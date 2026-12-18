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
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.unit.Density
import com.ventaclara.app.navigation.VentaClaraApp
import com.ventaclara.core.designsystem.theme.VentaClaraTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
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
        compose.onNodeWithText("Tu libreta de clientas").assertIsDisplayed()
        compose.onNodeWithText("Ventas").performClick()
        compose.onNodeWithText("Tus ventas").assertIsDisplayed()
        compose.onNodeWithText("Inventario").performClick()
        waitForText("Tu inventario está vacío")
        compose.onNodeWithText("Más").performClick()
        compose.onNodeWithText("Catálogos").performClick()
        compose.onNodeWithText("Próximamente · Fase 4").assertIsDisplayed()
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
}
