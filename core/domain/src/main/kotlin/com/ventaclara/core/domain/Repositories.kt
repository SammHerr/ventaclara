package com.ventaclara.core.domain

import com.ventaclara.core.domain.customer.Customer
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.customer.CustomerError
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.customer.CustomerListItem
import com.ventaclara.core.domain.customer.ReceivablesSummary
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
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.sales.AllocationShare
import com.ventaclara.core.domain.sales.AllocationStrategy
import com.ventaclara.core.domain.sales.Payment
import com.ventaclara.core.domain.sales.PaymentError
import com.ventaclara.core.domain.sales.PaymentRequest
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.PeriodSummary
import com.ventaclara.core.domain.sales.Sale
import com.ventaclara.core.domain.sales.SaleDraft
import com.ventaclara.core.domain.sales.SaleError
import com.ventaclara.core.domain.sales.SaleSummary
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

interface CustomerRepository {
    fun observeCustomers(query: String, filter: CustomerFilter): Flow<List<CustomerListItem>>
    fun observeCustomer(id: String): Flow<Customer?>
    fun observeBalance(customerId: String): Flow<Money>
    fun observeReceivables(): Flow<ReceivablesSummary>
    /** Al crear, si trae saldo anterior se registra como venta "Saldo de libreta" en la misma transacción. */
    suspend fun save(draft: CustomerDraft): Outcome<String, CustomerError>
    suspend fun archive(id: String)
}

interface SalesRepository {
    /** Ventas más recientes primero; [customerId] `null` = todas. */
    fun observeSales(customerId: String?, onlyOpen: Boolean): Flow<List<SaleSummary>>
    fun observeSale(id: String): Flow<Sale?>
    /** Abonos de una clienta o de una venta, más recientes primero. */
    fun observePayments(customerId: String? = null, saleId: String? = null): Flow<List<Payment>>
    /** Ventas, ganancia y cobranza entre [from] (incluido) y [to] (excluido). */
    fun observePeriod(from: Long, to: Long): Flow<PeriodSummary>

    /** Guarda venta, líneas, salida de inventario y pago inicial en una sola transacción. */
    suspend fun createSale(draft: SaleDraft, saleId: String): Outcome<String, SaleError>
    /** Calcula cómo se repartiría un abono, sin guardarlo. */
    suspend fun previewPayment(target: PaymentTarget, amount: Money, strategy: AllocationStrategy): Outcome<List<AllocationShare>, PaymentError>
    /** Registra el abono; si ya existe uno con el mismo id (doble toque), no hace nada. */
    suspend fun recordPayment(request: PaymentRequest, strategy: AllocationStrategy): Outcome<String, PaymentError>
    suspend fun voidPayment(paymentId: String, reason: String)
    /** Devuelve una pieza: deja de cobrarse, se revierten sus abonos y opcionalmente regresa al inventario. */
    suspend fun returnLine(lineId: String, restock: Boolean)
    /** Cancela la venta completa (todas sus piezas). */
    suspend fun cancelSale(saleId: String, restock: Boolean)
}
