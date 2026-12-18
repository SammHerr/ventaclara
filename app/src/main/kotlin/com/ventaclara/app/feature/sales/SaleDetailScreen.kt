package com.ventaclara.app.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.common.formatDateTime
import com.ventaclara.app.navigation.SaleDetailRoute
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.designsystem.component.BalanceBadge
import com.ventaclara.core.designsystem.component.ResponsiveTiles
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.sales.BalanceStatus
import com.ventaclara.core.domain.sales.Payment
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.Sale
import com.ventaclara.core.domain.sales.SaleLine
import com.ventaclara.core.domain.sales.SaleType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SaleDetailUiState(val sale: Sale? = null, val payments: List<Payment> = emptyList(), val loaded: Boolean = false)

@HiltViewModel
class SaleDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sales: SalesRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    private val saleId = savedStateHandle.toRoute<SaleDetailRoute>().saleId
    val payment = PaymentController(viewModelScope, sales, preferences)

    val state: StateFlow<SaleDetailUiState> = combine(sales.observeSale(saleId), sales.observePayments(saleId = saleId)) { s, p ->
        SaleDetailUiState(s, p, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SaleDetailUiState())

    fun paySale() {
        val sale = state.value.sale ?: return
        payment.open(PaymentTarget.Sale(sale.id), R.string.payment_title_sale, sale.balance)
    }

    fun payLine(line: SaleLine) = payment.open(PaymentTarget.Line(line.id), R.string.payment_title_line, line.balance)
    fun returnLine(lineId: String, restock: Boolean) { viewModelScope.launch { sales.returnLine(lineId, restock) } }
    fun cancelSale(restock: Boolean) { viewModelScope.launch { sales.cancelSale(saleId, restock) } }
    fun voidPayment(id: String, reason: String) { viewModelScope.launch { sales.voidPayment(id, reason) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleDetailScreen(onBack: () -> Unit, onOpenCustomer: (String) -> Unit, viewModel: SaleDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val paymentState by viewModel.payment.state.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    var returning by remember { mutableStateOf<SaleLine?>(null) }
    var voiding by remember { mutableStateOf<String?>(null) }
    val sale = state.sale

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sale?.let { stringResource(R.string.sale_folio, it.folio) }.orEmpty()) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
                actions = {
                    if (sale != null && !sale.isCancelled) {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.action_more)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.sale_cancel)) }, onClick = { menu = false; confirmCancel = true })
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (sale == null) return@Scaffold
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item { Header(sale, onOpenCustomer, viewModel::paySale) }
            item { SectionHeader(stringResource(R.string.new_sale_pieces)) }
            items(sale.lines, key = { it.id }) { line ->
                LineCard(
                    line, sale,
                    onPay = { viewModel.payLine(line) },
                    onReturn = { returning = line },
                )
            }
            item { SectionHeader(stringResource(R.string.sale_payments)) }
            if (state.payments.isEmpty()) {
                item { Text(stringResource(R.string.customer_no_payments), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(state.payments, key = { "p" + it.id }) { p -> PaymentRow(p, onVoid = { voiding = p.id }) }
        }
    }

    paymentState?.let { PaymentSheet(it, viewModel.payment) }
    if (confirmCancel) {
        RestockDialog(
            title = stringResource(R.string.sale_cancel_title),
            body = stringResource(R.string.sale_cancel_body),
            showRestock = sale?.type != SaleType.PREVIOUS_BALANCE,
            confirm = stringResource(R.string.sale_confirm_cancel),
            onDismiss = { confirmCancel = false },
            onConfirm = { restock -> viewModel.cancelSale(restock); confirmCancel = false },
        )
    }
    returning?.let { line ->
        RestockDialog(
            title = stringResource(R.string.sale_return_title, line.name),
            body = stringResource(R.string.sale_return_body),
            showRestock = line.variantId != null,
            confirm = stringResource(R.string.sale_confirm_return),
            onDismiss = { returning = null },
            onConfirm = { restock -> viewModel.returnLine(line.id, restock); returning = null },
        )
    }
    voiding?.let { id ->
        VoidPaymentDialog(onDismiss = { voiding = null }, onConfirm = { reason -> viewModel.voidPayment(id, reason); voiding = null })
    }
}

@Composable
private fun Header(sale: Sale, onOpenCustomer: (String) -> Unit, onPay: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaleStatusBadge(sale.status)
            Text(
                listOf(sale.type.label(), formatDateTime(sale.soldAt)).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val tiles = buildList<@Composable (Modifier) -> Unit> {
            add { m -> StatCard(stringResource(R.string.sale_total), sale.total.display(), Icons.Outlined.ReceiptLong, Tone.GOLD, m) }
            add { m ->
                StatCard(
                    stringResource(R.string.sale_balance), sale.balance.display(), Icons.Outlined.AccountBalanceWallet,
                    if (sale.balance.isPositive) Tone.PLUM else Tone.TEAL, m,
                    stringResource(R.string.sale_line_paid, sale.paid.display()),
                )
            }
            if (sale.type != SaleType.PREVIOUS_BALANCE) {
                add { m -> StatCard(stringResource(R.string.sale_profit), sale.profit.display(), Icons.AutoMirrored.Outlined.TrendingUp, Tone.TEAL, m) }
            }
        }
        ResponsiveTiles(minTileWidth = 150.dp, tiles = tiles)
        sale.notes?.let { Text(stringResource(R.string.sale_notes, it), style = MaterialTheme.typography.bodyMedium) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 480.dp)) {
            if (sale.balance.isPositive && !sale.isCancelled) {
                Button(onClick = onPay, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Payments, null)
                    Text(stringResource(R.string.sale_pay), Modifier.padding(start = 6.dp))
                }
            }
            sale.customerId?.let { id ->
                OutlinedButton(onClick = { onOpenCustomer(id) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Person, null)
                    Text(sale.customerName ?: stringResource(R.string.sale_open_customer), Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun LineCard(line: SaleLine, sale: Sale, onPay: () -> Unit, onReturn: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 840.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    line.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    textDecoration = if (line.isActive) null else TextDecoration.LineThrough,
                )
                Text(line.total.display(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            val meta = listOfNotNull(
                line.code, line.variantLabel?.takeIf { it.isNotBlank() && it != "Única" },
                stringResource(R.string.sale_line_detail, line.quantity, line.unitPrice.display()),
                line.discount.takeIf { it.isPositive }?.let { stringResource(R.string.sale_line_discount, it.display()) },
            ).joinToString(" · ")
            Text(meta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (line.isActive) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceBadge(line.balance)
                    if (line.paid.isPositive) Text(stringResource(R.string.sale_line_paid, line.paid.display()), style = MaterialTheme.typography.bodySmall)
                }
                if (!sale.isCancelled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (line.balance.isPositive && sale.lines.count { it.isActive } > 1) {
                            TextButton(onClick = onPay) { Text(stringResource(R.string.sale_line_pay)) }
                        }
                        TextButton(onClick = onReturn) { Text(stringResource(R.string.sale_line_return)) }
                    }
                }
            } else {
                SaleStatusBadge(BalanceStatus.CANCELLED)
                Text(stringResource(R.string.sale_line_returned), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun RestockDialog(
    title: String,
    body: String,
    showRestock: Boolean,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    var restock by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(body)
                if (showRestock) {
                    Row(
                        Modifier.fillMaxWidth().toggleable(restock, role = Role.Checkbox, onValueChange = { restock = it }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked = restock, onCheckedChange = null)
                        Text(stringResource(R.string.sale_restock))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(restock && showRestock) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.sale_keep)) } },
    )
}
