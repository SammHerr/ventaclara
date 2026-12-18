package com.ventaclara.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.VentaClaraTheme
import com.ventaclara.core.designsystem.theme.colors

/**
 * Bloque de color con un indicador (p. ej. "Ganancia del mes · $3,200.00").
 *
 * Cada indicador usa un [Tone] de la paleta según su significado. No tiene altura
 * fija: crece con el tamaño de letra y el texto puede ocupar varias líneas.
 */
@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = tone.colors()
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = colors.accent) {
                    Box(Modifier.padding(8.dp)) {
                        Icon(icon, contentDescription = null, tint = colors.container, modifier = Modifier.size(20.dp))
                    }
                }
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, color = colors.onContainer)
            if (supportingText != null) {
                Text(supportingText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val cardModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 120.dp)
        .semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(title, value, supportingText).joinToString(". ")
        }
    val cardColors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer)
    if (onClick != null) {
        Card(onClick = onClick, modifier = cardModifier, colors = cardColors, shape = MaterialTheme.shapes.large) { content() }
    } else {
        Card(modifier = cardModifier, colors = cardColors, shape = MaterialTheme.shapes.large) { content() }
    }
}

@Preview(name = "Letra normal")
@Preview(name = "Letra muy grande", fontScale = 2f)
@Composable
private fun StatCardPreview() {
    VentaClaraTheme {
        StatCard("Por cobrar", "$3,200.00", Icons.Outlined.AccountBalanceWallet, Tone.PLUM, supportingText = "4 clientas")
    }
}
