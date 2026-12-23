package com.dloren.mispantallas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Account
import com.dloren.mispantallas.data.ClientScreens
import com.dloren.mispantallas.data.byClient
import com.dloren.mispantallas.util.WhatsAppHelper
import kotlinx.coroutines.launch

/**
 * Los clientes de [accounts], que cambiaron de correo o de contraseña, para mandarle a cada uno
 * sus datos nuevos. A quien ya se le venció el alquiler va aparte: muchas veces la contraseña se
 * cambia justo para que no siga entrando. En [newClientIds] van las pantallas que con el mismo
 * cambio pasaron a otro cliente: a él no le cambió nada, son sus primeros datos.
 */
@Composable
internal fun NotifyClientsDialog(
    accounts: List<Account>,
    viewModel: AccountViewModel,
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit,
    newClientIds: Set<Long> = emptySet()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customChangeHeader by settingsViewModel.loginChangeMessage.collectAsStateWithLifecycle()
    val newClientHeader by settingsViewModel.whatsappMessage.collectAsStateWithLifecycle()
    val footer by settingsViewModel.whatsappFooter.collectAsStateWithLifecycle()
    val changeHeader = customChangeHeader.ifBlank { stringResource(R.string.default_login_change_message) }
    val today = rememberToday()
    // Se conserva aunque Android cierre la app mientras se está en WhatsApp.
    var sentKeys by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val (expired, active) = accounts.byClient().partition { client -> client.accounts.all { it.isExpired(today) } }

    fun send(client: ClientScreens) {
        scope.launch {
            // Se leen al enviar para que vayan los datos recién guardados.
            val current = client.accounts.mapNotNull { viewModel.getAccount(it.id) }
            val header = if (client.accounts.all { it.id in newClientIds }) newClientHeader else changeHeader
            WhatsAppHelper.sendMultipleToWhatsApp(context, current, client.client.phone, header, footer)
            sentKeys = sentKeys + client.key
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.notify_clients_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (active.isNotEmpty()) {
                    Text(stringResource(R.string.notify_clients_message))
                    active.forEach { client ->
                        NotifyClientRow(client, today, isSent = client.key in sentKeys, onSend = { send(client) })
                    }
                }
                if (expired.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.notify_clients_expired),
                        modifier = Modifier.padding(top = if (active.isEmpty()) 0.dp else 8.dp)
                    )
                    expired.forEach { client ->
                        NotifyClientRow(client, today, isSent = client.key in sentKeys, onSend = { send(client) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
private fun NotifyClientRow(client: ClientScreens, today: Long, isSent: Boolean, onSend: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = client.client.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            client.accounts.forEach { account ->
                Text(
                    text = "${account.platform} · ${account.profileName.ifBlank { "-" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (account.isExpired(today)) ClientDaysLabel(account, today)
            }
        }
        if (isSent) {
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.notify_client_sent),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        // Sigue disponible: la app no sabe si en WhatsApp se llegó a enviar.
        TextButton(onClick = onSend) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
            Text(text = "  " + stringResource(R.string.notify_client_send))
        }
    }
}
