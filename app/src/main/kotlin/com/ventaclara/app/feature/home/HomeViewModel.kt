package com.ventaclara.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.app.feature.sales.currentMonthRange
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.customer.ReceivablesSummary
import com.ventaclara.core.domain.inventory.InventorySummary
import com.ventaclara.core.domain.sales.PeriodSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val inventory: InventorySummary = InventorySummary.EMPTY,
    val month: PeriodSummary = PeriodSummary.EMPTY,
    val receivables: ReceivablesSummary = ReceivablesSummary.EMPTY,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    inventory: InventoryRepository,
    sales: SalesRepository,
    customers: CustomerRepository,
) : ViewModel() {
    private val month = currentMonthRange()

    val state: StateFlow<HomeUiState> = combine(
        inventory.observeSummary(),
        sales.observePeriod(month.first, month.second),
        customers.observeReceivables(),
    ) { i, m, r -> HomeUiState(i, m, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
