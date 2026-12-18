package com.ventaclara.catalogimport

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Rectángulo en coordenadas de página (puntos PDF, origen arriba a la izquierda,
 * "y" crece hacia abajo). Todo el motor trabaja en estas unidades; la imagen
 * renderizada se convierte con su escala (píxeles por punto).
 */
data class Box(val x0: Float, val top: Float, val x1: Float, val bottom: Float) {
    val width: Float get() = x1 - x0
    val height: Float get() = bottom - top
    val centerX: Float get() = (x0 + x1) / 2
    val centerY: Float get() = (top + bottom) / 2
    val area: Float get() = width * height

    fun union(other: Box) = Box(min(x0, other.x0), min(top, other.top), max(x1, other.x1), max(bottom, other.bottom))

    fun expand(left: Float, top: Float = left, right: Float = left, bottom: Float = top) =
        Box(x0 - left, this.top - top, x1 + right, this.bottom + bottom)

    fun clampTo(width: Float, height: Float) =
        Box(x0.coerceIn(0f, width), top.coerceIn(0f, height), x1.coerceIn(0f, width), bottom.coerceIn(0f, height))

    /** Distancia de un punto al rectángulo (0 si está dentro). */
    fun distanceTo(x: Float, y: Float): Float {
        val dx = max(max(x0 - x, 0f), x - x1)
        val dy = max(max(top - y, 0f), y - bottom)
        return sqrt(dx * dx + dy * dy)
    }

    fun contains(x: Float, y: Float) = x in x0..x1 && y in top..bottom

    companion object {
        fun around(boxes: List<Box>): Box = boxes.reduce(Box::union)
    }
}

/** Un carácter del PDF con su posición y tamaño de letra. */
data class Glyph(val text: String, val box: Box, val fontSize: Float)

/** Texto de una página tal como lo entrega el lector de PDF. */
data class PageText(val number: Int, val width: Float, val height: Float, val glyphs: List<Glyph>)

/** Renglón de texto ya armado a partir de sus caracteres. */
data class TextLine(val text: String, val box: Box, val fontSize: Float) {
    /** Texto sin espacios, para comparar con patrones como códigos y precios. */
    val compact: String get() = text.replace(" ", "")
}
