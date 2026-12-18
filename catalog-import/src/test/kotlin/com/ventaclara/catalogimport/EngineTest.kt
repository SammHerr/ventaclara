package com.ventaclara.catalogimport

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Test

/** Pruebas del motor con datos sintéticos: siempre corren, haya o no catálogos reales. */
class EngineTest {

    private fun glyphs(text: String, x: Float, top: Float, size: Float = 7f, advance: Float = size * 0.55f): List<Glyph> =
        text.mapIndexed { i, c -> Glyph(c.toString(), Box(x + i * advance, top, x + i * advance + advance * 0.9f, top + size), size) }

    @Test
    fun `une versalitas de distinto tamano y separa palabras`() {
        // "D" grande + "IAMONICE" chico + "MR" volado, como en el catálogo 1026.
        val g = glyphs("D", 100f, 0f, 9f) + glyphs("IAMONICE", 104.9f, 2.2f, 6f) + glyphs("MR", 131f, 2f, 3.5f) +
            glyphs("42", 100f, 20f) + glyphs("cm", 110f, 20f)
        val lines = LineBuilder.build(g)
        assertThat(lines.map { it.text }).containsExactly("DIAMONICEMR", "42 cm").inOrder()
    }

    @Test
    fun `interletrado negativo no parte el codigo`() {
        val g = glyphs("1026031", 50f, 10f, advance = 3.2f)
        assertThat(LineBuilder.build(g).single().text).isEqualTo("1026031")
    }

    @Test
    fun `reglas de atributos sin inventar categoria`() {
        assertThat(AttributeRules.options(listOf("6 al 10"))).containsExactly("6", "7", "8", "9", "10").inOrder()
        assertThat(AttributeRules.options(listOf("6/7, 8/9"))).containsExactly("6/7", "8/9").inOrder()
        assertThat(AttributeRules.options(listOf("18 cm", "21 cm"))).containsExactly("18 cm", "21 cm").inOrder()
        assertThat(AttributeRules.options(listOf("42 cm + 10 cm ext."))).isEmpty()

        assertThat(AttributeRules.category(listOf("Poste"), false)).isEqualTo("Aretes")
        assertThat(AttributeRules.category(listOf("Ear Cuff"), false)).isEqualTo("Aretes")
        assertThat(AttributeRules.category(listOf("9 al 12"), false)).isEqualTo("Anillos")
        assertThat(AttributeRules.category(listOf("60 cm"), false)).isEqualTo("Collares")
        assertThat(AttributeRules.category(listOf("14 cm + 2 cm ext."), false)).isEqualTo("Pulseras")
        assertThat(AttributeRules.category(listOf("Set de 5", "Medida Única"), false)).isEqualTo("Sets")
        assertThat(AttributeRules.category(emptyList(), true)).isEqualTo("Lentes de sol")
        // "Ajustable" puede ser anillo o pulsera: no se adivina.
        assertThat(AttributeRules.category(listOf("Ajustable"), false)).isNull()
        assertThat(AttributeRules.category(listOf("Medida Única"), false)).isNull()
    }

    @Test
    fun `edicion desde nombre o codigos`() {
        assertThat(NiceCatalogParser.editionFromFileName("CAT_NICE_1026_MX_WEB_baja.pdf")).isEqualTo("1026")
        assertThat(NiceCatalogParser.editionFromFileName("catalogo.pdf")).isNull()
        assertThat(NiceCatalogParser.editionFromCodes(listOf("1126031L", "1126032", "926756"))).isEqualTo("1126")
        assertThat(NiceCatalogParser.describeEdition("926")).isEqualTo("septiembre 2026")
        assertThat(NiceCatalogParser.describeEdition("1399")).isNull()
    }

    @Test
    fun `etiqueta completa con asterisco, material y precio con miles`() {
        val page = PageText(
            1, 400f, 500f,
            glyphs("*1026041", 100f, 100f) + glyphs("D", 98f, 108f, 9f) + glyphs("IAMONICE", 102.9f, 110f, 6f) +
                glyphs("44 cm + 5 cm ext.", 90f, 118f) + glyphs("$3,999", 102f, 126f) +
                // Otra etiqueta en otra columna no se mezcla.
                glyphs("1026042", 250f, 108f) + glyphs("Poste", 255f, 116f) + glyphs("$799", 256f, 124f),
        )
        val items = NiceCatalogParser().parsePage(page).associateBy { it.code }
        val necklace = items.getValue("1026041")
        assertThat(necklace.toneMayVary).isTrue()
        assertThat(necklace.material).isEqualTo("DIAMONICE®")
        assertThat(necklace.attributes).containsExactly("44 cm + 5 cm ext.")
        assertThat(necklace.price).isEqualTo(Money.ofPesos(3999))
        assertThat(necklace.provisionalName).isEqualTo("Collar 1026041")
        assertThat(items.getValue("1026042").attributes).containsExactly("Poste")
        assertThat(items.getValue("1026042").price).isEqualTo(Money.ofPesos(799))
    }

    @Test
    fun `foto - cada pieza va con su etiqueta y las fotos de ambiente se ignoran`() {
        val scale = 2f
        val w = 800
        val h = 1000
        val px = IntArray(w * h) { 0xFFF2F2F2.toInt() }
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
            for (y in (y0 * scale).toInt() until (y1 * scale).toInt()) for (x in (x0 * scale).toInt() until (x1 * scale).toInt()) px[y * w + x] = color
        }
        val gold = 0xFFD4A017.toInt()
        fill(40, 60, 120, 150, gold) // pieza sobre la etiqueta A (80, 160)
        fill(260, 40, 330, 140, gold) // pieza sobre la etiqueta B (300, 160)
        fill(20, 260, 380, 480, 0xFF553322.toInt()) // foto de ambiente sólida (modelo)
        val labels = listOf(Box(70f, 160f, 95f, 180f), Box(290f, 160f, 315f, 180f))
        val page = PageText(1, 400f, 500f, emptyList())
        val guesses = PhotoLocator.locate(page, Raster(w, h, px, scale), labels, emptyList())
        val a = guesses[0].box!!
        val b = guesses[1].box!!
        assertThat(a.x0).isLessThan(45f)
        assertThat(a.x1).isLessThan(140f)
        assertThat(a.bottom).isLessThan(170f)
        assertThat(b.x0).isGreaterThan(240f)
        assertThat(guesses.map { it.confidence }).containsExactly(PhotoGuess.Confidence.HIGH, PhotoGuess.Confidence.HIGH)
    }
}
