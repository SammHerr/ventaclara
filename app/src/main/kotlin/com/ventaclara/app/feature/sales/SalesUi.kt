package com.ventaclara.app.feature.sales

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.common.formatDateTime
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.sales.BalanceStatus
import com.ventaclara.core.domain.sales.Payment
import com.ventaclara.core.domain.sales.PaymentError
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.SaleSummary
import com.ventaclara.core.domain.sales.SaleType

@Composable
fun PaymentMethod.label(): String = stringResource(
    when (this) {
        PaymentMethod.CASH -> R.string.method_cash
        PaymentMethod.TRANSFER -> R.string.method_transfer
        PaymentMethod.CARD -> R.string.method_card
        PaymentMethod.OTHER -> R.string.method_other
    },
)

@Composable
fun SaleType.label(): String = stringResource(
    when (this) {
        SaleType.CASH -> R.string.sale_type_cash
        SaleType.CREDIT -> R.string.sale_type_credit
        SaleType.PREVIOUS_BALANCE -> R.string.sale_type_previous
    },
)

/** Etiqueta de estado de una venta: color + ícono + texto (nunca solo color). */
@Composable
fun SaleStatusBadge(status: BalanceStatus, modifier: Modifier = Modifier) {
    val (tone, icon, text) = when (status) {
        BalanceStatus.PENDING -> Triple(Tone.ROSE, Icons.Outlined.Schedule, R.string.sale_status_pending)
        BalanceStatus.PARTIAL -> Triple(Tone.PEACH, Icons.Outlined.Timelapse, R.string.sale_status_partial)
        BalanceStatus.PAID -> Triple(Tone.TEAL, Icons.Outlined.CheckCircle, R.string.sale_status_paid)
        BalanceStatus.CANCELLED -> Triple(Tone.LAVENDER, Icons.Outlined.Block, R.string.sale_status_cancelled)
    }
    val colors = tone.colors()
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = colors.container, contentColor = colors.onContainer) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, Modifier.size(16.dp), tint = colors.accent)
            Text(stringResource(text), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Círculo con la inicial de la clienta. */
@Composable
fun Initial(name: String, modifier: Modifier = Modifier, tone: Tone = Tone.PLUM) {
    val colors = tone.colors()
    Surface(shape = CircleShape, color = colors.container, contentColor = colors.accent, modifier = modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase().ifEmpty { "?" }, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun SaleCard(sale: SaleSummary, onClick: () -> Unit, showCustomer: Boolean = true) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (showCustomer) sale.customerName ?: stringResource(R.string.sale_walk_in) else stringResource(R.string.sale_folio, sale.folio),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(sale.total.display(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            val detail = listOfNotNull(
                if (showCustomer) stringResource(R.string.sale_folio, sale.folio) else null,
                sale.type.label(),
                sale.firstItemName?.takeIf { sale.type != SaleType.PREVIOUS_BALANCE }?.let { name ->
                    if (sale.pieces > 1) "$name + ${pluralStringResource(R.plurals.pieces_count, sale.pieces - 1, sale.pieces - 1)}" else name
                },
            ).joinToString(" · ")
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SaleStatusBadge(sale.status)
                if (sale.balance.isPositive && sale.status != BalanceStatus.CANCELLED) {
                    Text(
                        stringResource(R.string.payment_due, sale.balance.display()),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    formatDateTime(sale.soldAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
fun PaymentRow(payment: Payment, onVoid: (() -> Unit)?) {
    val voided = payment.isVoided
    val colors = (if (voided) Tone.LAVENDER else Tone.TEAL).colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = colors.container) {
                Icon(Icons.Outlined.Payments, null, tint = colors.accent, modifier = Modifier.padding(8.dp).size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    payment.amount.display(),
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (voided) TextDecoration.LineThrough else null,
                )
                Text(
                    stringResource(R.string.payment_with_sale, payment.method.label(), formatDateTime(payment.paidAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val applied = payment.allocations.filter { it.reversedAt == null }
                if (applied.isNotEmpty() && !voided) {
                    Text(
                        applied.joinToString("\n") { "${it.lineName} · #${it.saleFolio}: ${it.amount.display()}" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                payment.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (voided) {
                    Text(
                        stringResource(R.string.payment_voided, payment.voidReason.orEmpty()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (payment.refunded.isPositive) {
                    Text(
                        stringResource(R.string.payment_refunded, payment.refunded.display()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (!voided && onVoid != null) {
                TextButton(onClick = onVoid) { Text(stringResource(R.string.payment_void)) }
            }
        }
    }
}

@Composable
fun VoidPaymentDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payment_void_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.payment_void_body))
                FormField(reason, { reason = it }, stringResource(R.string.payment_void_reason))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = reason.isNotBlank()) {
                Text(stringResource(R.string.payment_void_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun MethodChips(selected: PaymentMethod, onSelect: (PaymentMethod) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaymentMethod.entries.forEach { m ->
            FilterChip(selected = m == selected, onClick = { onSelect(m) }, label = { Text(m.label()) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSheet(state: PaymentSheetState, controller: PaymentController) {
    ModalBottomSheet(onDismissRequest = controller::dismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(state.title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.payment_due, state.due.display()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            FormField(
                value = state.amountText,
                onValueChange = controller::onAmountChange,
                label = stringResource(R.string.payment_amount),
                prefix = "$",
                keyboardType = KeyboardType.Decimal,
                error = when {
                    state.amountInvalid -> stringResource(R.string.error_amount)
                    else -> state.error?.message()
                },
            )
            FilterChip(selected = false, onClick = controller::payAll, label = { Text(stringResource(R.string.payment_all, state.due.display())) })
            MethodChips(state.method, controller::onMethodChange)
            FormField(state.note, controller::onNoteChange, stringResource(R.string.payment_note))
            if (state.preview.isNotEmpty()) {
                val colors = Tone.TEAL.colors()
                Card(colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer)) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.payment_preview), style = MaterialTheme.typography.titleSmall)
                        state.preview.forEach { share ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(R.string.payment_preview_line, share.label, share.saleFolio),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(share.amount.display(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            Button(
                onClick = controller::submit,
                enabled = !state.saving && state.amountText.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.payment_confirm)) }
        }
    }
}

@Composable
fun PaymentError.message(): String = when (this) {
    PaymentError.ZeroAmount -> stringResource(R.string.error_payment_zero)
    PaymentError.NothingToPay -> stringResource(R.string.error_payment_nothing)
    is PaymentError.ExceedsBalance -> stringResource(R.string.error_payment_exceeds, maximum.display())
}
