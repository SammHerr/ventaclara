package com.ventaclara.app.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.core.designsystem.component.EmptyState
import com.ventaclara.core.designsystem.component.ResponsiveTiles
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.customer.ReceivablesSummary
import com.ventaclara.core.domain.sales.PeriodSummary
import com.ventaclara.core.domain.sales.SaleSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Inicio y fin (excluido) del mes actual en la zona horaria del teléfono, en milisegundos. */
fun currentMonthRange(zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
    val first = LocalDate.now(zone).withDayOfMonth(1)
    return first.atStartOfDay(zone).toInstant().toEpochMilli() to first.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()
}

data class SalesUiState(
    val onlyOpen: Boolean = false,
    val sales: List<SaleSummary> = emptyList(),
    val month: PeriodSummary = PeriodSummary.EMPTY,
    val receivables: ReceivablesSummary = ReceivablesSummary.EMPTY,
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SalesViewModel @Inject constructor(sales: SalesRepository, customers: CustomerRepository) : ViewModel() {
    private val onlyOpen = MutableStateFlow(false)
    private val month = currentMonthRange()

    val state: StateFlow<SalesUiState> = combine(
        onlyOpen,
        onlyOpen.flatMapLatest { sales.observeSales(null, it) },
        sales.observePeriod(month.first, month.second),
        customers.observeReceivables(),
    ) { open, list, period, receivables -> SalesUiState(open, list, period, receivables, loading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalesUiState())

    fun setOnlyOpen(value: Boolean) { onlyOpen.value = value }
}

@Composable
fun SalesScreen(onOpenSale: (String) -> Unit, onNewSale: () -> Unit, viewModel: SalesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SalesContent(state, viewModel::setOnlyOpen, onOpenSale, onNewSale)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesContent(state: SalesUiState, onOnlyOpen: (Boolean) -> Unit, onOpenSale: (String) -> Unit, onNewSale: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.sales_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewSale,
                icon = { Icon(Icons.Outlined.AddShoppingCart, null) },
                text = { Text(stringResource(R.string.sales_add)) },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp.scaledByFont(maxFactor = 1.6f)),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { MonthTiles(state.month, state.receivables) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!state.onlyOpen, { onOnlyOpen(false) }, { Text(stringResource(R.string.filter_all_fem)) })
                    FilterChip(state.onlyOpen, { onOnlyOpen(true) }, { Text(stringResource(R.string.sales_filter_open)) })
                }
            }
            if (!state.loading && state.sales.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        icon = Icons.Outlined.ShoppingBag,
                        title = stringResource(R.string.sales_empty_title),
                        message = stringResource(if (state.onlyOpen) R.string.sales_no_open else R.string.sales_empty_message),
                    )
                }
            }
            items(state.sales, key = { it.id }) { sale -> SaleCard(sale, { onOpenSale(sale.id) }) }
        }
    }
}

/**
 * Bloques de color del negocio: por cobrar (ciruela) a todo lo ancho porque es lo que más
 * consulta la vendedora; debajo, vendido (oro) y ganancia (verde azulado) del mes.
 */
@Composable
fun MonthTiles(month: PeriodSummary, receivables: ReceivablesSummary, onOpenReceivables: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard(
            stringResource(R.string.home_stat_receivable), receivables.total.display(), Icons.Outlined.AccountBalanceWallet, Tone.PLUM,
            supportingText = if (receivables.customersWithDebt == 0) stringResource(R.string.customers_none_with_debt)
            else pluralStringResource(R.plurals.customers_with_debt, receivables.customersWithDebt, receivables.customersWithDebt),
            onClick = onOpenReceivables,
        )
        ResponsiveTiles(
            minTileWidth = 160.dp,
            tiles = listOf(
                { m ->
                    StatCard(
                        stringResource(R.string.home_stat_sold_month), month.sold.display(), Icons.Outlined.Savings, Tone.GOLD, m,
                        stringResource(R.string.sales_collected_month, month.collected.display()),
                    )
                },
                { m ->
                    StatCard(
                        stringResource(R.string.home_stat_profit_month), month.profit.display(), Icons.AutoMirrored.Outlined.TrendingUp, Tone.TEAL, m,
                        pluralStringResource(R.plurals.sales_count_month, month.saleCount, month.saleCount),
                    )
                },
            ),
        )
        if (month.linesWithoutCost > 0) {
            Text(
                pluralStringResource(R.plurals.sales_lines_without_cost, month.linesWithoutCost, month.linesWithoutCost),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
