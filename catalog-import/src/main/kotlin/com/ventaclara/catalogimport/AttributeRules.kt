package com.ventaclara.catalogimport

/**
 * Interpreta los atributos de la etiqueta sin inventar datos: solo se
 * sugiere una categoría cuando la regla es clara; si no, queda vacía para que
 * la vendedora la elija.
 */
object AttributeRules {
    private val RANGE = Regex("^(\\d{1,2})\\s*al\\s*(\\d{1,2})$", RegexOption.IGNORE_CASE)
    private val SLASH_SIZES = Regex("^\\d{1,2}/\\d{1,2}(\\s*,\\s*\\d{1,2}/\\d{1,2})+,?$")
    private val LENGTH = Regex("^(\\d{1,3})\\s*cm\\b", RegexOption.IGNORE_CASE)
    private val EARRING = listOf("poste", "patente", "ear cuff", "arracada", "broquel")
    private val SET = Regex("^set de \\d+", RegexOption.IGNORE_CASE)

    /** Tallas o medidas que pueden convertirse en variantes. */
    fun options(attributes: List<String>): List<String> {
        val result = mutableListOf<String>()
        attributes.forEach { a ->
            val text = a.trim()
            RANGE.matchEntire(text)?.let { m ->
                val from = m.groupValues[1].toInt()
                val to = m.groupValues[2].toInt()
                if (from < to && to - from <= 12) (from..to).forEach { result += it.toString() }
                return@forEach
            }
            if (SLASH_SIZES.matches(text)) {
                result += text.trimEnd(',').split(',').map { it.trim() }
                return@forEach
            }
        }
        // Dos o más medidas distintas en renglones separados ("18 cm" / "21 cm").
        val lengths = attributes.filter { LENGTH.containsMatchIn(it.trim()) }
        if (result.isEmpty() && lengths.size >= 2) result += lengths.map { it.trim() }
        return result
    }

    fun category(attributes: List<String>, eyewearPage: Boolean): String? {
        val lower = attributes.map { it.trim().lowercase() }
        return when {
            eyewearPage && attributes.isEmpty() -> "Lentes de sol"
            lower.any { a -> SET.containsMatchIn(a) } -> "Sets"
            lower.any { a -> EARRING.any { a.contains(it) } } -> "Aretes"
            attributes.any { RANGE.matches(it.trim()) || SLASH_SIZES.matches(it.trim()) } -> "Anillos"
            else -> {
                val length = attributes.firstNotNullOfOrNull { LENGTH.find(it.trim())?.groupValues?.get(1)?.toInt() }
                when (length) {
                    null -> null
                    in 30..90 -> "Collares"
                    in 12..25 -> "Pulseras"
                    else -> null
                }
            }
        }
    }
}
