package com.ventaclara.app.feature.inventory

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.feature.common.toInput
import com.ventaclara.app.navigation.ProductEditorRoute
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.photo.PhotoStorage
import com.ventaclara.core.domain.CatalogSetupRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.PricingRepository
import com.ventaclara.core.domain.catalog.CatalogRepository
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.money.MoneyFormat
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.pricing.DiscountTier
import com.ventaclara.core.domain.pricing.Pricing
import com.ventaclara.core.domain.pricing.SellerBrandSettings
import com.ventaclara.core.domain.product.Brand
import com.ventaclara.core.domain.product.Category
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.ProductError
import com.ventaclara.core.domain.product.VariantDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VariantForm(
    val id: String? = null,
    val label: String = "",
    /** Vacío = 0. No se precarga "0" para que al escribir no quede "30" en lugar de "3". */
    val quantity: String = "",
    val minStock: String = "",
    /** Existencias actuales (solo al editar; se cambian con entradas o ajustes). */
    val currentStock: Int? = null,
)

data class ProductForm(
    val id: String? = null,
    val brandId: String? = VentaClaraDatabase.NICE_BRAND_ID,
    val categoryId: String? = null,
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val publicPrice: String = "",
    val productDiscount: String = "",
    val cost: String = "",
    /** true cuando la vendedora escribió el costo a mano (ya no se recalcula). */
    val costEdited: Boolean = false,
    val salePrice: String = "",
    val photoPath: String? = null,
    val notes: String = "",
    val hasVariants: Boolean = false,
    val variants: List<VariantForm> = listOf(VariantForm()),
)

data class EditorUiState(
    val form: ProductForm = ProductForm(),
    val brands: List<Brand> = emptyList(),
    val categories: List<Category> = emptyList(),
    /** Descuento que se aplicaría (producto > personalizado > nivel). */
    val effectiveDiscount: BasisPoints? = null,
    val discountSource: String? = null,
    val errors: List<ProductError> = emptyList(),
    val fieldErrors: Set<String> = emptySet(),
    val saving: Boolean = false,
    val processingPhoto: Boolean = false,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val products: ProductRepository,
    private val setup: CatalogSetupRepository,
    private val pricing: PricingRepository,
    private val photos: PhotoStorage,
    private val catalogs: CatalogRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<ProductEditorRoute>()
    private val editingId: String? = route.productId
    val isNew: Boolean get() = editingId == null

    private val form = MutableStateFlow(ProductForm())
    private val transient = MutableStateFlow(EditorUiState())

    private val pricingInputs = form.flatMapLatest { f ->
        val brand = f.brandId ?: return@flatMapLatest flowOf<Pair<List<DiscountTier>, SellerBrandSettings?>>(emptyList<DiscountTier>() to null)
        combine(pricing.observeTiers(brand), pricing.observeSettings(brand)) { t, s -> t to s }
    }

    /** Descuento de la marca para la vendedora (sin contar el del producto). */
    private val brandDiscount: StateFlow<BasisPoints?> = pricingInputs
        .map { (tiers, settings) -> Pricing.effectiveDiscount(null, settings, tiers) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val state: StateFlow<EditorUiState> = combine(
        form, setup.observeBrands(), setup.observeCategories(), pricingInputs, transient,
    ) { f, brands, categories, (tiers, settings), t ->
        val productDiscount = BasisPoints.parse(f.productDiscount).takeIf { f.productDiscount.isNotBlank() }
        val effective = Pricing.effectiveDiscount(productDiscount, settings, tiers)
        val source = when {
            productDiscount != null -> "Descuento de este producto"
            settings?.customDiscount != null -> "Tu descuento personalizado"
            settings?.tierId != null -> tiers.firstOrNull { it.id == settings.tierId }?.let { "Tu nivel ${it.name}" }
            else -> null
        }
        t.copy(form = f, brands = brands, categories = categories, effectiveDiscount = effective, discountSource = source)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditorUiState())

    init {
        viewModelScope.launch {
            val id = editingId
            if (id != null) {
                val p = products.observeProduct(id).first()
                if (p != null) {
                    form.value = ProductForm(
                        id = p.id, brandId = p.brand?.id, categoryId = p.category?.id, name = p.name,
                        code = p.catalogCode.orEmpty(), description = p.description.orEmpty(),
                        publicPrice = p.publicPrice.toInput(), productDiscount = p.discount?.let { (it.value / 100.0).toString().removeSuffix(".0") }.orEmpty(),
                        cost = p.variants.firstOrNull()?.cost.toInput(), costEdited = true,
                        salePrice = p.customSalePrice.toInput(), photoPath = p.photoPath, notes = p.notes.orEmpty(),
                        hasVariants = p.variants.size > 1 || p.variants.firstOrNull()?.label != ProductDraft.DEFAULT_VARIANT,
                        variants = p.variants.map {
                            VariantForm(it.id, it.label, "", it.minStock.takeIf { m -> m > 0 }?.toString().orEmpty(), currentStock = it.stock)
                        },
                    )
                }
            }
            route.catalogItemId?.takeIf { id == null }?.let { prefillFromCatalog(it) }
            transient.update { it.copy(loaded = true) }
        }
        // Cuando carga (o cambia) el descuento de la marca, se recalcula el costo sugerido.
        viewModelScope.launch { brandDiscount.collect { refreshSuggestedCost() } }
    }

    /**
     * Producto nuevo desde el catálogo: código, precio, categoría, foto recortada,
     * detalles y tallas como variantes. La vendedora solo escribe cuántas piezas tiene.
     */
    private suspend fun prefillFromCatalog(itemId: String) {
        val item = catalogs.getItem(itemId) ?: return
        val category = item.category?.let { setup.upsertCategory(it) }
        val photo = item.photoPath?.let { path ->
            runCatching { photos.importFrom(Uri.fromFile(photos.resolve(path))) }.getOrNull()
        }
        val notes = listOfNotNull(
            "Catálogo ${item.catalogTitle}, página ${item.page}.",
            "El tono del color de las piedras o perlas puede variar.".takeIf { item.toneMayVary },
        ).joinToString(" ")
        form.value = ProductForm(
            brandId = item.brandId, categoryId = category?.id, name = item.name, code = item.code,
            description = item.attributes, publicPrice = item.publicPrice.toInput(), photoPath = photo, notes = notes,
            hasVariants = item.options.isNotEmpty(),
            variants = if (item.options.isEmpty()) listOf(VariantForm()) else item.options.map { VariantForm(label = it) },
        )
        refreshSuggestedCost()
    }

    fun update(change: (ProductForm) -> ProductForm) {
        form.update { current ->
            val next = change(current)
            if (!next.costEdited) next.copy(cost = suggestedCost(next)?.toInput().orEmpty()) else next
        }
        transient.update { it.copy(errors = emptyList(), fieldErrors = emptySet()) }
    }

    /** Recalcula el costo cuando cambia el precio o el descuento (si no se escribió a mano). */
    fun refreshSuggestedCost() = update { it }

    private fun suggestedCost(f: ProductForm): Money? {
        val price = MoneyFormat.parse(f.publicPrice) ?: return null
        val discount = BasisPoints.parse(f.productDiscount).takeIf { f.productDiscount.isNotBlank() }
            ?: brandDiscount.value
            ?: return null
        return Pricing.costFromPublicPrice(price, discount)
    }

    fun useSuggestedCost() = update { it.copy(costEdited = false) }

    fun onPhotoPicked(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            transient.update { it.copy(processingPhoto = true) }
            runCatching { photos.importFrom(uri) }
                .onSuccess { path -> update { it.copy(photoPath = path) } }
            transient.update { it.copy(processingPhoto = false) }
        }
    }

    fun newCameraFile() = photos.newCameraFile()

    fun addCategory(name: String) {
        viewModelScope.launch {
            val category = setup.upsertCategory(name)
            update { it.copy(categoryId = category.id) }
        }
    }

    fun save(onSaved: (String) -> Unit) {
        val f = form.value
        val fieldErrors = buildSet {
            if (f.publicPrice.isNotBlank() && MoneyFormat.parse(f.publicPrice) == null) add("publicPrice")
            if (f.cost.isNotBlank() && MoneyFormat.parse(f.cost) == null) add("cost")
            if (f.salePrice.isNotBlank() && MoneyFormat.parse(f.salePrice) == null) add("salePrice")
            if (f.productDiscount.isNotBlank() && BasisPoints.parse(f.productDiscount) == null) add("discount")
            f.variants.forEachIndexed { i, v ->
                if (v.quantity.isNotBlank() && v.quantity.toIntOrNull()?.takeIf { it >= 0 } == null) add("qty$i")
                if (v.minStock.isNotBlank() && v.minStock.toIntOrNull()?.takeIf { it >= 0 } == null) add("min$i")
            }
        }
        if (fieldErrors.isNotEmpty()) {
            transient.update { it.copy(fieldErrors = fieldErrors) }
            return
        }
        val cost = MoneyFormat.parse(f.cost)
        val variants = (if (f.hasVariants) f.variants else f.variants.take(1).map { it.copy(label = ProductDraft.DEFAULT_VARIANT) })
            .map { VariantDraft(it.id, it.label, it.quantity.toIntOrNull() ?: 0, it.minStock.toIntOrNull() ?: 0, cost) }
        val draft = ProductDraft(
            id = f.id, brandId = f.brandId, categoryId = f.categoryId, name = f.name, catalogCode = f.code,
            description = f.description, publicPrice = MoneyFormat.parse(f.publicPrice),
            discount = BasisPoints.parse(f.productDiscount).takeIf { f.productDiscount.isNotBlank() },
            customSalePrice = MoneyFormat.parse(f.salePrice), photoPath = f.photoPath, notes = f.notes,
            variants = variants,
        )
        viewModelScope.launch {
            transient.update { it.copy(saving = true) }
            when (val result = products.save(draft)) {
                is Outcome.Success -> onSaved(result.value)
                is Outcome.Failure -> transient.update { it.copy(errors = result.errors) }
            }
            transient.update { it.copy(saving = false) }
        }
    }
}
