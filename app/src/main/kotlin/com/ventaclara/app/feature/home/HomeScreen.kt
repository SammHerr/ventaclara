package com.ventaclara.app.feature.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RemoveShoppingCart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ventaclara.app.R
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.VentaClaraTheme

private data class Stat(val title: Int, val icon: ImageVector)
private data class Step(val title: Int, val body: Int, val icon: ImageVector, val phase: Int)

private val stats = listOf(
    Stat(R.string.home_stat_receivable, Icons.Outlined.AccountBalanceWallet),
    Stat(R.string.home_stat_sold_month, Icons.Outlined.Savings),
    Stat(R.string.home_stat_profit_month, Icons.AutoMirrored.Outlined.TrendingUp),
    Stat(R.string.home_stat_out_of_stock, Icons.Outlined.RemoveShoppingCart),
)

private val steps = listOf(
    Step(R.string.home_step_inventory_title, R.string.home_step_inventory_body, Icons.Outlined.Inventory2, 1),
    Step(R.string.home_step_customers_title, R.string.home_step_customers_body, Icons.Outlined.People, 2),
    Step(R.string.home_step_catalog_title, R.string.home_step_catalog_body, Icons.Outlined.AutoStories, 4),
)

/**
 * Tablero de inicio.
 *
 * La cuadrícula usa columnas de ancho mínimo escalado por el tamaño de letra:
 * con letra normal caben 2 columnas en un teléfono; con letra muy grande, 1.
 * Las cifras muestran "—" hasta que existan ventas (Fase 2): no se muestran datos inventados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp.scaledByFont()),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.home_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.home_section_summary)) }
            items(stats) { stat ->
                StatCard(
                    title = stringResource(stat.title),
                    value = stringResource(R.string.home_stat_empty_value),
                    icon = stat.icon,
                    supportingText = stringResource(R.string.home_stat_no_data),
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionTitle(stringResource(R.string.home_section_getting_started))
            }
            items(steps, span = { GridItemSpan(maxLineSpan) }) { step -> StepCard(step) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(top = 12.dp)
            .semantics { heading() },
    )
}

@Composable
private fun StepCard(step: Step) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    step.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp).size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(step.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(step.body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.coming_soon_phase, step.phase),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Preview(name = "Teléfono", widthDp = 360, heightDp = 780)
@Preview(name = "Letra grande", widthDp = 360, heightDp = 780, fontScale = 1.6f)
@Preview(name = "Tableta", widthDp = 840, heightDp = 900)
@Composable
private fun HomeScreenPreview() {
    VentaClaraTheme { HomeScreen() }
}
