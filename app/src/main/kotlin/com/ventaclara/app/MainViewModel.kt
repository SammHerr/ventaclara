package com.ventaclara.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.data.backup.BackupManager
import com.ventaclara.core.data.preferences.AppearancePreference
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.designsystem.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
    backups: BackupManager,
) : ViewModel() {

    init {
        // Copia diaria dentro del teléfono al abrir la app (ADR-032). Un fallo aquí
        // no debe impedir usar la app: se ignora y se intenta en la próxima apertura.
        viewModelScope.launch {
            runCatching { backups.runDailyBackupIfDue() }
        }
    }

    val themeMode: StateFlow<ThemeMode> = preferences.appearance
        .map { it.toThemeMode() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
}

internal fun AppearancePreference.toThemeMode(): ThemeMode = when (this) {
    AppearancePreference.SYSTEM -> ThemeMode.SYSTEM
    AppearancePreference.LIGHT -> ThemeMode.LIGHT
    AppearancePreference.DARK -> ThemeMode.DARK
}
