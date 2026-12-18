package com.ventaclara.app.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.customer.CustomerListItem
import com.ventaclara.core.domain.customer.ReceivablesSummary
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

data class CustomersUiState(
    val query: String = "",
    val filter: CustomerFilter = CustomerFilter.ALL,
    val customers: List<CustomerListItem> = emptyList(),
    val receivables: ReceivablesSummary = ReceivablesSummary.EMPTY,
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class CustomersViewModel @Inject constructor(customers: CustomerRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(CustomerFilter.ALL)

    private val results = combine(query.debounce(150), filter) { q, f -> q to f }
        .flatMapLatest { (q, f) -> customers.observeCustomers(q, f) }

    val state: StateFlow<CustomersUiState> = combine(query, filter, results, customers.observeReceivables()) { q, f, list, r ->
        CustomersUiState(q, f, list, r, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomersUiState())

    fun onQueryChange(text: String) { query.value = text }
    fun onFilterChange(value: CustomerFilter) { filter.value = value }
}
