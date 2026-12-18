package com.ventaclara.app.feature.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ventaclara.core.data.backup.BackupManager
import com.ventaclara.core.data.backup.PreparedRestore
import com.ventaclara.core.data.preferences.UserPreferencesRepository
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.backup.BackupError
import com.ventaclara.core.domain.backup.ConsistencyReport
import com.ventaclara.core.domain.backup.LocalBackup
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class BackupWork { EXPORT, OPEN, RESTORE, CHECK }

sealed interface BackupMessage {
    data object Exported : BackupMessage
    data object Restored : BackupMessage
    data object Repaired : BackupMessage
    data class Error(val error: BackupError) : BackupMessage
}

data class BackupUiState(
    val lastExternalBackup: Long? = null,
    val localBackups: List<LocalBackup> = emptyList(),
    val working: BackupWork? = null,
    /** Respaldo ya abierto y validado, esperando que la vendedora confirme. */
    val pendingRestore: PreparedRestore? = null,
    val report: ConsistencyReport? = null,
    val message: BackupMessage? = null,
)

/**
 * Pantalla de Respaldo (Fase 3). La contraseña vive solo en memoria mientras se
 * elige dónde guardar el archivo y se borra (se llena de ceros) al terminar.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backups: BackupManager,
    preferences: UserPreferencesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    private var exportPassword: CharArray? = null

    init {
        viewModelScope.launch {
            preferences.lastExternalBackup.collect { at -> _state.update { it.copy(lastExternalBackup = at) } }
        }
        refreshLocal()
    }

    /** Paso 1 de "Crear respaldo": la contraseña ya pasó la validación del diálogo. */
    fun rememberExportPassword(password: CharArray) {
        exportPassword?.fill('\u0000')
        exportPassword = password
    }

    /** Paso 2: la vendedora eligió dónde guardar el archivo (o canceló: uri nula). */
    fun exportTo(uri: Uri?) {
        val password = exportPassword ?: return
        exportPassword = null
        if (uri == null) { password.fill('\u0000'); return }
        run(BackupWork.EXPORT) {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { backups.exportEncrypted(it, password) }
                }
                _state.update { it.copy(message = BackupMessage.Exported) }
            } finally {
                password.fill('\u0000')
            }
        }
    }

    fun openFile(uri: Uri, password: CharArray) = run(BackupWork.OPEN) {
        val outcome = try {
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)!!.use { backups.openEncrypted(it, password) }
            }
        } finally {
            password.fill('\u0000')
        }
        handlePrepared(outcome)
    }

    fun openLocal(backup: LocalBackup) = run(BackupWork.OPEN) { handlePrepared(backups.prepareLocal(backup)) }

    fun cancelRestore() = _state.update { it.copy(pendingRestore = null) }

    fun confirmRestore() {
        val prepared = _state.value.pendingRestore ?: return
        _state.update { it.copy(pendingRestore = null) }
        run(BackupWork.RESTORE) {
            when (val outcome = backups.restore(prepared)) {
                is Outcome.Success -> _state.update { it.copy(message = BackupMessage.Restored, report = null) }
                is Outcome.Failure -> showError(outcome.errors.first())
            }
            refreshLocal()
        }
    }

    fun check() = run(BackupWork.CHECK) {
        val report = backups.checkConsistency()
        _state.update { it.copy(report = report) }
    }

    fun repairStock() = run(BackupWork.CHECK) {
        backups.repairStock()
        _state.update { it.copy(report = backups.checkConsistency(), message = BackupMessage.Repaired) }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private fun handlePrepared(outcome: Outcome<PreparedRestore, BackupError>) {
        when (outcome) {
            is Outcome.Success -> _state.update { it.copy(pendingRestore = outcome.value) }
            is Outcome.Failure -> showError(outcome.errors.first())
        }
    }

    private fun showError(error: BackupError) = _state.update { it.copy(message = BackupMessage.Error(error)) }

    private fun refreshLocal() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { backups.listLocalBackups() }
            _state.update { it.copy(localBackups = list) }
        }
    }

    /** Una sola operación a la vez; cualquier excepción inesperada se muestra como error. */
    private fun run(work: BackupWork, block: suspend () -> Unit) {
        if (_state.value.working != null) return
        _state.update { it.copy(working = work) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(BackupError.Failed(e.message ?: e.javaClass.simpleName))
            } finally {
                _state.update { it.copy(working = null) }
            }
        }
    }

    override fun onCleared() {
        exportPassword?.fill('\u0000')
    }
}
