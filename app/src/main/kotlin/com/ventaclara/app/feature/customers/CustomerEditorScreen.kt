package com.ventaclara.app.feature.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.FormField
import com.ventaclara.app.navigation.CustomerEditorRoute
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.customer.CustomerError
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CustomerForm(
    val name: String = "",
    val number: String = "",
    val phone: String = "",
    val notes: String = "",
    val previousBalance: String = "",
    val errors: List<CustomerError> = emptyList(),
    val balanceInvalid: Boolean = false,
    val savedId: String? = null,
    val saving: Boolean = false,
)

@HiltViewModel
class CustomerEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val customers: CustomerRepository,
) : ViewModel() {
    private val editingId = savedStateHandle.toRoute<CustomerEditorRoute>().customerId
    val isNew get() = editingId == null
    private val _form = MutableStateFlow(CustomerForm())
    val form: StateFlow<CustomerForm> = _form.asStateFlow()

    init {
        if (editingId != null) viewModelScope.launch {
            customers.observeCustomer(editingId).first()?.let { c ->
                _form.update { it.copy(name = c.name, number = c.number.orEmpty(), phone = c.phone.orEmpty(), notes = c.notes.orEmpty()) }
            }
        }
    }

    fun update(transform: (CustomerForm) -> CustomerForm) = _form.update { transform(it).copy(errors = emptyList(), balanceInvalid = false) }

    fun save() {
        val f = _form.value
        if (f.saving) return
        val balance = if (f.previousBalance.isBlank()) Money.ZERO else MoneyFormat.parse(f.previousBalance)
        if (balance == null) {
            _form.update { it.copy(balanceInvalid = true) }
            return
        }
        _form.update { it.copy(saving = true) }
        viewModelScope.launch {
            val draft = CustomerDraft(editingId, f.name, f.number, f.phone, f.notes, if (isNew) balance else Money.ZERO)
            when (val r = customers.save(draft)) {
                is Outcome.Success -> _form.update { it.copy(savedId = r.value, saving = false) }
                is Outcome.Failure -> _form.update { it.copy(errors = r.errors, saving = false) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerEditorScreen(onBack: () -> Unit, onSaved: (String) -> Unit, viewModel: CustomerEditorViewModel = hiltViewModel()) {
    val f by viewModel.form.collectAsStateWithLifecycle()
    LaunchedEffect(f.savedId) { f.savedId?.let(onSaved) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isNew) R.string.customer_new_title else R.string.customer_edit_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormField(
                f.name, { v -> viewModel.update { it.copy(name = v) } }, stringResource(R.string.customer_field_name),
                capitalization = KeyboardCapitalization.Words,
                error = when {
                    CustomerError.NameRequired in f.errors -> stringResource(R.string.error_customer_name)
                    CustomerError.NameTooLong in f.errors -> stringResource(R.string.error_customer_name_long)
                    else -> null
                },
            )
            FormField(
                f.phone, { v -> viewModel.update { it.copy(phone = v) } }, stringResource(R.string.customer_field_phone),
                keyboardType = KeyboardType.Phone,
                error = if (CustomerError.InvalidPhone in f.errors) stringResource(R.string.error_customer_phone) else null,
            )
            FormField(
                f.number, { v -> viewModel.update { it.copy(number = v) } }, stringResource(R.string.customer_field_number),
                supporting = stringResource(R.string.customer_field_number_help),
                error = if (CustomerError.DuplicateNumber in f.errors) stringResource(R.string.error_customer_number) else null,
            )
            if (viewModel.isNew) {
                FormField(
                    f.previousBalance, { v -> viewModel.update { it.copy(previousBalance = v) } },
                    stringResource(R.string.customer_field_previous), prefix = "$", keyboardType = KeyboardType.Decimal,
                    supporting = stringResource(R.string.customer_field_previous_help),
                    error = if (f.balanceInvalid) stringResource(R.string.error_amount) else null,
                )
            }
            FormField(f.notes, { v -> viewModel.update { it.copy(notes = v) } }, stringResource(R.string.customer_field_notes), singleLine = false, minLines = 2)
            Button(onClick = viewModel::save, enabled = !f.saving, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}
