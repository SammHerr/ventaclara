package com.ventaclara.catalogimport

import com.ventaclara.core.domain.money.Money

/** Un producto encontrado en el catálogo, antes de que la vendedora lo revise. */
data class ParsedItem(
    /** Código tal como viene, sin el asterisco: "1026032L". */
    val code: String,
    val page: Int,
    /** El código traía "*": "el tono del color de las piedras o perlas puede variar". */
    val toneMayVary: Boolean,
    /** Línea o material indicado en la etiqueta, p. ej. "DIAMONICE®". */
    val material: String?,
    /** Renglones de la etiqueta entre el código y el precio, sin interpretar. */
    val attributes: List<String>,
    /** Opciones que pueden volverse variantes: tallas ("6", "7"…) o medidas ("18 cm", "21 cm"). */
    val options: List<String>,
    val price: Money?,
    /** Categoría sugerida por reglas (nombre de la categoría base) o null si no hay certeza. */
    val suggestedCategory: String?,
    /** Textos legales de la página que aplican al producto. */
    val notes: List<String>,
    /** Dónde está la etiqueta en la página. */
    val labelBox: Box,
) {
    /** Nombre provisional sin inventar nada: categoría + código ("Aretes 1026032L"). */
    val provisionalName: String get() = "${suggestedCategory?.singular() ?: "Producto"} $code"

    val attributesText: String get() = (listOfNotNull(material) + attributes).joinToString(" · ")
}

/** Resultado del análisis del texto de un catálogo completo. */
data class ParsedCatalog(
    val parserId: String,
    val brandName: String,
    /** Edición "MMAA" como aparece en los códigos, p. ej. "1026" = octubre 2026. */
    val edition: String?,
    val title: String,
    val pageCount: Int,
    val items: List<ParsedItem>,
)

/** Lectores de catálogo por marca (ADR del importador: un perfil por formato). */
interface CatalogParser {
    val id: String
    val brandName: String

    /** 0 = no reconoce el formato, 1 = seguro. */
    fun confidence(pages: List<PageText>, fileName: String): Float

    fun parse(pages: List<PageText>, fileName: String): ParsedCatalog
}

private fun String.singular(): String = when (this) {
    "Aretes" -> "Aretes"
    "Lentes de sol" -> "Lentes"
    "Accesorios" -> "Accesorio"
    else -> removeSuffix("es").takeIf { endsWith("es") && it.endsWith("r") } ?: removeSuffix("s")
}
