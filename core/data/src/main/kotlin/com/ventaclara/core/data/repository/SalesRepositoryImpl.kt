package com.ventaclara.core.data.repository

import androidx.room.withTransaction
import com.ventaclara.core.data.db.InventoryMovementEntity
import com.ventaclara.core.data.db.LineRow
import com.ventaclara.core.data.db.OpenLineRow
import com.ventaclara.core.data.db.PaymentAllocationEntity
import com.ventaclara.core.data.db.PaymentAllocationRow
import com.ventaclara.core.data.db.PaymentEntity
import com.ventaclara.core.data.db.SaleEntity
import com.ventaclara.core.data.db.SaleLineEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.sales.AllocationShare
import com.ventaclara.core.domain.sales.AllocationStrategy
import com.ventaclara.core.domain.sales.OpenLine
import com.ventaclara.core.domain.sales.Payment
import com.ventaclara.core.domain.sales.PaymentAllocation
import com.ventaclara.core.domain.sales.PaymentAllocator
import com.ventaclara.core.domain.sales.PaymentError
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.PaymentRequest
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.PeriodSummary
import com.ventaclara.core.domain.sales.Sale
import com.ventaclara.core.domain.sales.SaleDraft
import com.ventaclara.core.domain.sales.SaleError
import com.ventaclara.core.domain.sales.SaleLine
import com.ventaclara.core.domain.sales.SaleSummary
import com.ventaclara.core.domain.sales.SaleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class SalesRepositoryImpl @Inject constructor(
    private val db: VentaClaraDatabase,
    private val clock: Clock,
    private val ids: IdGenerator,
) : SalesRepository {

    private val saleDao = db.saleDao()
    private val paymentDao = db.paymentDao()
    private val variantDao = db.variantDao()
    private val movementDao = db.movementDao()

    override fun observeSales(customerId: String?, onlyOpen: Boolean): Flow<List<SaleSummary>> =
        saleDao.observeSummaries(customerId, onlyOpen).map { rows ->
            rows.map {
                SaleSummary(
                    id = it.id, folio = it.folio, customerId = it.customerId, customerName = it.customerName,
                    type = SaleType.valueOf(it.type), soldAt = it.soldAt, total = Money(it.totalCents),
                    paid = Money(it.paidCents), pieces = it.pieces, firstItemName = it.firstItem,
                    cancelled = it.cancelledAt != null,
                )
            }
        }

    override fun observeSale(id: String): Flow<Sale?> =
        combine(saleDao.observeSale(id), saleDao.observeLines(id)) { row, lines ->
            row?.let {
                Sale(
                    id = it.sale.id, folio = it.sale.folio, customerId = it.sale.customerId,
                    customerName = it.customerName, type = SaleType.valueOf(it.sale.type), soldAt = it.sale.soldAt,
                    notes = it.sale.notes, cancelledAt = it.sale.cancelledAt, lines = lines.map { l -> l.toDomain() },
                )
            }
        }

    override fun observePayments(customerId: String?, saleId: String?): Flow<List<Payment>> =
        paymentDao.observe(customerId, saleId).map(::toPayments)

    override fun observePeriod(from: Long, to: Long): Flow<PeriodSummary> =
        saleDao.observePeriod(from, to).map {
            PeriodSummary(Money(it.soldCents), Money(it.profitCents), it.linesWithoutCost, Money(it.collectedCents), it.saleCount)
        }

    override suspend fun createSale(draft: SaleDraft, saleId: String): Outcome<String, SaleError> = db.withTransaction {
        if (saleDao.getById(saleId) != null) return@withTransaction Outcome.Success(saleId)

        // Las existencias se vuelven a leer dentro de la transacción: la pantalla pudo quedar desactualizada.
        val checked = draft.copy(
            lines = draft.lines.map { line ->
                line.variantId?.let { v -> line.copy(available = variantDao.getById(v)?.stock ?: 0) } ?: line
            },
        )
        val errors = checked.validate()
        if (errors.isNotEmpty()) return@withTransaction Outcome.Failure(errors)

        val now = clock.now()
        val folio = saleDao.nextFolio()
        saleDao.insert(
            SaleEntity(
                id = saleId, folio = folio, customerId = draft.customerId, type = draft.type.name,
                soldAt = draft.soldAt, notes = draft.notes.trim().ifEmpty { null }, createdAt = now,
            ),
        )
        val lineEntities = checked.lines.mapIndexed { i, l ->
            SaleLineEntity(
                id = ids.newId(), saleId = saleId, position = i, productId = l.productId, variantId = l.variantId,
                name = l.name, code = l.code, variantLabel = l.variantLabel, quantity = l.quantity,
                unitListCents = l.unitListPrice?.centavos, unitPriceCents = l.unitPrice.centavos,
                discountCents = l.discount.centavos, unitCostCents = l.unitCost?.centavos, totalCents = l.total.centavos,
            )
        }
        saleDao.insertLines(lineEntities)
        lineEntities.filter { it.variantId != null }.forEach { line ->
            val variant = variantDao.getById(line.variantId!!)!!
            movementDao.insert(
                InventoryMovementEntity(
                    id = ids.newId(), variantId = variant.id, type = MovementType.SALE.name, quantity = -line.quantity,
                    unitCostCents = variant.costCents, reason = "Venta #$folio", occurredAt = draft.soldAt, createdAt = now,
                ),
            )
            variantDao.applyMovement(variant.id, -line.quantity, variant.costCents, now)
        }
        val payNow = checked.paymentNow
        if (payNow.isPositive) {
            val open = lineEntities.map { OpenLine(it.id, saleId, draft.soldAt, folio, it.position, Money(it.totalCents)) }
            insertPayment(
                id = "$saleId-pago", customerId = draft.customerId, amount = payNow, method = draft.method,
                paidAt = draft.soldAt, note = null, now = now,
                shares = PaymentAllocator.allocate(payNow, open, AllocationStrategy.PROPORTIONAL),
            )
        }
        Outcome.Success(saleId)
    }

    override suspend fun previewPayment(
        target: PaymentTarget,
        amount: Money,
        strategy: AllocationStrategy,
    ): Outcome<List<AllocationShare>, PaymentError> {
        val open = openLines(target)
        val errors = PaymentAllocator.validate(amount, open)
        return if (errors.isNotEmpty()) Outcome.Failure(errors) else Outcome.Success(PaymentAllocator.allocate(amount, open, strategy))
    }

    override suspend fun recordPayment(request: PaymentRequest, strategy: AllocationStrategy): Outcome<String, PaymentError> =
        db.withTransaction {
            if (paymentDao.getById(request.id) != null) return@withTransaction Outcome.Success(request.id)
            val open = openLines(request.target)
            val errors = PaymentAllocator.validate(request.amount, open)
            if (errors.isNotEmpty()) return@withTransaction Outcome.Failure(errors)
            val customerId = when (val t = request.target) {
                is PaymentTarget.Customer -> t.customerId
                else -> saleDao.getById(open.first().saleId)?.customerId
            }
            insertPayment(
                id = request.id, customerId = customerId, amount = request.amount, method = request.method,
                paidAt = request.paidAt, note = request.note.trim().ifEmpty { null }, now = clock.now(),
                shares = PaymentAllocator.allocate(request.amount, open, strategy),
            )
            Outcome.Success(request.id)
        }

    override suspend fun voidPayment(paymentId: String, reason: String) {
        paymentDao.markVoided(paymentId, clock.now(), reason.trim())
    }

    override suspend fun returnLine(lineId: String, restock: Boolean) {
        db.withTransaction {
            val line = saleDao.getLine(lineId) ?: return@withTransaction
            returnLineInTransaction(line, restock)
            if (saleDao.linesOf(line.saleId).all { it.returnedAt != null }) saleDao.markCancelled(line.saleId, clock.now())
        }
    }

    override suspend fun cancelSale(saleId: String, restock: Boolean) {
        db.withTransaction {
            saleDao.linesOf(saleId).forEach { returnLineInTransaction(it, restock) }
            saleDao.markCancelled(saleId, clock.now())
        }
    }

    private suspend fun returnLineInTransaction(line: SaleLineEntity, restock: Boolean) {
        val now = clock.now()
        if (saleDao.markLineReturned(line.id, now) == 0) return // ya estaba devuelta
        paymentDao.reverseAllocationsOfLine(line.id, now)
        if (restock && line.variantId != null) {
            val variant = variantDao.getById(line.variantId) ?: return
            val folio = saleDao.getById(line.saleId)?.folio
            movementDao.insert(
                InventoryMovementEntity(
                    id = ids.newId(), variantId = variant.id, type = MovementType.RETURN.name, quantity = line.quantity,
                    unitCostCents = line.unitCostCents, reason = "Devolución de venta #$folio", occurredAt = now, createdAt = now,
                ),
            )
            variantDao.applyMovement(variant.id, line.quantity, variant.costCents, now)
        }
    }

    private suspend fun openLines(target: PaymentTarget): List<OpenLine> {
        val rows = when (target) {
            is PaymentTarget.Line -> saleDao.openLines(target.lineId, null, null)
            is PaymentTarget.Sale -> saleDao.openLines(null, target.saleId, null)
            is PaymentTarget.Customer -> saleDao.openLines(null, null, target.customerId)
        }
        return rows.map(OpenLineRow::toDomain)
    }

    private suspend fun insertPayment(
        id: String, customerId: String?, amount: Money, method: PaymentMethod,
        paidAt: Long, note: String?, now: Long, shares: List<AllocationShare>,
    ) {
        paymentDao.insert(
            PaymentEntity(id = id, customerId = customerId, amountCents = amount.centavos, method = method.name,
                paidAt = paidAt, note = note, createdAt = now),
        )
        paymentDao.insertAllocations(
            shares.map { PaymentAllocationEntity(ids.newId(), id, it.saleId, it.lineId, it.amount.centavos) },
        )
    }
}

private fun OpenLineRow.toDomain() = OpenLine(lineId, saleId, soldAt, folio, position, Money(balanceCents), name)

private fun LineRow.toDomain() = SaleLine(
    id = line.id, saleId = line.saleId, productId = line.productId, variantId = line.variantId, name = line.name,
    code = line.code, variantLabel = line.variantLabel, quantity = line.quantity,
    unitListPrice = line.unitListCents?.let(::Money), unitPrice = Money(line.unitPriceCents),
    discount = Money(line.discountCents), unitCost = line.unitCostCents?.let(::Money), total = Money(line.totalCents),
    paid = Money(paidCents), returnedAt = line.returnedAt,
)

private fun toPayments(rows: List<PaymentAllocationRow>): List<Payment> =
    rows.groupBy { it.paymentId }.values.map { group ->
        val p = group.first()
        Payment(
            id = p.paymentId, customerId = p.customerId, amount = Money(p.amountCents),
            method = PaymentMethod.valueOf(p.method), paidAt = p.paidAt, note = p.note,
            voidedAt = p.voidedAt, voidReason = p.voidReason,
            allocations = group.filter { it.allocationId != null }.map {
                PaymentAllocation(
                    id = it.allocationId!!, paymentId = it.paymentId, saleId = it.saleId!!, saleLineId = it.lineId!!,
                    lineName = it.lineName.orEmpty(), saleFolio = it.folio ?: 0, amount = Money(it.allocationCents ?: 0),
                    reversedAt = it.reversedAt,
                )
            },
        )
    }
