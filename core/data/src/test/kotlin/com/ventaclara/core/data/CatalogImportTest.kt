package com.ventaclara.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.ventaclara.catalogimport.Box
import com.ventaclara.catalogimport.Glyph
import com.ventaclara.catalogimport.PageText
import com.ventaclara.catalogimport.Raster
import com.ventaclara.core.data.catalog.AndroidPdfReaderFactory
import com.ventaclara.core.data.catalog.CatalogImporter
import com.ventaclara.core.data.catalog.CatalogRepositoryImpl
import com.ventaclara.core.data.catalog.PdfReader
import com.ventaclara.core.data.catalog.PdfReaderFactory
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.catalog.CatalogItemEdit
import com.ventaclara.core.domain.catalog.ImportError
import com.ventaclara.core.domain.catalog.ImportState
import com.ventaclara.core.domain.catalog.ItemFilter
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.PageRect
import com.ventaclara.core.domain.catalog.PhotoConfidence
import com.ventaclara.core.domain.catalog.ReviewLevel
import com.ventaclara.core.domain.money.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatalogImportTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VentaClaraDatabase
    private lateinit var importer: CatalogImporter
    private lateinit var repo: CatalogRepositoryImpl
    private val clock = FakeClock()
    private var prices = mapOf("1026031" to "$849", "1026104" to "$349")

    /** PDF falso: una página con dos etiquetas NICE y dos "joyas" doradas encima de ellas. */
    private val fakeReaders = PdfReaderFactory { file ->
        if (!file.readText().startsWith("%PDF")) throw com.ventaclara.core.data.catalog.InvalidPdfException(IllegalStateException())
        object : PdfReader {
            override val pageCount = 1
            override fun text(page: Int) = PageText(
                1, 400f, 500f,
                label(100f, 300f, "1026031", "42 cm + 10 cm ext.", prices.getValue("1026031")) +
                    label(280f, 300f, "*1026104", "6 al 10", prices.getValue("1026104")),
            )
            override fun render(page: Int, pixelsPerPoint: Float): Raster {
                val w = (400 * pixelsPerPoint).toInt()
                val h = (500 * pixelsPerPoint).toInt()
                val px = IntArray(w * h) { 0xFFF4F4F4.toInt() }
                fun blob(x0: Int, y0: Int, x1: Int, y1: Int) {
                    for (y in (y0 * pixelsPerPoint).toInt() until (y1 * pixelsPerPoint).toInt())
                        for (x in (x0 * pixelsPerPoint).toInt() until (x1 * pixelsPerPoint).toInt()) px[y * w + x] = 0xFFD4A017.toInt()
                }
                blob(70, 150, 170, 280)
                blob(260, 200, 330, 285)
                return Raster(w, h, px, pixelsPerPoint)
            }
            override fun close() = Unit
        }
    }

    private fun label(centerX: Float, top: Float, vararg lines: String): List<Glyph> = lines.flatMapIndexed { i, text ->
        val size = 7f
        val width = text.length * size * 0.55f
        val y = top + i * 8f
        text.mapIndexed { j, c ->
            val x = centerX - width / 2 + j * size * 0.55f
            Glyph(c.toString(), Box(x, y, x + size * 0.5f, y + size), size)
        }
    }

    private fun pdf(name: String, content: String = "%PDF-1.4 $name"): File =
        File(context.cacheDir, name).apply { writeText(content) }

    @Before
    fun setUp() {
        File(context.filesDir, "catalog_photos").deleteRecursively()
        File(context.filesDir, "catalogs").deleteRecursively()
        db = inMemoryDatabase()
        importer = CatalogImporter(context, db, fakeReaders, clock, SequentialIds(), CoroutineScope(Dispatchers.Unconfined))
        repo = CatalogRepositoryImpl(context, db, fakeReaders, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `importa etiquetas, precios, opciones y recorta fotos`() = runBlocking<Unit> {
        val done = importer.importFile(pdf("CAT_NICE_1026.pdf"), "CAT_NICE_1026.pdf") as ImportState.Done
        assertThat(done.items).isEqualTo(2)
        assertThat(done.alreadyImported).isFalse()

        val catalog = repo.observeCatalog(done.catalogId).first()!!
        assertThat(catalog.title).isEqualTo("NICE 1026 (octubre 2026)")
        assertThat(catalog.pendingCount).isEqualTo(2)

        val items = repo.observeItems(done.catalogId, ItemFilter.ALL, "").first().associateBy { it.code }
        val necklace = items.getValue("1026031")
        assertThat(necklace.publicPrice).isEqualTo(Money.ofPesos(849))
        assertThat(necklace.category).isEqualTo("Collares")
        assertThat(necklace.name).isEqualTo("Collar 1026031")
        assertThat(necklace.photoConfidence).isEqualTo(PhotoConfidence.HIGH)
        assertThat(File(context.filesDir, necklace.photoPath!!).length()).isGreaterThan(0L)
        // El recorte cubre la joya de arriba de la etiqueta, no la de al lado.
        assertThat(necklace.crop!!.x0).isLessThan(75f)
        assertThat(necklace.crop!!.x1).isLessThan(200f)

        val ring = items.getValue("1026104")
        assertThat(ring.toneMayVary).isTrue()
        assertThat(ring.options).containsExactly("6", "7", "8", "9", "10").inOrder()
        assertThat(ring.category).isEqualTo("Anillos")
        assertThat(ring.reviewLevel).isEqualTo(ReviewLevel.READY)
    }

    @Test
    fun `el mismo PDF no se importa dos veces y un archivo que no es PDF se rechaza`() = runBlocking<Unit> {
        val first = importer.importFile(pdf("a.pdf"), "a.pdf") as ImportState.Done
        val second = importer.importFile(pdf("a.pdf"), "a.pdf") as ImportState.Done
        assertThat(second.alreadyImported).isTrue()
        assertThat(second.catalogId).isEqualTo(first.catalogId)
        assertThat(repo.observeCatalogs().first()).hasSize(1)

        val bad = importer.importFile(pdf("foto.pdf", "JPEG"), "foto.pdf")
        assertThat(bad).isEqualTo(ImportState.Failed(ImportError.NotAPdf))
    }

    @Test
    fun `nueva edicion detecta cambio de precio y conserva correcciones`() = runBlocking<Unit> {
        val first = importer.importFile(pdf("CAT_NICE_926.pdf"), "CAT_NICE_926.pdf") as ImportState.Done
        val old = repo.observeItems(first.catalogId, ItemFilter.ALL, "").first().first { it.code == "1026031" }
        repo.updateItem(old.id, CatalogItemEdit("Collar barbada cristales", "Collares", old.publicPrice, old.attributes))

        prices = mapOf("1026031" to "$899", "1026104" to "$349")
        val second = importer.importFile(pdf("CAT_NICE_1026.pdf"), "CAT_NICE_1026.pdf") as ImportState.Done
        val items = repo.observeItems(second.catalogId, ItemFilter.ALL, "").first().associateBy { it.code }
        assertThat(items.getValue("1026031").previousPrice).isEqualTo(Money.ofPesos(849))
        assertThat(items.getValue("1026031").priceChanged).isTrue()
        assertThat(items.getValue("1026031").name).isEqualTo("Collar barbada cristales")
        assertThat(items.getValue("1026104").priceChanged).isFalse()

        // Búsqueda en todos los catálogos, sin acentos.
        assertThat(repo.search("BARBADA").first().map { it.catalogId }).containsExactly(second.catalogId, first.catalogId)
    }

    @Test
    fun `aceptar listos, descartar, recortar de nuevo y borrar catalogo`() = runBlocking<Unit> {
        val done = importer.importFile(pdf("c.pdf"), "c.pdf") as ImportState.Done
        val items = repo.observeItems(done.catalogId, ItemFilter.ALL, "").first()
        val ready = items.count { it.reviewLevel == ReviewLevel.READY }
        assertThat(repo.acceptReady(done.catalogId)).isEqualTo(ready)
        assertThat(repo.observeItems(done.catalogId, ItemFilter.ACCEPTED, "").first()).hasSize(ready)

        val ring = items.first { it.code == "1026104" }
        repo.setStatus(ring.id, ItemStatus.DISCARDED)
        assertThat(repo.observeItems(done.catalogId, ItemFilter.ALL, "").first().map { it.code }).doesNotContain("1026104")
        assertThat(repo.search("1026104").first()).isEmpty()

        val necklace = items.first { it.code == "1026031" }
        repo.setCrop(necklace.id, PageRect(150f, 120f, 60f, 290f))
        val recropped = repo.getItem(necklace.id)!!
        assertThat(recropped.crop).isEqualTo(PageRect(60f, 120f, 150f, 290f))
        assertThat(recropped.photoPath).isNotEqualTo(necklace.photoPath)
        assertThat(File(context.filesDir, necklace.photoPath!!).exists()).isFalse()
        assertThat(File(context.filesDir, recropped.photoPath!!).exists()).isTrue()
        assertThat(repo.pageImage(done.catalogId, 1)).isNotNull()

        repo.deleteCatalog(done.catalogId)
        assertThat(repo.observeCatalogs().first()).isEmpty()
        assertThat(File(context.filesDir, recropped.photoPath!!).exists()).isFalse()
    }

    /** Lector real de Android (pdfbox-android) con el catálogo verdadero, si está en catalog-import/testdata. */
    @Test
    fun `lector de Android extrae los 91 productos del catalogo 1026`() = runBlocking<Unit> {
        val file = File("../../catalog-import/testdata/CAT_NICE_1026_MX_WEB_baja.pdf").takeIf { it.exists() }
            ?: File("../catalog-import/testdata/CAT_NICE_1026_MX_WEB_baja.pdf")
        assumeTrue(file.exists())
        val reader = AndroidPdfReaderFactory(context)
        // En Robolectric PdfRenderer no dibuja: se prueba el texto; las fotos quedan sin recorte.
        val real = CatalogImporter(context, db, { f -> reader.open(f) }, clock, SequentialIds(), CoroutineScope(Dispatchers.Unconfined))
        val done = real.importFile(file, file.name) as ImportState.Done
        assertThat(done.items).isEqualTo(91)
        val items = repo.observeItems(done.catalogId, ItemFilter.ALL, "").first()
        assertThat(items.count { it.publicPrice != null }).isEqualTo(91)
        assertThat(items.first { it.code == "1026036L" }.attributes).isEqualTo("DIAMONICE® · Poste")
    }
}
