package com.dloren.mispantallas.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Account
import com.dloren.mispantallas.data.Payment
import com.dloren.mispantallas.data.priceFor
import com.dloren.mispantallas.data.renewalStartMillis
import com.dloren.mispantallas.data.renewed
import com.dloren.mispantallas.util.DAY_PRESETS
import com.dloren.mispantallas.util.DateUtils
import com.dloren.mispantallas.util.WhatsAppHelper
import com.dloren.mispantallas.util.amountText
import com.dloren.mispantallas.util.filterAmountInput
import com.dloren.mispantallas.util.formatCurrency
import com.dloren.mispantallas.util.parseAmount
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renueva el alquiler de [account]: le suma los días, anota lo que pagó el cliente y, si se deja
 * marcado, le confirma por WhatsApp hasta cuándo quedó. Se abre igual desde todas las listas.
 */
@Composable
internal fun RenewRentalDialog(
    account: Account,
    viewModel: AccountViewModel,
    settingsViewModel: SettingsViewModel,
    onDismiss: () -> Unit,
    onRenewed: (Account) -> Unit = {}
) {
    val context = LocalContext.current
    val confirmationMessage by settingsViewModel.renewalConfirmationMessage.collectAsStateWithLifecycle()
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val today = rememberToday()

    var daysText by remember { mutableStateOf((account.durationDays.takeIf { it > 0 } ?: 30).toString()) }
    var fromExpiry by remember { mutableStateOf(false) }
    // null: no se tocó, así que sigue a los días que se elijan.
    var typedAmount by remember { mutableStateOf<String?>(null) }
    var keepPrice by remember { mutableStateOf(false) }
    var sendConfirmation by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val days = daysText.toIntOrNull() ?: 0
    val usualPrice = account.priceFor(days)
    val amount = typedAmount?.let { parseAmount(it) ?: 0.0 } ?: usualPrice
    val isOtherPrice = usualPrice > 0.0 && amount > 0.0 && amount != usualPrice
    val renewed = account.renewed(
        days = days,
        startMillis = account.renewalStartMillis(fromExpiry, today),
        price = if (usualPrice <= 0.0 || (isOtherPrice && keepPrice)) amount else usualPrice
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (account.platform.isBlank()) {
                    stringResource(R.string.renew_title_generic)
                } else {
                    stringResource(R.string.renew_title, account.platform)
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    ClientLabel(account.client)
                    if (account.profileName.isNotBlank()) {
                        Text(text = "Perfil: ${account.profileName}", style = MaterialTheme.typography.bodySmall)
                    }
                    CountdownLabel(account.remainingDays(today))
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DAY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = days == preset,
                            onClick = { daysText = preset.toString() },
                            label = { Text("$preset días") }
                        )
                    }
                }
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { new -> daysText = new.filter { it.isDigit() } },
                    label = { Text(stringResource(R.string.renew_days)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (account.remainingDays(today) < 0) {
                    Column {
                        ChoiceRow(
                            text = stringResource(R.string.renew_from_today),
                            onClick = { fromExpiry = false }
                        ) { RadioButton(selected = !fromExpiry, onClick = null) }
                        ChoiceRow(
                            text = stringResource(R.string.renew_from_expiry, dateFormat.format(Date(account.endDateMillis))),
                            onClick = { fromExpiry = true }
                        ) { RadioButton(selected = fromExpiry, onClick = null) }
                    }
                }
                if (days > 0) {
                    Text(
                        text = stringResource(R.string.renew_until, dateFormat.format(Date(renewed.endDateMillis))),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = typedAmount ?: amountText(usualPrice),
                    onValueChange = { typedAmount = filterAmountInput(it) },
                    label = { Text(stringResource(R.string.field_payment_amount)) },
                    supportingText = {
                        Text(
                            if (amount > 0.0) {
                                stringResource(R.string.renew_amount_recorded, formatCurrency(amount))
                            } else {
                                stringResource(R.string.renew_amount_empty)
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    if (isOtherPrice) {
                        ChoiceRow(
                            text = stringResource(R.string.renew_keep_price),
                            onClick = { keepPrice = !keepPrice }
                        ) { Checkbox(checked = keepPrice, onCheckedChange = null) }
                    }
                    ChoiceRow(
                        text = stringResource(R.string.renew_send_confirmation),
                        onClick = { sendConfirmation = !sendConfirmation }
                    ) { Checkbox(checked = sendConfirmation, onCheckedChange = null) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    // Un segundo toque mientras se cierra sumaría los días y el pago otra vez.
                    if (isSaving) return@TextButton
                    isSaving = true
                    val payment = if (amount > 0.0) {
                        Payment(
                            accountId = account.id,
                            amount = amount,
                            dateMillis = DateUtils.nowStartOfDayMillis(),
                            note = context.getString(R.string.renew_payment_note, days)
                        )
                    } else {
                        null
                    }
                    viewModel.renew(renewed, payment) {
                        if (sendConfirmation) {
                            WhatsAppHelper.sendRenewalConfirmation(context, renewed, confirmationMessage)
                        } else {
                            val until = dateFormat.format(Date(renewed.endDateMillis))
                            Toast.makeText(context, context.getString(R.string.renewed_until, until), Toast.LENGTH_LONG).show()
                        }
                        onRenewed(renewed)
                    }
                    onDismiss()
                },
                enabled = days > 0
            ) { Text(stringResource(R.string.renew)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

/** Una opción que se marca tocando en cualquier parte de su renglón. */
@Composable
private fun ChoiceRow(text: String, onClick: () -> Unit, control: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        control()
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Cuándo vence el alquiler de [account], con el botón para renovarlo, al abrir la pantalla. */
@Composable
internal fun RentalSummaryCard(account: Account, onRenew: () -> Unit) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val remaining = account.remainingDays(rememberToday())
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (remaining > 0) R.string.rental_expires else R.string.rental_expired,
                        dateFormat.format(Date(account.endDateMillis))
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                CountdownLabel(remaining)
            }
            TextButton(onClick = onRenew) { Text(stringResource(R.string.renew)) }
        }
    }
}
