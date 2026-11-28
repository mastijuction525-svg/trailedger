package org.trailedger.feature.mapdata

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import org.trailedger.core.model.ChunkStatus
import org.trailedger.core.model.MapChunk
import kotlin.math.roundToInt

@Composable
fun MapDataScreen(viewModel: MapDataViewModel = viewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val providers by viewModel.providers.collectAsState()
    val chunks by viewModel.chunks.collectAsState()
    val location by viewModel.location.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()

    val provider = viewModel.activeProvider()
    var radius by remember { mutableStateOf(settings.autoCacheRadiusKm) }
    var confirmDelete by remember { mutableStateOf(false) }
    var satelliteName by remember { mutableStateOf("Custom satellite") }
    var satelliteUrl by remember { mutableStateOf("") }
    var satelliteAttribution by remember { mutableStateOf("") }
    var satelliteLicense by remember { mutableStateOf("") }

    LaunchedEffect(settings.autoCacheRadiusKm) { radius = settings.autoCacheRadiusKm }

    val locationPermissions = remember {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.useCurrentLocation()
        }
    }

    fun findLocation() {
        val granted = locationPermissions.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) viewModel.useCurrentLocation() else locationLauncher.launch(locationPermissions)
    }

    LazyColumn(Modifier.fillMaxWidth()) {
        item {
            Column(Modifier.padding(16.dp)) {
                Text("Map data", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Offline regions are stored only on this device. No map tile request is made for GPS recording.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Active source", style = MaterialTheme.typography.labelMedium)
                    Text(provider?.name ?: "Loading…", style = MaterialTheme.typography.titleMedium)
                    if (provider != null) {
                        Text("Attribution: ${provider.attribution}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "License: ${provider.licenseName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                MapDataViewModel.openLicense(context, provider.licenseUrl)
                            }
                        )
                        Text(
                            if (provider.allowsOfflineDownload) "Offline downloads permitted" else "Offline downloads not permitted",
                            color = if (provider.allowsOfflineDownload) Color(0xFF81C784) else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            if (provider.allowsBackgroundPrefetch) {
                                "Provider permits background prefetch"
                            } else {
                                "Automatic background prefetch disabled by provider terms"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                providers.forEach { item ->
                    FilterChip(
                        selected = item.id == settings.activeMapProviderId,
                        onClick = { viewModel.setActiveProvider(item.id) },
                        label = { Text(item.name) }
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom satellite layer", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Satellite imagery is not bundled because licenses vary. Add a legally usable HTTPS XYZ raster source you are authorized to download.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = satelliteName,
                        onValueChange = { satelliteName = it },
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = satelliteUrl,
                        onValueChange = { satelliteUrl = it },
                        label = { Text("Tile URL ({z}/{x}/{y})") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = satelliteAttribution,
                        onValueChange = { satelliteAttribution = it },
                        label = { Text("Attribution") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = satelliteLicense,
                        onValueChange = { satelliteLicense = it },
                        label = { Text("License URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedButton(onClick = {
                        viewModel.addSatelliteSource(
                            satelliteName,
                            satelliteUrl,
                            satelliteAttribution,
                            satelliteLicense
                        )
                    }) { Text("Add satellite source") }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline radius: ${radius} km", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = radius.toFloat(),
                        onValueChange = { radius = it.roundToInt().coerceIn(1, 50) },
                        valueRange = 1f..50f,
                        steps = 48,
                        onValueChangeFinished = { viewModel.setRadius(radius) }
                    )
                    Text("Cache quota: ${settings.mapCacheQuotaMb} MB", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.setQuota(settings.mapCacheQuotaMb - 256) }) { Text("-256 MB") }
                        OutlinedButton(onClick = { viewModel.setQuota(settings.mapCacheQuotaMb + 256) }) { Text("+256 MB") }
                    }
                    Text("Expire after: ${settings.mapCacheTtlDays} days", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.setTtl(settings.mapCacheTtlDays - 1) }) { Text("-1 day") }
                        OutlinedButton(onClick = { viewModel.setTtl(settings.mapCacheTtlDays + 1) }) { Text("+1 day") }
                    }
                    ToggleRow("Wi-Fi only", settings.wifiOnlyDownloads) { viewModel.setWifiOnly(it) }
                    ToggleRow("Charging only", settings.chargingOnlyDownloads) { viewModel.setChargingOnly(it) }
                    ToggleRow("Allow mobile data", settings.allowMobileDataDownloads) { viewModel.setMobileData(it) }
                    ToggleRow("Allow automatic nearby cache", settings.autoCacheEnabled) { viewModel.setAutomaticCache(it) }
                    Text(
                        if (settings.autoCacheEnabled) {
                            "Bundled sources do not permit background prefetch, so downloads remain manual."
                        } else {
                            "Automatic prefetch is off. Download manually below; no background tile fetching occurs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Download area", style = MaterialTheme.typography.titleSmall)
                    val fix = location
                    Text(
                        if (fix == null) "Location: not acquired" else
                            "Location: %.4f, %.4f".format(fix.first, fix.second),
                        style = MaterialTheme.typography.bodySmall
                    )
                    val block = viewModel.blockedReason()
                    if (block.isNotEmpty()) {
                        Text("Blocked: $block", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { findLocation() }) { Text("Use my location") }
                        Button(
                            onClick = { viewModel.downloadHere(radius) },
                            enabled = !busy && location != null && block.isEmpty()
                        ) { Text(if (busy) "Downloading…" else "Download") }
                    }
                    if (busy) CircularProgressIndicator()
                    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.pauseAll() }) { Text("Pause") }
                        OutlinedButton(onClick = { viewModel.resumeAll() }) { Text("Resume") }
                        OutlinedButton(onClick = { viewModel.revalidate() }) { Text("Verify") }
                        OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete cache") }
                    }
                }
            }
        }

        item {
            Text(
                "Cached chunks (${chunks.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        items(chunks, key = { it.id }) { chunk -> ChunkRow(chunk) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete offline map cache?") },
            text = { Text("This removes downloaded regions for the active provider from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCache()
                    confirmDelete = false
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChunkRow(chunk: MapChunk) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "Ring ${chunk.priorityRing}  •  z${chunk.zoom}  •  ${chunk.x}/${chunk.y}",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "${chunk.status.name}  •  ${chunk.completedTiles}/${chunk.totalTiles} tiles  •  ${formatBytes(chunk.bytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = when (chunk.status) {
                    ChunkStatus.READY -> Color(0xFF81C784)
                    ChunkStatus.FAILED -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            if (chunk.totalTiles > 0 && chunk.status != ChunkStatus.READY) {
                @Suppress("DEPRECATION")
                LinearProgressIndicator(
                    progress = (chunk.completedTiles.toFloat() / chunk.totalTiles).coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
            chunk.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
