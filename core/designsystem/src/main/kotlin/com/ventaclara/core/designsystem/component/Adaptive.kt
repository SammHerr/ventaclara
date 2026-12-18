package com.ventaclara.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Escala una medida en `dp` según el tamaño de letra del sistema.
 *
 * Se usa para el ancho mínimo de columnas en cuadrículas: con letra grande las
 * tarjetas necesitan más ancho, así que la cuadrícula muestra menos columnas en
 * lugar de recortar el texto. Se limita a ×2 para no desperdiciar pantalla.
 */
@Composable
fun Dp.scaledByFont(maxFactor: Float = 2f): Dp {
    val factor = LocalDensity.current.fontScale.coerceIn(1f, maxFactor)
    return this * factor
}
