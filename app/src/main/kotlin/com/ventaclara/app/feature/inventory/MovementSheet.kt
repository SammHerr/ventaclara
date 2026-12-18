package com.ventaclara.app.feature.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.feature.common.toInput
import com.ventaclara.core.domain.inventory.MovementError
import com.ventaclara.core.domain.inventory.MovementRequest
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.MoneyFormat
import com.ventaclara.core.domain.product.Product

enum class MovementMode { ENTRY, ADJUST }

/**
 * Hoja para registrar una entrada de mercancía o un ajuste.
 * Cantidad con botones grandes − / + para no depender del teclado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementSheet(
    product: Product,
    mode: MovementMode,
    errors: List<MovementError>,
    onDismiss: () -> Unit,
    onSubmit: (MovementRequest) -> Unit,
) {
    var variantId by remember { mutableStateOf(product.variants.first().id) }
    var quantity by remember { mutableIntStateOf(1) }
    var subtract by remember { mutableStateOf(mode == MovementMode.ADJUST) }
    val variant = product.variants.first { it.id == variantId }
    var cost by remember(variantId) { mutableStateOf(variant.cost.toInput()) }
    var reason by remember { mutableStateOf("") }
    val reasons = listOf(
        stringResource(R.string.reason_count), stringResource(R.string.reason_damaged),
        stringResource(R.string.reason_gift), stringResource(R.string.reason_lost),
    )
    val costError = cost.isNotBlank() && MoneyFormat.parse(cost) == null

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(if (mode == MovementMode.ENTRY) R.string.movement_entry_title else R.string.movement_adjust_title),
                style = MaterialTheme.typography.titleLarge,
            )
            if (product.variants.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    product.variants.forEach { v ->
                        FilterChip(selected = v.id == variantId, onClick = { variantId = v.id }, label = { Text("${v.label} (${v.stock})") })
                    }
                }
            }
            if (mode == MovementMode.ADJUST) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = !subtract, onClick = { subtract = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text(stringResource(R.string.adjust_add))
                    }
                    SegmentedButton(selected = subtract, onClick = { subtract = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text(stringResource(R.string.adjust_subtract))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FilledTonalIconButton(onClick = { if (quantity > 1) quantity-- }) { Icon(Icons.Outlined.Remove, stringResource(R.string.action_decrease)) }
                Text("$quantity", style = MaterialTheme.typography.headlineMedium)
                FilledTonalIconButton(onClick = { quantity++ }) { Icon(Icons.Outlined.Add, stringResource(R.string.action_increase)) }
                Text(
                    stringResource(R.string.movement_current_stock, variant.stock),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (mode == MovementMode.ENTRY) {
                FormField(
                    value = cost, onValueChange = { cost = it }, label = stringResource(R.string.movement_cost_label),
                    supporting = stringResource(R.string.movement_cost_help), error = if (costError) stringResource(R.string.error_money) else null,
                    keyboardType = KeyboardType.Decimal, prefix = "$",
                )
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    reasons.forEach { r -> FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r) }) }
                }
                FormField(value = reason, onValueChange = { reason = it }, label = stringResource(R.string.movement_reason))
            }
            errors.forEach { e ->
                Text(
                    when (e) {
                        is MovementError.InsufficientStock -> pluralStringResource(R.plurals.error_insufficient_stock, e.available, e.available)
                        MovementError.ReasonRequired -> stringResource(R.string.error_reason_required)
                        MovementError.ZeroQuantity -> stringResource(R.string.error_zero_quantity)
                        MovementError.NegativeCost -> stringResource(R.string.error_money)
                    },
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    onSubmit(
                        MovementRequest(
                            variantId = variantId,
                            type = if (mode == MovementMode.ENTRY) MovementType.PURCHASE else MovementType.ADJUSTMENT,
                            quantity = if (mode == MovementMode.ADJUST && subtract) -quantity else quantity,
                            unitCost = if (mode == MovementMode.ENTRY) MoneyFormat.parse(cost) else null,
                            reason = reason.ifBlank { null },
                            occurredAt = System.currentTimeMillis(),
                        ),
                    )
                },
                enabled = !costError,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}
