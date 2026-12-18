package com.ventaclara.core.domain.common

import java.text.Normalizer

/**
 * Normaliza texto para búsquedas: minúsculas, sin acentos y con espacios simples.
 * Así "Anillo Diamonicé" se encuentra escribiendo "anillo diamonice".
 */
object TextNormalizer {
    private val marks = Regex("\\p{Mn}+")
    private val spaces = Regex("\\s+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace(spaces, " ")
            .trim()
}
