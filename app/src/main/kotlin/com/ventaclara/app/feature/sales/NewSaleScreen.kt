package com.ventaclara.app.feature.sales

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.feature.common.ProductPhoto
import com.ventaclara.app.feature.common.display
import com.ventaclara.core.designsystem.component.BalanceBadge
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StockBadge
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.common.TextNormalizer
import com.ventaclara.core.domain.customer.CustomerListItem
import com.ventaclara.core.domain.sales.SaleError
import com.ventaclara.core.domain.sales.SaleType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSaleScreen(onBack: () -> Unit, onSaved: (String) -> Unit, viewModel: NewSaleViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val f = state.form
    LaunchedEffect(f.savedId) { f.savedId?.let(onSaved) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_sale_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .widthIn(max = 840.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(stringResource(R.string.new_sale_customer))
            CustomerSelector(state.customer, viewModel::openCustomerPicker, onClear = { viewModel.selectCustomer(null) })

            SectionHeader(stringResource(R.string.new_sale_pieces))
            if (f.lines.isEmpty()) {
                Text(
                    stringResource(if (SaleError.NoLines in f.errors) R.string.error_sale_no_lines else R.string.new_sale_no_pieces),
                    color = if (SaleError.NoLines in f.errors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            f.lines.forEachIndexed { index, line ->
                LineEditor(
                    line = line,
                    errors = f.errors.filter { it.lineIndex() == index },
                    amountInvalid = index in f.invalidAmounts,
                    onQuantity = { viewModel.changeQuantity(line.key, it) },
                    onPrice = { viewModel.changePrice(line.key, it) },
                    onDiscount = { viewModel.changeDiscount(line.key, it) },
                    onRemove = { viewModel.removeLine(line.key) },
                )
            }
            OutlinedButton(onClick = viewModel::openPicker, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, null)
                Text(stringResource(R.string.new_sale_add_piece), Modifier.padding(start = 6.dp))
            }

            SectionHeader(stringResource(R.string.new_sale_payment))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(f.type == SaleType.CASH, { viewModel.setType(SaleType.CASH) }, SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.sale_type_cash))
                }
                SegmentedButton(f.type == SaleType.CREDIT, { viewModel.setType(SaleType.CREDIT) }, SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.sale_type_credit))
                }
            }
            if (f.type == SaleType.CREDIT && f.customerId == null) {
                Text(
                    stringResource(R.string.new_sale_credit_needs_customer),
                    color = if (SaleError.CustomerRequiredForCredit in f.errors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            MethodChips(f.method, viewModel::setMethod)
            if (f.type == SaleType.CREDIT) {
                FormField(
                    f.initialText, viewModel::setInitial, stringResource(R.string.new_sale_initial_payment),
                    prefix = "$", keyboardType = KeyboardType.Decimal,
                    supporting = stringResource(R.string.new_sale_initial_help),
                    error = when {
                        f.initialInvalid -> stringResource(R.string.error_amount)
                        SaleError.PaymentExceedsTotal in f.errors -> stringResource(R.string.error_sale_payment)
                        else -> null
                    },
                )
            }
            Summary(state)
            FormField(f.notes, viewModel::setNotes, stringResource(R.string.new_sale_notes), singleLine = false)
            Button(onClick = viewModel::submit, enabled = !f.saving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.new_sale_confirm))
            }
        }
    }

    if (state.customerPickerOpen) CustomerPickerSheet(state.customers, viewModel::selectCustomer, viewModel::closeCustomerPicker)
    if (state.picker.open) ProductPickerSheet(state.picker, viewModel)
}

private fun SaleError.lineIndex(): Int? = when (this) {
    is SaleError.InvalidQuantity -> line
    is SaleError.NegativePrice -> line
    is SaleError.DiscountTooLarge -> line
    is SaleError.InsufficientStock -> line
    else -> null
}

@Composable
private fun CustomerSelector(customer: CustomerListItem?, onChoose: () -> Unit, onClear: () -> Unit) {
    Card(
        onClick = onChoose,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (customer != null) {
                Initial(customer.customer.name)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(customer.customer.name, style = MaterialTheme.typography.titleMedium)
                    BalanceBadge(customer.balance)
                }
                IconButton(onClick = onClear) { Icon(Icons.Outlined.Close, stringResource(R.string.new_sale_no_customer)) }
            } else {
                Icon(Icons.Outlined.PersonSearch, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.new_sale_choose_customer), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.new_sale_no_customer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LineEditor(
    line: LineForm,
    errors: List<SaleError>,
    amountInvalid: Boolean,
    onQuantity: (Int) -> Unit,
    onPrice: (String) -> Unit,
    onDiscount: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductPhoto(line.photoPath, null, Modifier.size(56.dp))
                Column(Modifier.weight(1f)) {
                    Text(line.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(line.code, line.variantLabel, stringResource(R.string.new_sale_available, line.available)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, stringResource(R.string.new_sale_remove)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalIconButton(onClick = { onQuantity(-1) }, enabled = line.quantity > 1) { Icon(Icons.Outlined.Remove, stringResource(R.string.action_decrease)) }
                Text("${line.quantity}", style = MaterialTheme.typography.titleLarge)
                FilledTonalIconButton(onClick = { onQuantity(1) }, enabled = line.quantity < line.available) { Icon(Icons.Outlined.Add, stringResource(R.string.action_increase)) }
            }
            FormField(line.priceText, onPrice, stringResource(R.string.new_sale_price), prefix = "$", keyboardType = KeyboardType.Decimal,
                error = if (amountInvalid && line.price == null) stringResource(R.string.error_amount) else null)
            FormField(line.discountText, onDiscount, stringResource(R.string.new_sale_discount), prefix = "$", keyboardType = KeyboardType.Decimal,
                error = when {
                    amountInvalid && line.discount == null -> stringResource(R.string.error_amount)
                    errors.any { it is SaleError.DiscountTooLarge } -> stringResource(R.string.error_sale_discount)
                    else -> null
                })
            errors.forEach { e ->
                val text = when (e) {
                    is SaleError.InsufficientStock -> pluralStringResource(R.plurals.error_sale_stock, e.available, e.available)
                    is SaleError.InvalidQuantity -> stringResource(R.string.error_sale_quantity)
                    is SaleError.NegativePrice -> stringResource(R.string.error_sale_price)
                    else -> null
                }
                text?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun Summary(state: NewSaleUiState) {
    val colors = Tone.GOLD.colors()
    Card(colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text(stringResource(R.string.new_sale_total), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(state.total.display(), style = MaterialTheme.typography.headlineSmall)
            }
            Row {
                Text(stringResource(R.string.new_sale_profit), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(state.profit.display(), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.owesAfter.isPositive) {
                Text(stringResource(R.string.new_sale_owes_after, state.owesAfter.display()), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickerSheet(customers: List<CustomerListItem>, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val key = TextNormalizer.normalize(query)
    val filtered = customers.filter { key.isEmpty() || TextNormalizer.normalize(it.customer.name).contains(key) || it.customer.number?.startsWith(query) == true }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.new_sale_choose_customer), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text(stringResource(R.string.customers_search_hint)) },
                shape = MaterialTheme.shapes.extraLarge,
            )
            TextButton(onClick = { onSelect(null) }) { Text(stringResource(R.string.new_sale_no_customer)) }
            LazyColumn(Modifier.fillMaxWidth()) {
                items(filtered, key = { it.customer.id }) { c ->
                    ListItem(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(c.customer.id) },
                        supportingContent = { BalanceBadge(c.balance) },
                        leadingContent = { Initial(c.customer.name) },
                    ) { Text(c.customer.name) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPickerSheet(picker: PickerState, viewModel: NewSaleViewModel) {
    ModalBottomSheet(onDismissRequest = viewModel::closePicker) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val choosing = picker.choosingVariant
            if (choosing != null) {
                Text(stringResource(R.string.picker_variant), style = MaterialTheme.typography.titleLarge)
                Text(choosing.name, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                    choosing.variants.forEach { v ->
                        FilterChip(selected = false, onClick = { viewModel.pickVariant(v) }, label = { Text("${v.label} (${v.stock})") })
                    }
                }
                return@Column
            }
            Text(stringResource(R.string.picker_title), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                picker.query, viewModel::onPickerQuery, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text(stringResource(R.string.picker_search)) },
                shape = MaterialTheme.shapes.extraLarge,
            )
            if (picker.results.isEmpty()) {
                Text(stringResource(R.string.picker_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
            }
            LazyColumn(Modifier.fillMaxWidth()) {
                items(picker.results, key = { it.id }) { p ->
                    ListItem(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.pickProduct(p.id) },
                        supportingContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StockBadge(p.status, p.totalStock)
                                Text(p.salePrice.display(), color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        leadingContent = { ProductPhoto(p.photoPath, null, Modifier.size(48.dp)) },
                    ) { Text(p.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}
