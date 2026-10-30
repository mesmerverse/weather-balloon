package com.mesmerverse.weatherballoon.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mesmerverse.weatherballoon.WeatherViewModel
import com.mesmerverse.weatherballoon.data.OpenMeteo
import com.mesmerverse.weatherballoon.ui.theme.SkyPalette

/**
 * Where the forecast comes from, opened from the footer attribution: the
 * Open-Meteo credit and link live here, next to the choice of the public
 * instance or a self-hosted one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceSheet(
    state: WeatherViewModel.UiState,
    palette: SkyPalette,
    onDismiss: () -> Unit,
    onSave: (forecast: String?, geocoding: String?) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var custom by remember { mutableStateOf(state.forecastServer != null) }
    var forecastInput by remember { mutableStateOf(state.forecastServer ?: "") }
    var geocodingInput by remember { mutableStateOf(state.geocodingServer ?: "") }

    val forecastServer = OpenMeteo.normalizeServer(forecastInput)
    // Blank means "use the public geocoder", which is valid.
    val geocodingServer = geocodingInput.takeIf { it.isNotBlank() }?.let(OpenMeteo::normalizeServer)
    val geocodingValid = geocodingInput.isBlank() || geocodingServer != null
    val canSave = !custom || (forecastServer != null && geocodingValid)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text("Weather data", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Forecasts and place search come from Open-Meteo: open source, " +
                    "keyless, no account. Weather data is licensed CC BY 4.0.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { uriHandler.openUri("https://open-meteo.com") },
                // Line the label up with the text above, not the button's padding.
                modifier = Modifier.offset(x = (-12).dp),
            ) {
                Text("Visit open-meteo.com", color = palette.halo)
            }

            Text(
                "SERVER",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            Column(Modifier.selectableGroup()) {
                ServerOption(
                    title = "Public Open-Meteo",
                    subtitle = "api.open-meteo.com",
                    selected = !custom,
                    palette = palette,
                ) { custom = false }
                ServerOption(
                    title = "Your own server",
                    subtitle = "A self-hosted Open-Meteo instance, HTTPS only",
                    selected = custom,
                    palette = palette,
                ) { custom = true }
            }

            if (custom) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = forecastInput,
                    onValueChange = { forecastInput = it },
                    label = { Text("Forecast server") },
                    placeholder = { Text("https://weather.example.com") },
                    isError = forecastInput.isNotBlank() && forecastServer == null,
                    supportingText = {
                        Text(
                            if (forecastInput.isNotBlank() && forecastServer == null) {
                                invalidServerHint(forecastInput)
                            } else {
                                "The app requests /v1/forecast on this server"
                            },
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = geocodingInput,
                    onValueChange = { geocodingInput = it },
                    label = { Text("Place search server (optional)") },
                    placeholder = { Text("https://geocoding.example.com") },
                    isError = !geocodingValid,
                    supportingText = {
                        Text(
                            if (!geocodingValid) {
                                invalidServerHint(geocodingInput)
                            } else {
                                "Blank uses the public geocoder, which sees only what you type in search"
                            },
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (custom) onSave(forecastServer, geocodingServer) else onSave(null, null)
                    onDismiss()
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = palette.halo),
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Save")
            }
        }
    }
}

// Every request stays encrypted, custom servers included: the forecast request
// carries the (rounded) coordinates. Say why plain http is refused rather than
// leaving a self-hoster to guess.
private fun invalidServerHint(input: String): String =
    if (input.trim().startsWith("http://", ignoreCase = true)) {
        "Plain http isn't supported. Serve it over HTTPS, for example behind a reverse proxy"
    } else {
        "Not a valid https:// address. Use the host, optional port and path only"
    }

@Composable
private fun ServerOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    palette: SkyPalette,
    onSelect: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = palette.halo),
        )
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
