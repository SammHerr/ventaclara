package com.ventaclara.core.domain.sales

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Test

class SaleDraftTest {

    private fun line(qty: Int = 1, price: Long = 600, discount: Long = 0, cost: Long? = 390, available: Int = 5, variant: String = "v1") =
        SaleLineDraft("p1", variant, "Collar", "1026032L", "Única", qty, Money.ofPesos(price), Money.ofPesos(price),
            Money.ofPesos(discount), cost?.let { Money.ofPesos(it) }, available)

    @Test
    fun `total y ganancia consideran cantidad y descuento`() {
        val draft = SaleDraft(null, SaleType.CASH, listOf(line(qty = 2, discount = 100)), soldAt = 0)
        assertThat(draft.total).isEqualTo(Money.ofPesos(1_100))
        assertThat(draft.profit).isEqualTo(Money.ofPesos(1_100 - 780))
        assertThat(draft.paymentNow).isEqualTo(draft.total)
        assertThat(draft.validate()).isEmpty()
    }

    @Test
    fun `credito requiere clienta y el pago inicial no puede pasar del total`() {
        val draft = SaleDraft(null, SaleType.CREDIT, listOf(line()), initialPayment = Money.ofPesos(700), soldAt = 0)
        assertThat(draft.validate()).containsExactly(SaleError.CustomerRequiredForCredit, SaleError.PaymentExceedsTotal)
    }

    @Test
    fun `valida existencias, cantidades y descuentos`() {
        val errors = SaleDraft(
            "c1", SaleType.CREDIT,
            listOf(line(qty = 6), line(qty = 0, variant = "v2"), line(discount = 700, variant = "v3")),
            soldAt = 0,
        ).validate()
        assertThat(errors).containsAtLeast(
            SaleError.InsufficientStock(0, 5), SaleError.InvalidQuantity(1), SaleError.DiscountTooLarge(2),
        )
    }

    @Test
    fun `la misma pieza en dos lineas se valida contra la existencia total`() {
        val errors = SaleDraft("c1", SaleType.CREDIT, listOf(line(qty = 3), line(qty = 3)), soldAt = 0).validate()
        assertThat(errors).contains(SaleError.InsufficientStock(1, 5))
    }

    @Test
    fun `sin piezas no hay venta`() {
        assertThat(SaleDraft("c1", SaleType.CASH, emptyList(), soldAt = 0).validate()).contains(SaleError.NoLines)
    }

    @Test
    fun `estado de saldo`() {
        val total = Money.ofPesos(1_000)
        assertThat(BalanceStatus.of(total, Money.ZERO)).isEqualTo(BalanceStatus.PENDING)
        assertThat(BalanceStatus.of(total, Money.ofPesos(200))).isEqualTo(BalanceStatus.PARTIAL)
        assertThat(BalanceStatus.of(total, total)).isEqualTo(BalanceStatus.PAID)
        assertThat(BalanceStatus.of(total, total, cancelled = true)).isEqualTo(BalanceStatus.CANCELLED)
    }
}
