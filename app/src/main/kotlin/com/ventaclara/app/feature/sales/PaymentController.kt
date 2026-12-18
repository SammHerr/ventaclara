package com.ventaclara.app.feature.sales

import androidx.annotation.StringRes
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat
import com.ventaclara.core.domain.sales.AllocationShare
import com.ventaclara.core.domain.sales.PaymentError
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.PaymentRequest
import com.ventaclara.core.domain.sales.PaymentTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class PaymentSheetState(
    /** Se genera al abrir la hoja: si la vendedora toca dos veces "Registrar", solo se guarda un abono. */
    val requestId: String,
    val target: PaymentTarget,
    @StringRes val title: Int,
    val due: Money,
    val amountText: String = "",
    val method: PaymentMethod = PaymentMethod.CASH,
    val note: String = "",
    val preview: List<AllocationShare> = emptyList(),
    val error: PaymentError? = null,
    val amountInvalid: Boolean = false,
    val saving: Boolean = false,
)

/**
 * Lógica de la hoja de abono, compartida por la cuenta de la clienta y el detalle de venta.
 * Calcula la vista previa del reparto mientras se escribe y guarda el abono una sola vez.
 */
class PaymentController(
    private val scope: CoroutineScope,
    private val sales: SalesRepository,
    private val preferences: UserPreferencesRepository,
) {
    private val _state = MutableStateFlow<PaymentSheetState?>(null)
    val state: StateFlow<PaymentSheetState?> = _state.asStateFlow()
    private var previewJob: Job? = null

    fun open(target: PaymentTarget, @StringRes title: Int, due: Money) {
        _state.value = PaymentSheetState(UUID.randomUUID().toString(), target, title, due)
    }

    fun dismiss() {
        previewJob?.cancel()
        _state.value = null
    }

    fun onAmountChange(text: String) {
        _state.update { it?.copy(amountText = text, amountInvalid = false, error = null) }
        schedulePreview()
    }

    fun payAll() {
        val due = _state.value?.due ?: return
        onAmountChange(MoneyFormat.format(due).removePrefix("$").replace(",", ""))
    }

    fun onMethodChange(method: PaymentMethod) = _state.update { it?.copy(method = method) }
    fun onNoteChange(note: String) = _state.update { it?.copy(note = note) }

    private fun schedulePreview() {
        previewJob?.cancel()
        previewJob = scope.launch {
            delay(PREVIEW_DELAY_MS)
            val current = _state.value ?: return@launch
            val amount = MoneyFormat.parse(current.amountText)
            if (amount == null || !amount.isPositive) {
                _state.update { it?.copy(preview = emptyList()) }
                return@launch
            }
            when (val r = sales.previewPayment(current.target, amount, preferences.allocationStrategy.first())) {
                is Outcome.Success -> _state.update { it?.copy(preview = r.value, error = null) }
                is Outcome.Failure -> _state.update { it?.copy(preview = emptyList(), error = r.errors.first()) }
            }
        }
    }

    fun submit() {
        val current = _state.value ?: return
        if (current.saving) return
        val amount = MoneyFormat.parse(current.amountText)
        if (amount == null) {
            _state.update { it?.copy(amountInvalid = true) }
            return
        }
        _state.update { it?.copy(saving = true) }
        scope.launch {
            val request = PaymentRequest(
                id = current.requestId, target = current.target, amount = amount, method = current.method,
                paidAt = System.currentTimeMillis(), note = current.note,
            )
            when (val r = sales.recordPayment(request, preferences.allocationStrategy.first())) {
                is Outcome.Success -> dismiss()
                is Outcome.Failure -> _state.update { it?.copy(saving = false, error = r.errors.first()) }
            }
        }
    }

    private companion object { const val PREVIEW_DELAY_MS = 200L }
}
