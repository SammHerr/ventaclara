package com.ventaclara.core.domain.inventory

import com.ventaclara.core.domain.money.Money

/**
 * Tipos de movimiento de inventario. El signo de la cantidad lo decide el tipo,
 * no la pantalla, para que una salida nunca se registre como entrada por error.
 */
enum class MovementType(val direction: Direction) {
    /** Lo que la vendedora ya tenía al empezar a usar la app. */
    INITIAL(Direction.IN),
    /** Compra o mercancía recibida fuera de un pedido. */
    PURCHASE(Direction.IN),
    /** Mercancía recibida de un pedido (Fase 5). */
    ORDER_RECEIPT(Direction.IN),
    /** Venta (Fase 2). */
    SALE(Direction.OUT),
    /** Devolución de una clienta (Fase 2). */
    RETURN(Direction.IN),
    /** Corrección por conteo, pérdida, daño o regalo. Puede sumar o restar. */
    ADJUSTMENT(Direction.EITHER),
    ;

    enum class Direction { IN, OUT, EITHER }
}

data class InventoryMovement(
    val id: String,
    val variantId: String,
    val variantLabel: String,
    val type: MovementType,
    /** Positivo = entra, negativo = sale. */
    val quantity: Int,
    val unitCost: Money?,
    val reason: String?,
    val occurredAt: Long,
)

/** Petición de movimiento desde la pantalla, validada antes de guardarse. */
data class MovementRequest(
    val variantId: String,
    val type: MovementType,
    /** Cantidad con signo para ajustes; para entradas/salidas, cantidad positiva. */
    val quantity: Int,
    val unitCost: Money? = null,
    val reason: String? = null,
    val occurredAt: Long,
) {
    /** Cantidad con el signo correcto según el tipo. */
    val signedQuantity: Int
        get() = when (type.direction) {
            MovementType.Direction.IN -> quantity
            MovementType.Direction.OUT -> -quantity
            MovementType.Direction.EITHER -> quantity
        }

    fun validate(currentStock: Int, allowNegativeStock: Boolean = false): List<MovementError> = buildList {
        if (quantity == 0) add(MovementError.ZeroQuantity)
        if (type.direction != MovementType.Direction.EITHER && quantity < 0) add(MovementError.ZeroQuantity)
        if (type == MovementType.ADJUSTMENT && reason.isNullOrBlank()) add(MovementError.ReasonRequired)
        if (unitCost?.isNegative == true) add(MovementError.NegativeCost)
        if (!allowNegativeStock && currentStock + signedQuantity < 0) add(MovementError.InsufficientStock(currentStock))
    }
}

sealed interface MovementError {
    data object ZeroQuantity : MovementError
    data object ReasonRequired : MovementError
    data object NegativeCost : MovementError
    data class InsufficientStock(val available: Int) : MovementError
}

/** Resumen del inventario para el tablero y la pantalla de inventario. */
data class InventorySummary(
    val productCount: Int,
    val totalUnits: Int,
    /** Σ existencias × costo, solo de variantes con costo conocido. */
    val valueAtCost: Money,
    /** Σ existencias × precio de venta. */
    val valueAtSalePrice: Money,
    /** Piezas en existencia sin costo capturado (el valor al costo las excluye). */
    val unitsWithoutCost: Int,
    val outOfStockProducts: Int,
    val lowStockProducts: Int,
) {
    val potentialProfit: Money get() = valueAtSalePrice - valueAtCost

    companion object {
        val EMPTY = InventorySummary(0, 0, Money.ZERO, Money.ZERO, 0, 0, 0)
    }
}
