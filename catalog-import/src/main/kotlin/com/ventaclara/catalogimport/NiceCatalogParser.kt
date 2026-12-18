package com.ventaclara.catalogimport

import com.ventaclara.core.domain.money.MoneyFormat
import kotlin.math.abs

/**
 * Lector de catálogos NICE (formato de etiquetas verificado con las ediciones
 * 1026 y 1126 MEN):
 *
 * ```
 * [*]CÓDIGO[L]
 * [DIAMONICE®]
 * MEDIDA / TIPO (uno o más renglones, opcional)
 * $PRECIO
 * ```
 *
 * Una etiqueta empieza en un renglón que es un código y baja por los renglones
 * centrados debajo de él hasta encontrar el precio.
 */
class NiceCatalogParser : CatalogParser {
    override val id = "nice.labels.v1"
    override val brandName = "NICE"

    override fun confidence(pages: List<PageText>, fileName: String): Float {
        val lines = pages.flatMap { LineBuilder.build(it.glyphs) }
        val codes = lines.count { CODE.matches(it.compact) }
        val prices = lines.count { PRICE.matches(it.compact) }
        val legal = lines.any { it.text.contains("Diamonice", ignoreCase = true) || it.text.contains("NICE") }
        var score = 0f
        if (fileName.contains("NICE", ignoreCase = true)) score += 0.3f
        if (codes >= 3 && prices >= codes / 2) score += 0.5f
        if (legal) score += 0.2f
        return score.coerceAtMost(1f)
    }

    override fun parse(pages: List<PageText>, fileName: String): ParsedCatalog {
        val items = pages.flatMap { parsePage(it) }
        val edition = editionFromFileName(fileName) ?: editionFromCodes(items.map { it.code })
        val allText = pages.asSequence().flatMap { LineBuilder.build(it.glyphs) }.map { it.text }
        val isMen = fileName.contains("MEN", ignoreCase = true) || allText.any { it.contains("MEN´S") || it.contains("MEN'S") }
        val title = buildString {
            append("NICE")
            if (edition != null) append(' ').append(edition)
            if (isMen) append(" MEN")
            describeEdition(edition)?.let { append(" (").append(it).append(')') }
        }
        return ParsedCatalog(id, brandName, edition, title, pages.size, items)
    }

    fun parsePage(page: PageText): List<ParsedItem> {
        val lines = LineBuilder.build(page.glyphs)
        val notes = lines.filter { line -> LEGAL_NOTES.any { line.text.contains(it, ignoreCase = true) } }.map { it.text }
        val isEyewear = notes.any { it.contains("UV400", ignoreCase = true) } ||
            lines.any { it.text.contains("UV400", ignoreCase = true) }
        val used = mutableSetOf<TextLine>()
        return lines.filter { CODE.matches(it.compact) }.map { codeLine ->
            val block = mutableListOf<TextLine>()
            var current = codeLine
            var priceLine: TextLine? = null
            while (block.size < MAX_LABEL_LINES) {
                val next = lines
                    .filter { it !== current && it !== codeLine && it !in block && it !in used }
                    .filter { it.box.top - current.box.bottom in -2f..LINE_GAP }
                    .filter { abs(it.box.centerX - codeLine.box.centerX) < CENTER_TOLERANCE }
                    .minByOrNull { it.box.top }
                    ?: break
                if (CODE.matches(next.compact)) break
                current = next
                if (PRICE.matches(next.compact)) {
                    priceLine = next
                    break
                }
                block += next
            }
            used += block
            priceLine?.let { used += it }
            buildItem(page, codeLine, block, priceLine, notes, isEyewear)
        }
    }

    private fun buildItem(
        page: PageText,
        codeLine: TextLine,
        block: List<TextLine>,
        priceLine: TextLine?,
        notes: List<String>,
        isEyewear: Boolean,
    ): ParsedItem {
        val raw = codeLine.compact
        var material: String? = null
        val attributes = mutableListOf<String>()
        block.forEach { line ->
            val m = MATERIAL.find(line.text)
            if (m != null) {
                material = "DIAMONICE®"
                line.text.removeRange(m.range).trim().takeIf { it.isNotEmpty() }?.let { attributes += it }
            } else {
                attributes += line.text
            }
        }
        val box = Box.around(listOf(codeLine.box) + block.map { it.box } + listOfNotNull(priceLine?.box))
        return ParsedItem(
            code = raw.removePrefix("*"),
            page = page.number,
            toneMayVary = raw.startsWith("*"),
            material = material,
            attributes = attributes,
            options = AttributeRules.options(attributes),
            price = priceLine?.let { MoneyFormat.parse(it.compact) },
            suggestedCategory = AttributeRules.category(attributes, isEyewear),
            notes = notes,
            labelBox = box,
        )
    }

    companion object {
        val CODE = Regex("^\\*?\\d{6,7}L?$")
        val PRICE = Regex("^\\$\\d{1,3}(,\\d{3})*(\\.\\d{2})?$")
        private val MATERIAL = Regex("D\\s?IAMONICE\\s?(MR|®)?", RegexOption.IGNORE_CASE)
        private const val MAX_LABEL_LINES = 6
        /** Distancia máxima (pt) entre un renglón de la etiqueta y el siguiente. */
        private const val LINE_GAP = 4.5f
        /** Los renglones de una etiqueta están centrados bajo el código. */
        private const val CENTER_TOLERANCE = 35f
        private val LEGAL_NOTES = listOf(
            "Piedras de cristal", "baños de oro", "escala menor", "puede variar", "Armazón", "UV400", "hasta agotar",
        )
        private val FILE_EDITION = Regex("(?:CAT[_ -]?)?NICE[_ -]?(\\d{3,4})", RegexOption.IGNORE_CASE)
        private val MONTHS = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
        )

        fun editionFromFileName(name: String): String? = FILE_EDITION.find(name)?.groupValues?.get(1)

        /** La edición es el prefijo más común de los códigos (los 3 últimos dígitos son el número de pieza). */
        fun editionFromCodes(codes: List<String>): String? = codes
            .map { it.removeSuffix("L") }
            .filter { it.length >= 6 }
            .groupingBy { it.dropLast(3) }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        /** "1026" → "octubre 2026"; null si no tiene forma de mes y año. */
        fun describeEdition(edition: String?): String? {
            if (edition == null || edition.length !in 3..4) return null
            val month = edition.dropLast(2).toIntOrNull() ?: return null
            val year = edition.takeLast(2).toIntOrNull() ?: return null
            if (month !in 1..12) return null
            return "${MONTHS[month - 1]} 20${year.toString().padStart(2, '0')}"
        }
    }
}
