package com.khoryz666.waypoint.ui.backup

import android.app.Activity
import android.app.PendingIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.backup.BackupFile
import com.khoryz666.waypoint.backup.DriveException
import com.khoryz666.waypoint.backup.MIN_PASSPHRASE
import com.khoryz666.waypoint.backup.NeedsAuthorization
import com.khoryz666.waypoint.backup.NewerBackup
import com.khoryz666.waypoint.backup.NotABackup
import com.khoryz666.waypoint.backup.RestorePlan
import com.khoryz666.waypoint.backup.WrongPassphrase
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.ui.design.CheckIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpHeader
import com.khoryz666.waypoint.ui.design.WpInkButton
import com.khoryz666.waypoint.ui.design.WpMuted
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Accent
import com.khoryz666.waypoint.ui.theme.Success
import com.khoryz666.waypoint.work.BackupWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

sealed interface BackupError {
    data object PassphraseTooShort : BackupError
    data object WrongPassphrase : BackupError
    data object NotABackup : BackupError
    data object NewerVersion : BackupError
    data object NotConfigured : BackupError
    data object NotConnected : BackupError
    data object DriveAuth : BackupError
    data object Network : BackupError
    data class DriveHttp(val code: Int) : BackupError
    data object GoogleUnavailable : BackupError
    data object Cancelled : BackupError
    data object Generic : BackupError
}

enum class BackupNotice { PASSPHRASE_SAVED, BACKUP_DONE, RESTORE_DONE }

class BackupViewModel(private val c: AppContainer) : ViewModel() {
    val settings = c.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())
    val busy = MutableStateFlow(false)
    val loadingBackups = MutableStateFlow(false)
    val error = MutableStateFlow<BackupError?>(null)
    val notice = MutableStateFlow<BackupNotice?>(null)
    val token = MutableStateFlow<String?>(null)
    val consent = MutableStateFlow<PendingIntent?>(null)
    val backups = MutableStateFlow<List<BackupFile>>(emptyList())
    val selectedFile = MutableStateFlow<BackupFile?>(null)
    val pendingPlan = MutableStateFlow<RestorePlan?>(null)

    fun setPassphrase(passphrase: String, activity: Activity?) = work {
        if (passphrase.length < MIN_PASSPHRASE) {
            error.value = BackupError.PassphraseTooShort
            return@work
        }
        c.backup.setPassphrase(passphrase)
        if (activity != null) c.googleAuth.savePassphrase(activity, passphrase)
        c.settings.update { it.copy(backup = it.backup.copy(passphraseWarningShown = true)) }
        BackupWorker.scheduleDaily(c.appContext)
        error.value = null
        notice.value = BackupNotice.PASSPHRASE_SAVED
    }

    fun connect() = work {
        error.value = null
        val t = acquireToken() ?: return@work
        signedIn(t)
        loadBackups(t, reportErrors = true)
    }

    fun authorized(t: String?) = work {
        consent.value = null
        error.value = null
        if (t == null) {
            error.value = BackupError.Cancelled
            return@work
        }
        signedIn(t)
        loadBackups(t, reportErrors = true)
    }

    fun consentFailed() {
        consent.value = null
        error.value = BackupError.GoogleUnavailable
    }

    fun listBackups() = work {
        error.value = null
        val t = token.value
        if (t == null) {
            error.value = BackupError.NotConnected
            return@work
        }
        loadBackups(t, reportErrors = true)
    }

    fun backupNow() = work {
        error.value = null
        if (!c.settings.current().backup.hasKey) {
            error.value = BackupError.NotConfigured
            return@work
        }
        val t = token.value
        if (t == null) {
            error.value = BackupError.NotConnected
            return@work
        }
        try {
            c.backup.backup(t)
            error.value = null
            notice.value = BackupNotice.BACKUP_DONE
            loadBackups(t, reportErrors = false)
        } catch (e: Exception) {
            handle(e)
        }
    }

    fun selectFile(file: BackupFile) {
        selectedFile.value = file
        pendingPlan.value = null
        error.value = null
        notice.value = null
    }

    fun prepareRestore(file: BackupFile, passphrase: String) = work {
        pendingPlan.value = null
        error.value = null
        notice.value = null
        if (passphrase.isBlank()) return@work
        val t = token.value
        if (t == null) {
            error.value = BackupError.NotConnected
            return@work
        }
        try {
            pendingPlan.value = c.backup.prepareRestore(t, file, passphrase)
        } catch (e: Exception) {
            handle(e)
        }
    }

    fun confirmRestore() = work {
        val plan = pendingPlan.value ?: return@work
        error.value = null
        try {
            c.backup.applyRestore(plan)
            pendingPlan.value = null
            selectedFile.value = null
            error.value = null
            notice.value = BackupNotice.RESTORE_DONE
        } catch (e: Exception) {
            handle(e)
        }
    }

    fun cancelRestore() {
        pendingPlan.value = null
        selectedFile.value = null
    }

    fun clearMessages() {
        error.value = null
        notice.value = null
    }

    private suspend fun signedIn(t: String) {
        token.value = t
        c.settings.update { it.copy(backup = it.backup.copy(needsAuthorization = false, lastError = null)) }
    }

    private suspend fun acquireToken(): String? = try {
        c.googleAuth.token()
    } catch (e: NeedsAuthorization) {
        if (e.pendingIntent != null) consent.value = e.pendingIntent else error.value = BackupError.GoogleUnavailable
        null
    } catch (e: Exception) {
        error.value = BackupError.GoogleUnavailable
        null
    }

    private suspend fun loadBackups(t: String, reportErrors: Boolean) {
        loadingBackups.value = true
        try {
            backups.value = c.backup.list(t)
        } catch (e: Exception) {
            if (reportErrors) handle(e)
        } finally {
            loadingBackups.value = false
        }
    }

    private suspend fun handle(e: Exception) {
        error.value = when (e) {
            is WrongPassphrase -> BackupError.WrongPassphrase
            is NotABackup -> BackupError.NotABackup
            is NewerBackup -> BackupError.NewerVersion
            is NeedsAuthorization -> {
                if (e.pendingIntent != null) {
                    consent.value = e.pendingIntent
                    return
                }
                BackupError.GoogleUnavailable
            }
            is DriveException -> if (e.unauthorized) {
                token.value = null
                c.settings.update { it.copy(backup = it.backup.copy(needsAuthorization = true)) }
                BackupError.DriveAuth
            } else if (e.code == 0) {
                BackupError.Network
            } else {
                BackupError.DriveHttp(e.code)
            }
            else -> BackupError.Generic
        }
    }

    private fun work(block: suspend () -> Unit) = viewModelScope.launch {
        busy.value = true
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            handle(e)
        } finally {
            busy.value = false
        }
    }
}

@Composable
fun BackupScreen(c: AppContainer, onBack: () -> Unit) {
    val vm: BackupViewModel = viewModel { BackupViewModel(c) }
    val s by vm.settings.collectAsState()
    val busy by vm.busy.collectAsState()
    val loading by vm.loadingBackups.collectAsState()
    val error by vm.error.collectAsState()
    val notice by vm.notice.collectAsState()
    val token by vm.token.collectAsState()
    val consent by vm.consent.collectAsState()
    val backups by vm.backups.collectAsState()
    val selectedFile by vm.selectedFile.collectAsState()
    val plan by vm.pendingPlan.collectAsState()
    val activity = LocalContext.current as? Activity

    var setupStage by remember { mutableStateOf(0) }
    var passphrase by remember { mutableStateOf("") }
    var restorePassphrase by remember { mutableStateOf("") }
    var confirmReplace by remember { mutableStateOf(false) }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        vm.authorized(c.googleAuth.tokenFrom(result.data))
    }
    LaunchedEffect(consent) {
        consent?.let { pending ->
            vm.consent.value = null
            runCatching { authLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }
                .onFailure { vm.consentFailed() }
        }
    }
    LaunchedEffect(s.backup.hasKey) {
        if (s.backup.hasKey) {
            setupStage = 0
            passphrase = ""
        }
    }

    val connected = token != null
    val hasKey = s.backup.hasKey

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { WpHeader(stringResource(R.string.c_title), onBack = onBack) }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

        error?.let { err ->
            item {
                WpCard {
                    WpErrorRow(errorText(err))
                    TextButton(onClick = vm::clearMessages) { Text(stringResource(R.string.c_dismiss)) }
                }
            }
        }
        notice?.let { n ->
            item {
                WpCard {
                    Text(noticeText(n), color = Success, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = vm::clearMessages) { Text(stringResource(R.string.c_dismiss)) }
                }
            }
        }

        item {
            WpCard {
                Text(
                    stringResource(if (hasKey) R.string.c_backup_on_title else R.string.c_backup_off_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!hasKey) WpMuted(stringResource(R.string.c_backup_off_body))
                else {
                    WpMuted(stringResource(R.string.c_backup_boundary))
                    val last = s.backup.lastSuccessAt?.let { formatDate(it) } ?: stringResource(R.string.c_never_backed_up)
                    Text(stringResource(R.string.c_last_backup, last), style = MaterialTheme.typography.bodyMedium)
                    s.backup.lastError?.takeIf { it.isNotBlank() }?.let { WpError(it) }
                    WpMuted(stringResource(R.string.c_backup_hint))
                    WpPrimaryButton(
                        stringResource(R.string.c_back_up_now),
                        onClick = vm::backupNow,
                        enabled = !busy && connected,
                    )
                    if (!connected) WpMuted(stringResource(R.string.c_connect_first))
                }
                if (!hasKey && setupStage != 2) {
                    WpPrimaryButton(stringResource(R.string.c_setup_backup), onClick = { setupStage = 1 }, enabled = !busy)
                }
                if (!hasKey && setupStage == 2) {
                    WpHairline()
                    PassphraseField(
                        value = passphrase,
                        onValueChange = { passphrase = it; vm.error.value = null },
                        label = stringResource(R.string.c_passphrase_label),
                        placeholder = stringResource(R.string.c_passphrase_placeholder),
                    )
                    if (passphrase.isNotEmpty() && passphrase.length < MIN_PASSPHRASE) {
                        WpError(stringResource(R.string.c_passphrase_too_short))
                    }
                    WpPrimaryButton(
                        stringResource(R.string.c_save_passphrase),
                        onClick = {
                            vm.setPassphrase(passphrase, activity)
                            setupStage = 0
                            passphrase = ""
                        },
                        enabled = !busy && passphrase.length >= MIN_PASSPHRASE,
                    )
                    WpOutlineButton(
                        stringResource(R.string.c_cancel),
                        onClick = { setupStage = 0; passphrase = "" },
                        enabled = !busy,
                    )
                }
            }
        }

        item {
            WpCard {
                Text(stringResource(R.string.c_drive_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (connected) R.string.c_drive_connected else R.string.c_drive_not_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (connected) Success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (s.backup.needsAuthorization) WpError(stringResource(R.string.c_drive_needs_auth))
                WpMuted(stringResource(R.string.c_drive_scope))
                if (!connected) {
                    WpOutlineButton(
                        stringResource(if (s.backup.needsAuthorization) R.string.c_reconnect_drive else R.string.c_connect_drive),
                        onClick = vm::connect,
                        enabled = !busy,
                    )
                } else {
                    WpOutlineButton(stringResource(R.string.c_load_backups), onClick = vm::listBackups, enabled = !busy)
                }
            }
        }

        item {
            WpCard {
                Text(stringResource(R.string.c_restore_title), style = MaterialTheme.typography.titleMedium)
                when {
                    !connected -> WpMuted(stringResource(R.string.c_restore_hint))
                    loading -> {
                        WpMuted(stringResource(R.string.c_loading))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    backups.isEmpty() -> WpEmpty(stringResource(R.string.c_no_backups))
                    else -> {
                        Text(stringResource(R.string.c_backups_title), style = MaterialTheme.typography.labelMedium)
                        backups.forEachIndexed { index, file ->
                            RestoreFileRow(
                                file = file,
                                selected = selectedFile?.id == file.id,
                                onClick = { vm.selectFile(file); restorePassphrase = "" },
                            )
                            if (index != backups.lastIndex) WpHairline()
                        }
                    }
                }
                if (connected && selectedFile != null) {
                    val chosen = selectedFile!!
                    WpHairline()
                    Text(formatDate(chosen.createdAt), style = MaterialTheme.typography.titleSmall)
                    PassphraseField(
                        value = restorePassphrase,
                        onValueChange = { restorePassphrase = it; vm.error.value = null },
                        label = stringResource(R.string.c_restore_passphrase_label),
                        placeholder = stringResource(R.string.c_passphrase_placeholder),
                    )
                    WpOutlineButton(
                        stringResource(R.string.c_check_backup),
                        onClick = { vm.prepareRestore(chosen, restorePassphrase) },
                        enabled = !busy && restorePassphrase.isNotEmpty(),
                    )
                }
                plan?.let { p ->
                    WpHairline()
                    Text(stringResource(R.string.c_restore_ready_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.c_restore_ready_body, p.comparison.remoteRows, p.comparison.localRows),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (p.comparison.localNewer) WarningBox(stringResource(R.string.c_local_newer))
                    WpInkButton(
                        stringResource(R.string.c_replace_data),
                        onClick = { confirmReplace = true },
                        enabled = !busy,
                    )
                    WpOutlineButton(
                        stringResource(R.string.c_cancel),
                        onClick = { vm.cancelRestore(); restorePassphrase = "" },
                        enabled = !busy,
                    )
                }
            }
        }
    }

    if (setupStage == 1) {
        AlertDialog(
            onDismissRequest = { setupStage = 0 },
            title = { Text(stringResource(R.string.c_passphrase_warning_title)) },
            text = { Text(stringResource(R.string.c_passphrase_warning)) },
            confirmButton = {
                TextButton(onClick = { setupStage = 2 }) { Text(stringResource(R.string.c_understand)) }
            },
            dismissButton = {
                TextButton(onClick = { setupStage = 0 }) { Text(stringResource(R.string.c_cancel)) }
            },
        )
    }

    if (confirmReplace && plan != null) {
        val p = plan!!
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text(stringResource(R.string.c_restore_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.comparison.localNewer) Text(stringResource(R.string.c_restore_confirm_newer))
                    Text(stringResource(R.string.c_restore_confirm_body))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplace = false
                    restorePassphrase = ""
                    vm.confirmRestore()
                }) { Text(stringResource(R.string.c_replace)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) { Text(stringResource(R.string.c_cancel)) }
            },
        )
    }
}

@Composable
private fun RestoreFileRow(file: BackupFile, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(formatDate(file.createdAt), style = MaterialTheme.typography.bodyLarge)
            WpMuted(file.name)
        }
        if (selected) {
            Icon(CheckIcon, contentDescription = stringResource(R.string.c_selected), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PassphraseField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(Accent),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun WarningBox(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(12.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

private fun formatDate(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

@Composable
private fun errorText(error: BackupError): String = when (error) {
    BackupError.PassphraseTooShort -> stringResource(R.string.c_passphrase_too_short)
    BackupError.WrongPassphrase -> stringResource(R.string.c_error_wrong_passphrase)
    BackupError.NotABackup -> stringResource(R.string.c_error_not_backup)
    BackupError.NewerVersion -> stringResource(R.string.c_error_newer)
    BackupError.NotConfigured -> stringResource(R.string.c_error_not_configured)
    BackupError.NotConnected -> stringResource(R.string.c_error_not_connected)
    BackupError.DriveAuth -> stringResource(R.string.c_error_drive_auth)
    BackupError.Network -> stringResource(R.string.c_error_network)
    is BackupError.DriveHttp -> stringResource(R.string.c_error_drive, error.code)
    BackupError.GoogleUnavailable -> stringResource(R.string.c_google_unavailable)
    BackupError.Cancelled -> stringResource(R.string.c_error_cancelled)
    BackupError.Generic -> stringResource(R.string.c_error_generic)
}

@Composable
private fun noticeText(notice: BackupNotice): String = when (notice) {
    BackupNotice.PASSPHRASE_SAVED -> stringResource(R.string.c_passphrase_saved)
    BackupNotice.BACKUP_DONE -> stringResource(R.string.c_backup_done)
    BackupNotice.RESTORE_DONE -> stringResource(R.string.c_restore_done)
}
