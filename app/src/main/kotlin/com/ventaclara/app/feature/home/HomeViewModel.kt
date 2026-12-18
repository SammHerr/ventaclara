package com.ventaclara.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.app.feature.sales.currentMonthRange
import com.ventaclara.core.data.preferences.UserPreferencesRepository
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
    /** Último respaldo guardado fuera del teléfono; null si nunca se ha hecho. */
    val lastExternalBackup: Long? = null,
) {
    /** Hay algo que perder: productos o cuentas por cobrar. */
    val hasData: Boolean get() = inventory.productCount > 0 || receivables.total.isPositive
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    inventory: InventoryRepository,
    sales: SalesRepository,
    customers: CustomerRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    private val month = currentMonthRange()

    val state: StateFlow<HomeUiState> = combine(
        inventory.observeSummary(),
        sales.observePeriod(month.first, month.second),
        customers.observeReceivables(),
        preferences.lastExternalBackup,
    ) { i, m, r, b -> HomeUiState(i, m, r, b) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
