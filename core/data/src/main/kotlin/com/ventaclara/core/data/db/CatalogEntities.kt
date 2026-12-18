package com.ventaclara.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Tablas de la Fase 4 (importador de catálogos). No entran al respaldo: se
 * recuperan volviendo a importar el PDF (ADR-037).
 */

/** Un PDF importado (una edición de catálogo). */
@Entity(
    tableName = "catalog",
    foreignKeys = [ForeignKey(entity = BrandEntity::class, parentColumns = ["id"], childColumns = ["brand_id"])],
    indices = [Index("brand_id"), Index(value = ["sha256"], unique = true)],
)
data class CatalogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    val edition: String?,
    val title: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    /** Huella del archivo: el mismo PDF no se importa dos veces. */
    val sha256: String,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    @ColumnInfo(name = "page_width") val pageWidth: Float,
    @ColumnInfo(name = "page_height") val pageHeight: Float,
    @ColumnInfo(name = "parser_id") val parserId: String,
    /** Copia del PDF dentro de la app (ruta relativa) para ver páginas y recortar. */
    @ColumnInfo(name = "pdf_path") val pdfPath: String,
    @ColumnInfo(name = "imported_at") val importedAt: Long,
)

/** Producto detectado en un catálogo. */
@Entity(
    tableName = "catalog_item",
    foreignKeys = [
        ForeignKey(entity = CatalogEntity::class, parentColumns = ["id"], childColumns = ["catalog_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index(value = ["catalog_id", "code"], unique = true),
        Index(value = ["brand_id", "code"]),
        Index("search_text"),
    ],
)
data class CatalogItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "catalog_id") val catalogId: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    val code: String,
    val name: String,
    val page: Int,
    @ColumnInfo(name = "tone_may_vary") val toneMayVary: Boolean,
    val material: String?,
    val attributes: String,
    /** Opciones separadas por "|" ("6|7|8"). */
    val options: String,
    @ColumnInfo(name = "public_price_cents") val publicPriceCents: Long?,
    @ColumnInfo(name = "previous_price_cents") val previousPriceCents: Long?,
    val category: String?,
    val notes: String,
    @ColumnInfo(name = "label_x0") val labelX0: Float,
    @ColumnInfo(name = "label_top") val labelTop: Float,
    @ColumnInfo(name = "label_x1") val labelX1: Float,
    @ColumnInfo(name = "label_bottom") val labelBottom: Float,
    @ColumnInfo(name = "crop_x0") val cropX0: Float?,
    @ColumnInfo(name = "crop_top") val cropTop: Float?,
    @ColumnInfo(name = "crop_x1") val cropX1: Float?,
    @ColumnInfo(name = "crop_bottom") val cropBottom: Float?,
    @ColumnInfo(name = "photo_path") val photoPath: String?,
    @ColumnInfo(name = "photo_confidence") val photoConfidence: String,
    val status: String,
    /** La vendedora corrigió datos: una reimportación no los sobrescribe. */
    val edited: Boolean,
    /** Código + nombre + atributos normalizados para buscar sin acentos. */
    @ColumnInfo(name = "search_text") val searchText: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Fila de consulta: el producto detectado más los datos de su catálogo e inventario. */
data class CatalogItemRow(
    @androidx.room.Embedded val item: CatalogItemEntity,
    @ColumnInfo(name = "catalog_title") val catalogTitle: String,
    @ColumnInfo(name = "product_id") val productId: String?,
)

data class CatalogRow(
    @androidx.room.Embedded val catalog: CatalogEntity,
    @ColumnInfo(name = "brand_name") val brandName: String,
    @ColumnInfo(name = "item_count") val itemCount: Int,
    @ColumnInfo(name = "pending_count") val pendingCount: Int,
)
