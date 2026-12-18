package com.ventaclara.core.domain.product

import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.pricing.BasisPoints

data class Brand(val id: String, val name: String)

data class Category(val id: String, val name: String)

/** Existencias de una variante respecto a su mínimo. */
enum class StockStatus { AVAILABLE, LOW, OUT }

/**
 * Variante de un producto (talla, medida, color). Todo producto tiene al menos una;
 * si no maneja tallas se llama "Única".
 */
data class Variant(
    val id: String,
    val productId: String,
    val label: String,
    val stock: Int,
    val minStock: Int,
    /** Costo unitario para la vendedora; null = desconocido. */
    val cost: Money?,
) {
    val status: StockStatus
        get() = when {
            stock <= 0 -> StockStatus.OUT
            minStock > 0 && stock <= minStock -> StockStatus.LOW
            else -> StockStatus.AVAILABLE
        }
}

data class Product(
    val id: String,
    val brand: Brand?,
    val category: Category?,
    val name: String,
    val catalogCode: String?,
    val description: String?,
    val publicPrice: Money?,
    /** Descuento propio del producto; null = usar el de la marca/nivel. */
    val discount: BasisPoints?,
    /** Precio al que la vendedora lo vende si es distinto al público. */
    val customSalePrice: Money?,
    val photoPath: String?,
    val notes: String?,
    val variants: List<Variant>,
    val archived: Boolean = false,
) {
    /** Precio de venta sugerido: el personalizado o, si no hay, el público. */
    val salePrice: Money? get() = customSalePrice ?: publicPrice

    val totalStock: Int get() = variants.sumOf { it.stock }

    val status: StockStatus
        get() = when {
            totalStock <= 0 -> StockStatus.OUT
            variants.any { it.status == StockStatus.LOW } -> StockStatus.LOW
            else -> StockStatus.AVAILABLE
        }

    val hasSingleVariant: Boolean get() = variants.size == 1
}

/** Fila ligera para listas de inventario. */
data class ProductListItem(
    val id: String,
    val name: String,
    val catalogCode: String?,
    val brandName: String?,
    val categoryName: String?,
    val photoPath: String?,
    val salePrice: Money?,
    val totalStock: Int,
    val variantCount: Int,
    val status: StockStatus,
)

enum class StockFilter { ALL, LOW, OUT }

data class ProductQuery(
    val text: String = "",
    val filter: StockFilter = StockFilter.ALL,
    val categoryId: String? = null,
)
