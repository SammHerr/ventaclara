package com.ventaclara.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Tablas de la Fase 2: clientas, ventas y abonos.
 * Los saldos NO se guardan: se calculan de líneas y asignaciones (README §10.4),
 * así nunca hay un saldo "desfasado" que no cuadre con los abonos.
 */

@Entity(
    tableName = "customer",
    indices = [Index("name_key"), Index(value = ["number"], unique = true)],
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val number: String?,
    val name: String,
    /** Nombre normalizado para buscar sin acentos. */
    @ColumnInfo(name = "name_key") val nameKey: String,
    val phone: String?,
    val notes: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)

@Entity(
    tableName = "sale",
    foreignKeys = [ForeignKey(entity = CustomerEntity::class, parentColumns = ["id"], childColumns = ["customer_id"])],
    indices = [Index("customer_id"), Index("sold_at"), Index(value = ["folio"], unique = true)],
)
data class SaleEntity(
    @PrimaryKey val id: String,
    /** Número consecutivo visible para la vendedora ("Venta #12"). */
    val folio: Long,
    @ColumnInfo(name = "customer_id") val customerId: String?,
    val type: String,
    @ColumnInfo(name = "sold_at") val soldAt: Long,
    val notes: String?,
    @ColumnInfo(name = "cancelled_at") val cancelledAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Línea de venta con copia histórica del producto (nombre, código, precios y costo). */
@Entity(
    tableName = "sale_line",
    foreignKeys = [
        ForeignKey(entity = SaleEntity::class, parentColumns = ["id"], childColumns = ["sale_id"]),
        ForeignKey(entity = VariantEntity::class, parentColumns = ["id"], childColumns = ["variant_id"]),
    ],
    indices = [Index("sale_id"), Index("variant_id")],
)
data class SaleLineEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "sale_id") val saleId: String,
    val position: Int,
    @ColumnInfo(name = "product_id") val productId: String?,
    @ColumnInfo(name = "variant_id") val variantId: String?,
    val name: String,
    val code: String?,
    @ColumnInfo(name = "variant_label") val variantLabel: String?,
    val quantity: Int,
    @ColumnInfo(name = "unit_list_cents") val unitListCents: Long?,
    @ColumnInfo(name = "unit_price_cents") val unitPriceCents: Long,
    @ColumnInfo(name = "discount_cents") val discountCents: Long,
    @ColumnInfo(name = "unit_cost_cents") val unitCostCents: Long?,
    @ColumnInfo(name = "total_cents") val totalCents: Long,
    @ColumnInfo(name = "returned_at") val returnedAt: Long? = null,
)

/** Pago recibido. El id es la clave de idempotencia: un doble toque no crea dos pagos. */
@Entity(
    tableName = "payment",
    foreignKeys = [ForeignKey(entity = CustomerEntity::class, parentColumns = ["id"], childColumns = ["customer_id"])],
    indices = [Index("customer_id"), Index("paid_at")],
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "customer_id") val customerId: String?,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    val method: String,
    @ColumnInfo(name = "paid_at") val paidAt: Long,
    val note: String?,
    @ColumnInfo(name = "voided_at") val voidedAt: Long? = null,
    @ColumnInfo(name = "void_reason") val voidReason: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** Parte de un pago aplicada a una pieza. Se revierte (no se borra) si la pieza se devuelve. */
@Entity(
    tableName = "payment_allocation",
    foreignKeys = [
        ForeignKey(entity = PaymentEntity::class, parentColumns = ["id"], childColumns = ["payment_id"]),
        ForeignKey(entity = SaleLineEntity::class, parentColumns = ["id"], childColumns = ["sale_line_id"]),
    ],
    indices = [Index("payment_id"), Index("sale_line_id"), Index("sale_id")],
)
data class PaymentAllocationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "payment_id") val paymentId: String,
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "sale_line_id") val saleLineId: String,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    @ColumnInfo(name = "reversed_at") val reversedAt: Long? = null,
)
