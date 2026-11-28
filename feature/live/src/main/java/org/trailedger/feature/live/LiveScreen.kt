package org.trailedger.feature.live

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import org.trailedger.core.model.NetworkStatus
import org.trailedger.core.model.SportType
import org.trailedger.core.recording.RecordingState
import org.trailedger.core.recording.RecordingUiState
import java.util.Locale

@Composable
fun LiveScreen(viewModel: LiveViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.recordingState.collectAsState()
    val points by viewModel.routePoints.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val styleUrl by viewModel.styleUrl.collectAsState()
    var selectedSport by remember { mutableStateOf(SportType.RUNNING) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val permissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.start(selectedSport)
        } else {
            permissionMessage = "Location permission is required to record."
        }
    }

    LaunchedEffect(Unit) { viewModel.recoverIfNeeded() }

    fun beginRecording() {
        val granted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) viewModel.start(selectedSport) else permissionLauncher.launch(permissions)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StatusBanner(state)
        LiveMapView(
            points = points,
            current = state.lastSample,
            styleUrl = styleUrl,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        StatsPanel(state, settings.useMetricUnits)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SportType.entries) { sport ->
                FilterChip(
                    selected = sport == selectedSport,
                    onClick = { selectedSport = sport },
                    label = { Text(sport.label) },
                    enabled = state.recordingState == RecordingState.IDLE
                )
            }
        }
        Controls(state, ::beginRecording, viewModel)
        permissionMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }

    if (state.recordingState == RecordingState.INTERRUPTED) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Recording was interrupted") },
            text = {
                Text("All recorded points were saved on device. Continue this activity or finish and save it now.")
            },
            confirmButton = {
                TextButton(onClick = { viewModel.resumeInterrupted() }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.finishInterrupted() }) { Text("Finish & save") }
            }
        )
    }
}

@Composable
private fun StatusBanner(state: RecordingUiState) {
    val online = state.networkStatus == NetworkStatus.ONLINE
    val color = if (online) Color(0xFF1B5E20) else Color(0xFF37474F)
    val stateLabel = when (state.recordingState) {
        RecordingState.IDLE -> "READY"
        RecordingState.RECORDING -> "RECORDING"
        RecordingState.PAUSED -> "PAUSED"
        RecordingState.INTERRUPTED -> "RECOVERY"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = color),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = if (online) "ONLINE — Map data may refresh" else "OFFLINE — Recording stays local",
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = buildString {
                    append(stateLabel)
                    append("  •  ")
                    append(if (state.gpsEnabled) "GPS active" else "GPS unavailable")
                    append("  •  ")
                    append("${state.cachedChunks} cached regions")
                    state.message?.let { append("  •  $it") }
                },
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun StatsPanel(state: RecordingUiState, metric: Boolean) {
    val stats = state.stats
    val currentSpeed = state.lastSample?.speedMetersPerSecond?.toDouble() ?: 0.0
    val currentPace = if (currentSpeed > 0.0) 1_000.0 / currentSpeed else 0.0
    val paceScale = if (metric) 1.0 else 1.609344
    val rows = listOf(
        "Distance" to formatDistance(stats.distanceMeters, metric),
        "Duration" to formatDuration(stats.elapsedTimeMillis),
        "Current pace" to formatPace(currentPace * paceScale, metric),
        "Avg pace" to formatPace(stats.averagePaceSecPerKm * paceScale, metric),
        "Current speed" to formatSpeed(currentSpeed, metric),
        "Avg speed" to formatSpeed(stats.averageSpeedMps, metric),
        "Elevation" to formatAltitude(stats.smoothedAltitudeMeters ?: 0.0, metric),
        "GPS accuracy" to "±${formatAltitude(stats.averageAccuracyMeters.toDouble(), metric)}"
    )
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        rows.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) -> StatCard(label, value, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Controls(
    state: RecordingUiState,
    onStart: () -> Unit,
    viewModel: LiveViewModel
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (state.recordingState) {
            RecordingState.IDLE -> Button(onClick = onStart, modifier = Modifier.weight(1f)) { Text("Start") }
            RecordingState.RECORDING -> {
                OutlinedButton(onClick = { viewModel.pause() }, modifier = Modifier.weight(1f)) { Text("Pause") }
                OutlinedButton(onClick = { viewModel.lap() }, modifier = Modifier.weight(1f)) { Text("Lap") }
                Button(onClick = { viewModel.finish() }, modifier = Modifier.weight(1f)) { Text("Finish") }
            }
            RecordingState.PAUSED -> {
                Button(onClick = { viewModel.resume() }, modifier = Modifier.weight(1f)) { Text("Resume") }
                OutlinedButton(onClick = { viewModel.finish() }, modifier = Modifier.weight(1f)) { Text("Finish") }
            }
            RecordingState.INTERRUPTED -> Box(modifier = Modifier.weight(1f))
        }
    }
}

private fun formatDuration(millis: Long): String {
    val total = millis / 1_000L
    return String.format(Locale.US, "%02d:%02d:%02d", total / 3_600L, (total % 3_600L) / 60L, total % 60L)
}

private fun formatDistance(meters: Double, metric: Boolean): String = if (metric) {
    if (meters >= 1_000.0) String.format(Locale.US, "%.2f km", meters / 1_000.0)
    else String.format(Locale.US, "%.0f m", meters)
} else {
    val feet = meters * 3.28084
    if (feet >= 5_280.0) String.format(Locale.US, "%.2f mi", feet / 5_280.0)
    else String.format(Locale.US, "%.0f ft", feet)
}

private fun formatSpeed(metersPerSecond: Double, metric: Boolean): String =
    if (metric) {
        String.format(Locale.US, "%.1f km/h", metersPerSecond * 3.6)
    } else {
        String.format(Locale.US, "%.1f mph", metersPerSecond * 2.23694)
    }

private fun formatAltitude(meters: Double, metric: Boolean): String =
    if (metric) {
        String.format(Locale.US, "%.0f m", meters)
    } else {
        String.format(Locale.US, "%.0f ft", meters * 3.28084)
    }

private fun formatPace(secondsPerUnit: Double, metric: Boolean): String {
    if (secondsPerUnit <= 0.0 || secondsPerUnit.isInfinite()) {
        return if (metric) "--:-- /km" else "--:-- /mi"
    }
    val total = secondsPerUnit.toLong()
    return String.format(
        Locale.US,
        "%d:%02d %s",
        total / 60L,
        total % 60L,
        if (metric) "/km" else "/mi"
    )
}
