package com.ventaclara.core.data

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.repository.CatalogSetupRepositoryImpl
import com.ventaclara.core.data.repository.InventoryRepositoryImpl
import com.ventaclara.core.data.repository.ProductRepositoryImpl
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.inventory.MovementError
import com.ventaclara.core.domain.inventory.MovementRequest
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.ProductError
import com.ventaclara.core.domain.product.ProductQuery
import com.ventaclara.core.domain.product.StockFilter
import com.ventaclara.core.domain.product.StockStatus
import com.ventaclara.core.domain.product.VariantDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProductInventoryRepositoryTest {

    private lateinit var db: VentaClaraDatabase
    private lateinit var products: ProductRepositoryImpl
    private lateinit var inventory: InventoryRepositoryImpl
    private lateinit var setup: CatalogSetupRepositoryImpl

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val clock = FakeClock()
        val ids = SequentialIds()
        products = ProductRepositoryImpl(db, clock, ids)
        inventory = InventoryRepositoryImpl(db, clock, ids)
        setup = CatalogSetupRepositoryImpl(db.brandDao(), db.categoryDao(), clock, ids)
    }

    @After
    fun tearDown() = db.close()

    private fun collar(stock: Int = 2, cost: Money? = Money(55_185)) = ProductDraft(
        brandId = VentaClaraDatabase.NICE_BRAND_ID,
        name = "Collar cadena con cristales",
        catalogCode = "1026031",
        publicPrice = Money.ofPesos(849),
        variants = listOf(VariantDraft(initialStock = stock, minStock = 1, cost = cost)),
    )

    private suspend fun saveOk(draft: ProductDraft): String =
        (products.save(draft) as Outcome.Success).value

    @Test
    fun `alta con inventario inicial registra movimiento y existencias`() = runTest {
        val id = saveOk(collar())
        val product = products.observeProduct(id).first()!!
        assertThat(product.totalStock).isEqualTo(2)
        assertThat(product.variants.single().label).isEqualTo("Única")
        val moves = inventory.observeMovements(id).first()
        assertThat(moves.single().type).isEqualTo(MovementType.INITIAL)
        assertThat(db.movementDao().countInconsistentVariants()).isEqualTo(0)
    }

    @Test
    fun `codigo duplicado en la misma marca se rechaza`() = runTest {
        saveOk(collar())
        val result = products.save(collar().copy(name = "Otro"))
        assertThat(result).isEqualTo(Outcome.Failure(listOf(ProductError.DuplicateCode)))
        // Sin marca o con otra marca sí se permite el mismo código.
        assertThat(products.save(collar().copy(brandId = null))).isInstanceOf(Outcome.Success::class.java)
    }

    @Test
    fun `entradas promedian costo y salidas no dejan negativos`() = runTest {
        val id = saveOk(collar(stock = 2, cost = Money.ofPesos(100)))
        val variantId = products.observeProduct(id).first()!!.variants.single().id

        val entry = MovementRequest(variantId, MovementType.PURCHASE, 2, unitCost = Money.ofPesos(200), occurredAt = 5)
        assertThat(inventory.record(entry)).isEqualTo(Outcome.Success(Unit))
        var variant = products.observeProduct(id).first()!!.variants.single()
        assertThat(variant.stock).isEqualTo(4)
        assertThat(variant.cost).isEqualTo(Money.ofPesos(150))

        val tooMuch = MovementRequest(variantId, MovementType.ADJUSTMENT, -5, reason = "Conteo", occurredAt = 6)
        assertThat(inventory.record(tooMuch)).isEqualTo(Outcome.Failure(listOf(MovementError.InsufficientStock(4))))

        val loss = MovementRequest(variantId, MovementType.ADJUSTMENT, -4, reason = "Pieza dañada", occurredAt = 7)
        assertThat(inventory.record(loss)).isEqualTo(Outcome.Success(Unit))
        variant = products.observeProduct(id).first()!!.variants.single()
        assertThat(variant.stock).isEqualTo(0)
        assertThat(products.observeProduct(id).first()!!.status).isEqualTo(StockStatus.OUT)
        assertThat(db.movementDao().countInconsistentVariants()).isEqualTo(0)
    }

    @Test
    fun `busqueda sin acentos y filtros de existencias`() = runTest {
        saveOk(collar())
        saveOk(
            ProductDraft(
                name = "Anillo Diamonicé", catalogCode = "1026035", brandId = VentaClaraDatabase.NICE_BRAND_ID,
                variants = listOf(VariantDraft("", "7", 0), VariantDraft(null, "8", 1, minStock = 1)),
            ),
        )
        saveOk(ProductDraft(name = "Aretes poste", variants = listOf(VariantDraft(initialStock = 0))))

        assertThat(products.observeProducts(ProductQuery(text = "diamonice")).first().map { it.name })
            .containsExactly("Anillo Diamonicé")
        assertThat(products.observeProducts(ProductQuery(text = "1026031")).first()).hasSize(1)
        assertThat(products.observeProducts(ProductQuery(text = "nice")).first()).hasSize(2)
        assertThat(products.observeProducts(ProductQuery(filter = StockFilter.OUT)).first().map { it.name })
            .containsExactly("Aretes poste")
        assertThat(products.observeProducts(ProductQuery(filter = StockFilter.LOW)).first().map { it.name })
            .containsExactly("Anillo Diamonicé")
    }

    @Test
    fun `resumen de inventario separa piezas sin costo`() = runTest {
        saveOk(collar(stock = 2, cost = Money.ofPesos(500)))
        saveOk(ProductDraft(name = "Pulsera", publicPrice = Money.ofPesos(300), variants = listOf(VariantDraft(initialStock = 3))))
        val s = inventory.observeSummary().first()
        assertThat(s.productCount).isEqualTo(2)
        assertThat(s.totalUnits).isEqualTo(5)
        assertThat(s.valueAtCost).isEqualTo(Money.ofPesos(1000))
        assertThat(s.valueAtSalePrice).isEqualTo(Money.ofPesos(849 * 2 + 300 * 3))
        assertThat(s.unitsWithoutCost).isEqualTo(3)
    }

    @Test
    fun `categorias sin duplicar por mayusculas o acentos`() = runTest {
        val a = setup.upsertCategory("Tobilleras")
        val b = setup.upsertCategory("  tobilleras ")
        assertThat(b.id).isEqualTo(a.id)
        assertThat(setup.upsertCategory("ARETES").name).isEqualTo("Aretes")
    }

    @Test
    fun `editar no cambia existencias y archivar oculta el producto`() = runTest {
        val id = saveOk(collar(stock = 3))
        val p = products.observeProduct(id).first()!!
        val edited = collar().copy(
            id = id, name = "Collar editado",
            variants = listOf(VariantDraft(id = p.variants.single().id, label = "Única", initialStock = 99, minStock = 2)),
        )
        saveOk(edited)
        val after = products.observeProduct(id).first()!!
        assertThat(after.name).isEqualTo("Collar editado")
        assertThat(after.totalStock).isEqualTo(3)
        products.archive(id)
        assertThat(products.observeProducts(ProductQuery()).first()).isEmpty()
    }
}
