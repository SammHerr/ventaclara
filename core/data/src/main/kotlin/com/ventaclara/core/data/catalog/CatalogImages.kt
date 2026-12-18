package com.ventaclara.core.data.catalog

import android.graphics.Bitmap
import com.ventaclara.catalogimport.Raster
import com.ventaclara.core.domain.catalog.PageRect
import java.io.File
import kotlin.math.roundToInt

/** Recortes y vistas de página como JPEG. */
internal object CatalogImages {
    /** Lado mayor de la foto recortada: suficiente para la ficha y ligera para el teléfono. */
    private const val MAX_PHOTO = 900
    private const val QUALITY = 85

    fun saveCrop(raster: Raster, rect: PageRect, out: File) {
        val s = raster.pixelsPerPoint
        val x = (rect.x0 * s).roundToInt().coerceIn(0, raster.width - 1)
        val y = (rect.top * s).roundToInt().coerceIn(0, raster.height - 1)
        val w = (rect.width * s).roundToInt().coerceIn(1, raster.width - x)
        val h = (rect.height * s).roundToInt().coerceIn(1, raster.height - y)
        val crop = Bitmap.createBitmap(raster.pixels, y * raster.width + x, raster.width, w, h, Bitmap.Config.ARGB_8888)
        write(crop.scaledToMax(MAX_PHOTO), out)
    }

    fun savePage(raster: Raster, out: File) {
        val bitmap = Bitmap.createBitmap(raster.pixels, 0, raster.width, raster.width, raster.height, Bitmap.Config.ARGB_8888)
        write(bitmap, out)
    }

    private fun write(bitmap: Bitmap, out: File) {
        out.parentFile?.mkdirs()
        val tmp = File(out.parentFile, out.name + ".tmp")
        tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        tmp.renameTo(out)
    }

    private fun Bitmap.scaledToMax(max: Int): Bitmap {
        val longest = maxOf(width, height)
        if (longest <= max) return this
        val f = max.toFloat() / longest
        return Bitmap.createScaledBitmap(this, (width * f).roundToInt().coerceAtLeast(1), (height * f).roundToInt().coerceAtLeast(1), true)
    }
}
