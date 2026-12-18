package com.ventaclara.core.domain.sales

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.sum
import org.junit.jupiter.api.Test
import kotlin.random.Random

class PaymentAllocatorTest {

    private fun line(id: String, pesos: Long, sale: String = "s1", soldAt: Long = 0, position: Int = 0) =
        OpenLine(id, sale, soldAt, saleFolio = soldAt, position = position, balance = Money.ofPesos(pesos))

    @Test
    fun `ejemplo del README - abono a una pieza deja el saldo correcto`() {
        val shares = PaymentAllocator.allocate(
            Money.ofPesos(200), listOf(line("collar", 600)), AllocationStrategy.PROPORTIONAL,
        )
        assertThat(shares).containsExactly(AllocationShare("collar", "s1", Money.ofPesos(200)))
    }

    @Test
    fun `proporcional reparte 300 entre dos piezas de 400 en 150 y 150`() {
        val shares = PaymentAllocator.allocate(
            Money.ofPesos(300),
            listOf(line("collar", 400, position = 0), line("aretes", 400, position = 1)),
            AllocationStrategy.PROPORTIONAL,
        )
        assertThat(shares.map { it.amount }).containsExactly(Money.ofPesos(150), Money.ofPesos(150))
    }

    @Test
    fun `menor saldo primero liquida la pieza mas chica`() {
        val shares = PaymentAllocator.allocate(
            Money.ofPesos(300),
            listOf(line("collar", 500, position = 0), line("aretes", 200, position = 1)),
            AllocationStrategy.SMALLEST_FIRST,
        )
        assertThat(shares).containsExactly(
            AllocationShare("aretes", "s1", Money.ofPesos(200)),
            AllocationShare("collar", "s1", Money.ofPesos(100)),
        )
    }

    @Test
    fun `en orden respeta el orden de captura`() {
        val shares = PaymentAllocator.allocate(
            Money.ofPesos(300),
            listOf(line("collar", 500, position = 0), line("aretes", 200, position = 1)),
            AllocationStrategy.IN_ORDER,
        )
        assertThat(shares).containsExactly(AllocationShare("collar", "s1", Money.ofPesos(300)))
    }

    @Test
    fun `abono a la deuda total liquida primero la venta mas antigua`() {
        val shares = PaymentAllocator.allocate(
            Money.ofPesos(500),
            listOf(
                line("nueva", 400, sale = "s2", soldAt = 20),
                line("vieja", 300, sale = "s1", soldAt = 10),
            ),
            AllocationStrategy.PROPORTIONAL,
        )
        assertThat(shares).containsExactly(
            AllocationShare("vieja", "s1", Money.ofPesos(300), saleFolio = 10),
            AllocationShare("nueva", "s2", Money.ofPesos(200), saleFolio = 20),
        ).inOrder()
    }

    @Test
    fun `no permite abonar mas que la deuda ni cero`() {
        val lines = listOf(line("a", 100))
        assertThat(PaymentAllocator.validate(Money.ofPesos(101), lines))
            .containsExactly(PaymentError.ExceedsBalance(Money.ofPesos(100)))
        assertThat(PaymentAllocator.validate(Money.ZERO, lines)).containsExactly(PaymentError.ZeroAmount)
        assertThat(PaymentAllocator.validate(Money.ofPesos(1), listOf(line("a", 0))))
            .containsExactly(PaymentError.NothingToPay)
    }

    @Test
    fun `propiedad - la suma es exacta y ninguna pieza recibe mas que su saldo`() {
        val random = Random(42)
        repeat(3_000) {
            val lines = List(random.nextInt(1, 7)) { i ->
                OpenLine("l$i", "s${i % 3}", soldAt = (i % 3).toLong(), saleFolio = (i % 3).toLong(), position = i,
                    balance = Money(random.nextLong(0, 200_000)))
            }
            val due = lines.map { it.balance }.sum()
            if (due.isZero) return@repeat
            val amount = Money(random.nextLong(1, due.centavos + 1))
            AllocationStrategy.entries.forEach { strategy ->
                val shares = PaymentAllocator.allocate(amount, lines, strategy)
                assertThat(shares.map { it.amount }.sum()).isEqualTo(amount)
                shares.forEach { s ->
                    assertThat(s.amount).isAtMost(lines.first { it.lineId == s.lineId }.balance)
                }
            }
        }
    }
}
