package com.dloren.mispantallas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dloren.mispantallas.R
import com.dloren.mispantallas.util.STREAMING_PLATFORMS
import com.dloren.mispantallas.util.colorForPlatform
import com.dloren.mispantallas.util.findListedPlatform

/**
 * Lista desplegable con las plataformas de streaming más comunes y las que guardó el
 * usuario (cada una con su color) más una opción "Otra" que revela un campo libre para
 * una plataforma nueva, con un botón para guardarla en la lista.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformSelector(
    platform: String,
    onPlatformChange: (String) -> Unit,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val savedPlatforms by settingsViewModel.savedPlatforms.collectAsStateWithLifecycle()
    val listedPlatforms = STREAMING_PLATFORMS.map { it.name } + savedPlatforms
    var expanded by remember { mutableStateOf(false) }
    // Con "Otra" elegida el campo libre sigue a la vista aunque esté vacío.
    var isTyping by remember { mutableStateOf(false) }
    val isCustom = isTyping || (platform.isNotBlank() && platform !in listedPlatforms)

    Column(modifier = modifier) {
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { if (enabled) expanded = it }
        ) {
            OutlinedTextField(
                value = if (isCustom) stringResource(R.string.platform_other) else platform,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(stringResource(R.string.field_platform)) },
                leadingIcon = if (isCustom || platform.isBlank()) {
                    null
                } else {
                    { PlatformDot(colorForPlatform(platform)) }
                },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                listedPlatforms.forEach { name ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PlatformDot(colorForPlatform(name))
                                Text(text = name, modifier = Modifier.padding(start = 8.dp))
                            }
                        },
                        onClick = {
                            isTyping = false
                            onPlatformChange(name)
                            expanded = false
                        },
                        trailingIcon = if (name in savedPlatforms) {
                            {
                                IconButton(onClick = { settingsViewModel.removePlatform(name) }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.platform_remove, name)
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.platform_other)) },
                    onClick = {
                        isTyping = true
                        onPlatformChange("")
                        expanded = false
                    }
                )
            }
        }
        if (isCustom) {
            OutlinedTextField(
                value = platform,
                onValueChange = {
                    isTyping = true
                    onPlatformChange(it)
                },
                readOnly = !enabled,
                label = { Text(stringResource(R.string.platform_other)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
            if (enabled) {
                TextButton(
                    onClick = {
                        val name = platform.trim()
                        val listed = findListedPlatform(name, savedPlatforms)
                        if (listed == null) settingsViewModel.savePlatform(name)
                        isTyping = false
                        onPlatformChange(listed ?: name)
                    },
                    enabled = platform.isNotBlank()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(
                        text = stringResource(R.string.platform_save),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformDot(color: Color) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(color, CircleShape)
    )
}
