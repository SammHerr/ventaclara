package com.ventaclara.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category WHERE archived_at IS NULL ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE name_key = :key LIMIT 1")
    suspend fun findByKey(key: String): CategoryEntity?

    @Insert
    suspend fun insert(category: CategoryEntity)
}

@Dao
interface PricingDao {
    @Query("SELECT * FROM discount_tier WHERE brand_id = :brandId ORDER BY position")
    fun observeTiers(brandId: String): Flow<List<DiscountTierEntity>>

    @Query("SELECT * FROM discount_tier WHERE brand_id = :brandId ORDER BY position")
    suspend fun tiers(brandId: String): List<DiscountTierEntity>

    @Query("SELECT * FROM seller_brand_settings WHERE brand_id = :brandId")
    fun observeSettings(brandId: String): Flow<SellerBrandSettingsEntity?>

    @Query("SELECT * FROM seller_brand_settings WHERE brand_id = :brandId")
    suspend fun settings(brandId: String): SellerBrandSettingsEntity?

    @Upsert
    suspend fun upsertSettings(settings: SellerBrandSettingsEntity)
}

/** Fila de la lista de inventario, calculada en SQL. */
data class ProductListRow(
    val id: String,
    val name: String,
    val catalogCode: String?,
    val brandName: String?,
    val categoryName: String?,
    val photoPath: String?,
    val salePriceCents: Long?,
    val totalStock: Int,
    val variantCount: Int,
    val lowVariants: Int,
)

data class InventoryTotalsRow(
    val productCount: Int,
    val totalUnits: Int,
    val valueAtCostCents: Long,
    val valueAtSaleCents: Long,
    val unitsWithoutCost: Int,
)

data class MovementRow(
    val id: String,
    val variantId: String,
    val variantLabel: String,
    val type: String,
    val quantity: Int,
    val unitCostCents: Long?,
    val reason: String?,
    val occurredAt: Long,
)

@Dao
interface ProductDao {

    @Query(
        """
        SELECT p.id, p.name, p.catalog_code AS catalogCode, b.name AS brandName, c.name AS categoryName,
               p.photo_path AS photoPath, COALESCE(p.sale_price_cents, p.public_price_cents) AS salePriceCents,
               COALESCE(SUM(v.stock), 0) AS totalStock, COUNT(v.id) AS variantCount,
               COALESCE(SUM(CASE WHEN v.min_stock > 0 AND v.stock > 0 AND v.stock <= v.min_stock THEN 1 ELSE 0 END), 0) AS lowVariants
        FROM product p
        LEFT JOIN brand b ON b.id = p.brand_id
        LEFT JOIN category c ON c.id = p.category_id
        LEFT JOIN product_variant v ON v.product_id = p.id AND v.archived_at IS NULL
        WHERE p.archived_at IS NULL
          AND (:text = '' OR p.search_text LIKE '%' || :text || '%')
          AND (:categoryId IS NULL OR p.category_id = :categoryId)
        GROUP BY p.id
        HAVING (:filter = 'ALL')
            OR (:filter = 'OUT' AND totalStock <= 0)
            OR (:filter = 'LOW' AND totalStock > 0 AND lowVariants > 0)
        ORDER BY p.name COLLATE NOCASE
        """,
    )
    fun observeList(text: String, filter: String, categoryId: String?): Flow<List<ProductListRow>>

    @Query("SELECT * FROM product WHERE id = :id")
    fun observeById(id: String): Flow<ProductEntity?>

    @Query("SELECT * FROM product WHERE id = :id")
    suspend fun getById(id: String): ProductEntity?

    @Query("SELECT id FROM product WHERE brand_id IS :brandId AND catalog_code = :code AND id != :excludeId LIMIT 1")
    suspend fun findIdByCode(brandId: String?, code: String, excludeId: String): String?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(product: ProductEntity)

    @Update
    suspend fun update(product: ProductEntity)

    @Query("UPDATE product SET archived_at = :now, updated_at = :now WHERE id = :id")
    suspend fun archive(id: String, now: Long)

    @Query(
        """
        SELECT COUNT(DISTINCT p.id) AS productCount,
               COALESCE(SUM(CASE WHEN v.stock > 0 THEN v.stock ELSE 0 END), 0) AS totalUnits,
               COALESCE(SUM(CASE WHEN v.stock > 0 AND v.cost_cents IS NOT NULL THEN v.stock * v.cost_cents ELSE 0 END), 0) AS valueAtCostCents,
               COALESCE(SUM(CASE WHEN v.stock > 0 THEN v.stock * COALESCE(p.sale_price_cents, p.public_price_cents, 0) ELSE 0 END), 0) AS valueAtSaleCents,
               COALESCE(SUM(CASE WHEN v.stock > 0 AND v.cost_cents IS NULL THEN v.stock ELSE 0 END), 0) AS unitsWithoutCost
        FROM product p
        LEFT JOIN product_variant v ON v.product_id = p.id AND v.archived_at IS NULL
        WHERE p.archived_at IS NULL
        """,
    )
    fun observeTotals(): Flow<InventoryTotalsRow>
}

@Dao
interface VariantDao {
    @Query("SELECT * FROM product_variant WHERE product_id = :productId AND archived_at IS NULL ORDER BY position")
    fun observeByProduct(productId: String): Flow<List<VariantEntity>>

    @Query("SELECT * FROM product_variant WHERE product_id = :productId ORDER BY position")
    suspend fun allByProduct(productId: String): List<VariantEntity>

    @Query("SELECT * FROM product_variant WHERE id = :id")
    suspend fun getById(id: String): VariantEntity?

    @Insert
    suspend fun insert(variant: VariantEntity)

    @Update
    suspend fun update(variant: VariantEntity)

    @Query("UPDATE product_variant SET stock = stock + :delta, cost_cents = :costCents, updated_at = :now WHERE id = :id")
    suspend fun applyMovement(id: String, delta: Int, costCents: Long?, now: Long)
}

@Dao
interface MovementDao {
    @Insert
    suspend fun insert(movement: InventoryMovementEntity)

    @Query(
        """
        SELECT m.id, m.variant_id AS variantId, v.label AS variantLabel, m.type, m.quantity,
               m.unit_cost_cents AS unitCostCents, m.reason, m.occurred_at AS occurredAt
        FROM inventory_movement m JOIN product_variant v ON v.id = m.variant_id
        WHERE v.product_id = :productId
        ORDER BY m.occurred_at DESC, m.created_at DESC
        """,
    )
    fun observeByProduct(productId: String): Flow<List<MovementRow>>

    /** Para verificar consistencia: existencias según el libro de movimientos. */
    @Query("SELECT COALESCE(SUM(quantity), 0) FROM inventory_movement WHERE variant_id = :variantId")
    suspend fun ledgerStock(variantId: String): Int

    @Query("SELECT COUNT(*) FROM product_variant v WHERE v.stock != (SELECT COALESCE(SUM(m.quantity), 0) FROM inventory_movement m WHERE m.variant_id = v.id)")
    suspend fun countInconsistentVariants(): Int
}
