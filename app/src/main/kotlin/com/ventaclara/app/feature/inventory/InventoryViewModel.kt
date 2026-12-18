package com.ventaclara.app.feature.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.inventory.InventorySummary
import com.ventaclara.core.domain.product.ProductListItem
import com.ventaclara.core.domain.product.ProductQuery
import com.ventaclara.core.domain.product.StockFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InventoryUiState(
    val query: String = "",
    val filter: StockFilter = StockFilter.ALL,
    val products: List<ProductListItem> = emptyList(),
    val summary: InventorySummary = InventorySummary.EMPTY,
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class InventoryViewModel @Inject constructor(
    products: ProductRepository,
    inventory: InventoryRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(StockFilter.ALL)

    private val results = combine(query.debounce(150), filter) { text, f -> ProductQuery(text = text, filter = f) }
        .flatMapLatest { products.observeProducts(it) }

    val state: StateFlow<InventoryUiState> = combine(query, filter, results, inventory.observeSummary()) { q, f, list, summary ->
        InventoryUiState(query = q, filter = f, products = list, summary = summary, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState())

    fun onQueryChange(text: String) { query.value = text }
    fun onFilterChange(value: StockFilter) { filter.value = value }
}
