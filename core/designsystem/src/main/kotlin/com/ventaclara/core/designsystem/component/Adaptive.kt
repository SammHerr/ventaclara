package com.ventaclara.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/**
 * Coloca bloques en filas de igual ancho. El número de columnas depende del
 * ancho disponible y del tamaño de letra: con letra grande caben menos por fila.
 */
@Composable
fun ResponsiveTiles(
    minTileWidth: Dp,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    tiles: List<@Composable (Modifier) -> Unit>,
) {
    BoxWithConstraints(modifier) {
        val minWidth = minTileWidth.scaledByFont()
        val columns = ((maxWidth + spacing) / (minWidth + spacing)).toInt().coerceIn(1, tiles.size.coerceAtLeast(1))
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            tiles.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing), modifier = Modifier.height(IntrinsicSize.Min)) {
                    row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
