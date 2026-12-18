package com.ventaclara.catalogimport

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.io.File

/**
 * Lector de PDF para pruebas en la computadora con Apache PDFBox. Es el mismo
 * código que el adaptador de Android (pdfbox-android es un port con la misma API).
 */
class DesktopPdf(file: File) : AutoCloseable {
    private val doc = PDDocument.load(file)
    val pageCount: Int get() = doc.numberOfPages

    fun text(pageNumber: Int): PageText {
        val glyphs = mutableListOf<Glyph>()
        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String?, positions: MutableList<TextPosition>) {
                positions.forEach { tp -> glyphs += tp.toGlyph() }
            }
        }
        stripper.sortByPosition = false
        stripper.startPage = pageNumber
        stripper.endPage = pageNumber
        stripper.getText(doc)
        val box = doc.getPage(pageNumber - 1).cropBox
        return PageText(pageNumber, box.width, box.height, glyphs)
    }

    fun render(pageNumber: Int, dpi: Float): Raster {
        val image = PDFRenderer(doc).renderImageWithDPI(pageNumber - 1, dpi, ImageType.RGB)
        val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
        return Raster(image.width, image.height, pixels, dpi / 72f)
    }

    override fun close() = doc.close()

    private fun TextPosition.toGlyph(): Glyph {
        val size = fontSizeInPt
        val baseline = yDirAdj
        return Glyph(unicode, Box(xDirAdj, baseline - size * 0.8f, xDirAdj + widthDirAdj, baseline + size * 0.2f), size)
    }
}
