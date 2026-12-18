package com.ventaclara.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ventaclara.core.designsystem.theme.VentaClaraTheme
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat

/**
 * Etiqueta de saldo con el lenguaje de la libreta: "Debe $800.00" o "Pagado".
 * Usa color + ícono + texto, nunca solo color.
 */
@Composable
fun BalanceBadge(balance: Money, modifier: Modifier = Modifier) {
    val status = VentaClaraTheme.status
    val pending = balance.isPositive
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (pending) status.debtContainer else status.paidContainer,
        contentColor = if (pending) status.onDebtContainer else status.onPaidContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                if (pending) Icons.Outlined.Schedule else Icons.Outlined.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                if (pending) "Debe ${MoneyFormat.format(balance)}" else "Pagado",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Preview
@Composable
private fun BalanceBadgePreview() {
    VentaClaraTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BalanceBadge(Money.ofPesos(800))
            BalanceBadge(Money.ZERO)
        }
    }
}
