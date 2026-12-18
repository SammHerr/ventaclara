package com.ventaclara.core.data

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.repository.CustomerRepositoryImpl
import com.ventaclara.core.data.repository.InventoryRepositoryImpl
import com.ventaclara.core.data.repository.ProductRepositoryImpl
import com.ventaclara.core.data.repository.SalesRepositoryImpl
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.customer.CustomerError
import com.ventaclara.core.domain.customer.CustomerFilter
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.VariantDraft
import com.ventaclara.core.domain.sales.AllocationStrategy
import com.ventaclara.core.domain.sales.BalanceStatus
import com.ventaclara.core.domain.sales.PaymentError
import com.ventaclara.core.domain.sales.PaymentMethod
import com.ventaclara.core.domain.sales.PaymentRequest
import com.ventaclara.core.domain.sales.PaymentTarget
import com.ventaclara.core.domain.sales.SaleDraft
import com.ventaclara.core.domain.sales.SaleError
import com.ventaclara.core.domain.sales.SaleLineDraft
import com.ventaclara.core.domain.sales.SaleType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SalesRepositoryTest {

    private lateinit var db: VentaClaraDatabase
    private lateinit var products: ProductRepositoryImpl
    private lateinit var customers: CustomerRepositoryImpl
    private lateinit var sales: SalesRepositoryImpl
    private val clock = FakeClock()

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        val ids = SequentialIds()
        products = ProductRepositoryImpl(db, clock, ids)
        customers = CustomerRepositoryImpl(db, clock, ids)
        sales = SalesRepositoryImpl(db, clock, ids)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun product(name: String, price: Long, cost: Long, stock: Int): Pair<String, String> {
        val id = (products.save(
            ProductDraft(
                brandId = VentaClaraDatabase.NICE_BRAND_ID, name = name, publicPrice = Money.ofPesos(price),
                variants = listOf(VariantDraft(initialStock = stock, cost = Money.ofPesos(cost))),
            ),
        ) as Outcome.Success).value
        val variantId = products.observeProduct(id).first()!!.variants.single().id
        return id to variantId
    }

    private suspend fun customer(name: String = "Lupita", previous: Long = 0): String =
        (customers.save(CustomerDraft(name = name, previousBalance = Money.ofPesos(previous))) as Outcome.Success).value

    private fun line(ids: Pair<String, String>, name: String, price: Long, cost: Long, qty: Int = 1, available: Int = 99) =
        SaleLineDraft(ids.first, ids.second, name, null, "Única", qty, Money.ofPesos(price), Money.ofPesos(price),
            Money.ZERO, Money.ofPesos(cost), available)

    private suspend fun stockOf(productId: String) = products.observeProduct(productId).first()!!.totalStock

    /** Escenario del README §16.1: collar $600 y aretes $400 a crédito. */
    private suspend fun creditSale(customerId: String): Triple<String, Pair<String, String>, Pair<String, String>> {
        val collar = product("Collar", 600, 390, 3)
        val aretes = product("Aretes", 400, 260, 2)
        val saleId = "venta-1"
        val result = sales.createSale(
            SaleDraft(customerId, SaleType.CREDIT, listOf(line(collar, "Collar", 600, 390), line(aretes, "Aretes", 400, 260)),
                soldAt = clock.now()),
            saleId,
        )
        assertThat(result).isEqualTo(Outcome.Success(saleId))
        return Triple(saleId, collar, aretes)
    }

    @Test
    fun `venta a credito descuenta inventario y deja la deuda completa`() = runTest {
        val lupita = customer()
        val (saleId, collar, aretes) = creditSale(lupita)

        assertThat(stockOf(collar.first)).isEqualTo(2)
        assertThat(stockOf(aretes.first)).isEqualTo(1)
        val sale = sales.observeSale(saleId).first()!!
        assertThat(sale.folio).isEqualTo(1)
        assertThat(sale.total).isEqualTo(Money.ofPesos(1_000))
        assertThat(sale.status).isEqualTo(BalanceStatus.PENDING)
        assertThat(sale.profit).isEqualTo(Money.ofPesos(350))
        assertThat(customers.observeBalance(lupita).first()).isEqualTo(Money.ofPesos(1_000))
        assertThat(db.movementDao().countInconsistentVariants()).isEqualTo(0)
    }

    @Test
    fun `abono a una pieza y abono general proporcional`() = runTest {
        val lupita = customer()
        val (saleId) = creditSale(lupita)
        val collarLine = sales.observeSale(saleId).first()!!.lines.first { it.name == "Collar" }

        sales.recordPayment(
            PaymentRequest("pago-1", PaymentTarget.Line(collarLine.id), Money.ofPesos(200), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        var sale = sales.observeSale(saleId).first()!!
        assertThat(sale.lines.map { it.balance }).containsExactly(Money.ofPesos(400), Money.ofPesos(400)).inOrder()
        assertThat(sale.balance).isEqualTo(Money.ofPesos(800))
        assertThat(sale.status).isEqualTo(BalanceStatus.PARTIAL)

        sales.recordPayment(
            PaymentRequest("pago-2", PaymentTarget.Sale(saleId), Money.ofPesos(300), PaymentMethod.TRANSFER, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        sale = sales.observeSale(saleId).first()!!
        assertThat(sale.lines.map { it.balance }).containsExactly(Money.ofPesos(250), Money.ofPesos(250)).inOrder()
        assertThat(sales.observePayments(customerId = lupita).first()).hasSize(2)
    }

    @Test
    fun `doble toque no crea dos pagos y no se permite sobrepago`() = runTest {
        val lupita = customer()
        val (saleId) = creditSale(lupita)
        val request = PaymentRequest("pago-x", PaymentTarget.Sale(saleId), Money.ofPesos(100), PaymentMethod.CASH, clock.now())
        sales.recordPayment(request, AllocationStrategy.PROPORTIONAL)
        sales.recordPayment(request, AllocationStrategy.PROPORTIONAL)
        assertThat(sales.observePayments(saleId = saleId).first()).hasSize(1)

        val over = sales.recordPayment(
            PaymentRequest("pago-y", PaymentTarget.Sale(saleId), Money.ofPesos(901), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        assertThat(over).isEqualTo(Outcome.Failure(listOf(PaymentError.ExceedsBalance(Money.ofPesos(900)))))
    }

    @Test
    fun `anular un abono regresa la deuda`() = runTest {
        val lupita = customer()
        val (saleId) = creditSale(lupita)
        sales.recordPayment(
            PaymentRequest("pago-1", PaymentTarget.Customer(lupita), Money.ofPesos(1_000), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        assertThat(sales.observeSale(saleId).first()!!.status).isEqualTo(BalanceStatus.PAID)
        sales.voidPayment("pago-1", "Se capturó dos veces")
        assertThat(sales.observeSale(saleId).first()!!.status).isEqualTo(BalanceStatus.PENDING)
        val payment = sales.observePayments(customerId = lupita).first().single()
        assertThat(payment.isVoided).isTrue()
        assertThat(payment.voidReason).isEqualTo("Se capturó dos veces")
    }

    @Test
    fun `abono a la deuda total paga primero el saldo anterior`() = runTest {
        val lupita = customer(previous = 500)
        val (saleId) = creditSale(lupita)
        assertThat(customers.observeBalance(lupita).first()).isEqualTo(Money.ofPesos(1_500))

        sales.recordPayment(
            PaymentRequest("pago-1", PaymentTarget.Customer(lupita), Money.ofPesos(700), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        val all = sales.observeSales(lupita, onlyOpen = false).first()
        assertThat(all.first { it.type == SaleType.PREVIOUS_BALANCE }.status).isEqualTo(BalanceStatus.PAID)
        assertThat(sales.observeSale(saleId).first()!!.balance).isEqualTo(Money.ofPesos(800))
        assertThat(customers.observeCustomers("", CustomerFilter.WITH_DEBT).first().single().balance)
            .isEqualTo(Money.ofPesos(800))
    }

    @Test
    fun `devolver una pieza la regresa al inventario y revierte su abono`() = runTest {
        val lupita = customer()
        val (saleId, collar) = creditSale(lupita)
        sales.recordPayment(
            PaymentRequest("pago-1", PaymentTarget.Sale(saleId), Money.ofPesos(500), PaymentMethod.CASH, clock.now()),
            AllocationStrategy.PROPORTIONAL,
        )
        val collarLine = sales.observeSale(saleId).first()!!.lines.first { it.name == "Collar" }
        sales.returnLine(collarLine.id, restock = true)

        assertThat(stockOf(collar.first)).isEqualTo(3)
        val sale = sales.observeSale(saleId).first()!!
        assertThat(sale.total).isEqualTo(Money.ofPesos(400))
        assertThat(sale.balance).isEqualTo(Money.ofPesos(200)) // aretes: 400 − 200 abonados
        val payment = sales.observePayments(saleId = saleId).first().single()
        assertThat(payment.refunded).isEqualTo(Money.ofPesos(300))
        assertThat(db.movementDao().countInconsistentVariants()).isEqualTo(0)
    }

    @Test
    fun `cancelar venta repone todo y deja la deuda en cero`() = runTest {
        val lupita = customer()
        val (saleId, collar, aretes) = creditSale(lupita)
        sales.cancelSale(saleId, restock = true)
        assertThat(stockOf(collar.first)).isEqualTo(3)
        assertThat(stockOf(aretes.first)).isEqualTo(2)
        assertThat(sales.observeSale(saleId).first()!!.status).isEqualTo(BalanceStatus.CANCELLED)
        assertThat(customers.observeBalance(lupita).first()).isEqualTo(Money.ZERO)
    }

    @Test
    fun `venta de contado sin clienta queda pagada y cuenta en el mes`() = runTest {
        val collar = product("Collar", 600, 390, 3)
        val from = clock.now()
        sales.createSale(SaleDraft(null, SaleType.CASH, listOf(line(collar, "Collar", 600, 390, qty = 2)), soldAt = clock.now()), "v-cash")
        val sale = sales.observeSale("v-cash").first()!!
        assertThat(sale.status).isEqualTo(BalanceStatus.PAID)
        val period = sales.observePeriod(from, clock.now() + 1).first()
        assertThat(period.sold).isEqualTo(Money.ofPesos(1_200))
        assertThat(period.profit).isEqualTo(Money.ofPesos(420))
        assertThat(period.collected).isEqualTo(Money.ofPesos(1_200))
        assertThat(period.saleCount).isEqualTo(1)
    }

    @Test
    fun `no se vende mas de lo que hay y credito exige clienta`() = runTest {
        val collar = product("Collar", 600, 390, 1)
        val result = sales.createSale(
            SaleDraft(null, SaleType.CREDIT, listOf(line(collar, "Collar", 600, 390, qty = 2)), soldAt = clock.now()), "v",
        )
        assertThat((result as Outcome.Failure).errors).containsExactly(
            SaleError.CustomerRequiredForCredit, SaleError.InsufficientStock(0, 1),
        )
        assertThat(stockOf(collar.first)).isEqualTo(1)
    }

    @Test
    fun `numero de clienta no se repite`() = runTest {
        customers.save(CustomerDraft(name = "Ana", number = "12"))
        val dup = customers.save(CustomerDraft(name = "Bety", number = "12"))
        assertThat((dup as Outcome.Failure).errors).containsExactly(CustomerError.DuplicateNumber)
    }
}
