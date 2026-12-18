package com.ventaclara.app.feature.backup

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RestorePage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.formatDateTime
import com.ventaclara.core.data.backup.BackupManager
import com.ventaclara.core.designsystem.component.SectionHeader
import com.ventaclara.core.designsystem.component.StatCard
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.backup.BackupError
import com.ventaclara.core.domain.backup.BackupPassword
import com.ventaclara.core.domain.backup.BackupSummary
import com.ventaclara.core.domain.backup.ConsistencyReport
import com.ventaclara.core.domain.backup.LocalBackup
import com.ventaclara.core.domain.backup.PasswordError
import java.time.LocalDate
import java.util.concurrent.TimeUnit

@Composable
fun BackupScreen(onBack: () -> Unit, viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var passwordMode by rememberSaveable { mutableStateOf<PasswordMode?>(null) }
    var fileToOpen by rememberSaveable { mutableStateOf<Uri?>(null) }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        viewModel.exportTo(it)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileToOpen = uri
            passwordMode = PasswordMode.OPEN
        }
    }

    BackupContent(
        state = state,
        now = System.currentTimeMillis(),
        onBack = onBack,
        onCreate = { passwordMode = PasswordMode.CREATE },
        onRestoreFromFile = { openFile.launch(arrayOf("*/*")) },
        onRestoreLocal = viewModel::openLocal,
        onCheck = viewModel::check,
        onRepair = viewModel::repairStock,
        onConfirmRestore = viewModel::confirmRestore,
        onCancelRestore = viewModel::cancelRestore,
        onMessageShown = viewModel::messageShown,
    )

    passwordMode?.let { mode ->
        PasswordDialog(
            mode = mode,
            onDismiss = { passwordMode = null; fileToOpen = null },
            onConfirm = { password ->
                passwordMode = null
                when (mode) {
                    PasswordMode.CREATE -> {
                        viewModel.rememberExportPassword(password)
                        createFile.launch(suggestedFileName())
                    }
                    PasswordMode.OPEN -> fileToOpen?.let { viewModel.openFile(it, password) }.also { fileToOpen = null }
                }
            },
        )
    }
}

enum class PasswordMode { CREATE, OPEN }

/** "VentaClara-2026-12-18.vcbackup": la fecha ayuda a reconocer el más reciente. */
internal fun suggestedFileName(today: LocalDate = LocalDate.now()): String =
    "VentaClara-$today.${BackupManager.FILE_EXTENSION}"

/** Días completos desde el último respaldo externo, o null si nunca se hizo. */
internal fun daysSince(at: Long?, now: Long): Long? = at?.let { TimeUnit.MILLISECONDS.toDays((now - it).coerceAtLeast(0)) }

/** Verde si es reciente, durazno si ya toca hacer otro, rosa si nunca o hace más de un mes. */
internal fun backupTone(days: Long?): Tone = when {
    days == null -> Tone.ROSE
    days < BACKUP_REMINDER_DAYS -> Tone.TEAL
    days <= 30 -> Tone.PEACH
    else -> Tone.ROSE
}

/** Pasados estos días sin respaldo externo, Inicio lo recuerda. */
const val BACKUP_REMINDER_DAYS = 7

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupContent(
    state: BackupUiState,
    now: Long,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onRestoreFromFile: () -> Unit,
    onRestoreLocal: (LocalBackup) -> Unit,
    onCheck: () -> Unit,
    onRepair: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onMessageShown: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val messageText = state.message?.let { messageText(it) }
    LaunchedEffect(state.message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            onMessageShown()
        }
    }
    val busy = state.working != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val days = daysSince(state.lastExternalBackup, now)
            StatCard(
                title = stringResource(R.string.backup_status_title),
                value = when (days) {
                    null -> stringResource(R.string.backup_status_never)
                    0L -> stringResource(R.string.backup_today)
                    else -> pluralStringResource(R.plurals.backup_days_ago, days.toInt(), days.toInt())
                },
                icon = if (days != null && days < BACKUP_REMINDER_DAYS) Icons.Outlined.CloudDone else Icons.Outlined.WarningAmber,
                tone = backupTone(days),
                supportingText = when {
                    days != null && days < BACKUP_REMINDER_DAYS ->
                        stringResource(R.string.backup_status_ok) + "\n" + formatDateTime(state.lastExternalBackup!!)
                    days == null -> stringResource(R.string.backup_status_never_help)
                    else -> stringResource(R.string.backup_status_due)
                },
            )

            ActionCard(
                icon = Icons.Outlined.CloudUpload,
                tone = Tone.PLUM,
                title = stringResource(R.string.backup_create_title),
                body = stringResource(R.string.backup_create_body),
            ) {
                Button(onClick = onCreate, enabled = !busy) { Text(stringResource(R.string.backup_create_action)) }
            }

            ActionCard(
                icon = Icons.Outlined.RestorePage,
                tone = Tone.GOLD,
                title = stringResource(R.string.backup_restore_title),
                body = stringResource(R.string.backup_restore_body),
            ) {
                OutlinedButton(onClick = onRestoreFromFile, enabled = !busy) { Text(stringResource(R.string.backup_restore_action)) }
            }

            ActionCard(
                icon = Icons.Outlined.FactCheck,
                tone = Tone.TEAL,
                title = stringResource(R.string.backup_check_title),
                body = stringResource(R.string.backup_check_body),
            ) {
                state.report?.let { ReportText(it) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCheck, enabled = !busy) { Text(stringResource(R.string.backup_check_action)) }
                    if ((state.report?.stockMismatches ?: 0) > 0) {
                        FilledTonalButton(onClick = onRepair, enabled = !busy) { Text(stringResource(R.string.backup_check_repair)) }
                    }
                }
            }

            SectionHeader(stringResource(R.string.backup_local_title))
            Text(
                stringResource(R.string.backup_local_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.localBackups.isEmpty()) {
                Text(stringResource(R.string.backup_local_empty), style = MaterialTheme.typography.bodyMedium)
            }
            state.localBackups.forEach { LocalBackupRow(it, enabled = !busy, onRestore = { onRestoreLocal(it) }) }
        }
    }

    state.pendingRestore?.let { ConfirmRestoreDialog(it.summary, onConfirmRestore, onCancelRestore) }
    state.working?.takeIf { it != BackupWork.CHECK }?.let { WorkingDialog(it) }
}

@Composable
private fun messageText(message: BackupMessage): String = when (message) {
    BackupMessage.Exported -> stringResource(R.string.backup_done_export)
    BackupMessage.Restored -> stringResource(R.string.backup_done_restore)
    BackupMessage.Repaired -> stringResource(R.string.backup_check_ok)
    is BackupMessage.Error -> when (val e = message.error) {
        BackupError.WrongPasswordOrCorrupt -> stringResource(R.string.backup_error_password)
        BackupError.NotABackup -> stringResource(R.string.backup_error_format)
        is BackupError.NewerVersion -> stringResource(R.string.backup_error_newer)
        BackupError.ChecksumMismatch -> stringResource(R.string.backup_error_checksum)
        is BackupError.Failed -> stringResource(R.string.backup_error_failed, e.reason)
    }
}

@Composable
private fun ActionCard(
    icon: ImageVector,
    tone: Tone,
    title: String,
    body: String,
    actions: @Composable () -> Unit,
) {
    val colors = tone.colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = MaterialTheme.shapes.medium, color = colors.accent) {
                    Icon(icon, null, tint = colors.container, modifier = Modifier.padding(8.dp).size(24.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

@Composable
private fun ReportText(report: ConsistencyReport) {
    if (report.isHealthy) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, null)
            Text(stringResource(R.string.backup_check_ok), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            R.plurals.backup_check_stock to report.stockMismatches,
            R.plurals.backup_check_negative to report.negativeStock,
            R.plurals.backup_check_overpaid to report.overpaidLines,
            R.plurals.backup_check_overallocated to report.overallocatedPayments,
        ).filter { it.second > 0 }.forEach { (res, n) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.WarningAmber, null, modifier = Modifier.size(20.dp))
                Text(pluralStringResource(res, n, n), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LocalBackupRow(backup: LocalBackup, enabled: Boolean, onRestore: () -> Unit) {
    val context = LocalContext.current
    val tone = if (backup.kind == LocalBackup.Kind.DAILY) Tone.LAVENDER else Tone.PEACH
    val colors = tone.colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = MaterialTheme.shapes.medium, color = colors.container) {
                Icon(Icons.Outlined.History, null, tint = colors.accent, modifier = Modifier.padding(8.dp).size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(formatDateTime(backup.createdAt), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(
                        if (backup.kind == LocalBackup.Kind.DAILY) R.string.backup_local_daily else R.string.backup_local_before,
                    ) + " · " + Formatter.formatShortFileSize(context, backup.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRestore, enabled = enabled) { Text(stringResource(R.string.backup_local_restore)) }
        }
    }
}

@Composable
private fun ConfirmRestoreDialog(summary: BackupSummary, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.RestorePage, null) },
        title = { Text(stringResource(R.string.backup_confirm_title)) },
        text = {
            Text(
                stringResource(
                    R.string.backup_confirm_body,
                    formatDateTime(summary.createdAt),
                    summary.products, summary.customers, summary.sales, summary.payments, summary.photos,
                ),
            )
        },
        confirmButton = { Button(onClick = onConfirm) { Text(stringResource(R.string.backup_confirm_action)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun WorkingDialog(work: BackupWork) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        confirmButton = {},
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator(Modifier.size(32.dp))
                Text(
                    stringResource(
                        when (work) {
                            BackupWork.EXPORT -> R.string.backup_working_export
                            BackupWork.RESTORE -> R.string.backup_working_restore
                            else -> R.string.backup_working_open
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        },
    )
}

/**
 * Pide la contraseña. Al crear se pide dos veces y se advierte que no se puede
 * recuperar; al abrir, una sola vez.
 */
@Composable
fun PasswordDialog(mode: PasswordMode, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    val creating = mode == PasswordMode.CREATE
    val errors = if (creating) {
        BackupPassword.validate(password.toCharArray(), confirmation.toCharArray())
    } else {
        if (password.isEmpty()) listOf(PasswordError.TooShort) else emptyList()
    }
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()
    val toggle = @Composable {
        IconButton(onClick = { visible = !visible }) {
            Icon(
                if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                stringResource(if (visible) R.string.backup_password_hide else R.string.backup_password_show),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.backup_password_title))
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(if (creating) R.string.backup_password_body_create else R.string.backup_password_body_open))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.backup_password)) },
                    singleLine = true,
                    visualTransformation = transformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = toggle,
                    isError = attempted && creating && PasswordError.TooShort in errors,
                    supportingText = if (creating) {
                        { Text(pluralStringResource(R.plurals.backup_password_too_short, BackupPassword.MIN_LENGTH, BackupPassword.MIN_LENGTH)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (creating) {
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = { Text(stringResource(R.string.backup_password_confirm)) },
                        singleLine = true,
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = attempted && PasswordError.Mismatch in errors,
                        supportingText = if (attempted && PasswordError.Mismatch in errors) {
                            { Text(stringResource(R.string.backup_password_mismatch)) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                attempted = true
                if (errors.isEmpty()) onConfirm(password.toCharArray())
            }) { Text(stringResource(R.string.backup_continue)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
