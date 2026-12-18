package com.ventaclara.core.data.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.ventaclara.catalogimport.Box
import com.ventaclara.catalogimport.Glyph
import com.ventaclara.catalogimport.PageText
import com.ventaclara.catalogimport.Raster
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.Closeable
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt

/** Acceso a un PDF: texto con coordenadas y páginas renderizadas. */
interface PdfReader : Closeable {
    val pageCount: Int
    fun text(page: Int): PageText
    fun render(page: Int, pixelsPerPoint: Float): Raster
}

fun interface PdfReaderFactory {
    /** Lanza [InvalidPdfException] si el archivo no es un PDF legible. */
    fun open(file: File): PdfReader
}

class InvalidPdfException(cause: Throwable) : Exception(cause)

/**
 * Implementación de Android (ADR-035):
 * - Texto: pdfbox-android (port de Apache PDFBox, licencia Apache 2.0). Android
 *   no ofrece texto con coordenadas antes de la API 35.
 * - Imágenes: `PdfRenderer` del sistema (PDFium nativo, rápido y sin peso extra).
 * El PDF se abre con memoria temporal en disco para no agotar la RAM con
 * catálogos de 30 MB.
 */
class AndroidPdfReaderFactory @Inject constructor(
    @ApplicationContext private val context: Context,
) : PdfReaderFactory {
    override fun open(file: File): PdfReader {
        PDFBoxResourceLoader.init(context)
        return try {
            AndroidPdfReader(file, context.cacheDir)
        } catch (e: Exception) {
            throw InvalidPdfException(e)
        }
    }
}

private class AndroidPdfReader(file: File, tempDir: File) : PdfReader {
    private val doc = PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly().setTempDir(tempDir))
    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer by lazy { PdfRenderer(descriptor) }

    override val pageCount: Int get() = doc.numberOfPages

    override fun text(page: Int): PageText {
        val glyphs = mutableListOf<Glyph>()
        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String?, positions: MutableList<TextPosition>) {
                positions.forEach { tp ->
                    val size = tp.fontSizeInPt
                    val baseline = tp.yDirAdj
                    glyphs += Glyph(tp.unicode, Box(tp.xDirAdj, baseline - size * 0.8f, tp.xDirAdj + tp.widthDirAdj, baseline + size * 0.2f), size)
                }
            }
        }
        stripper.sortByPosition = false
        stripper.startPage = page
        stripper.endPage = page
        stripper.getText(doc)
        val box = doc.getPage(page - 1).cropBox
        return PageText(page, box.width, box.height, glyphs)
    }

    override fun render(page: Int, pixelsPerPoint: Float): Raster {
        renderer.openPage(page - 1).use { p ->
            val w = (p.width * pixelsPerPoint).roundToInt()
            val h = (p.height * pixelsPerPoint).roundToInt()
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            // PdfRenderer deja el fondo transparente: se pinta blanco como en papel.
            bitmap.eraseColor(Color.WHITE)
            p.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            bitmap.recycle()
            return Raster(w, h, pixels, pixelsPerPoint)
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
        doc.close()
    }
}
