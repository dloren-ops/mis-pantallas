package com.dloren.mispantallas.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.AutoBackupState
import com.dloren.mispantallas.util.BackupData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Activar la copia automática, o ver cómo va. */
@Composable
internal fun AutoBackupCard(
    autoBackupViewModel: AutoBackupViewModel,
    accountViewModel: AccountViewModel,
    isReadOnly: Boolean
) {
    val context = LocalContext.current
    val state = autoBackupViewModel.state.collectAsStateWithLifecycle().value ?: return
    val isWorking by autoBackupViewModel.isWorking.collectAsStateWithLifecycle()
    // El archivo elegido ya tenía una copia con datos que no están en el teléfono.
    var found by remember { mutableStateOf<Pair<Uri, BackupData>?>(null) }

    fun toast(text: Int) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun onStarted(isStarted: Boolean) = toast(if (isStarted) R.string.auto_backup_started else R.string.auto_backup_start_error)

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            autoBackupViewModel.choose(uri, onOtherData = { found = uri to it }, onStarted = ::onStarted)
        }
    }

    fun chooseFile() = filePicker.launch(AUTO_BACKUP_FILE_NAME)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(if (state.isOn) R.string.auto_backup_title_on else R.string.auto_backup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (state.isOn) {
                AutoBackupStatus(state)
            } else {
                Text(stringResource(R.string.auto_backup_what), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.auto_backup_where), style = MaterialTheme.typography.bodyMedium)
            }
            if (isWorking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            AutoBackupButtons(
                isOn = state.isOn,
                enabled = !isWorking,
                onChooseFile = ::chooseFile,
                onSaveNow = {
                    autoBackupViewModel.saveNow { isSaved ->
                        toast(if (isSaved) R.string.auto_backup_saved else R.string.auto_backup_save_error)
                    }
                },
                onStop = autoBackupViewModel::stop
            )
        }
    }

    found?.let { (uri, data) ->
        FoundBackupDialog(
            isReadOnly = isReadOnly,
            onRecover = {
                found = null
                accountViewModel.importBackup(data) { result ->
                    showImportResult(context, result)
                    autoBackupViewModel.start(uri, ::onStarted)
                }
            },
            onChooseOther = {
                found = null
                chooseFile()
            },
            onDismiss = { found = null }
        )
    }
}

/** El archivo elegido trae datos que se perderían. En solo lectura no se pueden agregar al teléfono. */
@Composable
private fun FoundBackupDialog(
    isReadOnly: Boolean,
    onRecover: () -> Unit,
    onChooseOther: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auto_backup_found_title)) },
        text = {
            Text(stringResource(if (isReadOnly) R.string.auto_backup_found_message_readonly else R.string.auto_backup_found_message))
        },
        confirmButton = {
            TextButton(onClick = if (isReadOnly) onChooseOther else onRecover) {
                Text(stringResource(if (isReadOnly) R.string.auto_backup_found_choose_other else R.string.auto_backup_found_recover))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AutoBackupStatus(state: AutoBackupState) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val progress = state.progress
    Text(
        text = if (progress.savedMillis > 0L) {
            stringResource(R.string.auto_backup_last, dateFormat.format(Date(progress.savedMillis)))
        } else {
            stringResource(R.string.auto_backup_nothing_yet)
        },
        style = MaterialTheme.typography.bodyMedium
    )
    Text(
        text = stringResource(
            if (state.isInGoogleDrive) R.string.auto_backup_file_drive else R.string.auto_backup_file,
            state.fileName.ifBlank { AUTO_BACKUP_FILE_NAME }
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val warning = when {
        progress.isFileTaken -> stringResource(R.string.auto_backup_file_taken)
        progress.isFailing -> stringResource(R.string.auto_backup_failing, dateFormat.format(Date(progress.failingSinceMillis)))
        state.isOnThisPhone -> stringResource(R.string.auto_backup_on_phone)
        else -> null
    }
    if (warning != null) {
        Text(
            text = warning,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoBackupButtons(
    isOn: Boolean,
    enabled: Boolean,
    onChooseFile: () -> Unit,
    onSaveNow: () -> Unit,
    onStop: () -> Unit
) {
    if (!isOn) {
        Button(onClick = onChooseFile, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auto_backup_start))
        }
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onSaveNow, enabled = enabled) {
            Text(stringResource(R.string.auto_backup_save_now))
        }
        OutlinedButton(onClick = onChooseFile, enabled = enabled) {
            Text(stringResource(R.string.auto_backup_change))
        }
        TextButton(onClick = onStop, enabled = enabled) {
            Text(stringResource(R.string.auto_backup_stop))
        }
    }
}

private const val AUTO_BACKUP_FILE_NAME = "MisPantallas_copia_automatica.json"
