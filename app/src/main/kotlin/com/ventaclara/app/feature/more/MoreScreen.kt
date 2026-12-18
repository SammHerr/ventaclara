package com.ventaclara.app.feature.more

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import com.ventaclara.app.R

private data class MoreEntry(val title: Int, val subtitle: Int, val icon: ImageVector, val onClick: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onOpenInventory: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val entries = listOf(
        MoreEntry(R.string.inventory_title, R.string.inventory_empty_body, Icons.Outlined.Inventory2, onOpenInventory),
        MoreEntry(R.string.orders_title, R.string.orders_empty_body, Icons.Outlined.LocalShipping, onOpenOrders),
        MoreEntry(R.string.reports_title, R.string.reports_empty_body, Icons.Outlined.Insights, onOpenReports),
        MoreEntry(R.string.backup_title, R.string.backup_empty_body, Icons.Outlined.CloudUpload, onOpenBackup),
        MoreEntry(R.string.settings_title, R.string.settings_subtitle, Icons.Outlined.Settings, onOpenSettings),
    )
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.more_title)) }) }) { padding ->
        LazyColumn(modifier = Modifier.padding(padding)) {
            items(entries) { entry ->
                ListItem(
                    modifier = Modifier.clickable(onClick = entry.onClick),
                    supportingContent = { Text(stringResource(entry.subtitle)) },
                    leadingContent = { Icon(entry.icon, contentDescription = null) },
                    trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
                ) {
                    Text(stringResource(entry.title))
                }
                HorizontalDivider()
            }
        }
    }
}
