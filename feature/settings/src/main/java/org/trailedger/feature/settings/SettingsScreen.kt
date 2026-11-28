package org.trailedger.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsState()
    val storage by viewModel.storage.collectAsState()
    val message by viewModel.message.collectAsState()

    var includeMaps by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    var weight by remember { mutableStateOf(settings.bodyWeightKg) }
    var threshold by remember { mutableStateOf(settings.autoPauseSpeedThresholdMps) }

    LaunchedEffect(settings.bodyWeightKg) { weight = settings.bodyWeightKg }
    LaunchedEffect(settings.autoPauseSpeedThresholdMps) { threshold = settings.autoPauseSpeedThresholdMps }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.createBackup(uri, includeMaps)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) viewModel.restoreBackup(uri) }

    LazyColumn(Modifier.fillMaxWidth()) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "No account. No analytics. No upload. Your data stays on this device unless you export it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recording", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.useMetricUnits,
                            onClick = { viewModel.setUnits(true) },
                            label = { Text("Metric") }
                        )
                        FilterChip(
                            selected = !settings.useMetricUnits,
                            onClick = { viewModel.setUnits(false) },
                            label = { Text("Imperial") }
                        )
                    }
                    Text("Body weight: ${weight.toInt()} kg", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = weight.toFloat(),
                        onValueChange = { weight = it.toDouble() },
                        valueRange = 20f..250f,
                        onValueChangeFinished = { viewModel.setBodyWeight(weight.toDouble()) }
                    )
                    Text("GPS interval: ${settings.gpsIntervalMillis} ms", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(500L, 1_000L, 2_000L, 5_000L).forEach { interval ->
                            OutlinedButton(onClick = { viewModel.setGpsInterval(interval) }) {
                                Text("${interval / 1_000L}s")
                            }
                        }
                    }
                    Text(
                        "Minimum GPS distance: ${settings.gpsMinDistanceMeters.toInt()} m",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.setGpsMinDistance(settings.gpsMinDistanceMeters - 1f) }) { Text("-1 m") }
                        OutlinedButton(onClick = { viewModel.setGpsMinDistance(settings.gpsMinDistanceMeters + 1f) }) { Text("+1 m") }
                    }
                    SettingSwitch("Auto-pause", settings.autoPauseEnabled) { viewModel.setAutoPause(it) }
                    if (settings.autoPauseEnabled) {
                        Text(
                            "Pause speed: ${"%.1f".format(threshold)} m/s",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = threshold,
                            onValueChange = { threshold = it },
                            valueRange = 0.1f..3f,
                            onValueChangeFinished = { viewModel.setAutoPauseThreshold(threshold) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.setAutoPauseDelay(settings.autoPauseDelayMillis - 1_000L) }) { Text("Shorter delay") }
                            OutlinedButton(onClick = { viewModel.setAutoPauseDelay(settings.autoPauseDelayMillis + 1_000L) }) { Text("Longer delay") }
                        }
                    }
                    SettingSwitch("Dark theme", settings.darkTheme) { viewModel.setDarkTheme(it) }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Storage & privacy", style = MaterialTheme.typography.titleMedium)
                    Text("Database: ${SettingsViewModel.formatBytes(storage.databaseBytes)}")
                    Text("Offline maps: ${SettingsViewModel.formatBytes(storage.mapBytes)}")
                    Text("Local backups: ${storage.backups}")
                    SettingSwitch("Include maps in backups", includeMaps) { includeMaps = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { backupLauncher.launch("trailedger-backup.zip") }) { Text("Back up") }
                        OutlinedButton(onClick = { restoreLauncher.launch("*/*") }) { Text("Restore") }
                        OutlinedButton(onClick = { viewModel.refreshStorage() }) { Text("Refresh") }
                    }
                    OutlinedButton(onClick = { confirmDelete = true }) {
                        Text("Delete all local data")
                    }
                    message?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            Column(Modifier.padding(16.dp)) {
                Text("TrailLedger 0.1.0", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Map attribution and licenses are shown in Map Data. OpenStreetMap data is © OpenStreetMap contributors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all local data?") },
            text = {
                Text(
                    "This permanently removes every activity, GPS track, personal record, offline map region, backup record and setting from this device. It cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteEverything()
                    confirmDelete = false
                }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
