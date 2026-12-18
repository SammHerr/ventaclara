package com.ventaclara.core.domain.pricing

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PricingTest {

    private val tiers = listOf(
        DiscountTier("t25", "nice", "Empresario", BasisPoints.ofPercent(25), null, 0),
        DiscountTier("t35", "nice", "Bronce", BasisPoints.ofPercent(35), null, 2),
    )

    @Test
    fun `costo con descuento de nivel Bronce`() {
        // Collar 1026031 a $849 con 35 % → $551.85
        assertThat(Pricing.costFromPublicPrice(Money.ofPesos(849), BasisPoints.ofPercent(35))).isEqualTo(Money(55_185))
        assertThat(Pricing.costFromPublicPrice(Money.ofPesos(849), BasisPoints.ofPercent(0))).isEqualTo(Money.ofPesos(849))
    }

    @Test
    fun `prioridad del descuento - producto, personalizado, nivel`() {
        val byTier = SellerBrandSettings("nice", tierId = "t35", customDiscount = null)
        assertThat(Pricing.effectiveDiscount(null, byTier, tiers)).isEqualTo(BasisPoints.ofPercent(35))
        val custom = byTier.copy(customDiscount = BasisPoints.ofPercent(30))
        assertThat(Pricing.effectiveDiscount(null, custom, tiers)).isEqualTo(BasisPoints.ofPercent(30))
        assertThat(Pricing.effectiveDiscount(BasisPoints.ofPercent(20), custom, tiers)).isEqualTo(BasisPoints.ofPercent(20))
    }

    @Test
    fun `sin configuracion no se inventa descuento`() {
        assertThat(Pricing.effectiveDiscount(null, null, tiers)).isNull()
        assertThat(Pricing.effectiveDiscount(null, SellerBrandSettings("nice", null, null), tiers)).isNull()
    }

    @Test
    fun `ganancia por pieza`() {
        assertThat(Pricing.unitProfit(Money.ofPesos(849), Money(55_185))).isEqualTo(Money(29_715))
        assertThat(Pricing.unitProfit(Money.ofPesos(849), null)).isNull()
    }

    @Test
    fun `costo promedio ponderado`() {
        // 2 piezas a $100 + 2 a $200 = $150
        assertThat(Pricing.weightedAverageCost(2, Money.ofPesos(100), 2, Money.ofPesos(200))).isEqualTo(Money.ofPesos(150))
        assertThat(Pricing.weightedAverageCost(0, Money.ofPesos(100), 3, Money.ofPesos(200))).isEqualTo(Money.ofPesos(200))
        assertThat(Pricing.weightedAverageCost(5, null, 1, Money.ofPesos(80))).isEqualTo(Money.ofPesos(80))
        assertThat(Pricing.weightedAverageCost(5, Money.ofPesos(80), 1, null)).isEqualTo(Money.ofPesos(80))
        // 1 a $1.00 + 2 a $1.01 = $3.03 / 3 = $1.01
        assertThat(Pricing.weightedAverageCost(1, Money(100), 2, Money(101))).isEqualTo(Money(101))
    }

    @Test
    fun `puntos basicos - lectura y formato`() {
        assertThat(BasisPoints.parse("35")).isEqualTo(BasisPoints(3500))
        assertThat(BasisPoints.parse("12.5 %")).isEqualTo(BasisPoints(1250))
        assertThat(BasisPoints.parse("12,75")).isEqualTo(BasisPoints(1275))
        assertThat(BasisPoints.parse("101")).isNull()
        assertThat(BasisPoints.parse("abc")).isNull()
        assertThat(BasisPoints(3500).format()).isEqualTo("35 %")
        assertThat(BasisPoints(1250).format()).isEqualTo("12.5 %")
        assertThrows<IllegalArgumentException> { BasisPoints(-1) }
    }
}
