package com.ventaclara.app.feature.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.sales.Initial
import com.ventaclara.core.designsystem.component.BalanceBadge
import com.ventaclara.core.designsystem.component.EmptyState
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.customer.CustomerListItem

@Composable
fun CustomersScreen(
    onOpenCustomer: (String) -> Unit,
    onAddCustomer: () -> Unit,
    viewModel: CustomersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CustomersContent(state, viewModel::onQueryChange, viewModel::onFilterChange, onOpenCustomer, onAddCustomer)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersContent(
    state: CustomersUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (CustomerFilter) -> Unit,
    onOpenCustomer: (String) -> Unit,
    onAddCustomer: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.customers_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddCustomer,
                icon = { Icon(Icons.Outlined.PersonAdd, null) },
                text = { Text(stringResource(R.string.customers_add)) },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 300.dp.scaledByFont(maxFactor = 1.6f)),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val r = state.receivables
                StatCard(
                    title = stringResource(R.string.home_stat_receivable),
                    value = r.total.display(),
                    icon = Icons.Outlined.AccountBalanceWallet,
                    tone = Tone.PLUM,
                    supportingText = if (r.customersWithDebt == 0) stringResource(R.string.customers_none_with_debt)
                    else pluralStringResource(R.plurals.customers_with_debt, r.customersWithDebt, r.customersWithDebt),
                    onClick = { onFilterChange(CustomerFilter.WITH_DEBT) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Outlined.Clear, stringResource(R.string.action_clear)) }
                            }
                        },
                        placeholder = { Text(stringResource(R.string.customers_search_hint)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(state.filter == CustomerFilter.ALL, { onFilterChange(CustomerFilter.ALL) }, { Text(stringResource(R.string.filter_all_fem)) })
                        FilterChip(state.filter == CustomerFilter.WITH_DEBT, { onFilterChange(CustomerFilter.WITH_DEBT) }, { Text(stringResource(R.string.customers_filter_debt)) })
                    }
                }
            }
            if (!state.loading && state.customers.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val nothingYet = state.query.isBlank() && state.filter == CustomerFilter.ALL
                    EmptyState(
                        icon = Icons.Outlined.People,
                        title = stringResource(if (nothingYet) R.string.customers_empty_title else R.string.inventory_no_results_title),
                        message = stringResource(if (nothingYet) R.string.customers_empty_message else R.string.customers_no_results),
                    )
                }
            }
            items(state.customers, key = { it.customer.id }) { item -> CustomerRow(item) { onOpenCustomer(item.customer.id) } }
        }
    }
}

@Composable
private fun CustomerRow(item: CustomerListItem, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Initial(item.customer.name, tone = if (item.balance.isPositive) Tone.PLUM else Tone.TEAL)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.customer.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(
                    item.customer.number?.let { stringResource(R.string.customer_number, it) },
                    item.customer.phone,
                ).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BalanceBadge(item.balance)
            }
        }
    }
}
