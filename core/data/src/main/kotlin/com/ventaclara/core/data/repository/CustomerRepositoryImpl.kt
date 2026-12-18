package com.ventaclara.core.data.repository

import androidx.room.withTransaction
import com.ventaclara.core.data.db.CustomerEntity
import com.ventaclara.core.data.db.CustomerRow
import com.ventaclara.core.data.db.SaleEntity
import com.ventaclara.core.data.db.SaleLineEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.common.TextNormalizer
import com.ventaclara.core.domain.customer.Customer
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.customer.CustomerError
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.customer.CustomerListItem
import com.ventaclara.core.domain.customer.ReceivablesSummary
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.sales.SaleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class CustomerRepositoryImpl @Inject constructor(
    private val db: VentaClaraDatabase,
    private val clock: Clock,
    private val ids: IdGenerator,
) : CustomerRepository {

    private val customerDao = db.customerDao()
    private val saleDao = db.saleDao()

    override fun observeCustomers(query: String, filter: CustomerFilter): Flow<List<CustomerListItem>> =
        customerDao.observeList(TextNormalizer.normalize(query), filter == CustomerFilter.WITH_DEBT)
            .map { rows -> rows.map { it.toItem() } }

    override fun observeCustomer(id: String): Flow<Customer?> = customerDao.observeById(id).map { it?.toDomain() }

    override fun observeBalance(customerId: String): Flow<Money> = customerDao.observeBalance(customerId).map(::Money)

    override fun observeReceivables(): Flow<ReceivablesSummary> =
        customerDao.observeReceivables().map { ReceivablesSummary(Money(it.totalCents), it.customers) }

    override suspend fun save(draft: CustomerDraft): Outcome<String, CustomerError> = db.withTransaction {
        val errors = draft.validate().toMutableList()
        val number = draft.number.trim().ifEmpty { null }
        if (number != null) {
            val owner = customerDao.findIdByNumber(number)
            if (owner != null && owner != draft.id) errors += CustomerError.DuplicateNumber
        }
        if (errors.isNotEmpty()) return@withTransaction Outcome.Failure(errors)

        val now = clock.now()
        val name = draft.name.trim().replace(Regex("\\s+"), " ")
        val existing = draft.id?.let { customerDao.getById(it) }
        if (existing != null) {
            customerDao.update(
                existing.copy(
                    number = number, name = name, nameKey = TextNormalizer.normalize(name),
                    phone = draft.phone.trim().ifEmpty { null }, notes = draft.notes.trim().ifEmpty { null },
                    updatedAt = now,
                ),
            )
            return@withTransaction Outcome.Success(existing.id)
        }
        val id = draft.id ?: ids.newId()
        customerDao.insert(
            CustomerEntity(
                id = id, number = number, name = name, nameKey = TextNormalizer.normalize(name),
                phone = draft.phone.trim().ifEmpty { null }, notes = draft.notes.trim().ifEmpty { null },
                createdAt = now, updatedAt = now,
            ),
        )
        if (draft.previousBalance.isPositive) {
            val saleId = ids.newId()
            saleDao.insert(
                SaleEntity(
                    id = saleId, folio = saleDao.nextFolio(), customerId = id, type = SaleType.PREVIOUS_BALANCE.name,
                    soldAt = now, notes = null, createdAt = now,
                ),
            )
            saleDao.insertLines(
                listOf(
                    SaleLineEntity(
                        id = ids.newId(), saleId = saleId, position = 0, productId = null, variantId = null,
                        name = PREVIOUS_BALANCE_LINE, code = null, variantLabel = null, quantity = 1,
                        unitListCents = null, unitPriceCents = draft.previousBalance.centavos, discountCents = 0,
                        unitCostCents = null, totalCents = draft.previousBalance.centavos,
                    ),
                ),
            )
        }
        Outcome.Success(id)
    }

    override suspend fun archive(id: String) {
        db.withTransaction {
            val customer = customerDao.getById(id) ?: return@withTransaction
            customerDao.update(customer.copy(archivedAt = clock.now()))
        }
    }

    companion object {
        /** Nombre de la línea que representa la deuda que la clienta traía en la libreta. */
        const val PREVIOUS_BALANCE_LINE = "Saldo de libreta"
    }
}

internal fun CustomerEntity.toDomain() = Customer(id, number, name, phone, notes, createdAt)

private fun CustomerRow.toItem() = CustomerListItem(customer.toDomain(), Money(balanceCents), openSales, oldestOpen)
