package com.ventaclara.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.data.backup.BackupCrypto
import com.ventaclara.core.data.backup.BackupManager
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.data.repository.CustomerRepositoryImpl
import com.ventaclara.core.data.repository.ProductRepositoryImpl
import com.ventaclara.core.data.repository.SalesRepositoryImpl
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.backup.BackupError
import com.ventaclara.core.domain.backup.LocalBackup
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.VariantDraft
import com.ventaclara.core.domain.sales.AllocationStrategy
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.PaymentRequest
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.SaleDraft
import com.ventaclara.core.domain.sales.SaleLineDraft
import com.ventaclara.core.domain.sales.SaleType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VentaClaraDatabase
    private lateinit var products: ProductRepositoryImpl
    private lateinit var customers: CustomerRepositoryImpl
    private lateinit var sales: SalesRepositoryImpl
    private lateinit var backups: BackupManager
    private val clock = FakeClock()
    private val password = "collar-dorado-2026".toCharArray()

    @Before
    fun setUp() {
        File(context.filesDir, "backups").deleteRecursively()
        File(context.filesDir, "photos").deleteRecursively()
        db = inMemoryDatabase()
        val ids = SequentialIds()
        products = ProductRepositoryImpl(db, clock, ids)
        customers = CustomerRepositoryImpl(db, clock, ids)
        sales = SalesRepositoryImpl(db, clock, ids)
        val prefs = UserPreferencesRepository(
            PreferenceDataStoreFactory.create { File(context.cacheDir, "prefs-${UUID.randomUUID()}.preferences_pb") },
        )
        backups = BackupManager(context, db, prefs, clock).apply { iterations = 1_000 }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed() {
        File(context.filesDir, "photos").mkdirs()
        File(context.filesDir, "photos/collar.jpg").writeBytes(byteArrayOf(1, 2, 3, 4))
        val productId = (products.save(
            ProductDraft(
                brandId = VentaClaraDatabase.NICE_BRAND_ID, name = "Collar", publicPrice = Money.ofPesos(600),
                photoPath = "photos/collar.jpg", variants = listOf(VariantDraft(initialStock = 3, cost = Money.ofPesos(390))),
            ),
        ) as Outcome.Success).value
        val variantId = products.observeProduct(productId).first()!!.variants.single().id
        val lupita = (customers.save(CustomerDraft(name = "Lupita", previousBalance = Money.ofPesos(100))) as Outcome.Success).value
        sales.createSale(
            SaleDraft(lupita, SaleType.CREDIT, listOf(SaleLineDraft(productId, variantId, "Collar", null, null, 1,
                Money.ofPesos(600), Money.ofPesos(600), Money.ZERO, Money.ofPesos(390), 3)), soldAt = clock.now()),
            "venta-1",
        )
        sales.recordPayment(
            PaymentRequest("pago-1", PaymentTarget.Customer(lupita), Money.ofPesos(250), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
    }

    private suspend fun export(): ByteArray = ByteArrayOutputStream().also { backups.exportEncrypted(it, password) }.toByteArray()

    private suspend fun receivable() = customers.observeReceivables().first().total

    @Test
    fun `respaldar y restaurar devuelve exactamente los mismos datos y fotos`() = runTest {
        seed()
        assertThat(receivable()).isEqualTo(Money.ofPesos(450))
        val file = export()

        // Después del respaldo cambian cosas: otra clienta, otro abono y se pierde la foto.
        customers.save(CustomerDraft(name = "Mari"))
        val lupita = customers.observeCustomers("lupita", CustomerFilter.ALL).first().single().customer.id
        sales.recordPayment(
            PaymentRequest("pago-2", PaymentTarget.Customer(lupita), Money.ofPesos(450), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        File(context.filesDir, "photos/collar.jpg").delete()

        val prepared = (backups.openEncrypted(ByteArrayInputStream(file), password) as Outcome.Success).value
        assertThat(prepared.summary.products).isEqualTo(1)
        assertThat(prepared.summary.customers).isEqualTo(1)
        assertThat(prepared.summary.sales).isEqualTo(2)
        assertThat(prepared.summary.payments).isEqualTo(1)
        assertThat(prepared.summary.photos).isEqualTo(1)

        assertThat(backups.restore(prepared)).isEqualTo(Outcome.Success(Unit))
        assertThat(customers.observeCustomers("", CustomerFilter.ALL).first().map { it.customer.name }).containsExactly("Lupita")
        assertThat(receivable()).isEqualTo(Money.ofPesos(450))
        assertThat(File(context.filesDir, "photos/collar.jpg").readBytes()).isEqualTo(byteArrayOf(1, 2, 3, 4))
        assertThat(backups.checkConsistency().isHealthy).isTrue()
        // Antes de restaurar se guardó una copia de los datos que había.
        assertThat(backups.listLocalBackups().map { it.kind }).contains(LocalBackup.Kind.BEFORE_RESTORE)
    }

    @Test
    fun `contrasena incorrecta o archivo alterado no se restauran`() = runTest {
        seed()
        val file = export()
        assertThat(backups.openEncrypted(ByteArrayInputStream(file), "otra-contrasena".toCharArray()))
            .isEqualTo(Outcome.Failure(listOf(BackupError.WrongPasswordOrCorrupt)))
        val tampered = file.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertThat(backups.openEncrypted(ByteArrayInputStream(tampered), password))
            .isEqualTo(Outcome.Failure(listOf(BackupError.WrongPasswordOrCorrupt)))
        assertThat(backups.openEncrypted(ByteArrayInputStream("hola".toByteArray()), password))
            .isEqualTo(Outcome.Failure(listOf(BackupError.NotABackup)))
    }

    @Test
    fun `el archivo no contiene datos legibles sin la contrasena`() = runTest {
        seed()
        val text = String(export(), Charsets.ISO_8859_1)
        assertThat(text).startsWith("VCBK")
        assertThat(text).doesNotContain("Lupita")
        assertThat(text).doesNotContain("Collar")
    }

    @Test
    fun `restaurar copia local diaria y conservar solo siete`() = runTest {
        assertThat(backups.runDailyBackupIfDue()).isNull() // sin datos no hay nada que respaldar
        seed()
        val daily = backups.runDailyBackupIfDue()!!
        assertThat(backups.runDailyBackupIfDue()).isNull() // ya hay una reciente
        customers.save(CustomerDraft(name = "Mari"))
        val prepared = (backups.prepareLocal(daily) as Outcome.Success).value
        backups.restore(prepared)
        assertThat(customers.observeCustomers("", CustomerFilter.ALL).first()).hasSize(1)

        repeat(9) { clock.time += 1_000; backups.createLocalBackup(LocalBackup.Kind.DAILY) }
        assertThat(backups.listLocalBackups().count { it.kind == LocalBackup.Kind.DAILY }).isEqualTo(7)
    }

    @Test
    fun `la revision detecta existencias desfasadas y las repara`() = runTest {
        seed()
        db.openHelper.writableDatabase.execSQL("UPDATE product_variant SET stock = 10")
        assertThat(backups.checkConsistency().stockMismatches).isEqualTo(1)
        backups.repairStock()
        assertThat(backups.checkConsistency().isHealthy).isTrue()
    }

    @Test
    fun `el respaldo incluye todas las tablas de la base`() {
        val tables = db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT IN ('android_metadata', 'room_master_table', 'sqlite_sequence')",
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        val field = Class.forName("com.ventaclara.core.data.backup.DatabaseSnapshot").getDeclaredField("TABLES").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val listed = field.get(null) as List<String>
        val excluded = Class.forName("com.ventaclara.core.data.backup.DatabaseSnapshot").getDeclaredField("EXCLUDED")
            .apply { isAccessible = true }.get(null) as List<String>
        assertThat(listed + excluded).containsExactlyElementsIn(tables)
    }

    @Test
    fun `cifrado - ida y vuelta`() {
        val out = ByteArrayOutputStream()
        BackupCrypto.encrypt(out, "secreto".toCharArray(), iterations = 1_000).use { it.write("hola mundo".toByteArray()) }
        val back = BackupCrypto.decrypt(ByteArrayInputStream(out.toByteArray()), "secreto".toCharArray()).readBytes()
        assertThat(String(back)).isEqualTo("hola mundo")
    }
}
