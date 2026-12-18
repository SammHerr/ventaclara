package com.ventaclara.app.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.ProductPhoto
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.common.formatDateTime
import com.ventaclara.core.designsystem.component.ResponsiveTiles
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.StockBadge
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.inventory.InventoryMovement
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.pricing.Pricing
import com.ventaclara.core.domain.product.Product

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: ProductDetailViewModel = hiltViewModel(),
) {
    val product by viewModel.product.collectAsStateWithLifecycle()
    val movements by viewModel.movements.collectAsStateWithLifecycle()
    val errors by viewModel.movementErrors.collectAsStateWithLifecycle()
    var sheetMode by remember { mutableStateOf<MovementMode?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(product?.name.orEmpty(), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) }
                },
                actions = {
                    IconButton(onClick = { onEdit(viewModel.productId) }) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more)) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.product_archive)) },
                            onClick = { menuOpen = false; confirmArchive = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val p = product ?: return@Scaffold
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(p) }
            item { PricePanel(p) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { sheetMode = MovementMode.ENTRY }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Add, null); Text(stringResource(R.string.movement_entry), Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = { sheetMode = MovementMode.ADJUST }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Tune, null); Text(stringResource(R.string.movement_adjust), Modifier.padding(start = 6.dp))
                    }
                }
            }
            item { SectionHeader(stringResource(R.string.product_variants)) }
            items(p.variants, key = { it.id }) { v ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(v.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.variant_cost_min, v.cost.display(), v.minStock),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StockBadge(v.status, v.stock)
                }
            }
            item { SectionHeader(stringResource(R.string.product_history)) }
            if (movements.isEmpty()) {
                item { Text(stringResource(R.string.product_history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(movements, key = { it.id }) { m -> MovementRow(m, showVariant = p.variants.size > 1); HorizontalDivider() }
            p.notes?.let { notes ->
                item { SectionHeader(stringResource(R.string.product_notes)) }
                item { Text(notes, style = MaterialTheme.typography.bodyMedium) }
            }
        }

        sheetMode?.let { mode ->
            MovementSheet(
                product = p,
                mode = mode,
                errors = errors,
                onDismiss = { sheetMode = null; viewModel.clearMovementErrors() },
                onSubmit = { request -> viewModel.recordMovement(request) { sheetMode = null } },
            )
        }
        if (confirmArchive) {
            AlertDialog(
                onDismissRequest = { confirmArchive = false },
                title = { Text(stringResource(R.string.product_archive_title)) },
                text = { Text(stringResource(R.string.product_archive_message)) },
                confirmButton = { TextButton(onClick = { confirmArchive = false; viewModel.archive(onBack) }) { Text(stringResource(R.string.product_archive)) } },
                dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }
}

@Composable
private fun Header(p: Product) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ProductPhoto(
            p.photoPath, contentDescription = p.name,
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp).aspectRatio(1.2f),
        )
        Text(p.name, style = MaterialTheme.typography.headlineSmall)
        val meta = listOfNotNull(p.brand?.name, p.catalogCode?.let { "Código $it" }, p.category?.name).joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        p.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        StockBadge(p.status, p.totalStock)
    }
}

/** Precio público, costo y ganancia por pieza en bloques de color. */
@Composable
private fun PricePanel(p: Product) {
    val cost = p.variants.firstOrNull()?.cost
    val profit = p.salePrice?.let { Pricing.unitProfit(it, cost) }
    ResponsiveTiles(
        minTileWidth = 140.dp,
        tiles = listOf(
            { m -> StatCard(stringResource(R.string.price_sale), p.salePrice.display(), Icons.Outlined.Sell, Tone.GOLD, m,
                supportingText = if (p.customSalePrice != null) stringResource(R.string.price_public_was, p.publicPrice.display()) else null) },
            { m -> StatCard(stringResource(R.string.price_cost), cost.display(), Icons.Outlined.Inventory2, Tone.LAVENDER, m,
                supportingText = if (cost == null) stringResource(R.string.price_cost_missing) else null) },
            { m -> StatCard(stringResource(R.string.price_profit), profit.display(), Icons.AutoMirrored.Outlined.TrendingUp,
                if ((profit ?: Money.ZERO).isNegative) Tone.ROSE else Tone.TEAL, m) },
        ),
    )
}

@Composable
private fun MovementRow(m: InventoryMovement, showVariant: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(m.type.label()), style = MaterialTheme.typography.titleSmall)
            val details = listOfNotNull(
                formatDateTime(m.occurredAt),
                if (showVariant) m.variantLabel else null,
                m.unitCost?.let { stringResource(R.string.movement_unit_cost, it.display()) },
                m.reason,
            ).joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val sign = if (m.quantity > 0) "+" else ""
        Text(
            "$sign${m.quantity}",
            style = MaterialTheme.typography.titleMedium,
            color = if (m.quantity > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
        )
    }
}

fun MovementType.label(): Int = when (this) {
    MovementType.INITIAL -> R.string.movement_type_initial
    MovementType.PURCHASE -> R.string.movement_type_purchase
    MovementType.ORDER_RECEIPT -> R.string.movement_type_order
    MovementType.SALE -> R.string.movement_type_sale
    MovementType.RETURN -> R.string.movement_type_return
    MovementType.ADJUSTMENT -> R.string.movement_type_adjustment
}

