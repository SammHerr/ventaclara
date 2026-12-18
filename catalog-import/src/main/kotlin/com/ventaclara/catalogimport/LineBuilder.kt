package com.ventaclara.catalogimport

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Arma renglones a partir de caracteres sueltos.
 *
 * Los PDF de catálogo colocan cada carácter por separado y a veces con
 * interletrado negativo o versalitas de distinto tamaño ("D" grande +
 * "IAMONICE" chico). Un carácter se une al renglón cuyo centro vertical está
 * cerca y cuyo final queda pegado a su izquierda; si no hay ninguno, empieza
 * un renglón nuevo. Se insertan espacios donde hay un hueco visible.
 */
object LineBuilder {

    fun build(glyphs: List<Glyph>): List<TextLine> {
        val lines = mutableListOf<MutableLine>()
        glyphs.asSequence()
            .filter { it.text.isNotBlank() && it.box.height > 0f }
            .sortedBy { it.box.x0 }
            .forEach { g ->
                val cy = g.box.centerY
                val h = g.box.height
                val target = lines
                    .filter { line ->
                        val tol = max(line.height, h)
                        val gap = g.box.x0 - line.x1
                        abs(line.centerY - cy) < tol * 0.6f && gap > -tol * 0.8f && gap < tol * 1.5f
                    }
                    .minByOrNull { abs(it.centerY - cy) }
                if (target == null) lines += MutableLine(g) else target.add(g)
            }
        return lines.map { it.toLine() }.sortedWith(compareBy({ it.box.top }, { it.box.x0 }))
    }

    private class MutableLine(first: Glyph) {
        val glyphs = mutableListOf(first)
        var x1 = first.box.x1
        var centerY = first.box.centerY
        var height = first.box.height

        fun add(g: Glyph) {
            glyphs += g
            x1 = max(x1, g.box.x1)
            // El renglón toma como referencia su carácter más alto (la mayúscula de las versalitas).
            if (g.box.height > height) {
                height = g.box.height
                centerY = g.box.centerY
            }
        }

        fun toLine(): TextLine {
            val text = StringBuilder()
            var previous: Glyph? = null
            for (g in glyphs) {
                val p = previous
                if (p != null && g.box.x0 - p.box.x1 > min(g.fontSize, p.fontSize) * 0.2f) text.append(' ')
                text.append(g.text)
                previous = g
            }
            return TextLine(
                text = text.toString().replace(Regex("\\s+"), " ").trim(),
                box = Box.around(glyphs.map { it.box }),
                fontSize = glyphs.maxOf { it.fontSize },
            )
        }
    }
}
