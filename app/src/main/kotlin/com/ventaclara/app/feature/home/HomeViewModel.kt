package com.ventaclara.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.inventory.InventorySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(inventory: InventoryRepository) : ViewModel() {
    val inventory: StateFlow<InventorySummary?> = inventory.observeSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
