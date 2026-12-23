package com.dloren.mispantallas.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.isLicenseEnding
import com.dloren.mispantallas.util.licenseEndingText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Aviso persistente de que la licencia venció y la app está en modo solo lectura. */
@Composable
fun ReadOnlyBanner(modifier: Modifier = Modifier) {
    WarningBanner(
        text = stringResource(R.string.license_readonly_banner),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier
    )
}

/** Aviso de que la licencia está por vencer. Mientras falte bastante no se ve. */
@Composable
fun LicenseEndingBanner(expiresAtMillis: Long, modifier: Modifier = Modifier) {
    val today = rememberToday()
    if (!isLicenseEnding(expiresAtMillis, today)) return
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    WarningBanner(
        text = stringResource(
            R.string.license_ending_banner,
            licenseEndingText(LocalContext.current, expiresAtMillis, today),
            dateFormat.format(Date(expiresAtMillis))
        ),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier
    )
}

@Composable
private fun WarningBanner(text: String, containerColor: Color, contentColor: Color, modifier: Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = containerColor) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = contentColor)
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
