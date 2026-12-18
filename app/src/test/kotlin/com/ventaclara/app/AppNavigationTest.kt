package com.ventaclara.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import com.ventaclara.core.data.db.CatalogEntity
import com.ventaclara.core.data.db.CatalogItemEntity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.unit.Density
import com.ventaclara.app.navigation.VentaClaraApp
import com.ventaclara.core.designsystem.theme.VentaClaraTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.customer.CustomerDraft
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.VariantDraft
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pruebas de navegación y del flujo principal de la Fase 1, con letra normal y
 * con letra muy grande (×2, el máximo de Android 14+).
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = HiltTestApplication::class, qualifiers = "w400dp-h900dp")
class AppNavigationTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<HiltTestActivity>()

    @Inject lateinit var products: ProductRepository
    @Inject lateinit var customers: CustomerRepository
    @Inject lateinit var db: VentaClaraDatabase

    @Before
    fun setUp() {
        org.robolectric.shadows.ShadowLog.stream = System.out
        hilt.inject()
    }

    private fun launch(fontScale: Float) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VentaClaraTheme { VentaClaraApp() }
            }
        }
    }

    /** Room y DataStore trabajan en otros hilos: se espera a que aparezca el texto. */
    private fun waitForText(text: String, timeoutMs: Long = 10_000) {
        compose.waitUntil(timeoutMs) {
            compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `inicio muestra el saludo y las cinco secciones`() {
        launch(fontScale = 1f)
        compose.onNodeWithText("¡Hola!").assertIsDisplayed()
        listOf("Inicio", "Inventario", "Ventas", "Clientas", "Más").forEach {
            compose.onAllNodesWithText(it).onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun `se puede navegar a cada seccion con letra muy grande`() {
        launch(fontScale = 2f)
        compose.onNodeWithText("Clientas").performClick()
        waitForText("Tu libreta de clientas")
        compose.onAllNodesWithText("Ventas").onFirst().performClick()
        waitForText("Tus ventas")
        compose.onNodeWithText("Inventario").performClick()
        waitForText("Tu inventario está vacío")
        compose.onNodeWithText("Más").performClick()
        compose.onNodeWithText("Catálogos").performClick()
        waitForText("Importar catálogo")
        compose.onNodeWithText("Elegir PDF").assertIsDisplayed()
    }

    @Test
    fun `alta de producto con inventario inicial aparece en el inventario`() {
        launch(fontScale = 1f)
        compose.onNodeWithText("Inventario").performClick()
        waitForText("Tu inventario está vacío")
        compose.onNodeWithText("Agregar producto", useUnmergedTree = true).performClick()
        waitForText("Nuevo producto")
        compose.onNode(hasSetTextAction() and hasText("Nombre")).performTextInput("Collar cadena")
        compose.onNode(hasSetTextAction() and hasText("Código del catálogo (opcional)")).performTextInput("1026031")
        compose.onNode(hasSetTextAction() and hasText("Precio público")).performScrollTo().performTextInput("849")
        compose.onNode(hasSetTextAction() and hasText("Piezas que tienes hoy")).performScrollTo().performTextInput("3")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()
        try {
            waitForText("3 piezas")
        } catch (e: Throwable) {
            compose.onRoot(useUnmergedTree = true).printToLog("ALTA")
            throw e
        }
    }

    @Test
    fun `venta a credito con abono inicial y abono posterior`() {
        runBlocking {
            products.save(
                ProductDraft(
                    brandId = VentaClaraDatabase.NICE_BRAND_ID, name = "Collar cadena", publicPrice = Money.ofPesos(849),
                    variants = listOf(VariantDraft(initialStock = 2, cost = Money.ofPesos(552))),
                ),
            )
            customers.save(CustomerDraft(name = "Lupita", previousBalance = Money.ofPesos(300)))
        }
        launch(fontScale = 1f)
        compose.onNodeWithText("Clientas").performClick()
        waitForText("Lupita")
        compose.onNodeWithText("Lupita").performClick()
        waitForText("Registrar abono")
        compose.onNodeWithText("Nueva venta", useUnmergedTree = true).performClick()
        waitForText("Agregar pieza")
        compose.onNodeWithText("Agregar pieza", useUnmergedTree = true).performClick()
        waitForText("Collar cadena")
        compose.onAllNodesWithText("Collar cadena").onFirst().performClick()
        waitForText("Hay 2", timeoutMs = 10_000)
        compose.onNode(hasSetTextAction() and hasText("Abono inicial (opcional)")).performScrollTo().performTextInput("200")
        waitForText("Quedará debiendo $649.00")
        compose.onNodeWithText("Registrar venta").performScrollTo().performClick()
        waitForText("Venta #2")
        waitForText("$649.00")
        compose.onNodeWithText("Abonar a la venta", useUnmergedTree = true).performClick()
        waitForText("Cantidad que abona")
        compose.onNode(hasSetTextAction() and hasText("Cantidad que abona")).performTextInput("149")
        waitForText("Así se aplicará")
        compose.onNodeWithText("Registrar abono").performScrollTo().performClick()
        try {
            waitForText("$500.00")
        } catch (e: Throwable) {
            compose.onRoot(useUnmergedTree = true).printToLog("VENTA")
            throw e
        }
    }

    @Test
    fun `inicio recuerda respaldar y la pantalla de respaldo revisa los datos`() {
        runBlocking {
            products.save(
                ProductDraft(
                    brandId = VentaClaraDatabase.NICE_BRAND_ID, name = "Arete gota", publicPrice = Money.ofPesos(399),
                    variants = listOf(VariantDraft(initialStock = 1, cost = Money.ofPesos(260))),
                ),
            )
        }
        launch(fontScale = 2f)
        waitForText("Haz un respaldo")
        compose.onNodeWithText("Respaldar ahora").performScrollTo().performClick()
        waitForText("Crear respaldo")
        compose.onNodeWithText("Nunca", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Revisar").performScrollTo().performClick()
        waitForText("Todo cuadra. No se encontraron problemas.")
        compose.onNodeWithText("Elegir archivo").performScrollTo().assertIsDisplayed()
    }

    /** Catálogo ya importado (la lectura del PDF se prueba en core:data): revisar, corregir y pasar al inventario. */
    @Test
    fun `producto del catalogo se corrige y se agrega al inventario`() {
        runBlocking {
            val dao = db.catalogDao()
            dao.insertCatalog(
                CatalogEntity(
                    "cat1", VentaClaraDatabase.NICE_BRAND_ID, "1026", "NICE 1026 (octubre 2026)", "CAT_NICE_1026.pdf", "sha",
                    32, 481.9f, 623.6f, "nice.labels.v1", "catalogs/cat1.pdf", 1L,
                ),
            )
            dao.insertItems(
                listOf(
                    CatalogItemEntity(
                        "it1", "cat1", VentaClaraDatabase.NICE_BRAND_ID, "1026032L", "Aretes 1026032L", 3, false, null, "Poste", "",
                        31900, null, "Aretes", "", 0f, 0f, 1f, 1f, null, null, null, null, null, "NONE", "PENDING", false,
                        "1026032l aretes 1026032l poste aretes", 1L,
                    ),
                ),
            )
        }
        launch(fontScale = 1f)
        compose.onNodeWithText("Más").performClick()
        compose.onNodeWithText("Catálogos").performClick()
        waitForText("NICE 1026 (octubre 2026)")
        compose.onNodeWithText("NICE 1026 (octubre 2026)").performClick()
        waitForText("1026032L")
        compose.onAllNodesWithText("1026032L", useUnmergedTree = true).onFirst().performClick()
        waitForText("Agregar a mi inventario")
        compose.onNode(hasSetTextAction() and hasText("Aretes 1026032L")).performTextClearance()
        compose.onNode(hasSetTextAction() and hasText("Nombre")).performTextInput("Aretes bola dorada")
        compose.onNodeWithText("Guardar cambios").performScrollTo().performClick()
        waitForText("Cambios guardados.")
        compose.onNodeWithText("Agregar a mi inventario").performScrollTo().performClick()
        try { waitForText("Nuevo producto") } catch (e: Throwable) { compose.onRoot(useUnmergedTree = true).printToLog("CAT"); throw e }
        compose.onNode(hasSetTextAction() and hasText("Aretes bola dorada")).assertExists()
        compose.onNode(hasSetTextAction() and hasText("Piezas que tienes hoy")).performScrollTo().performTextInput("2")
        compose.onNodeWithText("Guardar").performScrollTo().performClick()
        waitForText("2 piezas")
        compose.onAllNodesWithText("Aretes bola dorada").onFirst().assertIsDisplayed()
    }
}
