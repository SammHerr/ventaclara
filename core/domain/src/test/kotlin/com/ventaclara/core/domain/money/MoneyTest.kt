package com.ventaclara.core.domain.money

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.random.Random

class MoneyTest {

    @Test
    fun `aritmetica basica en centavos`() {
        val collar = Money.ofPesos(600)
        val aretes = Money.ofPesos(400)
        assertThat(collar + aretes).isEqualTo(Money.ofPesos(1000))
        assertThat(collar - Money.ofPesos(200)).isEqualTo(Money.ofPesos(400))
        assertThat(Money(84_950) * 3).isEqualTo(Money(254_850))
        assertThat(listOf(collar, aretes, Money(50)).sum()).isEqualTo(Money(100_050))
    }

    @Test
    fun `desbordamiento lanza error en lugar de dar un saldo incorrecto`() {
        assertThrows<ArithmeticException> { Money(Long.MAX_VALUE) + Money(1) }
    }

    @Test
    fun `porcentaje en puntos basicos redondea al centavo`() {
        assertThat(Money.ofPesos(1000).percent(2550)).isEqualTo(Money.ofPesos(255))
        // $0.05 × 50 % = 2.5 centavos → 3 (mitad hacia arriba)
        assertThat(Money(5).percent(5000)).isEqualTo(Money(3))
        assertThat(Money.ofPesos(849).percent(0)).isEqualTo(Money.ZERO)
    }

    @Test
    fun `reparto proporcional del ejemplo de abono general`() {
        // Collar $400 y aretes $400 pendientes; abono general de $300.
        val parts = Money.ofPesos(300).allocate(listOf(40_000, 40_000))
        assertThat(parts).containsExactly(Money.ofPesos(150), Money.ofPesos(150)).inOrder()
    }

    @Test
    fun `reparto con centavos sobrantes suma exactamente el total`() {
        val parts = Money(100).allocate(listOf(1, 1, 1))
        assertThat(parts).containsExactly(Money(34), Money(33), Money(33)).inOrder()
        assertThat(parts.sum()).isEqualTo(Money(100))
    }

    @Test
    fun `reparto con pesos en cero se hace en partes iguales`() {
        assertThat(Money(10).allocate(listOf(0, 0))).containsExactly(Money(5), Money(5))
    }

    @Test
    fun `propiedad - el reparto nunca pierde ni inventa centavos`() {
        val random = Random(seed = 2026)
        repeat(5_000) {
            val amount = Money(random.nextLong(0, 10_000_000))
            val weights = List(random.nextInt(1, 12)) { random.nextLong(0, 5_000_000) }
            val parts = amount.allocate(weights)
            assertThat(parts.sum()).isEqualTo(amount)
            assertThat(parts.all { it.centavos >= 0 }).isTrue()
        }
    }

    @Test
    fun `formato mexicano`() {
        assertThat(MoneyFormat.format(Money.ofPesos(3999))).isEqualTo("$3,999.00")
        assertThat(MoneyFormat.format(Money(123_456_789))).isEqualTo("$1,234,567.89")
        assertThat(MoneyFormat.format(Money(-2000))).isEqualTo("-$20.00")
        assertThat(MoneyFormat.format(Money.ofPesos(849), showCents = false)).isEqualTo("$849")
        assertThat(MoneyFormat.format(Money(5), showCents = false)).isEqualTo("$0.05")
    }

    @Test
    fun `lectura de lo que escribe la vendedora`() {
        assertThat(MoneyFormat.parse("849")).isEqualTo(Money.ofPesos(849))
        assertThat(MoneyFormat.parse("$1,299")).isEqualTo(Money.ofPesos(1299))
        assertThat(MoneyFormat.parse("12.5")).isEqualTo(Money(1250))
        assertThat(MoneyFormat.parse("12,50")).isEqualTo(Money(1250))
        assertThat(MoneyFormat.parse(" 200 ")).isEqualTo(Money.ofPesos(200))
        assertThat(MoneyFormat.parse("12.345")).isNull()
        assertThat(MoneyFormat.parse("abc")).isNull()
        assertThat(MoneyFormat.parse("")).isNull()
    }
}
