package com.dloren.mispantallas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Client
import com.dloren.mispantallas.data.clientFrom
import com.dloren.mispantallas.data.completedWith
import com.dloren.mispantallas.data.suggestionsFor
import com.dloren.mispantallas.util.WhatsAppHelper

/**
 * Las casillas de nombre y WhatsApp de un cliente. Mientras se escribe en una, debajo salen los
 * [knownClients] que coinciden: al tocar uno se llenan las dos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClientFields(
    client: Client,
    onClientChange: (Client) -> Unit,
    knownClients: List<Client>,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false
) {
    var query by remember { mutableStateOf("") }
    val suggestions = remember(knownClients, query, client) { knownClients.suggestionsFor(query) - client }
    val needsContactPick = client.name.isNotBlank() && client.phone.isNotBlank() &&
        !WhatsAppHelper.isContact(client.phone)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = client.name,
            onValueChange = {
                query = it
                onClientChange(client.copy(name = it))
            },
            label = { Text(stringResource(R.string.field_client_name)) },
            singleLine = true,
            readOnly = readOnly,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = client.phone,
            onValueChange = {
                query = it
                onClientChange(client.copy(phone = it))
            },
            label = { Text(stringResource(R.string.field_client_phone)) },
            supportingText = {
                Text(
                    stringResource(
                        if (needsContactPick) R.string.client_phone_not_a_contact else R.string.field_client_phone_hint
                    )
                )
            },
            singleLine = true,
            readOnly = readOnly,
            modifier = Modifier.fillMaxWidth()
        )
        if (suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { suggestion ->
                    SuggestionChip(
                        onClick = {
                            query = ""
                            onClientChange(suggestion)
                        },
                        label = {
                            Text(
                                text = listOf(suggestion.name, suggestion.phone).filter { it.isNotBlank() }.joinToString(" · "),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}

/** Pide el cliente de una o varias pantallas. Con solo el WhatsApp de uno conocido, le pone su nombre. */
@Composable
internal fun ClientDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Client) -> Unit,
    initial: Client = Client(),
    knownClients: List<Client> = emptyList()
) {
    var client by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ClientFields(
                client = client,
                onClientChange = { client = it },
                knownClients = knownClients,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(clientFrom(client.name, client.phone).completedWith(knownClients)) },
                enabled = !client.isBlank
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

/** De quién es la pantalla, en las listas. */
@Composable
internal fun ClientLabel(client: Client, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = client.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
