package com.ventaclara.core.domain.pricing

import com.ventaclara.core.domain.money.Money

/**
 * Porcentaje en **puntos básicos** (1 % = 100 pb) para evitar decimales.
 * 25 % = `BasisPoints(2500)`.
 */
@JvmInline
value class BasisPoints(val value: Int) {
    init {
        require(value in 0..MAX) { "El descuento debe estar entre 0 % y 100 %" }
    }

    /** Texto para mostrar: "25 %", "12.5 %". */
    fun format(): String {
        val whole = value / 100
        val decimals = value % 100
        return if (decimals == 0) "$whole %" else "$whole.${decimals.toString().padStart(2, '0').trimEnd('0')} %"
    }

    companion object {
        const val MAX = 10_000
        fun ofPercent(percent: Int) = BasisPoints(percent * 100)

        /** Interpreta "25", "25%", "12.5". Devuelve null si no es válido. */
        fun parse(text: String): BasisPoints? {
            val clean = text.trim().removeSuffix("%").trim().replace(',', '.')
            val match = Regex("^(\\d{1,3})(?:\\.(\\d{1,2}))?$").matchEntire(clean) ?: return null
            val value = match.groupValues[1].toInt() * 100 + match.groupValues[2].padEnd(2, '0').ifEmpty { "00" }.toInt()
            return if (value in 0..MAX) BasisPoints(value) else null
        }
    }
}

/**
 * Nivel de descuento de una marca (p. ej. NICE "Bronce" = 35 %).
 * Son datos editables, no reglas fijas en el código.
 */
data class DiscountTier(
    val id: String,
    val brandId: String,
    val name: String,
    val discount: BasisPoints,
    /** Requisito descrito por la marca, solo informativo. */
    val requirement: String?,
    val position: Int,
)

/** Configuración de la vendedora para una marca: su nivel actual o un descuento propio. */
data class SellerBrandSettings(
    val brandId: String,
    val tierId: String?,
    val customDiscount: BasisPoints?,
)

object Pricing {

    /** Costo para la vendedora = precio público × (1 − descuento). Redondeo al centavo. */
    fun costFromPublicPrice(publicPrice: Money, discount: BasisPoints): Money =
        publicPrice - publicPrice.percent(discount.value)

    /**
     * Descuento que aplica a un producto, por prioridad:
     * 1. Descuento propio del producto (algunas líneas de producto tienen otro descuento).
     * 2. Descuento personalizado de la vendedora para la marca.
     * 3. Descuento de su nivel actual.
     * Si nada está configurado devuelve null: el costo queda "por capturar", nunca inventado.
     */
    fun effectiveDiscount(
        productDiscount: BasisPoints?,
        settings: SellerBrandSettings?,
        tiers: List<DiscountTier>,
    ): BasisPoints? =
        productDiscount
            ?: settings?.customDiscount
            ?: settings?.tierId?.let { id -> tiers.firstOrNull { it.id == id }?.discount }

    /** Ganancia por pieza; null si no se conoce el costo. */
    fun unitProfit(salePrice: Money, cost: Money?): Money? = cost?.let { salePrice - it }

    /**
     * Costo promedio ponderado al recibir mercancía con otro costo.
     * Si no se conocía el costo anterior, toma el nuevo.
     */
    fun weightedAverageCost(currentStock: Int, currentCost: Money?, incomingQty: Int, incomingCost: Money?): Money? {
        require(incomingQty > 0) { "La entrada debe ser mayor a cero" }
        if (incomingCost == null) return currentCost
        if (currentCost == null || currentStock <= 0) return incomingCost
        val total = currentCost * currentStock + incomingCost * incomingQty
        val units = (currentStock + incomingQty).toLong()
        val q = total.centavos / units
        val r = total.centavos % units
        return Money(if (r * 2 >= units) q + 1 else q)
    }
}
