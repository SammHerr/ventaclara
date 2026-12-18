package com.ventaclara.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.data.preferences.AppearancePreference
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.designsystem.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferences.appearance
        .map { it.toThemeMode() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
}

internal fun AppearancePreference.toThemeMode(): ThemeMode = when (this) {
    AppearancePreference.SYSTEM -> ThemeMode.SYSTEM
    AppearancePreference.LIGHT -> ThemeMode.LIGHT
    AppearancePreference.DARK -> ThemeMode.DARK
}
