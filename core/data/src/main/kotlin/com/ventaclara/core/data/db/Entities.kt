package com.ventaclara.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Tablas de la Fase 1. Convenciones:
 * - IDs UUID en texto (listos para sincronizar entre dispositivos).
 * - Dinero en centavos (INTEGER), porcentajes en puntos básicos.
 * - Fechas en milisegundos desde 1970 (UTC).
 * - Nada se borra físicamente si tiene historial: se archiva con `archived_at`.
 */

@Entity(
    tableName = "category",
    indices = [Index(value = ["name_key"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Nombre normalizado (sin acentos ni mayúsculas) para evitar duplicados. */
    @ColumnInfo(name = "name_key") val nameKey: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)

/** Nivel de descuento de una marca. Para NICE se precargan los del plan de carrera. */
@Entity(
    tableName = "discount_tier",
    foreignKeys = [ForeignKey(entity = BrandEntity::class, parentColumns = ["id"], childColumns = ["brand_id"])],
    indices = [Index("brand_id")],
)
data class DiscountTierEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "brand_id") val brandId: String,
    val name: String,
    @ColumnInfo(name = "discount_bp") val discountBp: Int,
    val requirement: String?,
    val position: Int,
    /** De dónde salió el dato (p. ej. "Plan de carrera NICE 2018"). */
    val source: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Nivel o descuento propio de la vendedora para cada marca. */
@Entity(
    tableName = "seller_brand_settings",
    foreignKeys = [
        ForeignKey(entity = BrandEntity::class, parentColumns = ["id"], childColumns = ["brand_id"]),
        ForeignKey(
            entity = DiscountTierEntity::class, parentColumns = ["id"], childColumns = ["tier_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("tier_id")],
)
data class SellerBrandSettingsEntity(
    @PrimaryKey @ColumnInfo(name = "brand_id") val brandId: String,
    @ColumnInfo(name = "tier_id") val tierId: String?,
    @ColumnInfo(name = "custom_discount_bp") val customDiscountBp: Int?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "product",
    foreignKeys = [
        ForeignKey(entity = BrandEntity::class, parentColumns = ["id"], childColumns = ["brand_id"]),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["category_id"]),
    ],
    indices = [
        Index("brand_id"),
        Index("category_id"),
        // Un código de catálogo no se repite dentro de la misma marca (NULL se permite varias veces).
        Index(value = ["brand_id", "catalog_code"], unique = true),
        Index("search_text"),
    ],
)
data class ProductEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "brand_id") val brandId: String?,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    val name: String,
    @ColumnInfo(name = "catalog_code") val catalogCode: String?,
    val description: String?,
    @ColumnInfo(name = "public_price_cents") val publicPriceCents: Long?,
    @ColumnInfo(name = "discount_bp") val discountBp: Int?,
    @ColumnInfo(name = "sale_price_cents") val salePriceCents: Long?,
    @ColumnInfo(name = "photo_path") val photoPath: String?,
    val notes: String?,
    /** Nombre, código, marca y categoría normalizados, para buscar con un solo LIKE. */
    @ColumnInfo(name = "search_text") val searchText: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)

@Entity(
    tableName = "product_variant",
    foreignKeys = [ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["product_id"])],
    indices = [Index(value = ["product_id", "label_key"], unique = true)],
)
data class VariantEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "product_id") val productId: String,
    val label: String,
    @ColumnInfo(name = "label_key") val labelKey: String,
    /** Existencias en caché; la verdad es la suma de `inventory_movement`. */
    val stock: Int,
    @ColumnInfo(name = "min_stock") val minStock: Int,
    @ColumnInfo(name = "cost_cents") val costCents: Long?,
    val position: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)

/** Libro de movimientos: nunca se edita ni se borra; se corrige con un ajuste. */
@Entity(
    tableName = "inventory_movement",
    foreignKeys = [ForeignKey(entity = VariantEntity::class, parentColumns = ["id"], childColumns = ["variant_id"])],
    indices = [Index("variant_id"), Index("occurred_at")],
)
data class InventoryMovementEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "variant_id") val variantId: String,
    val type: String,
    val quantity: Int,
    @ColumnInfo(name = "unit_cost_cents") val unitCostCents: Long?,
    val reason: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
