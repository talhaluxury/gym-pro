package com.gympro.app.presentation.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.gympro.app.R
import com.gympro.app.data.backup.BackupManager
import com.gympro.app.data.backup.BackupResult
import com.gympro.app.presentation.components.ConfirmationDialog
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.theme.GymColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.system.exitProcess

data class BackupUiState(
    val working: Boolean = false,
    @StringRes val messageRes: Int? = null,
    val isError: Boolean = false,
    val restartNeeded: Boolean = false
)

@HiltViewModel
class BackupViewModel @Inject constructor(private val backup: BackupManager) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun export(uri: Uri) {
        if (_state.value.working) return
        _state.value = BackupUiState(working = true)
        viewModelScope.launch {
            val result = backup.export(uri)
            _state.update {
                BackupUiState(
                    messageRes = if (result == BackupResult.SUCCESS) R.string.backup_done_export else errorRes(result),
                    isError = result != BackupResult.SUCCESS
                )
            }
        }
    }

    fun restore(uri: Uri) {
        if (_state.value.working) return
        _state.value = BackupUiState(working = true)
        viewModelScope.launch {
            val result = backup.stageRestore(uri)
            _state.update {
                if (result == BackupResult.SUCCESS) BackupUiState(messageRes = R.string.backup_done_restore, restartNeeded = true)
                else BackupUiState(messageRes = errorRes(result), isError = true)
            }
        }
    }

    private fun errorRes(result: BackupResult): Int = when (result) {
        BackupResult.NOT_A_BACKUP -> R.string.backup_err_not_backup
        BackupResult.TOO_NEW -> R.string.backup_err_too_new
        BackupResult.CORRUPT -> R.string.backup_err_corrupt
        else -> R.string.backup_err_io
    }
}

@Composable
fun BackupScreen(onBack: () -> Unit, vm: BackupViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmRestore by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.export(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.restore(uri)
    }

    Column(Modifier.fillMaxSize()) {
        GymTopBar(stringResource(R.string.settings_backup), onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GymSurfaceCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_export_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_export_body), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                PrimaryButton(
                    text = stringResource(R.string.backup_export_button),
                    onClick = {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("gympro-backup-$stamp.zip")
                    },
                    modifier = Modifier.padding(top = 12.dp),
                    enabled = !state.working && !state.restartNeeded,
                    loading = state.working,
                    leadingIcon = Icons.Filled.Save
                )
            }
            GymSurfaceCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_restore_body), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
                SecondaryButton(
                    text = stringResource(R.string.backup_restore_button),
                    onClick = { confirmRestore = true },
                    modifier = Modifier.padding(top = 12.dp),
                    enabled = !state.working && !state.restartNeeded,
                    leadingIcon = Icons.Filled.Restore
                )
            }
            state.messageRes?.let { res ->
                Text(
                    stringResource(res),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state.isError) GymColors.Orange else GymColors.TextPrimary
                )
            }
            if (state.restartNeeded) {
                PrimaryButton(
                    text = stringResource(R.string.backup_close_app),
                    onClick = {
                        // The staged restore is applied when the process starts again, so the process must really end.
                        context.findActivity()?.finishAffinity()
                        exitProcess(0)
                    }
                )
            }
        }
    }

    if (confirmRestore) {
        ConfirmationDialog(
            title = stringResource(R.string.backup_restore_confirm_title),
            message = stringResource(R.string.backup_restore_confirm_message),
            confirmText = stringResource(R.string.backup_restore_confirm_action),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                confirmRestore = false
                restoreLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { confirmRestore = false }
        )
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
