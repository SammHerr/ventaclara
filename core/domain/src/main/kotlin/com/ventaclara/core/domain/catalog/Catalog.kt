package com.ventaclara.core.domain.catalog

import com.ventaclara.core.domain.money.Money
import kotlinx.coroutines.flow.Flow

/** Rectángulo en puntos de la página del PDF (origen arriba a la izquierda). */
data class PageRect(val x0: Float, val top: Float, val x1: Float, val bottom: Float) {
    val width: Float get() = x1 - x0
    val height: Float get() = bottom - top

    /** Normaliza (esquinas en orden) y mantiene un tamaño mínimo dentro de la página. */
    fun normalized(pageWidth: Float, pageHeight: Float, minSize: Float = 12f): PageRect {
        var a = minOf(x0, x1).coerceIn(0f, pageWidth)
        var b = minOf(top, bottom).coerceIn(0f, pageHeight)
        var c = maxOf(x0, x1).coerceIn(0f, pageWidth)
        var d = maxOf(top, bottom).coerceIn(0f, pageHeight)
        if (c - a < minSize) { c = (a + minSize).coerceAtMost(pageWidth); a = c - minSize }
        if (d - b < minSize) { d = (b + minSize).coerceAtMost(pageHeight); b = d - minSize }
        return PageRect(a, b, c, d)
    }
}

data class Catalog(
    val id: String,
    val brandId: String,
    val brandName: String,
    val edition: String?,
    val title: String,
    val fileName: String,
    val pageCount: Int,
    val pageWidth: Float,
    val pageHeight: Float,
    val importedAt: Long,
    val itemCount: Int,
    val pendingCount: Int,
)

enum class ItemStatus {
    /** Recién detectado: la vendedora no lo ha revisado. */
    PENDING,
    /** Revisado y confirmado. */
    ACCEPTED,
    /** No es un producto o no le interesa: no aparece en búsquedas. */
    DISCARDED,
}

enum class PhotoConfidence { HIGH, LOW, NONE }

/** Semáforo de la revisión (sección 14.3 del README). */
enum class ReviewLevel {
    /** Código, precio y foto segura. */
    READY,
    /** Revisar foto o categoría. */
    CHECK,
    /** Falta el precio. */
    MISSING,
}

data class CatalogItem(
    val id: String,
    val catalogId: String,
    val catalogTitle: String,
    val brandId: String,
    val code: String,
    val name: String,
    val page: Int,
    val toneMayVary: Boolean,
    val material: String?,
    val attributes: String,
    /** Tallas o medidas que pueden volverse variantes. */
    val options: List<String>,
    val publicPrice: Money?,
    /** Precio en la edición anterior en que apareció el mismo código, si era distinto. */
    val previousPrice: Money?,
    val category: String?,
    val notes: String,
    val crop: PageRect?,
    val photoPath: String?,
    val photoConfidence: PhotoConfidence,
    val status: ItemStatus,
    /** Producto del inventario con el mismo código, si ya existe. */
    val inventoryProductId: String?,
) {
    val reviewLevel: ReviewLevel
        get() = when {
            publicPrice == null -> ReviewLevel.MISSING
            photoPath == null || photoConfidence != PhotoConfidence.HIGH || category == null -> ReviewLevel.CHECK
            else -> ReviewLevel.READY
        }

    val priceChanged: Boolean get() = previousPrice != null && publicPrice != null && previousPrice != publicPrice
}

data class CatalogItemEdit(
    val name: String,
    val category: String?,
    val publicPrice: Money?,
    val attributes: String,
)

enum class ItemFilter { ALL, PENDING, ACCEPTED, DISCARDED }

/** Avance de una importación en curso. */
sealed interface ImportState {
    data object Idle : ImportState
    data class Reading(val fileName: String) : ImportState
    data class Photos(val fileName: String, val page: Int, val pages: Int) : ImportState
    data class Done(val catalogId: String, val items: Int, val alreadyImported: Boolean) : ImportState
    data class Failed(val error: ImportError) : ImportState
}

sealed interface ImportError {
    /** No es un PDF o está dañado. */
    data object NotAPdf : ImportError
    /** Es un PDF pero no se reconoció ningún producto (formato desconocido o escaneado). */
    data object NoProducts : ImportError
    data class Failed(val reason: String) : ImportError
}

interface CatalogRepository {
    fun observeCatalogs(): Flow<List<Catalog>>
    fun observeCatalog(id: String): Flow<Catalog?>
    fun observeItems(catalogId: String, filter: ItemFilter, query: String): Flow<List<CatalogItem>>
    /** Búsqueda en todos los catálogos (sin descartados). */
    fun search(query: String): Flow<List<CatalogItem>>
    fun observeItem(id: String): Flow<CatalogItem?>
    suspend fun getItem(id: String): CatalogItem?
    suspend fun updateItem(id: String, edit: CatalogItemEdit)
    suspend fun setStatus(id: String, status: ItemStatus)
    /** Acepta todos los pendientes en verde. Devuelve cuántos. */
    suspend fun acceptReady(catalogId: String): Int
    /** Vuelve a recortar la foto con el recuadro elegido por la vendedora. */
    suspend fun setCrop(id: String, crop: PageRect)
    /** Imagen de la página para ver el original o ajustar el recorte. */
    suspend fun pageImage(catalogId: String, page: Int): String?
    suspend fun deleteCatalog(id: String)
}
