package com.ventaclara.app.feature.catalog

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.formatDateTime
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.scaledByFont
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.catalog.Catalog
import com.ventaclara.core.domain.catalog.ImportError
import com.ventaclara.core.domain.catalog.ImportState
import com.ventaclara.core.domain.catalog.ItemFilter

/* ---------- Catálogos: importar, buscar y lista ---------- */

@Composable
fun CatalogScreen(
    onBack: () -> Unit,
    onOpenCatalog: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    viewModel: CatalogsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { viewModel.import(it) }
    CatalogContent(
        state = state,
        onBack = onBack,
        onImport = { picker.launch(arrayOf("application/pdf")) },
        onQuery = viewModel::setQuery,
        onOpenCatalog = onOpenCatalog,
        onOpenItem = onOpenItem,
        onReviewImported = { id -> viewModel.acknowledgeImport(); onOpenCatalog(id) },
        onDismissImport = viewModel::acknowledgeImport,
        onDelete = viewModel::delete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogContent(
    state: CatalogsUiState,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onQuery: (String) -> Unit,
    onOpenCatalog: (String) -> Unit,
    onOpenItem: (String) -> Unit,
    onReviewImported: (String) -> Unit,
    onDismissImport: () -> Unit,
    onDelete: (String) -> Unit,
) {
    var toDelete by remember { mutableStateOf<Catalog?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_catalog)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp.scaledByFont()),
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            item(span = full) {
                SearchField(state.query, onQuery, stringResource(R.string.catalog_search_hint))
            }
            if (state.query.isNotBlank()) {
                if (state.results.isEmpty()) {
                    item(span = full) { Text(stringResource(R.string.catalog_search_empty), style = MaterialTheme.typography.bodyLarge) }
                }
                items(state.results, key = { it.id }) { item ->
                    CatalogItemCard(item, onClick = { onOpenItem(item.id) }, showCatalog = true)
                }
            } else {
                item(span = full) { ImportCard(state.import, onImport, onReviewImported, onDismissImport) }
                item(span = full) { SectionHeader(stringResource(R.string.catalog_list_title)) }
                if (state.loaded && state.catalogs.isEmpty()) {
                    item(span = full) {
                        Text(
                            stringResource(R.string.catalog_list_empty), style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(state.catalogs, key = { it.id }, span = { full() }) { catalog ->
                    CatalogCard(catalog, onClick = { onOpenCatalog(catalog.id) }, onDelete = { toDelete = catalog })
                }
            }
        }
    }
    toDelete?.let { catalog ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            icon = { Icon(Icons.Outlined.DeleteOutline, null) },
            title = { Text(stringResource(R.string.catalog_delete_title)) },
            text = { Text(catalog.title + "\n\n" + stringResource(R.string.catalog_delete_body)) },
            confirmButton = { TextButton(onClick = { onDelete(catalog.id); toDelete = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ImportCard(state: ImportState, onImport: () -> Unit, onReview: (String) -> Unit, onDismiss: () -> Unit) {
    val failed = state is ImportState.Failed
    val colors = (if (failed) Tone.ROSE else Tone.GOLD).colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = MaterialTheme.shapes.medium, color = colors.accent) {
                    Icon(
                        if (failed) Icons.Outlined.ErrorOutline else Icons.Outlined.PictureAsPdf, null,
                        tint = colors.container, modifier = Modifier.padding(8.dp).size(24.dp),
                    )
                }
                Text(
                    stringResource(R.string.catalog_import_title), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            when (state) {
                ImportState.Idle -> {
                    Text(stringResource(R.string.catalog_import_body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onImport) { Text(stringResource(R.string.catalog_import_action)) }
                }
                is ImportState.Reading -> Progress(stringResource(R.string.catalog_import_reading, state.fileName), null)
                is ImportState.Photos -> Progress(
                    stringResource(R.string.catalog_import_photos, state.page, state.pages),
                    state.page.toFloat() / state.pages,
                )
                is ImportState.Done -> {
                    Text(
                        if (state.alreadyImported) {
                            stringResource(R.string.catalog_import_already)
                        } else {
                            pluralStringResource(R.plurals.catalog_import_done, state.items, state.items)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onReview(state.catalogId) }) { Text(stringResource(R.string.catalog_import_review)) }
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.catalog_import_action)) }
                    }
                }
                is ImportState.Failed -> {
                    Text(
                        when (val e = state.error) {
                            ImportError.NotAPdf -> stringResource(R.string.catalog_import_not_pdf)
                            ImportError.NoProducts -> stringResource(R.string.catalog_import_no_products)
                            is ImportError.Failed -> stringResource(R.string.catalog_import_failed, e.reason)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(onClick = { onDismiss(); onImport() }) { Text(stringResource(R.string.catalog_import_action)) }
                }
            }
        }
    }
}

@Composable
private fun Progress(text: String, fraction: Float?) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
    if (fraction == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    }
    Text(stringResource(R.string.catalog_import_keep), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun CatalogCard(catalog: Catalog, onClick: () -> Unit, onDelete: () -> Unit) {
    val tone = Tone.LAVENDER.colors()
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.medium, color = tone.container) {
                Icon(Icons.Outlined.AutoStories, null, tint = tone.accent, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(catalog.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    pluralStringResource(R.plurals.catalog_items, catalog.itemCount, catalog.itemCount) + " · " +
                        pluralStringResource(R.plurals.catalog_pages, catalog.pageCount, catalog.pageCount),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    formatDateTime(catalog.importedAt), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (catalog.pendingCount > 0) {
                    Text(
                        pluralStringResource(R.plurals.catalog_pending, catalog.pendingCount, catalog.pendingCount),
                        style = MaterialTheme.typography.labelLarge, color = Tone.PEACH.colors().accent,
                    )
                } else {
                    Text(stringResource(R.string.catalog_all_reviewed), style = MaterialTheme.typography.labelLarge, color = Tone.TEAL.colors().accent)
                }
            }
            Column {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.catalog_more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.catalog_delete)) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
}

/* ---------- Revisión de un catálogo ---------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogDetailScreen(onBack: () -> Unit, onOpenItem: (String) -> Unit, viewModel: CatalogDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val acceptedText = state.acceptedMessage?.let { pluralStringResource(R.plurals.catalog_accepted_count, it, it) }
    LaunchedEffect(acceptedText) {
        if (acceptedText != null) {
            snackbar.showSnackbar(acceptedText)
            viewModel.messageShown()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.catalog?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp.scaledByFont()),
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ItemFilter.PENDING to R.string.catalog_filter_pending,
                            ItemFilter.ACCEPTED to R.string.catalog_filter_accepted,
                            ItemFilter.ALL to R.string.catalog_filter_all,
                            ItemFilter.DISCARDED to R.string.catalog_filter_discarded,
                        ).forEach { (f, label) ->
                            FilterChip(state.filter == f, { viewModel.setFilter(f) }, { Text(stringResource(label)) })
                        }
                    }
                    SearchField(state.query, viewModel::setQuery, stringResource(R.string.catalog_items_search))
                    Text(
                        stringResource(R.string.catalog_review_help), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.readyCount > 0) {
                        FilledTonalButton(onClick = viewModel::acceptReady, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(pluralStringResource(R.plurals.catalog_accept_ready, state.readyCount, state.readyCount))
                        }
                    }
                }
            }
            if (state.loaded && state.items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.catalog_items_empty), style = MaterialTheme.typography.bodyLarge)
                }
            }
            items(state.items, key = { it.id }) { item -> CatalogItemCard(item, onClick = { onOpenItem(item.id) }) }
        }
    }
}
