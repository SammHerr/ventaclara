package com.ventaclara.app.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.inventory.Dropdown
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.PhotoConfidence

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogItemScreen(
    onBack: () -> Unit,
    onAdjustPhoto: (String) -> Unit,
    onAddToInventory: (String) -> Unit,
    onOpenProduct: (String) -> Unit,
    viewModel: CatalogItemViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.item?.code ?: stringResource(R.string.catalog_item_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
    ) { padding ->
        val item = state.item ?: return@Scaffold
        val form = state.form
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CatalogPhoto(item.photoPath, item.name, Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 320.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(item.statusLook())
                OutlinedButton(onClick = { onAdjustPhoto(item.id) }) {
                    Icon(Icons.Outlined.Crop, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.catalog_item_adjust_photo), Modifier.padding(start = 6.dp))
                }
            }
            when (item.photoConfidence) {
                PhotoConfidence.LOW -> Notice(Tone.PEACH, Icons.Outlined.WarningAmber, stringResource(R.string.catalog_item_photo_low))
                PhotoConfidence.NONE -> Notice(Tone.PEACH, Icons.Outlined.WarningAmber, stringResource(R.string.catalog_item_photo_none))
                PhotoConfidence.HIGH -> Unit
            }

            Text(
                stringResource(R.string.catalog_item_page, item.catalogTitle, item.page),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.priceChanged) {
                Notice(Tone.GOLD, Icons.Outlined.Info, stringResource(R.string.catalog_price_changed, item.previousPrice.display()) + " → " + item.publicPrice.display())
            }
            if (item.toneMayVary) Notice(Tone.LAVENDER, Icons.Outlined.Info, stringResource(R.string.catalog_item_tone))
            if (item.options.isNotEmpty()) {
                Text(stringResource(R.string.catalog_item_options, item.options.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
            }

            FormField(
                form.name, { v -> viewModel.update { it.copy(name = v) } }, stringResource(R.string.catalog_item_name),
                supporting = stringResource(R.string.catalog_item_name_help),
            )
            Dropdown(
                label = stringResource(R.string.catalog_item_category),
                selected = form.category ?: stringResource(R.string.catalog_item_no_category),
                options = listOf<Pair<String?, String>>(null to stringResource(R.string.catalog_item_no_category)) + state.categories.map { it to it },
                onSelect = { v -> viewModel.update { it.copy(category = v) } },
            )
            FormField(
                form.price, { v -> viewModel.update { it.copy(price = v) } }, stringResource(R.string.catalog_item_price),
                keyboardType = KeyboardType.Decimal, prefix = "$",
                error = if (state.priceError) stringResource(R.string.error_amount) else null,
            )
            FormField(form.attributes, { v -> viewModel.update { it.copy(attributes = v) } }, stringResource(R.string.catalog_item_attributes))
            if (state.dirty) {
                Button(onClick = viewModel::save, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.catalog_item_save)) }
            } else if (state.saved) {
                // Confirmación en línea (no un aviso flotante que tape los botones de abajo).
                Notice(Tone.TEAL, Icons.Outlined.CheckCircle, stringResource(R.string.catalog_item_saved))
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (item.status) {
                    ItemStatus.PENDING -> {
                        FilledTonalButton(onClick = { viewModel.setStatus(ItemStatus.ACCEPTED) }) { Text(stringResource(R.string.catalog_item_accept)) }
                        OutlinedButton(onClick = { viewModel.setStatus(ItemStatus.DISCARDED) }) { Text(stringResource(R.string.catalog_item_discard)) }
                    }
                    ItemStatus.ACCEPTED -> OutlinedButton(onClick = { viewModel.setStatus(ItemStatus.DISCARDED) }) { Text(stringResource(R.string.catalog_item_discard)) }
                    ItemStatus.DISCARDED -> OutlinedButton(onClick = { viewModel.setStatus(ItemStatus.PENDING) }) { Text(stringResource(R.string.catalog_item_restore)) }
                }
            }
            val productId = item.inventoryProductId
            if (productId != null) {
                OutlinedButton(onClick = { onOpenProduct(productId) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Inventory2, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.catalog_item_open_inventory), Modifier.padding(start = 6.dp))
                }
            } else if (item.status != ItemStatus.DISCARDED) {
                Button(onClick = { onAddToInventory(item.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.AddBusiness, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.catalog_item_add_inventory), Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun Notice(tone: Tone, icon: ImageVector, text: String) {
    val colors = tone.colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = colors.accent)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
