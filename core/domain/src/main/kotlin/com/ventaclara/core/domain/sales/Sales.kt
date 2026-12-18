package com.ventaclara.core.domain.sales

import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.sum

enum class SaleType {
    /** Pagada en el momento. */
    CASH,
    /** A crédito: la clienta paga con abonos. */
    CREDIT,
    /** Deuda que la clienta ya traía en la libreta. No mueve inventario ni cuenta como venta del periodo. */
    PREVIOUS_BALANCE,
}

enum class PaymentMethod { CASH, TRANSFER, CARD, OTHER }

/** Estado de pago de una línea o de una venta. */
enum class BalanceStatus {
    PENDING, PARTIAL, PAID, CANCELLED;

    companion object {
        fun of(total: Money, paid: Money, cancelled: Boolean = false): BalanceStatus = when {
            cancelled -> CANCELLED
            paid >= total -> PAID
            paid.isZero -> PENDING
            else -> PARTIAL
        }
    }
}

/**
 * Línea de venta con **copia histórica** del producto: si después cambia el
 * precio o el nombre, la venta sigue diciendo lo que se vendió y a cuánto.
 */
data class SaleLine(
    val id: String,
    val saleId: String,
    val productId: String?,
    val variantId: String?,
    val name: String,
    val code: String?,
    val variantLabel: String?,
    val quantity: Int,
    val unitListPrice: Money?,
    val unitPrice: Money,
    val discount: Money,
    val unitCost: Money?,
    /** (precio × cantidad) − descuento. */
    val total: Money,
    /** Σ asignaciones vigentes de abonos a esta línea. */
    val paid: Money,
    val returnedAt: Long?,
) {
    val isActive: Boolean get() = returnedAt == null
    val balance: Money get() = if (isActive) total - paid else Money.ZERO
    val status: BalanceStatus get() = BalanceStatus.of(total, paid, cancelled = !isActive)
    /** Ganancia de la línea; `null` si no se conoce el costo. */
    val profit: Money? get() = unitCost?.let { total - it * quantity }
}

data class Sale(
    val id: String,
    val folio: Long,
    val customerId: String?,
    val customerName: String?,
    val type: SaleType,
    val soldAt: Long,
    val notes: String?,
    val cancelledAt: Long?,
    val lines: List<SaleLine>,
) {
    private val activeLines get() = lines.filter { it.isActive }
    val isCancelled: Boolean get() = cancelledAt != null
    val total: Money get() = activeLines.map { it.total }.sum()
    val paid: Money get() = activeLines.map { it.paid }.sum()
    val balance: Money get() = total - paid
    val status: BalanceStatus get() = BalanceStatus.of(total, paid, cancelled = isCancelled)
    /** Ganancia de las líneas con costo conocido. */
    val profit: Money get() = activeLines.mapNotNull { it.profit }.sum()
    val linesWithoutCost: Int get() = activeLines.count { it.unitCost == null && type != SaleType.PREVIOUS_BALANCE }
}

/** Venta resumida para listas. */
data class SaleSummary(
    val id: String,
    val folio: Long,
    val customerId: String?,
    val customerName: String?,
    val type: SaleType,
    val soldAt: Long,
    val total: Money,
    val paid: Money,
    val pieces: Int,
    val firstItemName: String?,
    val cancelled: Boolean,
) {
    val balance: Money get() = if (cancelled) Money.ZERO else total - paid
    val status: BalanceStatus get() = BalanceStatus.of(total, paid, cancelled)
}

/** Línea capturada en la pantalla de nueva venta. */
data class SaleLineDraft(
    val productId: String?,
    val variantId: String?,
    val name: String,
    val code: String?,
    val variantLabel: String?,
    val quantity: Int,
    val unitListPrice: Money?,
    val unitPrice: Money,
    val discount: Money = Money.ZERO,
    val unitCost: Money?,
    /** Existencias disponibles al momento de capturar (para validar). */
    val available: Int,
) {
    val gross: Money get() = unitPrice * quantity
    val total: Money get() = gross - discount
}

data class SaleDraft(
    val customerId: String?,
    val type: SaleType,
    val lines: List<SaleLineDraft>,
    /** Contado: se ignora (se paga el total). Crédito: pago inicial opcional. */
    val initialPayment: Money = Money.ZERO,
    val method: PaymentMethod = PaymentMethod.CASH,
    val soldAt: Long,
    val notes: String = "",
) {
    val total: Money get() = lines.map { it.total }.sum()
    val profit: Money get() = lines.mapNotNull { l -> l.unitCost?.let { l.total - it * l.quantity } }.sum()
    val paymentNow: Money get() = if (type == SaleType.CASH) total else initialPayment

    fun validate(): List<SaleError> = buildList {
        require(type != SaleType.PREVIOUS_BALANCE) { "El saldo anterior se registra desde la clienta" }
        if (lines.isEmpty()) add(SaleError.NoLines)
        if (type == SaleType.CREDIT && customerId == null) add(SaleError.CustomerRequiredForCredit)
        lines.forEachIndexed { i, l ->
            if (l.quantity <= 0) add(SaleError.InvalidQuantity(i))
            if (l.unitPrice.isNegative) add(SaleError.NegativePrice(i))
            if (l.discount.isNegative || (l.quantity > 0 && l.discount > l.gross)) add(SaleError.DiscountTooLarge(i))
            if (l.variantId != null && l.quantity > l.available) add(SaleError.InsufficientStock(i, l.available))
        }
        // La misma variante en dos líneas: se valida contra la existencia total.
        lines.indices.filter { lines[it].variantId != null }.groupBy { lines[it].variantId }.forEach { (_, idx) ->
            val available = lines[idx.first()].available
            if (idx.size > 1 && idx.sumOf { lines[it].quantity } > available) {
                add(SaleError.InsufficientStock(idx.last(), available))
            }
        }
        if (initialPayment.isNegative) add(SaleError.NegativePayment)
        if (type == SaleType.CREDIT && initialPayment > total) add(SaleError.PaymentExceedsTotal)
    }
}

sealed interface SaleError {
    data object NoLines : SaleError
    data object CustomerRequiredForCredit : SaleError
    data class InvalidQuantity(val line: Int) : SaleError
    data class NegativePrice(val line: Int) : SaleError
    data class DiscountTooLarge(val line: Int) : SaleError
    data class InsufficientStock(val line: Int, val available: Int) : SaleError
    data object NegativePayment : SaleError
    data object PaymentExceedsTotal : SaleError
}

/** Ventas, ganancia y cobranza de un periodo (normalmente el mes). */
data class PeriodSummary(
    /** Total vendido (contado + crédito), sin saldos anteriores ni devoluciones. */
    val sold: Money,
    /** Ganancia de lo vendido, solo de piezas con costo conocido. */
    val profit: Money,
    val linesWithoutCost: Int,
    /** Dinero efectivamente cobrado en el periodo (abonos vigentes). */
    val collected: Money,
    val saleCount: Int,
) {
    companion object {
        val EMPTY = PeriodSummary(Money.ZERO, Money.ZERO, 0, Money.ZERO, 0)
    }
}
