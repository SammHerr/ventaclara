package com.ventaclara.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ventaclara.core.domain.sales.AllocationStrategy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Apariencia elegida por la vendedora. Se guarda como texto para sobrevivir a cambios del enum. */
enum class AppearancePreference { SYSTEM, LIGHT, DARK }

/** Preferencias simples de la app (no son datos del negocio, por eso no van en Room). */
@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val appearance: Flow<AppearancePreference> = dataStore.data.map { prefs ->
        prefs[APPEARANCE]?.let { stored ->
            AppearancePreference.entries.firstOrNull { it.name == stored }
        } ?: AppearancePreference.SYSTEM
    }

    suspend fun setAppearance(value: AppearancePreference) {
        dataStore.edit { it[APPEARANCE] = value.name }
    }

    /** Cómo se reparte un abono general entre las piezas (README §16.2). */
    val allocationStrategy: Flow<AllocationStrategy> = dataStore.data.map { prefs ->
        prefs[ALLOCATION]?.let { stored -> AllocationStrategy.entries.firstOrNull { it.name == stored } }
            ?: AllocationStrategy.PROPORTIONAL
    }

    suspend fun setAllocationStrategy(value: AllocationStrategy) {
        dataStore.edit { it[ALLOCATION] = value.name }
    }

    private companion object {
        val APPEARANCE = stringPreferencesKey("appearance")
        val ALLOCATION = stringPreferencesKey("allocation_strategy")
    }
}
