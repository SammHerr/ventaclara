package com.ventaclara.core.domain.product

import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.pricing.BasisPoints

/**
 * Datos capturados en el formulario de producto, antes de guardarse.
 * [validate] concentra todas las reglas para que la pantalla solo muestre los errores.
 */
data class ProductDraft(
    val id: String? = null,
    val brandId: String? = null,
    val categoryId: String? = null,
    val name: String = "",
    val catalogCode: String = "",
    val description: String = "",
    val publicPrice: Money? = null,
    val discount: BasisPoints? = null,
    val customSalePrice: Money? = null,
    val photoPath: String? = null,
    val notes: String = "",
    val variants: List<VariantDraft> = listOf(VariantDraft()),
) {
    fun validate(): List<ProductError> = buildList {
        if (name.isBlank()) add(ProductError.NameRequired)
        if (name.length > MAX_NAME) add(ProductError.NameTooLong)
        if (catalogCode.isNotBlank() && !catalogCode.trim().matches(CODE_REGEX)) add(ProductError.InvalidCode)
        if (publicPrice?.isNegative == true) add(ProductError.NegativePrice)
        if (customSalePrice?.isNegative == true) add(ProductError.NegativePrice)
        if (variants.isEmpty()) add(ProductError.VariantRequired)
        val labels = variants.map { it.label.trim().lowercase().ifEmpty { DEFAULT_VARIANT.lowercase() } }
        if (labels.size != labels.toSet().size) add(ProductError.DuplicateVariant)
        variants.forEachIndexed { index, v ->
            if (id == null && v.initialStock < 0) add(ProductError.NegativeStock(index))
            if (v.minStock < 0) add(ProductError.NegativeStock(index))
            if (v.cost?.isNegative == true) add(ProductError.NegativePrice)
        }
    }

    companion object {
        const val DEFAULT_VARIANT = "Única"
        const val MAX_NAME = 120
        /** Letras, números y guiones; sin espacios. Cubre "1026032L" y códigos de otras marcas. */
        val CODE_REGEX = Regex("^[A-Za-z0-9-]{1,30}$")
    }
}

data class VariantDraft(
    val id: String? = null,
    val label: String = "",
    /** Solo para productos nuevos: se registra como movimiento de inventario inicial. */
    val initialStock: Int = 0,
    val minStock: Int = 0,
    val cost: Money? = null,
)

sealed interface ProductError {
    data object NameRequired : ProductError
    data object NameTooLong : ProductError
    data object InvalidCode : ProductError
    data object NegativePrice : ProductError
    data object VariantRequired : ProductError
    data object DuplicateVariant : ProductError
    data class NegativeStock(val variantIndex: Int) : ProductError
    /** El código ya existe para esa marca (lo detecta el repositorio). */
    data object DuplicateCode : ProductError
}
