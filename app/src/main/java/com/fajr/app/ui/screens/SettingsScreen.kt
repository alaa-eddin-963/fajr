package com.fajr.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fajr.app.R
import com.fajr.app.data.Settings
import com.fajr.app.prayer.CalculationMethod
import com.fajr.app.ui.theme.Fajr
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: Settings,
    exactAlarmsAllowed: Boolean,
    locating: Boolean,
    onBack: () -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    onUpdateLocation: () -> Unit,
    onEnterManually: () -> Unit,
    onAllowExactAlarms: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .safeDrawingPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Fajr.GoldPale)
            }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleMedium, color = Fajr.Ivory)
        }

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Section(R.string.section_location) {
                val place = settings.place
                Text(
                    text = when {
                        place == null -> stringResource(R.string.no_location)
                        place.name != null -> place.name
                        else -> coordinates(place.latitude, place.longitude)
                    },
                    color = Fajr.Ivory,
                )
                if (place != null) {
                    Text(
                        coordinates(place.latitude, place.longitude),
                        style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onUpdateLocation, enabled = !locating) {
                        Text(stringResource(if (locating) R.string.locating else R.string.update_location), color = Fajr.Gold)
                    }
                    TextButton(onClick = onEnterManually) {
                        Text(stringResource(R.string.enter_manually), color = Fajr.Gold)
                    }
                }
            }

            Section(R.string.section_method) {
                Text(stringResource(R.string.method_help), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                CalculationMethod.entries.forEach { m ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChange { it.copy(method = m) } }
                            .padding(vertical = 2.dp),
                    ) {
                        RadioButton(
                            selected = settings.method == m,
                            onClick = { onChange { it.copy(method = m) } },
                            colors = RadioButtonDefaults.colors(selectedColor = Fajr.Gold, unselectedColor = Fajr.Muted),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(methodName(m)), color = Fajr.Ivory)
                            Text(
                                String.format(Locale.getDefault(), "%s°", formatAngle(m.fajrAngle)),
                                style = MaterialTheme.typography.bodySmall, color = Fajr.Muted,
                            )
                        }
                    }
                }
            }

            Section(R.string.section_adjust) {
                Text(stringResource(R.string.adjust_help), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { onChange { it.copy(fajrOffsetMinutes = (it.fajrOffsetMinutes - 1).coerceAtLeast(-30)) } },
                    ) { Text("−", style = MaterialTheme.typography.headlineSmall, color = Fajr.Gold) }
                    Text(
                        stringResource(R.string.minutes_signed, settings.fajrOffsetMinutes),
                        color = Fajr.Ivory, modifier = Modifier.width(120.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    TextButton(
                        onClick = { onChange { it.copy(fajrOffsetMinutes = (it.fajrOffsetMinutes + 1).coerceAtMost(30)) } },
                    ) { Text("+", style = MaterialTheme.typography.headlineSmall, color = Fajr.Gold) }
                }
            }

            Section(R.string.section_reminders) {
                ToggleRow(R.string.remind_fajr, settings.fajrReminder) { v -> onChange { it.copy(fajrReminder = v) } }
                ToggleRow(R.string.remind_sunrise, settings.sunriseReminder) { v -> onChange { it.copy(sunriseReminder = v) } }
                if (settings.sunriseReminder) {
                    Text(stringResource(R.string.remind_sunrise_before), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 20, 30).forEach { min ->
                            FilterChip(
                                selected = settings.sunriseReminderMinutes == min,
                                onClick = { onChange { it.copy(sunriseReminderMinutes = min) } },
                                label = { Text(stringResource(R.string.minutes_short, min)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Fajr.Gold,
                                    selectedLabelColor = Fajr.EmeraldDeep,
                                    labelColor = Fajr.GoldPale,
                                ),
                            )
                        }
                    }
                }
                if ((settings.fajrReminder || settings.sunriseReminder) && !exactAlarmsAllowed) {
                    HorizontalDivider(color = Fajr.Gold.copy(alpha = 0.12f))
                    Text(stringResource(R.string.exact_alarm_help), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                    TextButton(onClick = onAllowExactAlarms) {
                        Text(stringResource(R.string.allow_exact_alarms), color = Fajr.Gold)
                    }
                }
            }

            Text(
                stringResource(R.string.disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = Fajr.Muted.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Fajr.EmeraldDeep.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(title).uppercase(), style = MaterialTheme.typography.labelMedium, color = Fajr.Gold)
        content()
    }
}

@Composable
private fun ToggleRow(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
    ) {
        Text(stringResource(label), color = Fajr.Ivory, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Fajr.EmeraldDeep,
                checkedTrackColor = Fajr.Gold,
                uncheckedThumbColor = Fajr.Muted,
                uncheckedTrackColor = Fajr.EmeraldDeep,
            ),
        )
    }
}

/** Manual latitude/longitude entry, for when location is off or the user wants another city. */
@Composable
fun ManualLocationDialog(onDismiss: () -> Unit, onConfirm: (Double, Double) -> Unit) {
    var lat by remember { mutableStateOf("") }
    var lng by remember { mutableStateOf("") }
    val latV = lat.replace(',', '.').toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lngV = lng.replace(',', '.').toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Fajr.EmeraldSurface,
        title = { Text(stringResource(R.string.enter_manually), color = Fajr.Ivory) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.manual_help), style = MaterialTheme.typography.bodySmall, color = Fajr.Muted)
                OutlinedTextField(
                    value = lat, onValueChange = { lat = it },
                    label = { Text(stringResource(R.string.latitude)) },
                    placeholder = { Text("33.5138") },
                    isError = lat.isNotBlank() && latV == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    value = lng, onValueChange = { lng = it },
                    label = { Text(stringResource(R.string.longitude)) },
                    placeholder = { Text("36.2765") },
                    isError = lng.isNotBlank() && lngV == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(latV!!, lngV!!) }, enabled = latV != null && lngV != null) {
                Text(stringResource(R.string.save), color = if (latV != null && lngV != null) Fajr.Gold else Fajr.Muted.copy(alpha = 0.4f))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Fajr.Muted) }
        },
    )
}

/** Coordinates read left to right in every language; the isolate keeps minus signs in place in Arabic. */
private fun coordinates(lat: Double, lng: Double): String =
    "\u2066" + String.format(Locale.US, "%.4f°, %.4f°", lat, lng) + "\u2069"

private fun formatAngle(a: Double): String =
    if (a % 1.0 == 0.0) a.toInt().toString() else a.toString()

@StringRes
private fun methodName(m: CalculationMethod): Int = when (m) {
    CalculationMethod.MUSLIM_WORLD_LEAGUE -> R.string.method_mwl
    CalculationMethod.UMM_AL_QURA -> R.string.method_umm_al_qura
    CalculationMethod.EGYPTIAN -> R.string.method_egypt
    CalculationMethod.KARACHI -> R.string.method_karachi
    CalculationMethod.ISNA -> R.string.method_isna
    CalculationMethod.TURKEY_DIYANET -> R.string.method_diyanet
    CalculationMethod.GULF -> R.string.method_gulf
    CalculationMethod.MALAYSIA_JAKIM -> R.string.method_jakim
    CalculationMethod.SINGAPORE -> R.string.method_singapore
    CalculationMethod.TEHRAN -> R.string.method_tehran
}
