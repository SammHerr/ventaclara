package com.ventaclara.app.feature.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.ventaclara.app.navigation.ProductDetailRoute
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.inventory.InventoryMovement
import com.ventaclara.core.domain.inventory.MovementError
import com.ventaclara.core.domain.inventory.MovementRequest
import com.ventaclara.core.domain.product.Product
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val products: ProductRepository,
    private val inventory: InventoryRepository,
) : ViewModel() {

    val productId: String = savedStateHandle.toRoute<ProductDetailRoute>().productId

    /** null mientras carga; después, el producto (o null si no existe). */
    val product: StateFlow<Product?> = products.observeProduct(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val movements: StateFlow<List<InventoryMovement>> = inventory.observeMovements(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _movementErrors = MutableStateFlow<List<MovementError>>(emptyList())
    val movementErrors: StateFlow<List<MovementError>> = _movementErrors.asStateFlow()

    fun recordMovement(request: MovementRequest, onDone: () -> Unit) {
        viewModelScope.launch {
            when (val result = inventory.record(request)) {
                is Outcome.Success -> { _movementErrors.value = emptyList(); onDone() }
                is Outcome.Failure -> _movementErrors.value = result.errors
            }
        }
    }

    fun clearMovementErrors() { _movementErrors.value = emptyList() }

    fun archive(onDone: () -> Unit) {
        viewModelScope.launch { products.archive(productId); onDone() }
    }
}
