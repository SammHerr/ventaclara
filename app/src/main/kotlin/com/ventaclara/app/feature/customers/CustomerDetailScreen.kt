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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.app.feature.sales.PaymentController
import com.ventaclara.app.feature.sales.PaymentRow
import com.ventaclara.app.feature.sales.PaymentSheet
import com.ventaclara.app.feature.sales.SaleCard
import com.ventaclara.app.feature.sales.VoidPaymentDialog
import com.ventaclara.app.navigation.CustomerDetailRoute
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.customer.Customer
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.sales.Payment
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.SaleSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CustomerDetailUiState(
    val customer: Customer? = null,
    val balance: Money = Money.ZERO,
    val sales: List<SaleSummary> = emptyList(),
    val payments: List<Payment> = emptyList(),
)

@HiltViewModel
class CustomerDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    customers: CustomerRepository,
    private val sales: SalesRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    val customerId = savedStateHandle.toRoute<CustomerDetailRoute>().customerId
    val payment = PaymentController(viewModelScope, sales, preferences)

    val state: StateFlow<CustomerDetailUiState> = combine(
        customers.observeCustomer(customerId),
        customers.observeBalance(customerId),
        sales.observeSales(customerId, onlyOpen = false),
        sales.observePayments(customerId = customerId),
    ) { c, b, s, p -> CustomerDetailUiState(c, b, s, p) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerDetailUiState())

    fun openPayment() = payment.open(PaymentTarget.Customer(customerId), R.string.payment_title_customer, state.value.balance)

    fun voidPayment(id: String, reason: String) {
        viewModelScope.launch { sales.voidPayment(id, reason) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onNewSale: (String) -> Unit,
    onOpenSale: (String) -> Unit,
    viewModel: CustomerDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val paymentState by viewModel.payment.state.collectAsStateWithLifecycle()
    var voiding by remember { mutableStateOf<String?>(null) }
    val customer = state.customer

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(customer?.name.orEmpty()) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
                actions = {
                    IconButton(onClick = { onEdit(viewModel.customerId) }) { Icon(Icons.Outlined.Edit, stringResource(R.string.action_edit)) }
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp.scaledByFont(maxFactor = 1.6f)),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val owes = state.balance.isPositive
                    val open = state.sales.count { it.balance.isPositive }
                    StatCard(
                        title = stringResource(if (owes) R.string.customer_owes else R.string.customer_up_to_date),
                        value = state.balance.display(),
                        icon = if (owes) Icons.Outlined.AccountBalanceWallet else Icons.Outlined.Verified,
                        tone = if (owes) Tone.PLUM else Tone.TEAL,
                        supportingText = if (owes) pluralStringResource(R.plurals.customer_open_sales, open, open)
                        else stringResource(R.string.customer_up_to_date_help),
                    )
                    val meta = listOfNotNull(
                        customer?.number?.let { stringResource(R.string.customer_number, it) }, customer?.phone, customer?.notes,
                    )
                    if (meta.isNotEmpty()) {
                        Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { onNewSale(viewModel.customerId) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.AddShoppingCart, null)
                            Text(stringResource(R.string.customer_new_sale), Modifier.padding(start = 6.dp))
                        }
                        FilledTonalButton(onClick = viewModel::openPayment, enabled = owes, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Payments, null)
                            Text(stringResource(R.string.customer_pay), Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(R.string.customer_sales)) }
            if (state.sales.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyLine(stringResource(R.string.customer_no_sales)) }
            }
            items(state.sales, key = { "s" + it.id }) { sale -> SaleCard(sale, { onOpenSale(sale.id) }, showCustomer = false) }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(R.string.customer_payments)) }
            if (state.payments.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyLine(stringResource(R.string.customer_no_payments)) }
            }
            items(state.payments, key = { "p" + it.id }) { p -> PaymentRow(p, onVoid = { voiding = p.id }) }
        }
    }
    paymentState?.let { PaymentSheet(it, viewModel.payment) }
    voiding?.let { id ->
        VoidPaymentDialog(onDismiss = { voiding = null }, onConfirm = { reason -> viewModel.voidPayment(id, reason); voiding = null })
    }
}

@Composable
internal fun EmptyLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
}
