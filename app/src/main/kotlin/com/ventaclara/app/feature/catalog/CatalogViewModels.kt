package com.ventaclara.app.feature.catalog

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.feature.common.toInput
import com.ventaclara.app.navigation.CatalogCropRoute
import com.ventaclara.app.navigation.CatalogDetailRoute
import com.ventaclara.app.navigation.CatalogItemRoute
import com.ventaclara.core.data.catalog.CatalogImporter
import com.ventaclara.core.domain.CatalogSetupRepository
import com.ventaclara.core.domain.catalog.Catalog
import com.ventaclara.core.domain.catalog.CatalogItem
import com.ventaclara.core.domain.catalog.CatalogItemEdit
import com.ventaclara.core.domain.catalog.CatalogRepository
import com.ventaclara.core.domain.catalog.ImportState
import com.ventaclara.core.domain.catalog.ItemFilter
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.PageRect
import com.ventaclara.core.domain.money.MoneyFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT = 5_000L

/* ---------- Lista de catálogos, importación y búsqueda ---------- */

data class CatalogsUiState(
    val catalogs: List<Catalog> = emptyList(),
    val query: String = "",
    val results: List<CatalogItem> = emptyList(),
    val import: ImportState = ImportState.Idle,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class CatalogsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: CatalogRepository,
    private val importer: CatalogImporter,
) : ViewModel() {
    private val query = MutableStateFlow("")

    private val results = query.debounce(200).flatMapLatest { q ->
        if (q.isBlank()) flowOf(emptyList()) else repository.search(q.trim())
    }

    val state: StateFlow<CatalogsUiState> = combine(repository.observeCatalogs(), query, results, importer.state) { c, q, r, i ->
        CatalogsUiState(c, q, if (q.isBlank()) emptyList() else r, i, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), CatalogsUiState())

    fun setQuery(value: String) { query.value = value }

    fun import(uri: Uri?) {
        if (uri == null) return
        importer.start(uri, displayName(uri))
    }

    fun acknowledgeImport() = importer.acknowledge()

    fun delete(catalogId: String) {
        viewModelScope.launch { repository.deleteCatalog(catalogId) }
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "catalogo.pdf"
}

/* ---------- Revisión de un catálogo ---------- */

data class CatalogDetailUiState(
    val catalog: Catalog? = null,
    val filter: ItemFilter = ItemFilter.PENDING,
    val query: String = "",
    val items: List<CatalogItem> = emptyList(),
    /** Pendientes en verde que se pueden aceptar de una vez. */
    val readyCount: Int = 0,
    val acceptedMessage: Int? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CatalogDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogRepository,
) : ViewModel() {
    private val catalogId = savedStateHandle.toRoute<CatalogDetailRoute>().catalogId
    private val filter = MutableStateFlow(ItemFilter.PENDING)
    private val query = MutableStateFlow("")
    private val accepted = MutableStateFlow<Int?>(null)

    private val items = combine(filter, query) { f, q -> f to q }
        .flatMapLatest { (f, q) -> repository.observeItems(catalogId, f, q.trim()) }
    private val pending = repository.observeItems(catalogId, ItemFilter.PENDING, "")

    val state: StateFlow<CatalogDetailUiState> = combine(
        repository.observeCatalog(catalogId), filter, query, items, combine(pending, accepted) { p, a -> p to a },
    ) { catalog, f, q, list, (pendingItems, message) ->
        CatalogDetailUiState(
            catalog = catalog, filter = f, query = q, items = list,
            readyCount = pendingItems.count { it.reviewLevel == com.ventaclara.core.domain.catalog.ReviewLevel.READY },
            acceptedMessage = message, loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), CatalogDetailUiState())

    init {
        // Si no queda nada por revisar, se abre en "Todos".
        viewModelScope.launch {
            val first = pending.first()
            if (first.isEmpty()) filter.value = ItemFilter.ALL
        }
    }

    fun setFilter(value: ItemFilter) { filter.value = value }
    fun setQuery(value: String) { query.value = value }

    fun acceptReady() {
        viewModelScope.launch { accepted.value = repository.acceptReady(catalogId) }
    }

    fun messageShown() { accepted.value = null }
}

/* ---------- Ficha de un producto del catálogo ---------- */

data class CatalogItemForm(
    val name: String = "",
    val category: String? = null,
    val price: String = "",
    val attributes: String = "",
)

data class CatalogItemUiState(
    val item: CatalogItem? = null,
    val form: CatalogItemForm = CatalogItemForm(),
    val categories: List<String> = emptyList(),
    val priceError: Boolean = false,
    val dirty: Boolean = false,
    val saved: Boolean = false,
    val loaded: Boolean = false,
)

@HiltViewModel
class CatalogItemViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogRepository,
    setup: CatalogSetupRepository,
) : ViewModel() {
    private val itemId = savedStateHandle.toRoute<CatalogItemRoute>().itemId
    private val form = MutableStateFlow<CatalogItemForm?>(null)
    private val flags = MutableStateFlow(Triple(false, false, false)) // priceError, dirty, saved

    val state: StateFlow<CatalogItemUiState> = combine(
        repository.observeItem(itemId), form, setup.observeCategories(), flags,
    ) { item, f, categories, (priceError, dirty, saved) ->
        CatalogItemUiState(
            item = item, form = f ?: item?.toForm() ?: CatalogItemForm(),
            categories = (categories.map { it.name } + listOfNotNull(item?.category)).distinct(),
            priceError = priceError, dirty = dirty, saved = saved, loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), CatalogItemUiState())

    fun update(change: (CatalogItemForm) -> CatalogItemForm) {
        val current = form.value ?: state.value.item?.toForm() ?: return
        form.value = change(current)
        flags.value = Triple(false, true, false)
    }

    fun save() {
        val f = form.value ?: return
        val price = if (f.price.isBlank()) null else MoneyFormat.parse(f.price)
        if (f.price.isNotBlank() && price == null) {
            flags.update { it.copy(first = true) }
            return
        }
        viewModelScope.launch {
            repository.updateItem(itemId, CatalogItemEdit(f.name, f.category, price, f.attributes))
            form.value = null
            flags.value = Triple(false, false, true)
        }
    }

    fun setStatus(status: ItemStatus) {
        viewModelScope.launch {
            // Al aceptar se guardan también los cambios escritos.
            if (status == ItemStatus.ACCEPTED && form.value != null) save()
            repository.setStatus(itemId, status)
        }
    }

    private fun CatalogItem.toForm() = CatalogItemForm(name, category, publicPrice.toInput(), attributes)
}

/* ---------- Ajuste del recorte sobre la página ---------- */

data class CropUiState(
    val item: CatalogItem? = null,
    val catalog: Catalog? = null,
    val pageImage: String? = null,
    val crop: PageRect? = null,
    val failed: Boolean = false,
    val saving: Boolean = false,
)

@HiltViewModel
class CatalogCropViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: CatalogRepository,
) : ViewModel() {
    private val itemId = savedStateHandle.toRoute<CatalogCropRoute>().itemId
    private val _state = MutableStateFlow(CropUiState())
    val state: StateFlow<CropUiState> = _state

    init {
        viewModelScope.launch {
            val item = repository.observeItem(itemId).filterNotNull().first()
            val catalog = repository.observeCatalog(item.catalogId).filterNotNull().first()
            // Sin recorte previo se propone un cuadro encima de la etiqueta.
            val initial = item.crop ?: PageRect(
                (catalog.pageWidth / 2 - 80f), (catalog.pageHeight / 2 - 80f), (catalog.pageWidth / 2 + 80f), (catalog.pageHeight / 2 + 80f),
            )
            _state.update { it.copy(item = item, catalog = catalog, crop = initial) }
            val image = runCatching { repository.pageImage(item.catalogId, item.page) }.getOrNull()
            _state.update { it.copy(pageImage = image, failed = image == null) }
        }
    }

    fun setCrop(rect: PageRect) = _state.update { it.copy(crop = rect) }

    fun save(onDone: () -> Unit) {
        val crop = _state.value.crop ?: return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            runCatching { repository.setCrop(itemId, crop) }
                .onSuccess { onDone() }
                .onFailure { _state.update { s -> s.copy(failed = true) } }
            _state.update { it.copy(saving = false) }
        }
    }
}

