package com.dloren.mispantallas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Account
import com.dloren.mispantallas.data.ProviderRenewal
import com.dloren.mispantallas.data.providerRenewals
import com.dloren.mispantallas.util.WhatsAppHelper

/**
 * Cuentas que hay que renovar con el proveedor (Netflix, Disney+, etc.), en
 * orden de vencimiento de ese ciclo, para no olvidarse de pagarlas/renovarlas
 * cada cierta cantidad de días (1 a 30, según lo que se configure por cuenta).
 * Cada cuenta aparece una sola vez, con la lista de clientes que tienen alguno
 * de sus perfiles. No tiene que ver con el ciclo de alquiler con el cliente,
 * que se maneja desde "Mis Pantallas".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenewalsScreen(
    viewModel: AccountViewModel,
    settingsViewModel: SettingsViewModel,
    onAccountClick: (Long) -> Unit,
    onBack: () -> Unit,
    isReadOnly: Boolean = false
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val renewals = remember(accounts) { accounts.providerRenewals() }
    val whatsappMessage by settingsViewModel.whatsappMessage.collectAsStateWithLifecycle()
    val whatsappFooter by settingsViewModel.whatsappFooter.collectAsStateWithLifecycle()
    val renewalReminderMessage by settingsViewModel.renewalReminderMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.renewals_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isReadOnly) {
                ReadOnlyBanner()
            }
            if (renewals.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_renewals),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(renewals, key = { it.carrier.id }) { renewal ->
                        RenewalCard(
                            renewal = renewal,
                            isReadOnly = isReadOnly,
                            onClick = { onAccountClick(renewal.carrier.id) },
                            onSend = { account ->
                                WhatsAppHelper.sendToWhatsApp(context, account, whatsappMessage, whatsappFooter)
                            },
                            onSendReminder = { account ->
                                WhatsAppHelper.sendRenewalReminder(context, account, renewalReminderMessage)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Una cuenta del proveedor con su cuenta regresiva y los clientes que tienen sus perfiles. */
@Composable
private fun RenewalCard(
    renewal: ProviderRenewal,
    isReadOnly: Boolean,
    onClick: () -> Unit,
    onSend: (Account) -> Unit,
    onSendReminder: (Account) -> Unit
) {
    val account = renewal.carrier
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformAvatar(account.platform)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.platform.ifBlank { account.email.ifBlank { "Cuenta" } },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (account.email.isNotBlank()) {
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    account.providerRemainingDays()?.let { CountdownLabel(it, isProviderCountdown = true) }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            if (renewal.rented.isEmpty()) {
                Text(
                    text = stringResource(R.string.renewal_no_clients),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.renewal_clients),
                    style = MaterialTheme.typography.labelLarge
                )
                renewal.rented.forEach { rented ->
                    RenewalClientRow(
                        account = rented,
                        isReadOnly = isReadOnly,
                        onSend = { onSend(rented) },
                        onSendReminder = { onSendReminder(rented) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RenewalClientRow(
    account: Account,
    isReadOnly: Boolean,
    onSend: () -> Unit,
    onSendReminder: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.clientPhone,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            if (account.profileName.isNotBlank()) {
                Text(
                    text = "Perfil: ${account.profileName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!isReadOnly) {
            IconButton(onClick = onSendReminder) {
                Icon(
                    Icons.Filled.NotificationsActive,
                    contentDescription = stringResource(R.string.send_renewal_reminder),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            IconButton(onClick = onSend) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.send_whatsapp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
