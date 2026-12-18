package com.ventaclara.app.feature.sales

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.feature.common.toInput
import com.ventaclara.app.navigation.NewSaleRoute
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.customer.CustomerListItem
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat
import com.ventaclara.core.domain.product.Product
import com.ventaclara.core.domain.product.ProductListItem
import com.ventaclara.core.domain.product.ProductQuery
import com.ventaclara.core.domain.product.Variant
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.SaleDraft
import com.ventaclara.core.domain.sales.SaleError
import com.ventaclara.core.domain.sales.SaleLineDraft
import com.ventaclara.core.domain.sales.SaleType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Pieza en captura. Los montos se guardan como texto mientras se escriben. */
data class LineForm(
    val key: String,
    val productId: String,
    val variantId: String,
    val name: String,
    val code: String?,
    val variantLabel: String?,
    val photoPath: String?,
    val quantity: Int = 1,
    val priceText: String,
    val discountText: String = "",
    val unitListPrice: Money?,
    val unitCost: Money?,
    val available: Int,
) {
    val price: Money? get() = MoneyFormat.parse(priceText)
    val discount: Money? get() = if (discountText.isBlank()) Money.ZERO else MoneyFormat.parse(discountText)
}

data class NewSaleForm(
    val customerId: String? = null,
    val lines: List<LineForm> = emptyList(),
    val type: SaleType = SaleType.CASH,
    val method: PaymentMethod = PaymentMethod.CASH,
    val initialText: String = "",
    val notes: String = "",
    val errors: List<SaleError> = emptyList(),
    /** Índices de líneas con precio o descuento ilegible. */
    val invalidAmounts: Set<Int> = emptySet(),
    val initialInvalid: Boolean = false,
    val saving: Boolean = false,
    val savedId: String? = null,
)

data class PickerState(
    val open: Boolean = false,
    val query: String = "",
    val results: List<ProductListItem> = emptyList(),
    /** Producto con varias tallas/colores esperando elección. */
    val choosingVariant: Product? = null,
)

data class NewSaleUiState(
    val form: NewSaleForm = NewSaleForm(),
    val customers: List<CustomerListItem> = emptyList(),
    val picker: PickerState = PickerState(),
    val customerPickerOpen: Boolean = false,
) {
    val customer: CustomerListItem? get() = customers.firstOrNull { it.customer.id == form.customerId }
    val total: Money get() = form.lines.fold(Money.ZERO) { acc, l ->
        val gross = (l.price ?: Money.ZERO) * l.quantity
        acc + (gross - (l.discount ?: Money.ZERO).coerceAtMost(gross))
    }
    val profit: Money get() = form.lines.fold(Money.ZERO) { acc, l ->
        val cost = l.unitCost ?: return@fold acc
        val gross = (l.price ?: Money.ZERO) * l.quantity
        acc + (gross - (l.discount ?: Money.ZERO).coerceAtMost(gross)) - cost * l.quantity
    }
    val owesAfter: Money get() = if (form.type == SaleType.CREDIT) (total - (MoneyFormat.parse(form.initialText) ?: Money.ZERO)).coerceAtLeast(Money.ZERO) else Money.ZERO
}

private fun Money.coerceAtMost(max: Money) = if (this > max) max else this
private fun Money.coerceAtLeast(min: Money) = if (this < min) min else this

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class NewSaleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    customers: CustomerRepository,
    private val products: ProductRepository,
    private val sales: SalesRepository,
) : ViewModel() {

    /** Se genera una vez por pantalla: un doble toque en "Registrar" no crea dos ventas. */
    private val saleId = UUID.randomUUID().toString()
    private val initialCustomer = savedStateHandle.toRoute<NewSaleRoute>().customerId

    private val form = MutableStateFlow(
        NewSaleForm(customerId = initialCustomer, type = if (initialCustomer != null) SaleType.CREDIT else SaleType.CASH),
    )
    private val picker = MutableStateFlow(PickerState())
    private val customerPickerOpen = MutableStateFlow(false)

    private val pickerResults = picker.map { it.query }.debounce(150)
        .flatMapLatest { q -> products.observeProducts(ProductQuery(text = q)) }
        .map { list -> list.filter { it.totalStock > 0 } }

    val state: StateFlow<NewSaleUiState> = combine(
        form, customers.observeCustomers("", CustomerFilter.ALL), picker, pickerResults, customerPickerOpen,
    ) { f, c, p, results, cpo -> NewSaleUiState(f, c, p.copy(results = results), cpo) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewSaleUiState(form.value))

    private fun edit(transform: (NewSaleForm) -> NewSaleForm) =
        form.update { transform(it).copy(errors = emptyList(), invalidAmounts = emptySet(), initialInvalid = false) }

    // Clienta
    fun openCustomerPicker() { customerPickerOpen.value = true }
    fun closeCustomerPicker() { customerPickerOpen.value = false }
    fun selectCustomer(id: String?) {
        edit { it.copy(customerId = id, type = if (id == null) SaleType.CASH else it.type) }
        customerPickerOpen.value = false
    }

    // Piezas
    fun openPicker() = picker.update { PickerState(open = true) }
    fun closePicker() = picker.update { PickerState() }
    fun onPickerQuery(q: String) = picker.update { it.copy(query = q) }

    fun pickProduct(id: String) {
        viewModelScope.launch {
            val product = products.observeProduct(id).first() ?: return@launch
            val inStock = product.variants.filter { it.stock > 0 }
            when {
                inStock.size == 1 -> addLine(product, inStock.single())
                inStock.size > 1 -> picker.update { it.copy(choosingVariant = product.copy(variants = inStock)) }
            }
        }
    }

    fun pickVariant(variant: Variant) {
        val product = picker.value.choosingVariant ?: return
        addLine(product, variant)
    }

    private fun addLine(product: Product, variant: Variant) {
        edit { f ->
            val existing = f.lines.indexOfFirst { it.variantId == variant.id }
            if (existing >= 0) {
                f.copy(lines = f.lines.mapIndexed { i, l -> if (i == existing) l.copy(quantity = (l.quantity + 1).coerceAtMost(l.available)) else l })
            } else {
                f.copy(
                    lines = f.lines + LineForm(
                        key = UUID.randomUUID().toString(), productId = product.id, variantId = variant.id, name = product.name,
                        code = product.catalogCode, variantLabel = variant.label.takeIf { product.variants.size > 1 || it != "Única" },
                        photoPath = product.photoPath, priceText = product.salePrice.toInput(),
                        unitListPrice = product.publicPrice, unitCost = variant.cost, available = variant.stock,
                    ),
                )
            }
        }
        closePicker()
    }

    fun changeQuantity(key: String, delta: Int) = edit { f ->
        f.copy(lines = f.lines.map { if (it.key == key) it.copy(quantity = (it.quantity + delta).coerceIn(1, it.available.coerceAtLeast(1))) else it })
    }
    fun changePrice(key: String, text: String) = edit { f -> f.copy(lines = f.lines.map { if (it.key == key) it.copy(priceText = text) else it }) }
    fun changeDiscount(key: String, text: String) = edit { f -> f.copy(lines = f.lines.map { if (it.key == key) it.copy(discountText = text) else it }) }
    fun removeLine(key: String) = edit { f -> f.copy(lines = f.lines.filterNot { it.key == key }) }

    // Pago
    fun setType(type: SaleType) = edit { it.copy(type = type) }
    fun setMethod(method: PaymentMethod) = edit { it.copy(method = method) }
    fun setInitial(text: String) = edit { it.copy(initialText = text) }
    fun setNotes(text: String) = edit { it.copy(notes = text) }

    fun submit() {
        val f = form.value
        if (f.saving) return
        val badAmounts = f.lines.indices.filter { f.lines[it].price == null || f.lines[it].discount == null }.toSet()
        val initial = if (f.initialText.isBlank()) Money.ZERO else MoneyFormat.parse(f.initialText)
        if (badAmounts.isNotEmpty() || initial == null) {
            form.update { it.copy(invalidAmounts = badAmounts, initialInvalid = initial == null) }
            return
        }
        val draft = SaleDraft(
            customerId = f.customerId,
            type = f.type,
            lines = f.lines.map {
                SaleLineDraft(
                    productId = it.productId, variantId = it.variantId, name = it.name, code = it.code, variantLabel = it.variantLabel,
                    quantity = it.quantity, unitListPrice = it.unitListPrice, unitPrice = it.price!!, discount = it.discount!!,
                    unitCost = it.unitCost, available = it.available,
                )
            },
            initialPayment = if (f.type == SaleType.CREDIT) initial else Money.ZERO,
            method = f.method,
            soldAt = System.currentTimeMillis(),
            notes = f.notes,
        )
        val errors = draft.validate()
        if (errors.isNotEmpty()) {
            form.update { it.copy(errors = errors) }
            return
        }
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = sales.createSale(draft, saleId)) {
                is Outcome.Success -> form.update { it.copy(saving = false, savedId = r.value) }
                is Outcome.Failure -> form.update { it.copy(saving = false, errors = r.errors) }
            }
        }
    }
}

