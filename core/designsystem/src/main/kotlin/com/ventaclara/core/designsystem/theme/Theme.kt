package com.ventaclara.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal val LightColors: ColorScheme = lightColorScheme(
    primary = PlumLight, onPrimary = OnPlumLight,
    primaryContainer = PlumContainerLight, onPrimaryContainer = OnPlumContainerLight,
    secondary = GoldLight, onSecondary = OnGoldLight,
    secondaryContainer = GoldContainerLight, onSecondaryContainer = OnGoldContainerLight,
    tertiary = TealLight, onTertiary = OnTealLight,
    tertiaryContainer = TealContainerLight, onTertiaryContainer = OnTealContainerLight,
    error = ErrorLight, onError = OnErrorLight,
    errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
    background = SurfaceLight, onBackground = OnSurfaceLight,
    surface = SurfaceLight, onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight, onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight, outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    inverseSurface = InverseSurfaceLight, inverseOnSurface = InverseOnSurfaceLight,
    inversePrimary = InversePrimaryLight,
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = PlumDark, onPrimary = OnPlumDark,
    primaryContainer = PlumContainerDark, onPrimaryContainer = OnPlumContainerDark,
    secondary = GoldDark, onSecondary = OnGoldDark,
    secondaryContainer = GoldContainerDark, onSecondaryContainer = OnGoldContainerDark,
    tertiary = TealDark, onTertiary = OnTealDark,
    tertiaryContainer = TealContainerDark, onTertiaryContainer = OnTealContainerDark,
    error = ErrorDark, onError = OnErrorDark,
    errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
    background = SurfaceDark, onBackground = OnSurfaceDark,
    surface = SurfaceDark, onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark, onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark, outlineVariant = OutlineVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    inverseSurface = InverseSurfaceDark, inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = InversePrimaryDark,
)

/**
 * Colores con significado de negocio. Siempre se acompañan de texto o ícono:
 * el color nunca es la única señal (accesibilidad para daltonismo).
 */
@Immutable
data class StatusColors(
    val debt: Color,
    val onDebt: Color,
    val debtContainer: Color,
    val onDebtContainer: Color,
    val paid: Color,
    val onPaid: Color,
    val paidContainer: Color,
    val onPaidContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

private fun statusColorsFrom(scheme: ColorScheme) = StatusColors(
    debt = scheme.error, onDebt = scheme.onError,
    debtContainer = scheme.errorContainer, onDebtContainer = scheme.onErrorContainer,
    paid = scheme.tertiary, onPaid = scheme.onTertiary,
    paidContainer = scheme.tertiaryContainer, onPaidContainer = scheme.onTertiaryContainer,
    warningContainer = scheme.secondaryContainer, onWarningContainer = scheme.onSecondaryContainer,
)

val LocalStatusColors = staticCompositionLocalOf { statusColorsFrom(LightColors) }

/** Preferencia de apariencia elegida por la vendedora. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Tema de la app. No se usan "colores dinámicos" del sistema para que la
 * identidad visual y el contraste revisado sean los mismos en todos los teléfonos.
 */
@Composable
fun VentaClaraTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = if (dark) DarkColors else LightColors
    CompositionLocalProvider(LocalStatusColors provides statusColorsFrom(scheme)) {
        MaterialTheme(
            colorScheme = scheme,
            typography = VentaClaraTypography,
            shapes = VentaClaraShapes,
            content = content,
        )
    }
}

/** Acceso cómodo: `VentaClaraTheme.status.debt`. */
object VentaClaraTheme {
    val status: StatusColors
        @Composable get() = LocalStatusColors.current
}
