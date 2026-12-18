package com.ventaclara.core.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Guarda las fotos de productos dentro del almacenamiento privado de la app.
 *
 * - Se reducen a máx. 1280 px y JPEG 85 % (~100-250 KB) para que el respaldo no pese de más.
 * - Se corrige la rotación que guardan las cámaras en EXIF.
 * - La base de datos guarda solo la ruta relativa ("photos/<uuid>.jpg").
 */
@Singleton
class PhotoStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir: File get() = File(context.filesDir, PHOTO_DIR).apply { mkdirs() }

    /** Archivo temporal para que la cámara escriba la foto antes de procesarla. */
    fun newCameraFile(): File = File(context.cacheDir, "camera").apply { mkdirs() }
        .let { File(it, "captura-${UUID.randomUUID()}.jpg") }

    suspend fun importFrom(uri: Uri): String = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "El archivo no es una imagen válida" }

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIZE) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("No se pudo leer la imagen")

        val rotation = context.contentResolver.openInputStream(uri).use { input ->
            input?.let { ExifInterface(it).rotationDegrees } ?: 0
        }
        val scaled = decoded.scaleDown(MAX_SIZE).rotate(rotation)

        val name = "${UUID.randomUUID()}.jpg"
        File(dir, name).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        "$PHOTO_DIR/$name"
    }

    /** Ruta absoluta para mostrar la foto. */
    fun resolve(relativePath: String): File = File(context.filesDir, relativePath)

    private fun Bitmap.scaleDown(max: Int): Bitmap {
        val longest = maxOf(width, height)
        if (longest <= max) return this
        val factor = max.toFloat() / longest
        return Bitmap.createScaledBitmap(this, (width * factor).toInt(), (height * factor).toInt(), true)
    }

    private fun Bitmap.rotate(degrees: Int): Bitmap {
        if (degrees == 0) return this
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, m, true)
    }

    companion object {
        const val PHOTO_DIR = "photos"
        private const val MAX_SIZE = 1280
        private const val QUALITY = 85
    }
}
