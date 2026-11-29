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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.sp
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
    var threeD by remember { mutableStateOf(true) }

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

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            LiveMapView(
                points = points,
                current = state.lastSample,
                styleUrl = styleUrl,
                threeD = threeD,
                modifier = Modifier.fillMaxSize()
            )

            FilterChip(
                selected = threeD,
                onClick = { threeD = !threeD },
                label = { Text(if (threeD) "3D" else "2D", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) {
                Text(
                    text = if (state.recordingState == RecordingState.RECORDING) "LIVE ROUTE" else "ROUTE READY",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column {
                        Text(
                            "DISTANCE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            formatDistance(state.stats.distanceMeters, settings.useMetricUnits),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            "DURATION",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            formatDuration(state.stats.elapsedTimeMillis),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        StatsPanel(state, settings.useMetricUnits)

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SportType.entries) { sport ->
                FilterChip(
                    selected = sport == selectedSport,
                    onClick = { selectedSport = sport },
                    enabled = state.recordingState == RecordingState.IDLE,
                    label = { Text(sport.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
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
    val dot = if (online) Color(0xFF62C476) else Color(0xFF9AA4AA)
    val stateLabel = when (state.recordingState) {
        RecordingState.IDLE -> "READY"
        RecordingState.RECORDING -> "RECORDING"
        RecordingState.PAUSED -> "PAUSED"
        RecordingState.INTERRUPTED -> "RECOVERY"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(shape = CircleShape, color = dot) {
                Box(Modifier.size(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (online) "ONLINE — Map data may refresh" else "OFFLINE — Recording stays local",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text = if (online) "ONLINE" else "OFFLINE",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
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
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
        rows.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { index, (label, value) ->
                    StatCard(
                        label = label,
                        value = value,
                        highlight = index == 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, highlight: Boolean, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label.uppercase(),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun Controls(
    state: RecordingUiState,
    onStart: () -> Unit,
    viewModel: LiveViewModel
) {
    val primaryColors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    )
    val outlinedColors = ButtonDefaults.outlinedButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (state.recordingState) {
            RecordingState.IDLE -> Button(
                onClick = onStart,
                modifier = Modifier.weight(1f),
                colors = primaryColors,
                shape = RoundedCornerShape(14.dp)
            ) { Text("Start", fontWeight = FontWeight.Bold) }

            RecordingState.RECORDING -> {
                OutlinedButton(
                    onClick = { viewModel.pause() },
                    modifier = Modifier.weight(1f),
                    colors = outlinedColors,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Pause") }
                OutlinedButton(
                    onClick = { viewModel.lap() },
                    modifier = Modifier.weight(1f),
                    colors = outlinedColors,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Lap") }
                Button(
                    onClick = { viewModel.finish() },
                    modifier = Modifier.weight(1f),
                    colors = primaryColors,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Finish", fontWeight = FontWeight.Bold) }
            }

            RecordingState.PAUSED -> {
                Button(
                    onClick = { viewModel.resume() },
                    modifier = Modifier.weight(1f),
                    colors = primaryColors,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Resume", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { viewModel.finish() },
                    modifier = Modifier.weight(1f),
                    colors = outlinedColors,
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Finish") }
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
