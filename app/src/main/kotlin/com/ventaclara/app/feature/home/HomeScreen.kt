package com.ventaclara.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.core.designsystem.component.HeroCard
import com.ventaclara.core.designsystem.component.ResponsiveTiles
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.inventory.InventorySummary

@Composable
fun HomeScreen(
    onOpenInventory: () -> Unit = {},
    onAddProduct: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val summary by viewModel.inventory.collectAsStateWithLifecycle()
    HomeContent(summary, onOpenInventory, onAddProduct)
}

/**
 * Tablero de inicio: cada indicador en un bloque de color de la paleta.
 * Los de ventas y cobranza muestran "—" hasta la Fase 2: no se muestran datos inventados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(summary: InventorySummary?, onOpenInventory: () -> Unit, onAddProduct: () -> Unit) {
    val s = summary ?: InventorySummary.EMPTY
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroCard(
                title = stringResource(R.string.home_greeting),
                subtitle = stringResource(R.string.home_subtitle),
            ) {
                FilledTonalButton(onClick = onAddProduct, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Outlined.Add, null)
                    Text(stringResource(R.string.inventory_add_product), Modifier.padding(start = 6.dp))
                }
            }

            SectionHeader(stringResource(R.string.home_section_business))
            val noData = stringResource(R.string.home_stat_empty_value)
            val soon = stringResource(R.string.home_stat_phase2)
            ResponsiveTiles(
                minTileWidth = 160.dp,
                tiles = listOf(
                    { m -> StatCard(stringResource(R.string.home_stat_receivable), noData, Icons.Outlined.AccountBalanceWallet, Tone.PLUM, m, soon) },
                    { m -> StatCard(stringResource(R.string.home_stat_sold_month), noData, Icons.Outlined.Savings, Tone.GOLD, m, soon) },
                    { m -> StatCard(stringResource(R.string.home_stat_profit_month), noData, Icons.AutoMirrored.Outlined.TrendingUp, Tone.TEAL, m, soon) },
                ),
            )

            SectionHeader(stringResource(R.string.home_section_inventory))
            ResponsiveTiles(
                minTileWidth = 160.dp,
                tiles = listOf(
                    { m ->
                        StatCard(
                            stringResource(R.string.inventory_value_cost), s.valueAtCost.display(), Icons.Outlined.Inventory2, Tone.LAVENDER, m,
                            pluralStringResource(R.plurals.units_count, s.totalUnits, s.totalUnits), onClick = onOpenInventory,
                        )
                    },
                    { m ->
                        StatCard(
                            stringResource(R.string.home_stat_low), s.lowStockProducts.toString(), Icons.Outlined.WarningAmber, Tone.PEACH, m,
                            stringResource(R.string.home_stat_low_help), onClick = onOpenInventory,
                        )
                    },
                    { m ->
                        StatCard(
                            stringResource(R.string.home_stat_out_of_stock), s.outOfStockProducts.toString(), Icons.Outlined.RemoveShoppingCart, Tone.ROSE, m,
                            stringResource(R.string.home_stat_out_help), onClick = onOpenInventory,
                        )
                    },
                ),
            )

            if (s.productCount == 0) {
                SectionHeader(stringResource(R.string.home_section_getting_started))
                StepCard(Icons.Outlined.Inventory2, R.string.home_step_inventory_title, R.string.home_step_inventory_body, Tone.LAVENDER, null)
                StepCard(Icons.Outlined.People, R.string.home_step_customers_title, R.string.home_step_customers_body, Tone.PLUM, 2)
                StepCard(Icons.Outlined.AutoStories, R.string.home_step_catalog_title, R.string.home_step_catalog_body, Tone.GOLD, 4)
            }
        }
    }
}

@Composable
private fun StepCard(icon: ImageVector, title: Int, body: Int, tone: Tone, phase: Int?) {
    val colors = tone.colors()
    Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.medium, color = colors.container) {
                Icon(icon, null, tint = colors.accent, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (phase == null) stringResource(R.string.home_step_available) else stringResource(R.string.coming_soon_phase, phase),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (phase == null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}
