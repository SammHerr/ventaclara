package com.ventaclara.core.domain.sales

import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.sum

/** Pago recibido de una clienta. Nunca se borra: si fue un error, se anula con motivo. */
data class Payment(
    val id: String,
    val customerId: String?,
    val amount: Money,
    val method: PaymentMethod,
    val paidAt: Long,
    val note: String?,
    val voidedAt: Long?,
    val voidReason: String?,
    val allocations: List<PaymentAllocation>,
) {
    val isVoided: Boolean get() = voidedAt != null
    /** Lo que sigue aplicado a piezas (baja si una pieza se devolvió). */
    val applied: Money get() = allocations.filter { it.reversedAt == null }.map { it.amount }.sum()
    /** Monto devuelto a la clienta por devoluciones o cancelaciones. */
    val refunded: Money get() = if (isVoided) Money.ZERO else amount - applied
}

data class PaymentAllocation(
    val id: String,
    val paymentId: String,
    val saleId: String,
    val saleLineId: String,
    val lineName: String,
    val saleFolio: Long,
    val amount: Money,
    /** Se llena si la pieza se devolvió o la venta se canceló. */
    val reversedAt: Long?,
)

/** A qué se aplica un abono. */
sealed interface PaymentTarget {
    /** A una pieza específica de una venta. */
    data class Line(val lineId: String) : PaymentTarget
    /** A una venta, repartido entre sus piezas. */
    data class Sale(val saleId: String) : PaymentTarget
    /** A toda la deuda de la clienta: ventas más antiguas primero. */
    data class Customer(val customerId: String) : PaymentTarget
}

/** Cómo repartir un abono general entre las piezas de una venta (README §16.2). */
enum class AllocationStrategy {
    /** Proporcional al saldo de cada pieza (predeterminada). */
    PROPORTIONAL,
    /** Liquida primero las piezas con menor saldo. */
    SMALLEST_FIRST,
    /** En el orden en que se capturaron. */
    IN_ORDER,
}

data class PaymentRequest(
    /** Se genera al abrir la pantalla: un doble toque no crea dos pagos (idempotencia). */
    val id: String,
    val target: PaymentTarget,
    val amount: Money,
    val method: PaymentMethod,
    val paidAt: Long,
    val note: String = "",
)

sealed interface PaymentError {
    data object ZeroAmount : PaymentError
    data object NothingToPay : PaymentError
    data class ExceedsBalance(val maximum: Money) : PaymentError
}

/** Pieza con saldo pendiente, entrada del repartidor. */
data class OpenLine(
    val lineId: String,
    val saleId: String,
    val soldAt: Long,
    val saleFolio: Long,
    /** Orden de la pieza dentro de la venta. */
    val position: Int,
    val balance: Money,
    /** Nombre de la pieza, para mostrar la vista previa del reparto. */
    val label: String = "",
)

data class AllocationShare(
    val lineId: String,
    val saleId: String,
    val amount: Money,
    val label: String = "",
    val saleFolio: Long = 0,
)

/**
 * Reparte un abono entre piezas pendientes. Garantiza:
 * - la suma de las partes es exactamente el abono;
 * - ninguna pieza recibe más que su saldo;
 * - entre ventas, la más antigua se liquida primero.
 */
object PaymentAllocator {

    fun validate(amount: Money, lines: List<OpenLine>): List<PaymentError> {
        val due = lines.map { it.balance }.sum()
        return buildList {
            if (!amount.isPositive) add(PaymentError.ZeroAmount)
            if (due.isZero) add(PaymentError.NothingToPay)
            else if (amount > due) add(PaymentError.ExceedsBalance(due))
        }
    }

    fun allocate(amount: Money, lines: List<OpenLine>, strategy: AllocationStrategy): List<AllocationShare> {
        require(validate(amount, lines).isEmpty()) { "Abono inválido para las piezas dadas" }
        val open = lines.filter { it.balance.isPositive }
        val bySale = open.groupBy { it.saleId }.values
            .sortedWith(compareBy<List<OpenLine>>({ it.first().soldAt }, { it.first().saleFolio }))
        var remaining = amount
        val result = mutableListOf<AllocationShare>()
        for (saleLines in bySale) {
            if (remaining.isZero) break
            val saleDue = saleLines.map { it.balance }.sum()
            val forSale = minOf(remaining, saleDue)
            result += allocateWithinSale(forSale, saleLines.sortedBy { it.position }, strategy)
            remaining -= forSale
        }
        return result.filter { it.amount.isPositive }
    }

    private fun allocateWithinSale(amount: Money, lines: List<OpenLine>, strategy: AllocationStrategy): List<AllocationShare> =
        when (strategy) {
            AllocationStrategy.PROPORTIONAL -> proportional(amount, lines)
            AllocationStrategy.SMALLEST_FIRST -> sequential(amount, lines.sortedWith(compareBy({ it.balance }, { it.position })))
            AllocationStrategy.IN_ORDER -> sequential(amount, lines)
        }

    private fun sequential(amount: Money, lines: List<OpenLine>): List<AllocationShare> {
        var remaining = amount
        return lines.map { line ->
            val share = minOf(remaining, line.balance)
            remaining -= share
            AllocationShare(line.lineId, line.saleId, share, line.label, line.saleFolio)
        }
    }

    /**
     * Proporcional al saldo. Con el método del residuo mayor ninguna parte excede
     * su saldo cuando el abono es ≤ la suma de saldos, porque cada cuota es
     * ⌊abono × saldo / total⌋ + (0 o 1) ≤ saldo.
     */
    private fun proportional(amount: Money, lines: List<OpenLine>): List<AllocationShare> {
        val shares = amount.allocate(lines.map { it.balance.centavos })
        return lines.zip(shares) { line, share -> AllocationShare(line.lineId, line.saleId, share, line.label, line.saleFolio) }
    }
}
