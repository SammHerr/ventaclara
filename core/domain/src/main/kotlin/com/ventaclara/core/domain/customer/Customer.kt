package com.ventaclara.core.domain.customer

import com.ventaclara.core.domain.money.Money

data class Customer(
    val id: String,
    /** Número de clienta de la libreta, si la vendedora lo usa. */
    val number: String?,
    val name: String,
    val phone: String?,
    val notes: String?,
    val createdAt: Long,
)

/** Clienta con su saldo para las listas. */
data class CustomerListItem(
    val customer: Customer,
    /** Lo que debe hoy (suma de saldos de ventas no canceladas). */
    val balance: Money,
    val openSales: Int,
    /** Fecha de la venta pendiente más antigua, para ordenar por antigüedad. */
    val oldestOpenSaleAt: Long?,
)

enum class CustomerFilter { ALL, WITH_DEBT }

/** Resumen de cuentas por cobrar para el tablero. */
data class ReceivablesSummary(val total: Money, val customersWithDebt: Int) {
    companion object {
        val EMPTY = ReceivablesSummary(Money.ZERO, 0)
    }
}

/** Formulario de clienta. */
data class CustomerDraft(
    val id: String? = null,
    val name: String = "",
    val number: String = "",
    val phone: String = "",
    val notes: String = "",
    /** Solo al dar de alta: deuda que ya traía en la libreta. */
    val previousBalance: Money = Money.ZERO,
) {
    fun validate(): List<CustomerError> = buildList {
        if (name.isBlank()) add(CustomerError.NameRequired)
        if (name.trim().length > MAX_NAME) add(CustomerError.NameTooLong)
        val digits = phone.filter(Char::isDigit)
        if (phone.isNotBlank() && (digits.length !in 7..15 || !phone.matches(PHONE_CHARS))) add(CustomerError.InvalidPhone)
        if (previousBalance.isNegative) add(CustomerError.NegativeBalance)
    }

    companion object {
        const val MAX_NAME = 80
        private val PHONE_CHARS = Regex("^[0-9+()\\-\\s]+$")
    }
}

sealed interface CustomerError {
    data object NameRequired : CustomerError
    data object NameTooLong : CustomerError
    data object InvalidPhone : CustomerError
    data object NegativeBalance : CustomerError
    data object DuplicateNumber : CustomerError
}
