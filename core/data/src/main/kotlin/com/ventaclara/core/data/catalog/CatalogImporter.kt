package com.ventaclara.core.data.catalog

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.ventaclara.catalogimport.CatalogParser
import com.ventaclara.catalogimport.LineBuilder
import com.ventaclara.catalogimport.NiceCatalogParser
import com.ventaclara.catalogimport.PhotoGuess
import com.ventaclara.catalogimport.PhotoLocator
import com.ventaclara.core.data.db.CatalogEntity
import com.ventaclara.core.data.db.CatalogItemEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.di.ApplicationScope
import com.ventaclara.core.data.repository.Clock
import com.ventaclara.core.data.repository.IdGenerator
import com.ventaclara.core.domain.catalog.ImportError
import com.ventaclara.core.domain.catalog.ImportState
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.PageRect
import com.ventaclara.core.domain.catalog.PhotoConfidence
import com.ventaclara.core.domain.common.TextNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Importa un catálogo PDF en el teléfono (sección 14 del README):
 * huella → texto → etiquetas → fotos → guardado en una transacción.
 *
 * Corre en un alcance de la aplicación (no de la pantalla): la vendedora puede
 * salir de la pantalla y el avance sigue visible al volver (ADR-036).
 */
@Singleton
class CatalogImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: VentaClaraDatabase,
    private val readers: PdfReaderFactory,
    private val clock: Clock,
    private val ids: IdGenerator,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val parsers: List<CatalogParser> = listOf(NiceCatalogParser())
    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state.asStateFlow()

    val isBusy: Boolean get() = _state.value is ImportState.Reading || _state.value is ImportState.Photos

    /** Copia el archivo elegido y lo importa en segundo plano. */
    fun start(uri: Uri, fileName: String) {
        if (isBusy) return
        _state.value = ImportState.Reading(fileName)
        scope.launch {
            val temp = File(context.cacheDir, "importar.pdf")
            _state.value = try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
                }
                importFile(temp, fileName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ImportState.Failed(ImportError.Failed(e.message ?: e.javaClass.simpleName))
            } finally {
                temp.delete()
            }
        }
    }

    fun acknowledge() {
        if (!isBusy) _state.value = ImportState.Idle
    }

    internal suspend fun importFile(file: File, fileName: String): ImportState = withContext(Dispatchers.IO) {
        val sha = sha256(file)
        db.catalogDao().findBySha(sha)?.let { existing ->
            return@withContext ImportState.Done(existing.id, db.catalogDao().itemsOf(existing.id).size, alreadyImported = true)
        }
        _state.value = ImportState.Reading(fileName)
        val reader = try {
            readers.open(file)
        } catch (_: Exception) {
            return@withContext ImportState.Failed(ImportError.NotAPdf)
        }
        reader.use { pdf ->
            val pages = (1..pdf.pageCount).map { pdf.text(it) }
            val parser = parsers.maxBy { it.confidence(pages, fileName) }
            val parsed = parser.parse(pages, fileName)
            if (parsed.items.isEmpty()) return@withContext ImportState.Failed(ImportError.NoProducts)

            val catalogId = ids.newId()
            val brandId = VentaClaraDatabase.NICE_BRAND_ID
            val pdfPath = "$CATALOG_DIR/$catalogId.pdf"
            file.copyTo(File(context.filesDir, pdfPath), overwrite = true)

            // Fotos, página por página para no tener más de una imagen en memoria.
            val itemIds = parsed.items.associateWith { ids.newId() }
            val photos = mutableMapOf<String, Pair<PageRect?, PhotoGuess.Confidence>>()
            val byPage = parsed.items.groupBy { it.page }
            byPage.entries.forEachIndexed { index, (pageNumber, items) ->
                _state.value = ImportState.Photos(fileName, index + 1, byPage.size)
                val page = pages[pageNumber - 1]
                val raster = runCatching { pdf.render(pageNumber, RENDER_SCALE) }.getOrNull()
                if (raster == null) {
                    items.forEach { photos[itemIds.getValue(it)] = null to PhotoGuess.Confidence.NONE }
                    return@forEachIndexed
                }
                val guesses = PhotoLocator.locate(page, raster, items.map { it.labelBox }, LineBuilder.build(page.glyphs))
                items.zip(guesses).forEach { (item, guess) ->
                    val id = itemIds.getValue(item)
                    val rect = guess.box?.let { PageRect(it.x0, it.top, it.x1, it.bottom) }
                    if (rect != null) runCatching { CatalogImages.saveCrop(raster, rect, File(context.filesDir, photoPath(id))) }
                    photos[id] = rect to guess.confidence
                }
            }

            val now = clock.now()
            val first = pages.first()
            db.withTransaction {
                val dao = db.catalogDao()
                dao.insertCatalog(
                    CatalogEntity(
                        id = catalogId, brandId = brandId, edition = parsed.edition, title = parsed.title, fileName = fileName,
                        sha256 = sha, pageCount = parsed.pageCount, pageWidth = first.width, pageHeight = first.height,
                        parserId = parsed.parserId, pdfPath = pdfPath, importedAt = now,
                    ),
                )
                dao.insertItems(
                    parsed.items.distinctBy { it.code }.map { item ->
                        val id = itemIds.getValue(item)
                        val (rect, confidence) = photos[id] ?: (null to PhotoGuess.Confidence.NONE)
                        val previous = dao.latestPrice(brandId, item.code, catalogId)
                        // Lo que la vendedora corrigió en una edición anterior se conserva.
                        val earlier = dao.latestEdited(brandId, item.code, catalogId)
                        val name = earlier?.name ?: item.provisionalName
                        val category = earlier?.category ?: item.suggestedCategory
                        val attributes = item.attributesText
                        CatalogItemEntity(
                            id = id, catalogId = catalogId, brandId = brandId, code = item.code, name = name, page = item.page,
                            toneMayVary = item.toneMayVary, material = item.material, attributes = attributes,
                            options = item.options.joinToString("|"), publicPriceCents = item.price?.centavos,
                            previousPriceCents = previous, category = category, notes = item.notes.joinToString("\n"),
                            labelX0 = item.labelBox.x0, labelTop = item.labelBox.top, labelX1 = item.labelBox.x1, labelBottom = item.labelBox.bottom,
                            cropX0 = rect?.x0, cropTop = rect?.top, cropX1 = rect?.x1, cropBottom = rect?.bottom,
                            photoPath = rect?.let { photoPath(id) }, photoConfidence = confidence.toDomain().name,
                            status = ItemStatus.PENDING.name, edited = earlier != null,
                            searchText = searchText(item.code, name, attributes, category), updatedAt = now,
                        )
                    },
                )
            }
            ImportState.Done(catalogId, parsed.items.size, alreadyImported = false)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val CATALOG_DIR = "catalogs"
        const val PHOTO_DIR = "catalog_photos"
        /** 2 píxeles por punto ≈ 144 ppp: fotos nítidas en el teléfono sin agotar memoria. */
        const val RENDER_SCALE = 2f

        fun photoPath(itemId: String, version: Long? = null) =
            "$PHOTO_DIR/$itemId${version?.let { "-$it" }.orEmpty()}.jpg"

        fun searchText(code: String, name: String, attributes: String, category: String?) =
            TextNormalizer.normalize(listOfNotNull(code, name, attributes, category).joinToString(" "))
    }
}

internal fun PhotoGuess.Confidence.toDomain() = when (this) {
    PhotoGuess.Confidence.HIGH -> PhotoConfidence.HIGH
    PhotoGuess.Confidence.LOW -> PhotoConfidence.LOW
    PhotoGuess.Confidence.NONE -> PhotoConfidence.NONE
}
