package org.trailedger.feature.mapdata

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                Text(
                    "MAP SOURCES & OFFLINE REGIONS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Map data",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Offline regions are stored only on this device. No map tile request is made for GPS recording.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Active source",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                    Text(
                        provider?.name ?: "Loading…",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (provider != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.22f)
                                )
                        )
                        Text(
                            "Attribution: ${provider.attribution}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "License: ${provider.licenseName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.clickable {
                                MapDataViewModel.openLicense(context, provider.licenseUrl)
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val statusAccent = if (provider.allowsOfflineDownload) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                            StatusPill(
                                text = if (provider.allowsOfflineDownload) {
                                    "Offline downloads permitted"
                                } else {
                                    "Offline downloads not permitted"
                                },
                                containerColor = statusAccent.copy(alpha = 0.2f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        StatusPill(
                            text = if (provider.allowsBackgroundPrefetch) {
                                "Provider permits background prefetch"
                            } else {
                                "Automatic background prefetch disabled by provider terms"
                            },
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { providerItem ->
                        FilterChip(
                            selected = providerItem.id == settings.activeMapProviderId,
                            onClick = { viewModel.setActiveProvider(providerItem.id) },
                            label = { Text(providerItem.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "Custom satellite layer", kicker = "ADD A SOURCE") {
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
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = satelliteUrl,
                    onValueChange = { satelliteUrl = it },
                    label = { Text("Tile URL ({z}/{x}/{y})") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = satelliteAttribution,
                    onValueChange = { satelliteAttribution = it },
                    label = { Text("Attribution") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = satelliteLicense,
                    onValueChange = { satelliteLicense = it },
                    label = { Text("License URL") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        viewModel.addSatelliteSource(
                            satelliteName,
                            satelliteUrl,
                            satelliteAttribution,
                            satelliteLicense
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Add satellite source") }
            }
        }

        item {
            SectionCard(title = "Offline storage", kicker = "CACHE SETTINGS") {
                Text(
                    "Offline radius: ${radius} km",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = radius.toFloat(),
                    onValueChange = { radius = it.roundToInt().coerceIn(1, 50) },
                    valueRange = 1f..50f,
                    steps = 48,
                    onValueChangeFinished = { viewModel.setRadius(radius) },
                    modifier = Modifier.fillMaxWidth()
                )
                SectionDivider()

                Text("Cache quota: ${settings.mapCacheQuotaMb} MB", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.setQuota(settings.mapCacheQuotaMb - 256) },
                        modifier = Modifier.weight(1f)
                    ) { Text("-256 MB") }
                    OutlinedButton(
                        onClick = { viewModel.setQuota(settings.mapCacheQuotaMb + 256) },
                        modifier = Modifier.weight(1f)
                    ) { Text("+256 MB") }
                }
                SectionDivider()

                Text("Expire after: ${settings.mapCacheTtlDays} days", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.setTtl(settings.mapCacheTtlDays - 1) },
                        modifier = Modifier.weight(1f)
                    ) { Text("-1 day") }
                    OutlinedButton(
                        onClick = { viewModel.setTtl(settings.mapCacheTtlDays + 1) },
                        modifier = Modifier.weight(1f)
                    ) { Text("+1 day") }
                }
                SectionDivider()

                ToggleRow("Wi-Fi only", settings.wifiOnlyDownloads) { viewModel.setWifiOnly(it) }
                SectionDivider()
                ToggleRow("Charging only", settings.chargingOnlyDownloads) { viewModel.setChargingOnly(it) }
                SectionDivider()
                ToggleRow("Allow mobile data", settings.allowMobileDataDownloads) { viewModel.setMobileData(it) }
                SectionDivider()
                ToggleRow("Allow automatic nearby cache", settings.autoCacheEnabled) { viewModel.setAutomaticCache(it) }
                SectionDivider()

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

        item {
            SectionCard(title = "Download area", kicker = "OFFLINE REGIONS") {
                val fix = location
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        if (fix == null) "Location: not acquired" else
                            "Location: %.4f, %.4f".format(fix.first, fix.second),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                val block = viewModel.blockedReason()
                if (block.isNotEmpty()) {
                    Text(
                        "Blocked: $block",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { findLocation() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Use my location") }
                    Button(
                        onClick = { viewModel.downloadHere(radius) },
                        enabled = !busy && location != null && block.isEmpty(),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (busy) "Downloading…" else "Download") }
                }
                if (busy) CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                message?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                SectionDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.pauseAll() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pause") }
                    OutlinedButton(
                        onClick = { viewModel.resumeAll() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Resume") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.revalidate() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Verify") }
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        )
                    ) { Text("Delete cache") }
                }
            }
        }

        item {
            Text(
                "Cached chunks (${chunks.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        items(chunks, key = { it.id }) { chunk -> ChunkRow(chunk) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    "Delete offline map cache?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { Text("This removes downloaded regions for the active provider from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCache()
                        confirmDelete = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    kicker: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    kicker,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun SectionDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
}

@Composable
private fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        modifier = modifier
            .background(containerColor, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChunkRow(chunk: MapChunk) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val statusColor = when (chunk.status) {
                ChunkStatus.READY -> MaterialTheme.colorScheme.tertiary
                ChunkStatus.FAILED -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Ring ${chunk.priorityRing}  •  z${chunk.zoom}  •  ${chunk.x}/${chunk.y}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(8.dp)
                        .background(statusColor, RoundedCornerShape(50))
                )
            }
            Text(
                "${chunk.status.name}  •  ${chunk.completedTiles}/${chunk.totalTiles} tiles  •  ${formatBytes(chunk.bytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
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
