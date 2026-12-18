package com.ventaclara.catalogimport

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Página renderizada: píxeles ARGB y cuántos píxeles mide un punto PDF. */
class Raster(val width: Int, val height: Int, val pixels: IntArray, val pixelsPerPoint: Float) {
    init {
        require(pixels.size == width * height) { "Tamaño de imagen inconsistente" }
    }
}

/** Dónde quedó la foto de un producto y qué tan segura es la detección. */
data class PhotoGuess(val box: Box?, val confidence: Confidence) {
    enum class Confidence {
        /** Las piezas cercanas a la etiqueta no se disputan con otra etiqueta. */
        HIGH,
        /** Alguna pieza quedaba casi igual de cerca de otra etiqueta: revisar. */
        LOW,
        /** No se encontró ninguna pieza: la vendedora marca el recuadro. */
        NONE,
    }
}

/**
 * Encuentra la foto de cada producto en la página renderizada.
 *
 * 1. Marca como "pieza" lo que se distingue del fondo claro: color saturado
 *    (oro, piedras) o más oscuro que su entorno (plata, sombras marcadas).
 * 2. Borra el texto (etiquetas, notas legales, número de página) y la bandera
 *    junto al precio.
 * 3. Une píxeles cercanos y separa las piezas en regiones conectadas;
 *    descarta polvo y regiones enormes (fotos de ambiente con modelo).
 * 4. Asigna cada región a la etiqueta más cercana. Si dos etiquetas quedan a
 *    distancia parecida, la foto se marca para revisión.
 */
object PhotoLocator {

    /** Ancho máximo de la cuadrícula de análisis (la imagen se submuestrea). */
    private const val WORK_WIDTH = 600
    private const val SATURATION_MIN = 42
    private const val DARKER_THAN_SURROUNDING = 34
    private const val SURROUNDING_RADIUS_PT = 22f
    private const val JOIN_RADIUS_PT = 3.5f
    private const val MIN_REGION_PT2 = 40f
    private const val MAX_REGION_FRACTION = 0.45f
    private const val SOLID_PHOTO_FRACTION = 0.2f
    private const val SOLID_PHOTO_FILL = 0.6f
    private const val AMBIGUITY_RATIO = 1.3f
    private const val MARGIN_FRACTION = 0.06f

    fun locate(page: PageText, raster: Raster, labels: List<Box>, textLines: List<TextLine>): List<PhotoGuess> {
        if (labels.isEmpty()) return emptyList()
        val step = max(1, (raster.width + WORK_WIDTH - 1) / WORK_WIDTH)
        val w = raster.width / step
        val h = raster.height / step
        val ptPerCell = step / raster.pixelsPerPoint

        // 1. Luminosidad y saturación en la cuadrícula de trabajo.
        val lum = IntArray(w * h)
        val sat = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val p = raster.pixels[(y * step) * raster.width + x * step]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            lum[y * w + x] = (r * 299 + g * 587 + b * 114) / 1000
            sat[y * w + x] = max(r, max(g, b)) - min(r, min(g, b))
        }
        val mean = boxMean(lum, w, h, (SURROUNDING_RADIUS_PT / ptPerCell).roundToInt().coerceAtLeast(2))
        val fg = BooleanArray(w * h) { i -> sat[i] >= SATURATION_MIN || lum[i] < mean[i] - DARKER_THAN_SURROUNDING }

        // 2. Borrar texto y la bandera a la izquierda del precio.
        textLines.forEach { line ->
            val b = line.box.expand(left = line.box.height * 1.8f, top = 1.5f, right = 1.5f, bottom = 1.5f)
            clear(fg, w, h, b, ptPerCell)
        }

        // 3. Unir píxeles cercanos y separar regiones.
        val joined = dilate(fg, w, h, (JOIN_RADIUS_PT / ptPerCell).roundToInt().coerceAtLeast(1))
        val regions = regions(joined, w, h)
        val minCells = (MIN_REGION_PT2 / (ptPerCell * ptPerCell)).roundToInt().coerceAtLeast(4)
        val pageCells = w * h

        // 4. Asignar cada región a la etiqueta más cercana.
        val assigned = Array(labels.size) { mutableListOf<Box>() }
        val doubtful = BooleanArray(labels.size)
        regions.filter { it.cells.size >= minCells }.forEach { region ->
            val bbox = region.bbox(ptPerCell)
            if (isAmbientPhoto(region, pageCells)) return@forEach
            val distances = labels.map { label ->
                var best = Float.MAX_VALUE
                // Muestra de celdas: suficiente para cadenas largas sin recorrer todo.
                val stride = max(1, region.cells.size / 400)
                var i = 0
                while (i < region.cells.size) {
                    val c = region.cells[i]
                    val d = label.distanceTo((c % w + 0.5f) * ptPerCell, (c / w + 0.5f) * ptPerCell)
                    if (d < best) best = d
                    i += stride
                }
                best
            }
            val order = distances.indices.sortedBy { distances[it] }
            val first = order[0]
            assigned[first] += bbox
            if (order.size > 1) {
                val d1 = max(distances[first], 1f)
                val d2 = distances[order[1]]
                if (d2 / d1 < AMBIGUITY_RATIO) {
                    doubtful[first] = true
                    doubtful[order[1]] = true
                }
            }
        }
        return labels.indices.map { i ->
            if (assigned[i].isEmpty()) {
                PhotoGuess(null, PhotoGuess.Confidence.NONE)
            } else {
                val union = Box.around(assigned[i])
                val m = max(union.width, union.height) * MARGIN_FRACTION
                PhotoGuess(
                    union.expand(m).clampTo(page.width, page.height),
                    if (doubtful[i]) PhotoGuess.Confidence.LOW else PhotoGuess.Confidence.HIGH,
                )
            }
        }
    }

    /**
     * Foto de ambiente (modelo, fondo de lentejuelas): región enorme, o grande
     * y casi sólida. Las joyas son pequeñas o, si son grandes (cadenas), ralas.
     */
    private fun isAmbientPhoto(region: Region, pageCells: Int): Boolean {
        val bboxCells = (region.maxX - region.minX + 1) * (region.maxY - region.minY + 1)
        val pageFraction = bboxCells.toFloat() / pageCells
        val fill = region.cells.size.toFloat() / bboxCells
        return pageFraction > MAX_REGION_FRACTION || (pageFraction > SOLID_PHOTO_FRACTION && fill > SOLID_PHOTO_FILL)
    }

    private class Region(val cells: IntArray, val minX: Int, val minY: Int, val maxX: Int, val maxY: Int) {
        fun bbox(ptPerCell: Float) = Box(minX * ptPerCell, minY * ptPerCell, (maxX + 1) * ptPerCell, (maxY + 1) * ptPerCell)
    }

    /** Promedio de una ventana cuadrada usando imagen integral. */
    private fun boxMean(values: IntArray, w: Int, h: Int, r: Int): IntArray {
        val integral = LongArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0L
            for (x in 0 until w) {
                row += values[y * w + x]
                integral[(y + 1) * (w + 1) + x + 1] = integral[y * (w + 1) + x + 1] + row
            }
        }
        return IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val x0 = max(0, x - r)
            val y0 = max(0, y - r)
            val x1 = min(w, x + r + 1)
            val y1 = min(h, y + r + 1)
            val sum = integral[y1 * (w + 1) + x1] - integral[y0 * (w + 1) + x1] - integral[y1 * (w + 1) + x0] + integral[y0 * (w + 1) + x0]
            (sum / ((x1 - x0) * (y1 - y0))).toInt()
        }
    }

    private fun clear(mask: BooleanArray, w: Int, h: Int, box: Box, ptPerCell: Float) {
        val x0 = (box.x0 / ptPerCell).toInt().coerceIn(0, w)
        val x1 = (box.x1 / ptPerCell).toInt().plus(1).coerceIn(0, w)
        val y0 = (box.top / ptPerCell).toInt().coerceIn(0, h)
        val y1 = (box.bottom / ptPerCell).toInt().plus(1).coerceIn(0, h)
        for (y in y0 until y1) for (x in x0 until x1) mask[y * w + x] = false
    }

    /** Dilatación cuadrada con imagen integral (rápida aunque el radio crezca). */
    private fun dilate(mask: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val counts = IntArray(w * h) { if (mask[it]) 1 else 0 }
        val integral = IntArray((w + 1) * (h + 1))
        for (y in 0 until h) {
            var row = 0
            for (x in 0 until w) {
                row += counts[y * w + x]
                integral[(y + 1) * (w + 1) + x + 1] = integral[y * (w + 1) + x + 1] + row
            }
        }
        return BooleanArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val x0 = max(0, x - r)
            val y0 = max(0, y - r)
            val x1 = min(w, x + r + 1)
            val y1 = min(h, y + r + 1)
            integral[y1 * (w + 1) + x1] - integral[y0 * (w + 1) + x1] - integral[y1 * (w + 1) + x0] + integral[y0 * (w + 1) + x0] > 0
        }
    }

    /** Regiones conectadas (4 vecinos) con recorrido iterativo para no agotar la pila. */
    private fun regions(mask: BooleanArray, w: Int, h: Int): List<Region> {
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        val result = mutableListOf<Region>()
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var top = 0
            stack[top++] = start
            seen[start] = true
            val cells = ArrayList<Int>()
            var minX = w; var minY = h; var maxX = 0; var maxY = 0
            while (top > 0) {
                val c = stack[--top]
                cells += c
                val x = c % w
                val y = c / w
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0) push(c - 1, mask, seen, stack, top).also { top = it }
                if (x < w - 1) push(c + 1, mask, seen, stack, top).also { top = it }
                if (y > 0) push(c - w, mask, seen, stack, top).also { top = it }
                if (y < h - 1) push(c + w, mask, seen, stack, top).also { top = it }
            }
            result += Region(cells.toIntArray(), minX, minY, maxX, maxY)
        }
        return result
    }

    private fun push(c: Int, mask: BooleanArray, seen: BooleanArray, stack: IntArray, top: Int): Int {
        if (!mask[c] || seen[c]) return top
        seen[c] = true
        stack[top] = c
        return top + 1
    }
}
