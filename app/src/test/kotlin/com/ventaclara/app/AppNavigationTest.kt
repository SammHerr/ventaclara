package com.ventaclara.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import com.ventaclara.app.navigation.VentaClaraApp
import com.ventaclara.core.designsystem.theme.VentaClaraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pruebas de la navegación principal con letra normal y con letra muy grande
 * (fontScale 2.0, el máximo de Android 14+), para asegurar que nada queda inaccesible.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AppNavigationTest {

    @get:Rule
    val compose = createComposeRule()

    private fun launch(fontScale: Float) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VentaClaraTheme { VentaClaraApp() }
            }
        }
    }

    @Test
    fun `inicio muestra resumen y las cinco secciones`() {
        launch(fontScale = 1f)
        compose.onNodeWithText("¡Hola!").assertIsDisplayed()
        listOf("Inicio", "Catálogo", "Ventas", "Clientas", "Más").forEach {
            compose.onAllNodesWithText(it).onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun `se puede navegar a cada seccion con letra muy grande`() {
        launch(fontScale = 2f)
        compose.onNodeWithText("Clientas").performClick()
        compose.onNodeWithText("Tu libreta de clientas").assertIsDisplayed()
        compose.onNodeWithText("Catálogo").performClick()
        compose.onNodeWithText("Tus catálogos digitales").assertIsDisplayed()
        compose.onNodeWithText("Ventas").performClick()
        compose.onNodeWithText("Tus ventas").assertIsDisplayed()
        compose.onNodeWithText("Más").performClick()
        compose.onNodeWithText("Inventario").performClick()
        compose.onNodeWithText("Próximamente · Fase 1").assertIsDisplayed()
    }
}
