package com.ventaclara.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.preferences.AppearancePreference
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.domain.PricingRepository
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.pricing.DiscountTier
import com.ventaclara.core.domain.pricing.SellerBrandSettings
import com.ventaclara.core.domain.sales.AllocationStrategy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val pricing: PricingRepository,
) : ViewModel() {

    private val brandId = VentaClaraDatabase.NICE_BRAND_ID

    val appearance: StateFlow<AppearancePreference> = preferences.appearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearancePreference.SYSTEM)

    val tiers: StateFlow<List<DiscountTier>> = pricing.observeTiers(brandId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<SellerBrandSettings?> = pricing.observeSettings(brandId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val allocation: StateFlow<AllocationStrategy> = preferences.allocationStrategy
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AllocationStrategy.PROPORTIONAL)

    fun setAllocation(value: AllocationStrategy) {
        viewModelScope.launch { preferences.setAllocationStrategy(value) }
    }

    fun setAppearance(value: AppearancePreference) {
        viewModelScope.launch { preferences.setAppearance(value) }
    }

    fun selectTier(tierId: String?) {
        viewModelScope.launch { pricing.selectTier(brandId, tierId) }
    }

    fun setCustomDiscount(discount: BasisPoints?) {
        viewModelScope.launch { pricing.setCustomDiscount(brandId, discount) }
    }
}
