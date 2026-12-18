package com.ventaclara.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Tonos para los bloques de color del tablero e indicadores.
 * Cada tono trae fondo (container), texto (onContainer) y acento (íconos y cifras),
 * con contraste AA en claro y oscuro.
 *
 * Se asignan por significado, siempre igual en toda la app:
 * - PLUM: dinero por cobrar / acciones principales
 * - GOLD: ventas
 * - TEAL: ganancias y valores positivos
 * - LAVENDER: inventario
 * - PEACH: avisos (por agotarse)
 * - ROSE: alertas (agotados, deudas vencidas)
 */
enum class Tone { PLUM, GOLD, TEAL, LAVENDER, PEACH, ROSE }

@Immutable
data class ToneColors(val container: Color, val onContainer: Color, val accent: Color)

private val lightTones = mapOf(
    Tone.PLUM to ToneColors(Color(0xFFFFD7F0), Color(0xFF33002B), Color(0xFF7B3F6E)),
    Tone.GOLD to ToneColors(Color(0xFFFFDEA6), Color(0xFF271900), Color(0xFF7A5A1E)),
    Tone.TEAL to ToneColors(Color(0xFFA6F2DD), Color(0xFF00201A), Color(0xFF1F6A5B)),
    Tone.LAVENDER to ToneColors(Color(0xFFECDCFF), Color(0xFF25005A), Color(0xFF6B4FA0)),
    Tone.PEACH to ToneColors(Color(0xFFFFDBCC), Color(0xFF351000), Color(0xFF9A4521)),
    Tone.ROSE to ToneColors(Color(0xFFFFDAD6), Color(0xFF410002), Color(0xFFBA1A1A)),
)

private val darkTones = mapOf(
    Tone.PLUM to ToneColors(Color(0xFF622858), Color(0xFFFFD7F0), Color(0xFFEDB1DB)),
    Tone.GOLD to ToneColors(Color(0xFF5D4208), Color(0xFFFFDEA6), Color(0xFFEBC17A)),
    Tone.TEAL to ToneColors(Color(0xFF005143), Color(0xFFA6F2DD), Color(0xFF8AD5C1)),
    Tone.LAVENDER to ToneColors(Color(0xFF4A3577), Color(0xFFECDCFF), Color(0xFFD4BBFF)),
    Tone.PEACH to ToneColors(Color(0xFF7A2F0B), Color(0xFFFFDBCC), Color(0xFFFFB595)),
    Tone.ROSE to ToneColors(Color(0xFF93000A), Color(0xFFFFDAD6), Color(0xFFFFB4AB)),
)

/** Colores del tono según el tema activo (claro u oscuro). */
@Composable
fun Tone.colors(): ToneColors {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return (if (dark) darkTones else lightTones).getValue(this)
}

/** Para vistas previas y pruebas. */
fun Tone.colors(dark: Boolean): ToneColors = (if (dark) darkTones else lightTones).getValue(this)

