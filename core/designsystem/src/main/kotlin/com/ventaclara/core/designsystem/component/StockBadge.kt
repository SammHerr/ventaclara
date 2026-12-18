package com.ventaclara.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.product.StockStatus

/** Etiqueta de existencias: "3 piezas", "Quedan 1", "Agotado". Color + ícono + texto. */
@Composable
fun StockBadge(status: StockStatus, stock: Int, modifier: Modifier = Modifier) {
    val (tone, icon, text) = when (status) {
        StockStatus.OUT -> Triple(Tone.ROSE, Icons.Outlined.ErrorOutline, "Agotado")
        StockStatus.LOW -> Triple(Tone.PEACH, Icons.Outlined.WarningAmber, "Quedan $stock")
        StockStatus.AVAILABLE -> Triple(Tone.TEAL, Icons.Outlined.CheckCircle, if (stock == 1) "1 pieza" else "$stock piezas")
    }
    val colors = tone.colors()
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = colors.container, contentColor = colors.onContainer) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.accent)
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}
