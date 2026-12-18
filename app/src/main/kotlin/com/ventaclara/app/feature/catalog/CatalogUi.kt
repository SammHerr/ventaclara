package com.ventaclara.app.feature.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.display
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.catalog.CatalogItem
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.ReviewLevel
import java.io.File

/**
 * Foto recortada del catálogo sobre fondo blanco, completa (sin recortar más),
 * como se ve en el catálogo impreso.
 */
@Composable
fun CatalogPhoto(photoPath: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val file = remember(photoPath) { photoPath?.let { File(context.filesDir, it) } }
    val tone = Tone.LAVENDER.colors()
    Box(
        modifier = modifier.clip(MaterialTheme.shapes.medium).background(if (file != null) Color.White else tone.container),
        contentAlignment = Alignment.Center,
    ) {
        if (file != null) {
            AsyncImage(model = file, contentDescription = contentDescription, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Diamond, null, tint = tone.accent, modifier = Modifier.fillMaxSize(0.4f))
        }
    }
}

/** Estado de revisión: color + ícono + texto (nunca solo color). */
data class StatusLook(val tone: Tone, val icon: ImageVector, val label: Int)

fun CatalogItem.statusLook(): StatusLook = when (status) {
    ItemStatus.ACCEPTED -> StatusLook(Tone.TEAL, Icons.Outlined.CheckCircle, R.string.catalog_status_accepted)
    ItemStatus.DISCARDED -> StatusLook(Tone.LAVENDER, Icons.Outlined.RemoveCircleOutline, R.string.catalog_status_discarded)
    ItemStatus.PENDING -> when (reviewLevel) {
        ReviewLevel.READY -> StatusLook(Tone.TEAL, Icons.Outlined.CheckCircle, R.string.catalog_review_ready)
        ReviewLevel.CHECK -> StatusLook(Tone.PEACH, Icons.Outlined.WarningAmber, R.string.catalog_review_check)
        ReviewLevel.MISSING -> StatusLook(Tone.ROSE, Icons.Outlined.ErrorOutline, R.string.catalog_review_missing)
    }
}

@Composable
fun StatusPill(look: StatusLook, modifier: Modifier = Modifier) {
    val colors = look.tone.colors()
    Surface(modifier = modifier, shape = MaterialTheme.shapes.small, color = colors.container, contentColor = colors.onContainer) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(look.icon, null, tint = colors.accent, modifier = Modifier.size(16.dp))
            Text(stringResource(look.label), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Tarjeta de un producto detectado (cuadrícula de revisión y resultados de búsqueda). */
@Composable
fun CatalogItemCard(item: CatalogItem, onClick: () -> Unit, modifier: Modifier = Modifier, showCatalog: Boolean = false) {
    val look = item.statusLook()
    val description = listOfNotNull(item.code, item.name, item.publicPrice?.display(), stringResource(look.label)).joinToString(". ")
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Box {
            CatalogPhoto(item.photoPath, null, Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp))
            StatusPill(look, Modifier.padding(12.dp).align(Alignment.TopStart))
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.code, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.attributes.isNotBlank()) {
                Text(
                    item.attributes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(item.publicPrice.display(), style = MaterialTheme.typography.titleMedium)
            if (item.priceChanged) {
                Text(
                    stringResource(R.string.catalog_price_changed, item.previousPrice.display()),
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showCatalog) {
                Text(
                    stringResource(R.string.catalog_item_page, item.catalogTitle, item.page),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.inventoryProductId != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Inventory2, null, tint = Tone.LAVENDER.colors().accent, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.catalog_in_inventory), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        placeholder = { Text(hint) },
        label = null,
    )
}
