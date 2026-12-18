package com.ventaclara.core.data.repository

import androidx.room.withTransaction
import com.ventaclara.core.data.db.InventoryMovementEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.inventory.InventoryMovement
import com.ventaclara.core.domain.inventory.InventorySummary
import com.ventaclara.core.domain.inventory.MovementError
import com.ventaclara.core.domain.inventory.MovementRequest
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.pricing.Pricing
import com.ventaclara.core.domain.product.ProductQuery
import com.ventaclara.core.domain.product.StockFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class InventoryRepositoryImpl @Inject constructor(
    private val db: VentaClaraDatabase,
    private val clock: Clock,
    private val ids: IdGenerator,
) : InventoryRepository {

    private val productDao = db.productDao()
    private val variantDao = db.variantDao()
    private val movementDao = db.movementDao()

    override fun observeSummary(): Flow<InventorySummary> = combine(
        productDao.observeTotals(),
        productDao.observeList("", StockFilter.OUT.name, null),
        productDao.observeList("", StockFilter.LOW.name, null),
    ) { totals, out, low ->
        InventorySummary(
            productCount = totals.productCount,
            totalUnits = totals.totalUnits,
            valueAtCost = Money(totals.valueAtCostCents),
            valueAtSalePrice = Money(totals.valueAtSaleCents),
            unitsWithoutCost = totals.unitsWithoutCost,
            outOfStockProducts = out.size,
            lowStockProducts = low.size,
        )
    }

    override fun observeMovements(productId: String): Flow<List<InventoryMovement>> =
        movementDao.observeByProduct(productId).map { rows ->
            rows.map {
                InventoryMovement(
                    id = it.id, variantId = it.variantId, variantLabel = it.variantLabel,
                    type = MovementType.valueOf(it.type), quantity = it.quantity,
                    unitCost = it.unitCostCents?.let(::Money), reason = it.reason, occurredAt = it.occurredAt,
                )
            }
        }

    override suspend fun record(request: MovementRequest): Outcome<Unit, MovementError> =
        db.withTransaction {
            val variant = variantDao.getById(request.variantId)
                ?: error("La variante ${request.variantId} no existe")
            val errors = request.validate(currentStock = variant.stock)
            if (errors.isNotEmpty()) return@withTransaction Outcome.Failure(errors)

            val signed = request.signedQuantity
            val currentCost = variant.costCents?.let(::Money)
            val newCost = if (signed > 0 && request.type.direction != MovementType.Direction.EITHER) {
                Pricing.weightedAverageCost(variant.stock, currentCost, signed, request.unitCost)
            } else {
                currentCost
            }
            val now = clock.now()
            movementDao.insert(
                InventoryMovementEntity(
                    id = ids.newId(), variantId = variant.id, type = request.type.name, quantity = signed,
                    unitCostCents = request.unitCost?.centavos, reason = request.reason?.trim()?.ifEmpty { null },
                    occurredAt = request.occurredAt, createdAt = now,
                ),
            )
            variantDao.applyMovement(variant.id, signed, newCost?.centavos, now)
            Outcome.Success(Unit)
        }
}
