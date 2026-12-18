package com.ventaclara.catalogimport

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Pruebas "golden" con los catálogos reales. Los PDF no se suben al
 * repositorio (material de NICE): si no están en catalog-import/testdata, las
 * pruebas se omiten. Los datos esperados vienen de docs/productos-extraidos-prototipo.csv
 * (revisado a mano en la Etapa 0).
 */
class NiceCatalogGoldenTest {
    private val dir = File(System.getProperty("catalogs.dir") ?: "testdata")
    private val parser = NiceCatalogParser()

    private fun parse(name: String): Pair<ParsedCatalog, List<PageText>> {
        val file = File(dir, name)
        assumeTrue(file.exists(), "Falta $name en testdata/")
        DesktopPdf(file).use { pdf ->
            val pages = (1..pdf.pageCount).map { pdf.text(it) }
            assertThat(parser.confidence(pages, name)).isAtLeast(0.8f)
            return parser.parse(pages, name) to pages
        }
    }

    private fun expected(edition: String): Map<String, List<String>> {
        val csv = File(dir, "../../docs/productos-extraidos-prototipo.csv")
        return csv.readLines().drop(1).map { parseCsvLine(it) }.filter { it[0] == edition }.associateBy { it[2] }
    }

    @Test
    fun `catalogo 1026 - 91 productos con codigo, precio y atributos`() {
        val (catalog, _) = parse(F1026)
        assertThat(catalog.edition).isEqualTo("1026")
        assertThat(catalog.title).isEqualTo("NICE 1026 (octubre 2026)")
        assertThat(catalog.items.map { it.code }.toSet()).hasSize(91)
        assertThat(catalog.items.filter { it.price == null }).isEmpty()
        checkAgainstPrototype(catalog, expected("1026"))

        val earring = catalog.items.single { it.code == "1026036L" }
        assertThat(earring.material).isEqualTo("DIAMONICE®")
        assertThat(earring.attributes).containsExactly("Poste")
        assertThat(earring.suggestedCategory).isEqualTo("Aretes")
        assertThat(earring.price).isEqualTo(Money.ofPesos(399))

        val ring = catalog.items.single { it.code == "1026104" }
        assertThat(ring.toneMayVary).isTrue()
        assertThat(ring.options).containsExactly("6", "7", "8", "9", "10").inOrder()
        assertThat(ring.suggestedCategory).isEqualTo("Anillos")

        val glasses = catalog.items.filter { it.page == 24 }
        assertThat(glasses).hasSize(4)
        assertThat(glasses.map { it.suggestedCategory }.toSet()).containsExactly("Lentes de sol")
        assertThat(catalog.items.single { it.code == "1026031" }.suggestedCategory).isEqualTo("Collares")
    }

    @Test
    fun `catalogo 1126 MEN - 55 productos`() {
        val (catalog, _) = parse(FMEN)
        assertThat(catalog.edition).isEqualTo("1126")
        assertThat(catalog.title).isEqualTo("NICE 1126 MEN (noviembre 2026)")
        assertThat(catalog.items.map { it.code }.toSet()).hasSize(55)
        assertThat(catalog.items.filter { it.price == null }).isEmpty()
        checkAgainstPrototype(catalog, expected("1126 MEN"))
        assertThat(catalog.items.single { it.code == "1126072" }.options).containsExactly("9", "10", "11", "12").inOrder()
        assertThat(catalog.items.single { it.code == "1126034" }.suggestedCategory).isEqualTo("Pulseras")
    }

    private fun checkAgainstPrototype(catalog: ParsedCatalog, expected: Map<String, List<String>>) {
        assertThat(catalog.items.map { it.code }.toSet()).isEqualTo(expected.keys)
        catalog.items.forEach { item ->
            val row = expected.getValue(item.code)
            assertThat(item.page).isEqualTo(row[1].toInt())
            assertThat(item.toneMayVary).isEqualTo(row[3] == "sí")
            // El prototipo perdió 4 precios por su agrupación simple; el motor real los encuentra.
            if (row[5].isNotEmpty()) assertThat(item.price.toString()).isEqualTo(Money.ofPesos(row[5].filter { it.isDigit() }.toInt()).toString())
        }
    }

    /**
     * Recorta las fotos y genera hojas de revisión en build/photo-review.
     * Exige que casi todos los productos tengan foto; la calidad del recorte se
     * revisa viendo las hojas.
     */
    @Test
    fun `fotos - casi todos los productos tienen recorte`() {
        val review = File(System.getProperty("review.dir") ?: "build/photo-review").apply { mkdirs() }
        var total = 0
        var withPhoto = 0
        var high = 0
        listOf(F1026, FMEN).forEach { name ->
            val file = File(dir, name)
            assumeTrue(file.exists())
            DesktopPdf(file).use { pdf ->
                val pages = (1..pdf.pageCount).map { pdf.text(it) }
                val catalog = parser.parse(pages, name)
                catalog.items.groupBy { it.page }.forEach { (pageNumber, items) ->
                    val page = pages[pageNumber - 1]
                    val raster = pdf.render(pageNumber, 144f)
                    val guesses = PhotoLocator.locate(page, raster, items.map { it.labelBox }, LineBuilder.build(page.glyphs))
                    total += items.size
                    withPhoto += guesses.count { it.box != null }
                    high += guesses.count { it.confidence == PhotoGuess.Confidence.HIGH }
                    drawReview(raster, items, guesses, File(review, "${name.take(12)}_p$pageNumber.jpg"))
                    saveCrops(raster, items, guesses, File(review, "crops").apply { mkdirs() })
                }
            }
        }
        println("Fotos: $withPhoto/$total con recorte, $high seguras")
        assertThat(withPhoto.toFloat() / total).isAtLeast(0.95f)
    }

    /** Recortes individuales, para revisar a ojo la calidad de cada foto. */
    private fun saveCrops(raster: Raster, items: List<ParsedItem>, guesses: List<PhotoGuess>, dir: File) {
        val img = BufferedImage(raster.width, raster.height, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, raster.width, raster.height, raster.pixels, 0, raster.width)
        val s = raster.pixelsPerPoint
        items.zip(guesses).forEach { (item, guess) ->
            val b = guess.box ?: return@forEach
            val x = (b.x0 * s).toInt().coerceIn(0, raster.width - 1)
            val y = (b.top * s).toInt().coerceIn(0, raster.height - 1)
            val w = (b.width * s).toInt().coerceIn(1, raster.width - x)
            val h = (b.height * s).toInt().coerceIn(1, raster.height - y)
            ImageIO.write(img.getSubimage(x, y, w, h), "jpg", File(dir, "${item.code}.jpg"))
        }
    }

    private fun drawReview(raster: Raster, items: List<ParsedItem>, guesses: List<PhotoGuess>, out: File) {
        val img = BufferedImage(raster.width, raster.height, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, raster.width, raster.height, raster.pixels, 0, raster.width)
        val g = img.createGraphics()
        val s = raster.pixelsPerPoint
        g.stroke = BasicStroke(2f)
        val palette = listOf(Color.RED, Color.BLUE, Color.MAGENTA, Color(0, 140, 0), Color.ORANGE, Color.CYAN, Color.BLACK)
        items.forEachIndexed { i, item ->
            g.color = palette[i % palette.size]
            val l = item.labelBox
            g.drawRect((l.x0 * s).toInt(), (l.top * s).toInt(), (l.width * s).toInt(), (l.height * s).toInt())
            guesses[i].box?.let { b ->
                if (guesses[i].confidence == PhotoGuess.Confidence.LOW) g.stroke = BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(8f, 6f), 0f)
                g.drawRect((b.x0 * s).toInt(), (b.top * s).toInt(), (b.width * s).toInt(), (b.height * s).toInt())
                g.stroke = BasicStroke(2f)
            }
            g.drawString(item.code, (l.x0 * s).toInt(), (l.top * s).toInt() - 2)
        }
        g.dispose()
        ImageIO.write(img, "jpg", out)
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quoted = false
        for (c in line) {
            when {
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { out += cur.toString(); cur.clear() }
                else -> cur.append(c)
            }
        }
        out += cur.toString()
        return out
    }

    companion object {
        const val F1026 = "CAT_NICE_1026_MX_WEB_baja.pdf"
        const val FMEN = "CAT_NICE_1126_MEN_MX.pdf"
    }
}
