package com.ventaclara.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Abonado vigente de la línea `l`: asignaciones no revertidas de pagos no anulados. */
private const val LINE_PAID =
    "(SELECT COALESCE(SUM(a.amount_cents), 0) FROM payment_allocation a JOIN payment p ON p.id = a.payment_id " +
        "WHERE a.sale_line_id = l.id AND a.reversed_at IS NULL AND p.voided_at IS NULL)"

/** Saldo de la línea `l` (cero si se devolvió). */
private const val LINE_BALANCE = "(CASE WHEN l.returned_at IS NULL THEN l.total_cents - $LINE_PAID ELSE 0 END)"

data class CustomerRow(
    @Embedded val customer: CustomerEntity,
    @ColumnInfo(name = "balance_cents") val balanceCents: Long,
    @ColumnInfo(name = "open_sales") val openSales: Int,
    @ColumnInfo(name = "oldest_open") val oldestOpen: Long?,
)

data class ReceivablesRow(
    @ColumnInfo(name = "total_cents") val totalCents: Long,
    val customers: Int,
)

@Dao
interface CustomerDao {
    @Insert suspend fun insert(customer: CustomerEntity)
    @Update suspend fun update(customer: CustomerEntity)

    @Query("SELECT * FROM customer WHERE id = :id") suspend fun getById(id: String): CustomerEntity?
    @Query("SELECT * FROM customer WHERE id = :id") fun observeById(id: String): Flow<CustomerEntity?>
    @Query("SELECT id FROM customer WHERE number = :number") suspend fun findIdByNumber(number: String): String?

    @Query(
        """
        SELECT c.*,
               COALESCE(SUM(CASE WHEN s.cancelled_at IS NULL THEN $LINE_BALANCE ELSE 0 END), 0) AS balance_cents,
               COUNT(DISTINCT CASE WHEN s.cancelled_at IS NULL AND $LINE_BALANCE > 0 THEN s.id END) AS open_sales,
               MIN(CASE WHEN s.cancelled_at IS NULL AND $LINE_BALANCE > 0 THEN s.sold_at END) AS oldest_open
        FROM customer c
        LEFT JOIN sale s ON s.customer_id = c.id
        LEFT JOIN sale_line l ON l.sale_id = s.id
        WHERE c.archived_at IS NULL
          AND (:query = '' OR c.name_key LIKE '%' || :query || '%' OR c.number LIKE :query || '%' OR c.phone LIKE '%' || :query || '%')
        GROUP BY c.id
        HAVING :withDebt = 0 OR balance_cents > 0
        ORDER BY CASE WHEN :withDebt = 1 THEN -balance_cents ELSE 0 END, c.name_key
        """,
    )
    fun observeList(query: String, withDebt: Boolean): Flow<List<CustomerRow>>

    @Query(
        """
        SELECT COALESCE(SUM($LINE_BALANCE), 0) FROM sale s JOIN sale_line l ON l.sale_id = s.id
        WHERE s.customer_id = :customerId AND s.cancelled_at IS NULL
        """,
    )
    fun observeBalance(customerId: String): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(b), 0) AS total_cents, COUNT(*) AS customers FROM (
            SELECT s.customer_id, SUM($LINE_BALANCE) AS b FROM sale s JOIN sale_line l ON l.sale_id = s.id
            WHERE s.cancelled_at IS NULL AND s.customer_id IS NOT NULL
            GROUP BY s.customer_id HAVING b > 0
        )
        """,
    )
    fun observeReceivables(): Flow<ReceivablesRow>
}

data class SaleSummaryRow(
    val id: String,
    val folio: Long,
    @ColumnInfo(name = "customer_id") val customerId: String?,
    @ColumnInfo(name = "customer_name") val customerName: String?,
    val type: String,
    @ColumnInfo(name = "sold_at") val soldAt: Long,
    @ColumnInfo(name = "cancelled_at") val cancelledAt: Long?,
    @ColumnInfo(name = "total_cents") val totalCents: Long,
    @ColumnInfo(name = "paid_cents") val paidCents: Long,
    val pieces: Int,
    @ColumnInfo(name = "first_item") val firstItem: String?,
)

data class SaleRow(
    @Embedded val sale: SaleEntity,
    @ColumnInfo(name = "customer_name") val customerName: String?,
)

data class LineRow(
    @Embedded val line: SaleLineEntity,
    @ColumnInfo(name = "paid_cents") val paidCents: Long,
)

data class OpenLineRow(
    @ColumnInfo(name = "line_id") val lineId: String,
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "sold_at") val soldAt: Long,
    val folio: Long,
    val position: Int,
    @ColumnInfo(name = "balance_cents") val balanceCents: Long,
    val name: String,
)

data class PeriodRow(
    @ColumnInfo(name = "sold_cents") val soldCents: Long,
    @ColumnInfo(name = "profit_cents") val profitCents: Long,
    @ColumnInfo(name = "lines_without_cost") val linesWithoutCost: Int,
    @ColumnInfo(name = "collected_cents") val collectedCents: Long,
    @ColumnInfo(name = "sale_count") val saleCount: Int,
)

@Dao
interface SaleDao {
    @Insert suspend fun insert(sale: SaleEntity)
    @Insert suspend fun insertLines(lines: List<SaleLineEntity>)

    @Query("SELECT * FROM sale WHERE id = :id") suspend fun getById(id: String): SaleEntity?
    @Query("SELECT * FROM sale_line WHERE id = :id") suspend fun getLine(id: String): SaleLineEntity?
    @Query("SELECT * FROM sale_line WHERE sale_id = :saleId ORDER BY position") suspend fun linesOf(saleId: String): List<SaleLineEntity>
    @Query("SELECT COALESCE(MAX(folio), 0) + 1 FROM sale") suspend fun nextFolio(): Long

    @Query("UPDATE sale_line SET returned_at = :at WHERE id = :lineId AND returned_at IS NULL")
    suspend fun markLineReturned(lineId: String, at: Long): Int

    @Query("UPDATE sale SET cancelled_at = :at WHERE id = :saleId AND cancelled_at IS NULL")
    suspend fun markCancelled(saleId: String, at: Long)

    @Query(
        """
        SELECT s.id, s.folio, s.customer_id, c.name AS customer_name, s.type, s.sold_at, s.cancelled_at,
               COALESCE(SUM(CASE WHEN l.returned_at IS NULL THEN l.total_cents ELSE 0 END), 0) AS total_cents,
               COALESCE(SUM(CASE WHEN l.returned_at IS NULL THEN $LINE_PAID ELSE 0 END), 0) AS paid_cents,
               COALESCE(SUM(CASE WHEN l.returned_at IS NULL THEN l.quantity ELSE 0 END), 0) AS pieces,
               (SELECT x.name FROM sale_line x WHERE x.sale_id = s.id ORDER BY x.position LIMIT 1) AS first_item
        FROM sale s
        LEFT JOIN customer c ON c.id = s.customer_id
        LEFT JOIN sale_line l ON l.sale_id = s.id
        WHERE (:customerId IS NULL OR s.customer_id = :customerId)
        GROUP BY s.id
        HAVING :onlyOpen = 0 OR (s.cancelled_at IS NULL AND total_cents - paid_cents > 0)
        ORDER BY s.sold_at DESC, s.folio DESC
        """,
    )
    fun observeSummaries(customerId: String?, onlyOpen: Boolean): Flow<List<SaleSummaryRow>>

    @Query("SELECT s.*, c.name AS customer_name FROM sale s LEFT JOIN customer c ON c.id = s.customer_id WHERE s.id = :id")
    fun observeSale(id: String): Flow<SaleRow?>

    @Query("SELECT l.*, $LINE_PAID AS paid_cents FROM sale_line l WHERE l.sale_id = :saleId ORDER BY l.position")
    fun observeLines(saleId: String): Flow<List<LineRow>>

    @Query(
        """
        SELECT l.id AS line_id, s.id AS sale_id, s.sold_at, s.folio, l.position, $LINE_BALANCE AS balance_cents, l.name
        FROM sale_line l JOIN sale s ON s.id = l.sale_id
        WHERE s.cancelled_at IS NULL AND l.returned_at IS NULL
          AND ((:lineId IS NOT NULL AND l.id = :lineId)
            OR (:saleId IS NOT NULL AND s.id = :saleId)
            OR (:customerId IS NOT NULL AND s.customer_id = :customerId))
        ORDER BY s.sold_at, s.folio, l.position
        """,
    )
    suspend fun openLines(lineId: String?, saleId: String?, customerId: String?): List<OpenLineRow>

    @Query(
        """
        SELECT
          (SELECT COALESCE(SUM(l.total_cents), 0) FROM sale_line l JOIN sale s ON s.id = l.sale_id
             WHERE s.cancelled_at IS NULL AND l.returned_at IS NULL AND s.type != 'PREVIOUS_BALANCE'
               AND s.sold_at >= :from AND s.sold_at < :to) AS sold_cents,
          (SELECT COALESCE(SUM(l.total_cents - l.unit_cost_cents * l.quantity), 0) FROM sale_line l JOIN sale s ON s.id = l.sale_id
             WHERE s.cancelled_at IS NULL AND l.returned_at IS NULL AND s.type != 'PREVIOUS_BALANCE'
               AND l.unit_cost_cents IS NOT NULL AND s.sold_at >= :from AND s.sold_at < :to) AS profit_cents,
          (SELECT COUNT(*) FROM sale_line l JOIN sale s ON s.id = l.sale_id
             WHERE s.cancelled_at IS NULL AND l.returned_at IS NULL AND s.type != 'PREVIOUS_BALANCE'
               AND l.unit_cost_cents IS NULL AND s.sold_at >= :from AND s.sold_at < :to) AS lines_without_cost,
          (SELECT COALESCE(SUM(a.amount_cents), 0) FROM payment_allocation a JOIN payment p ON p.id = a.payment_id
             WHERE a.reversed_at IS NULL AND p.voided_at IS NULL AND p.paid_at >= :from AND p.paid_at < :to) AS collected_cents,
          (SELECT COUNT(*) FROM sale s WHERE s.cancelled_at IS NULL AND s.type != 'PREVIOUS_BALANCE'
               AND s.sold_at >= :from AND s.sold_at < :to) AS sale_count
        """,
    )
    fun observePeriod(from: Long, to: Long): Flow<PeriodRow>
}

data class PaymentAllocationRow(
    @ColumnInfo(name = "p_id") val paymentId: String,
    @ColumnInfo(name = "p_customer_id") val customerId: String?,
    @ColumnInfo(name = "p_amount_cents") val amountCents: Long,
    @ColumnInfo(name = "p_method") val method: String,
    @ColumnInfo(name = "p_paid_at") val paidAt: Long,
    @ColumnInfo(name = "p_note") val note: String?,
    @ColumnInfo(name = "p_voided_at") val voidedAt: Long?,
    @ColumnInfo(name = "p_void_reason") val voidReason: String?,
    @ColumnInfo(name = "a_id") val allocationId: String?,
    @ColumnInfo(name = "a_sale_id") val saleId: String?,
    @ColumnInfo(name = "a_line_id") val lineId: String?,
    @ColumnInfo(name = "a_amount_cents") val allocationCents: Long?,
    @ColumnInfo(name = "a_reversed_at") val reversedAt: Long?,
    @ColumnInfo(name = "line_name") val lineName: String?,
    val folio: Long?,
)

@Dao
interface PaymentDao {
    @Insert suspend fun insert(payment: PaymentEntity)
    @Insert suspend fun insertAllocations(allocations: List<PaymentAllocationEntity>)
    @Query("SELECT * FROM payment WHERE id = :id") suspend fun getById(id: String): PaymentEntity?

    @Query("UPDATE payment SET voided_at = :at, void_reason = :reason WHERE id = :id AND voided_at IS NULL")
    suspend fun markVoided(id: String, at: Long, reason: String)

    @Query("UPDATE payment_allocation SET reversed_at = :at WHERE sale_line_id = :lineId AND reversed_at IS NULL")
    suspend fun reverseAllocationsOfLine(lineId: String, at: Long)

    @Query(
        """
        SELECT p.id AS p_id, p.customer_id AS p_customer_id, p.amount_cents AS p_amount_cents, p.method AS p_method,
               p.paid_at AS p_paid_at, p.note AS p_note, p.voided_at AS p_voided_at, p.void_reason AS p_void_reason,
               a.id AS a_id, a.sale_id AS a_sale_id, a.sale_line_id AS a_line_id, a.amount_cents AS a_amount_cents,
               a.reversed_at AS a_reversed_at, l.name AS line_name, s.folio
        FROM payment p
        LEFT JOIN payment_allocation a ON a.payment_id = p.id
        LEFT JOIN sale_line l ON l.id = a.sale_line_id
        LEFT JOIN sale s ON s.id = a.sale_id
        WHERE (:customerId IS NULL OR p.customer_id = :customerId)
          AND (:saleId IS NULL OR p.id IN (SELECT payment_id FROM payment_allocation WHERE sale_id = :saleId))
        ORDER BY p.paid_at DESC, p.created_at DESC, s.folio, l.position
        """,
    )
    fun observe(customerId: String?, saleId: String?): Flow<List<PaymentAllocationRow>>
}
