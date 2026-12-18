package com.ventaclara.core.domain

import com.ventaclara.core.domain.inventory.InventoryMovement
import com.ventaclara.core.domain.inventory.InventorySummary
import com.ventaclara.core.domain.inventory.MovementError
import com.ventaclara.core.domain.inventory.MovementRequest
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.pricing.DiscountTier
import com.ventaclara.core.domain.pricing.SellerBrandSettings
import com.ventaclara.core.domain.product.Brand
import com.ventaclara.core.domain.product.Category
import com.ventaclara.core.domain.product.Product
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.ProductError
import com.ventaclara.core.domain.product.ProductListItem
import com.ventaclara.core.domain.product.ProductQuery
import kotlinx.coroutines.flow.Flow

/** Resultado de una operación que puede fallar por reglas de negocio. */
sealed interface Outcome<out T, out E> {
    data class Success<T>(val value: T) : Outcome<T, Nothing>
    data class Failure<E>(val errors: List<E>) : Outcome<Nothing, E>
}

interface CatalogSetupRepository {
    fun observeBrands(): Flow<List<Brand>>
    fun observeCategories(): Flow<List<Category>>
    /** Crea la categoría o devuelve la existente con el mismo nombre (sin distinguir mayúsculas). */
    suspend fun upsertCategory(name: String): Category
}

interface PricingRepository {
    fun observeTiers(brandId: String): Flow<List<DiscountTier>>
    fun observeSettings(brandId: String): Flow<SellerBrandSettings?>
    suspend fun selectTier(brandId: String, tierId: String?)
    suspend fun setCustomDiscount(brandId: String, discount: BasisPoints?)
}

interface ProductRepository {
    fun observeProducts(query: ProductQuery): Flow<List<ProductListItem>>
    fun observeProduct(id: String): Flow<Product?>
    /** Guarda en una sola transacción el producto, sus variantes y el inventario inicial. */
    suspend fun save(draft: ProductDraft): Outcome<String, ProductError>
    suspend fun archive(id: String)
}

interface InventoryRepository {
    fun observeSummary(): Flow<InventorySummary>
    fun observeMovements(productId: String): Flow<List<InventoryMovement>>
    /** Registra el movimiento y actualiza existencias y costo en una sola transacción. */
    suspend fun record(request: MovementRequest): Outcome<Unit, MovementError>
}
