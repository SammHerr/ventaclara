package com.ventaclara.core.data.backup

import android.content.Context
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.data.repository.Clock
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.backup.BackupError
import com.ventaclara.core.domain.backup.BackupSummary
import com.ventaclara.core.domain.backup.ConsistencyReport
import com.ventaclara.core.domain.backup.LocalBackup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** Respaldo listo para restaurarse: ya se descifró y verificó en un archivo temporal. */
class PreparedRestore internal constructor(internal val file: File, val summary: BackupSummary)

/**
 * Respaldo y restauración (README §18).
 *
 * - **Respaldo externo:** ZIP (manifest + datos JSON + fotos) cifrado con la contraseña de la
 *   vendedora; ella elige dónde guardarlo (Drive, WhatsApp, computadora).
 * - **Copias automáticas locales:** una al día (se conservan 7) y una antes de cada
 *   restauración (se conservan 3). Viven en el almacenamiento privado de la app, que el
 *   sistema ya cifra, para poder deshacer errores sin pedir contraseña.
 * - **Restaurar** valida formato, versión y suma de verificación antes de tocar nada, guarda
 *   una copia de los datos actuales y reemplaza todo en una sola transacción.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: VentaClaraDatabase,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    /** Solo una operación de respaldo/restauración a la vez. */
    private val mutex = Mutex()
    internal var iterations = BackupCrypto.DEFAULT_ITERATIONS

    private val photosDir get() = File(context.filesDir, PHOTOS)
    private val localDir get() = File(context.filesDir, "backups").apply { mkdirs() }

    // ---------- Respaldo externo cifrado ----------

    suspend fun exportEncrypted(out: OutputStream, password: CharArray): BackupSummary = mutex.withLock {
        withContext(Dispatchers.IO) {
            val summary = BackupCrypto.encrypt(out, password, iterations).use { writeArchive(it) }
            preferences.setLastExternalBackup(summary.createdAt)
            summary
        }
    }

    suspend fun openEncrypted(input: InputStream, password: CharArray): Outcome<PreparedRestore, BackupError> =
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val temp = File(context.cacheDir, "restaurar.zip")
                try {
                    BackupCrypto.decrypt(input, password).use { plain -> temp.outputStream().use { plain.copyTo(it) } }
                } catch (e: BackupCrypto.InvalidFormatException) {
                    temp.delete()
                    return@withContext Outcome.Failure(listOf(BackupError.NotABackup))
                } catch (e: Exception) {
                    // Etiqueta GCM inválida: contraseña equivocada o archivo alterado.
                    temp.delete()
                    return@withContext Outcome.Failure(listOf(BackupError.WrongPasswordOrCorrupt))
                }
                inspect(temp)
            }
        }

    // ---------- Copias locales ----------

    suspend fun createLocalBackup(kind: LocalBackup.Kind): LocalBackup = mutex.withLock { createLocalUnlocked(kind) }

    private suspend fun createLocalUnlocked(kind: LocalBackup.Kind): LocalBackup = withContext(Dispatchers.IO) {
        val now = clock.now()
        val file = File(localDir, "${kind.prefix}-$now.$LOCAL_EXT")
        file.outputStream().use { writeArchive(it, now) }
        prune(kind)
        file.toLocalBackup()!!
    }

    fun listLocalBackups(): List<LocalBackup> =
        localDir.listFiles().orEmpty().mapNotNull { it.toLocalBackup() }.sortedByDescending { it.createdAt }

    suspend fun prepareLocal(backup: LocalBackup): Outcome<PreparedRestore, BackupError> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val source = File(localDir, backup.name)
            if (!source.exists()) return@withContext Outcome.Failure(listOf(BackupError.Failed("La copia ya no existe")))
            val temp = File(context.cacheDir, "restaurar.zip")
            source.copyTo(temp, overwrite = true)
            inspect(temp)
        }
    }

    /** Copia diaria: se llama al abrir la app. No hace nada si no hay datos o si ya hay una de hoy. */
    suspend fun runDailyBackupIfDue(): LocalBackup? = mutex.withLock {
        val last = listLocalBackups().firstOrNull { it.kind == LocalBackup.Kind.DAILY }
        if (last != null && clock.now() - last.createdAt < DAILY_INTERVAL_MS) return@withLock null
        if (!hasBusinessData()) return@withLock null
        createLocalUnlocked(LocalBackup.Kind.DAILY)
    }

    // ---------- Restaurar ----------

    suspend fun restore(prepared: PreparedRestore): Outcome<Unit, BackupError> = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                if (hasBusinessData()) createLocalUnlocked(LocalBackup.Kind.BEFORE_RESTORE)
                val staging = File(context.filesDir, "$PHOTOS.restaurando").apply { deleteRecursively(); mkdirs() }
                var data: JsonObject? = null
                ZipInputStream(prepared.file.inputStream().buffered()).use { zip ->
                    generateSequence { zip.nextEntry }.forEach { entry ->
                        when {
                            entry.name == DATA -> data = DatabaseSnapshot.json.parseToJsonElement(zip.readBytes().decodeToString()).jsonObject
                            entry.name.startsWith("$PHOTOS/") && !entry.isDirectory -> {
                                val name = entry.name.removePrefix("$PHOTOS/")
                                require(name.isNotEmpty() && '/' !in name && '\\' !in name && name != ".." && name != ".") { "Nombre de foto inválido" }
                                File(staging, name).outputStream().use { zip.copyTo(it) }
                            }
                        }
                    }
                }
                val content = data ?: return@withContext Outcome.Failure(listOf(BackupError.NotABackup))
                db.runInTransaction { DatabaseSnapshot.replaceAll(db.openHelper.writableDatabase, content) }
                photosDir.deleteRecursively()
                check(staging.renameTo(photosDir)) { "No se pudieron mover las fotos" }
                Outcome.Success(Unit)
            } catch (e: Exception) {
                Outcome.Failure(listOf(BackupError.Failed(e.message ?: e.javaClass.simpleName)))
            } finally {
                prepared.file.delete()
            }
        }
    }

    // ---------- Revisión de consistencia ----------

    suspend fun checkConsistency(): ConsistencyReport = withContext(Dispatchers.IO) {
        val sql = db.openHelper.readableDatabase
        fun count(query: String) = sql.query(query).use { it.moveToFirst(); it.getInt(0) }
        ConsistencyReport(
            stockMismatches = count(
                "SELECT COUNT(*) FROM product_variant v WHERE v.stock != " +
                    "(SELECT COALESCE(SUM(m.quantity), 0) FROM inventory_movement m WHERE m.variant_id = v.id)",
            ),
            negativeStock = count("SELECT COUNT(*) FROM product_variant WHERE stock < 0"),
            overpaidLines = count(
                "SELECT COUNT(*) FROM sale_line l WHERE l.returned_at IS NULL AND l.total_cents < " +
                    "(SELECT COALESCE(SUM(a.amount_cents), 0) FROM payment_allocation a JOIN payment p ON p.id = a.payment_id " +
                    "WHERE a.sale_line_id = l.id AND a.reversed_at IS NULL AND p.voided_at IS NULL)",
            ),
            overallocatedPayments = count(
                "SELECT COUNT(*) FROM payment p WHERE p.voided_at IS NULL AND p.amount_cents < " +
                    "(SELECT COALESCE(SUM(a.amount_cents), 0) FROM payment_allocation a WHERE a.payment_id = p.id AND a.reversed_at IS NULL)",
            ),
        )
    }

    /** Recalcula las existencias desde el libro de movimientos (la fuente de verdad). */
    suspend fun repairStock() = withContext(Dispatchers.IO) {
        db.runInTransaction {
            db.openHelper.writableDatabase.execSQL(
                "UPDATE product_variant SET stock = " +
                    "(SELECT COALESCE(SUM(m.quantity), 0) FROM inventory_movement m WHERE m.variant_id = product_variant.id)",
            )
        }
    }

    // ---------- Interno ----------

    private fun hasBusinessData(): Boolean = db.openHelper.readableDatabase
        .query("SELECT (SELECT COUNT(*) FROM product) + (SELECT COUNT(*) FROM customer)")
        .use { it.moveToFirst(); it.getInt(0) > 0 }

    /** Escribe el ZIP: manifest.json, data.json y las fotos. */
    private fun writeArchive(out: OutputStream, createdAt: Long = clock.now()): BackupSummary {
        var data: JsonObject? = null
        db.runInTransaction { data = DatabaseSnapshot.export(db.openHelper.readableDatabase) }
        val dataBytes = DatabaseSnapshot.json.encodeToString(JsonObject.serializer(), data!!).encodeToByteArray()
        val photos = photosDir.listFiles().orEmpty().filter { it.isFile }
        val summary = BackupSummary(
            createdAt = createdAt,
            appVersion = appVersion(),
            schemaVersion = db.openHelper.readableDatabase.version,
            products = DatabaseSnapshot.count(data!!, "product"),
            customers = DatabaseSnapshot.count(data!!, "customer"),
            sales = DatabaseSnapshot.count(data!!, "sale"),
            payments = DatabaseSnapshot.count(data!!, "payment"),
            photos = photos.size,
        )
        val zip = ZipOutputStream(out.buffered())
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write(manifest(summary, sha256(dataBytes)).toString().encodeToByteArray())
        zip.closeEntry()
        zip.putNextEntry(ZipEntry(DATA))
        zip.write(dataBytes)
        zip.closeEntry()
        photos.forEach { photo ->
            zip.putNextEntry(ZipEntry("$PHOTOS/${photo.name}"))
            photo.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.finish()
        zip.flush()
        return summary
    }

    /** Lee y verifica un ZIP ya descifrado sin modificar nada. */
    private fun inspect(file: File): Outcome<PreparedRestore, BackupError> {
        var manifest: JsonObject? = null
        var dataHash: String? = null
        var photos = 0
        try {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                generateSequence { zip.nextEntry }.forEach { entry ->
                    when {
                        entry.name == MANIFEST -> manifest = DatabaseSnapshot.json.parseToJsonElement(zip.readBytes().decodeToString()).jsonObject
                        entry.name == DATA -> dataHash = sha256(zip.readBytes())
                        entry.name.startsWith("$PHOTOS/") -> photos++
                    }
                }
            }
        } catch (e: Exception) {
            file.delete()
            return Outcome.Failure(listOf(BackupError.NotABackup))
        }
        val m = manifest
        if (m == null || m["app"]?.jsonPrimitive?.content != APP_ID || dataHash == null) {
            file.delete()
            return Outcome.Failure(listOf(BackupError.NotABackup))
        }
        if (m["dataSha256"]?.jsonPrimitive?.content != dataHash) {
            file.delete()
            return Outcome.Failure(listOf(BackupError.ChecksumMismatch))
        }
        val schema = m["schemaVersion"]!!.jsonPrimitive.int
        if (schema > db.openHelper.readableDatabase.version) {
            file.delete()
            return Outcome.Failure(listOf(BackupError.NewerVersion(schema)))
        }
        val counts = m["counts"]!!.jsonObject
        fun c(key: String) = counts[key]?.jsonPrimitive?.int ?: 0
        return Outcome.Success(
            PreparedRestore(
                file,
                BackupSummary(
                    createdAt = m["createdAt"]!!.jsonPrimitive.long, appVersion = m["appVersion"]?.jsonPrimitive?.content.orEmpty(),
                    schemaVersion = schema, products = c("product"), customers = c("customer"), sales = c("sale"),
                    payments = c("payment"), photos = photos,
                ),
            ),
        )
    }

    private fun manifest(s: BackupSummary, dataSha256: String) = JsonObject(
        mapOf(
            "app" to JsonPrimitive(APP_ID),
            "format" to JsonPrimitive(1),
            "appVersion" to JsonPrimitive(s.appVersion),
            "schemaVersion" to JsonPrimitive(s.schemaVersion),
            "createdAt" to JsonPrimitive(s.createdAt),
            "dataSha256" to JsonPrimitive(dataSha256),
            "counts" to JsonObject(
                mapOf(
                    "product" to JsonPrimitive(s.products), "customer" to JsonPrimitive(s.customers),
                    "sale" to JsonPrimitive(s.sales), "payment" to JsonPrimitive(s.payments), "photos" to JsonPrimitive(s.photos),
                ),
            ),
        ),
    )

    private fun prune(kind: LocalBackup.Kind) {
        val keep = if (kind == LocalBackup.Kind.DAILY) KEEP_DAILY else KEEP_BEFORE_RESTORE
        listLocalBackups().filter { it.kind == kind }.drop(keep).forEach { File(localDir, it.name).delete() }
    }

    private fun File.toLocalBackup(): LocalBackup? {
        val match = LOCAL_NAME.matchEntire(name) ?: return null
        val kind = LocalBackup.Kind.entries.firstOrNull { it.prefix == match.groupValues[1] } ?: return null
        return LocalBackup(name, match.groupValues[2].toLong(), length(), kind)
    }

    private fun appVersion(): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private val LocalBackup.Kind.prefix get() = when (this) {
        LocalBackup.Kind.DAILY -> "diario"
        LocalBackup.Kind.BEFORE_RESTORE -> "antes-de-restaurar"
    }

    companion object {
        private const val APP_ID = "ventaclara"
        private const val MANIFEST = "manifest.json"
        private const val DATA = "data.json"
        private const val PHOTOS = "photos"
        private const val LOCAL_EXT = "vczip"
        private val LOCAL_NAME = Regex("^(diario|antes-de-restaurar)-(\\d+)\\.vczip$")
        private const val DAILY_INTERVAL_MS = 20L * 60 * 60 * 1000
        private const val KEEP_DAILY = 7
        private const val KEEP_BEFORE_RESTORE = 3
        const val FILE_EXTENSION = "vcbackup"
    }
}
