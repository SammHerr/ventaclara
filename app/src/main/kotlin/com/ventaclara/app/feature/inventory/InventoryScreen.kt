package com.ventaclara.app.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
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
import com.ventaclara.app.feature.common.ProductPhoto
import com.ventaclara.app.feature.common.display
import com.ventaclara.core.designsystem.component.EmptyState
import com.ventaclara.core.designsystem.component.ResponsiveTiles
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.StockBadge
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.product.ProductListItem
import com.ventaclara.core.domain.product.StockFilter

@Composable
fun InventoryScreen(
    onOpenProduct: (String) -> Unit,
    onAddProduct: () -> Unit,
    viewModel: InventoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    InventoryContent(state, viewModel::onQueryChange, viewModel::onFilterChange, onOpenProduct, onAddProduct)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryContent(
    state: InventoryUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (StockFilter) -> Unit,
    onOpenProduct: (String) -> Unit,
    onAddProduct: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.inventory_title)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddProduct,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.inventory_add_product)) },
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
            item(span = { GridItemSpan(maxLineSpan) }) { SummaryRow(state) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchAndFilters(state.query, state.filter, onQueryChange, onFilterChange)
            }
            if (!state.loading && state.products.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val nothingYet = state.query.isBlank() && state.filter == StockFilter.ALL
                    EmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = stringResource(if (nothingYet) R.string.inventory_empty_title else R.string.inventory_no_results_title),
                        message = stringResource(if (nothingYet) R.string.inventory_empty_message else R.string.inventory_no_results_message),
                    )
                }
            }
            items(state.products, key = { it.id }) { product ->
                ProductRow(product, onClick = { onOpenProduct(product.id) })
            }
        }
    }
}

@Composable
private fun SummaryRow(state: InventoryUiState) {
    val s = state.summary
    // Tres bloques de color; con letra grande pasan a una sola columna.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ResponsiveTiles(
            minTileWidth = 160.dp,
            tiles = listOf(
                { m ->
                    StatCard(
                        title = stringResource(R.string.inventory_value_cost),
                        value = s.valueAtCost.display(),
                        icon = Icons.Outlined.Savings,
                        tone = Tone.LAVENDER,
                        supportingText = pluralStringResource(R.plurals.units_count, s.totalUnits, s.totalUnits),
                        modifier = m,
                    )
                },
                { m ->
                    StatCard(
                        title = stringResource(R.string.inventory_potential_profit),
                        value = s.potentialProfit.display(),
                        icon = Icons.AutoMirrored.Outlined.TrendingUp,
                        tone = Tone.TEAL,
                        supportingText = stringResource(R.string.inventory_value_sale, s.valueAtSalePrice.display()),
                        modifier = m,
                    )
                },
            ),
        )
        if (s.unitsWithoutCost > 0) {
            Text(
                pluralStringResource(R.plurals.inventory_units_without_cost, s.unitsWithoutCost, s.unitsWithoutCost),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchAndFilters(
    query: String,
    filter: StockFilter,
    onQueryChange: (String) -> Unit,
    onFilterChange: (StockFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.action_clear))
                    }
                }
            },
            placeholder = { Text(stringResource(R.string.inventory_search_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                StockFilter.ALL to R.string.filter_all,
                StockFilter.LOW to R.string.filter_low,
                StockFilter.OUT to R.string.filter_out,
            ).forEach { (value, label) ->
                FilterChip(selected = filter == value, onClick = { onFilterChange(value) }, label = { Text(stringResource(label)) })
            }
        }
    }
}

@Composable
private fun ProductRow(product: ProductListItem, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProductPhoto(product.photoPath, contentDescription = null, modifier = Modifier.size(72.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(product.catalogCode, product.categoryName).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StockBadge(product.status, product.totalStock)
                    Text(product.salePrice.display(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
