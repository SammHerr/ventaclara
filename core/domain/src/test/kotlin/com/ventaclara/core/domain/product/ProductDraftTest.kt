package com.ventaclara.core.domain.product

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.domain.money.Money
import org.junit.jupiter.api.Test

class ProductDraftTest {

    private val valid = ProductDraft(name = "Collar cadena", catalogCode = "1026031", publicPrice = Money.ofPesos(849))

    @Test
    fun `producto valido no tiene errores`() {
        assertThat(valid.validate()).isEmpty()
        assertThat(valid.copy(catalogCode = "").validate()).isEmpty()
    }

    @Test
    fun `el nombre es obligatorio`() {
        assertThat(valid.copy(name = "  ").validate()).contains(ProductError.NameRequired)
    }

    @Test
    fun `codigo con espacios o simbolos no es valido`() {
        assertThat(valid.copy(catalogCode = "10 26").validate()).contains(ProductError.InvalidCode)
        assertThat(valid.copy(catalogCode = "*1026045").validate()).contains(ProductError.InvalidCode)
        assertThat(valid.copy(catalogCode = "1026032L").validate()).isEmpty()
    }

    @Test
    fun `variantes duplicadas o existencias negativas`() {
        val dup = valid.copy(variants = listOf(VariantDraft(label = "7"), VariantDraft(label = " 7 ")))
        assertThat(dup.validate()).contains(ProductError.DuplicateVariant)
        val neg = valid.copy(variants = listOf(VariantDraft(initialStock = -1)))
        assertThat(neg.validate()).contains(ProductError.NegativeStock(0))
        assertThat(valid.copy(variants = emptyList()).validate()).contains(ProductError.VariantRequired)
    }

    @Test
    fun `estado de existencias`() {
        fun v(stock: Int, min: Int) = Variant("v", "p", "Única", stock, min, null)
        assertThat(v(0, 0).status).isEqualTo(StockStatus.OUT)
        assertThat(v(2, 2).status).isEqualTo(StockStatus.LOW)
        assertThat(v(3, 2).status).isEqualTo(StockStatus.AVAILABLE)
        assertThat(v(1, 0).status).isEqualTo(StockStatus.AVAILABLE)
    }

    @Test
    fun `precio de venta usa el personalizado si existe`() {
        val p = Product("p", null, null, "X", null, null, Money.ofPesos(849), null, null, null, null, emptyList())
        assertThat(p.salePrice).isEqualTo(Money.ofPesos(849))
        assertThat(p.copy(customSalePrice = Money.ofPesos(800)).salePrice).isEqualTo(Money.ofPesos(800))
    }
}
