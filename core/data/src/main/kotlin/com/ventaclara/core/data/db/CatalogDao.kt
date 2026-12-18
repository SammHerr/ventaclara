package com.ventaclara.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

private const val ITEM_SELECT = """
    SELECT ci.*, c.title AS catalog_title,
        (SELECT p.id FROM product p WHERE p.brand_id = ci.brand_id AND p.catalog_code = ci.code AND p.archived_at IS NULL LIMIT 1) AS product_id
    FROM catalog_item ci JOIN catalog c ON c.id = ci.catalog_id
"""

private const val CATALOG_SELECT = """
    SELECT c.*, b.name AS brand_name,
        (SELECT COUNT(*) FROM catalog_item i WHERE i.catalog_id = c.id AND i.status != 'DISCARDED') AS item_count,
        (SELECT COUNT(*) FROM catalog_item i WHERE i.catalog_id = c.id AND i.status = 'PENDING') AS pending_count
    FROM catalog c JOIN brand b ON b.id = c.brand_id
"""

@Dao
interface CatalogDao {
    @Insert suspend fun insertCatalog(catalog: CatalogEntity)
    @Insert suspend fun insertItems(items: List<CatalogItemEntity>)
    @Update suspend fun updateItem(item: CatalogItemEntity)

    @Query("SELECT * FROM catalog WHERE sha256 = :sha LIMIT 1")
    suspend fun findBySha(sha: String): CatalogEntity?

    @Query("SELECT * FROM catalog WHERE id = :id")
    suspend fun getCatalog(id: String): CatalogEntity?

    @Query("$CATALOG_SELECT ORDER BY c.imported_at DESC")
    fun observeCatalogs(): Flow<List<CatalogRow>>

    @Query("$CATALOG_SELECT WHERE c.id = :id")
    fun observeCatalog(id: String): Flow<CatalogRow?>

    @Query(
        """$ITEM_SELECT WHERE ci.catalog_id = :catalogId
        AND (:status IS NULL AND ci.status != 'DISCARDED' OR ci.status = :status)
        AND (:query = '' OR ci.search_text LIKE '%' || :query || '%')
        ORDER BY ci.page, ci.label_top, ci.label_x0""",
    )
    fun observeItems(catalogId: String, status: String?, query: String): Flow<List<CatalogItemRow>>

    @Query(
        """$ITEM_SELECT WHERE ci.status != 'DISCARDED' AND ci.search_text LIKE '%' || :query || '%'
        ORDER BY c.imported_at DESC, ci.page, ci.label_top LIMIT 200""",
    )
    fun search(query: String): Flow<List<CatalogItemRow>>

    @Query("$ITEM_SELECT WHERE ci.id = :id")
    fun observeItem(id: String): Flow<CatalogItemRow?>

    @Query("$ITEM_SELECT WHERE ci.id = :id")
    suspend fun getItemRow(id: String): CatalogItemRow?

    @Query("SELECT * FROM catalog_item WHERE id = :id")
    suspend fun getItem(id: String): CatalogItemEntity?

    @Query("SELECT * FROM catalog_item WHERE catalog_id = :catalogId")
    suspend fun itemsOf(catalogId: String): List<CatalogItemEntity>

    /** Precio del mismo código en la edición importada más reciente (otra distinta). */
    @Query(
        """SELECT ci.public_price_cents FROM catalog_item ci JOIN catalog c ON c.id = ci.catalog_id
        WHERE ci.brand_id = :brandId AND ci.code = :code AND ci.catalog_id != :exceptCatalog
        AND ci.public_price_cents IS NOT NULL ORDER BY c.imported_at DESC LIMIT 1""",
    )
    suspend fun latestPrice(brandId: String, code: String, exceptCatalog: String): Long?

    /** Versión corregida por la vendedora del mismo código en otra edición. */
    @Query(
        """SELECT ci.* FROM catalog_item ci JOIN catalog c ON c.id = ci.catalog_id
        WHERE ci.brand_id = :brandId AND ci.code = :code AND ci.catalog_id != :exceptCatalog AND ci.edited = 1
        ORDER BY c.imported_at DESC LIMIT 1""",
    )
    suspend fun latestEdited(brandId: String, code: String, exceptCatalog: String): CatalogItemEntity?

    @Query("UPDATE catalog_item SET status = :status, updated_at = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: String, now: Long)

    @Query("DELETE FROM catalog WHERE id = :id")
    suspend fun deleteCatalog(id: String)
}
