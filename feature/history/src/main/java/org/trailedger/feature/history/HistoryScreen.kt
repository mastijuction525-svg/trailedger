package org.trailedger.feature.history

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.trailedger.feature.live.LiveMapView
import java.util.Locale

@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activities by viewModel.activities.collectAsState()
    val records by viewModel.records.collectAsState()
    val metric by viewModel.useMetricUnits.collectAsState()
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text != null) {
                val count = viewModel.importGpx(text)
                message = "Imported $count activity"
            }
        }
    }

    LaunchedEffect(selectedId) { selectedId?.let { viewModel.load(it) } }

    if (selectedId != null) {
        DetailScreen(
            viewModel = viewModel,
            activityId = checkNotNull(selectedId),
            metric = metric,
            onBack = { selectedId = null }
        )
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { importLauncher.launch("*/*") }) { Text("Import GPX") }
        }
        message?.let { Text(it, modifier = Modifier.padding(horizontal = 12.dp)) }
        if (records.isNotEmpty()) {
            Text(
                "Personal records: ${records.size}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(activities) { activity ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clickable { selectedId = activity.id }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(activity.title.ifBlank { activity.sportType.label }, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${formatDistance(activity.distanceMeters, metric)}  •  " +
                                formatPace(activity.averagePaceSecPerKm, metric),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                .format(java.util.Date(activity.startTimeMillis)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(
    viewModel: HistoryViewModel,
    activityId: Long,
    metric: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val detail by viewModel.detail.collectAsState()
    val styleUrl by viewModel.styleUrl.collectAsState()
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingExport
        if (uri != null && pending != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(pending.second.toByteArray(Charsets.UTF_8)) }
        }
        pendingExport = null
    }

    LaunchedEffect(activityId) { viewModel.load(activityId) }

    val summary = detail.summary
    if (summary == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Loading activity…")
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(12.dp)) {
                Text(summary.title.ifBlank { summary.sportType.label }, style = MaterialTheme.typography.headlineSmall)
                Text("${formatDistance(summary.distanceMeters, metric)}  •  " +
                    formatPace(summary.averagePaceSecPerKm, metric))
                if (summary.wasInterrupted) Text("Saved after interruption", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onBack, Modifier.padding(top = 8.dp)) { Text("Back") }
            }
        }
        item {
            LiveMapView(
                points = detail.points,
                current = detail.points.lastOrNull(),
                styleUrl = styleUrl,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(260.dp)
            )
        }
        item {
            val altitudes = detail.points.mapNotNull { it.altitudeMeters?.toFloat() }
                .map { if (metric) it else it * 3.28084f }
            val speedsMps = detail.points.mapNotNull { it.speedMetersPerSecond }
            val speeds = speedsMps.map { (if (metric) it * 3.6f else it * 2.23694f) }
            val paces = speedsMps.filter { it > 0f }.map {
                if (metric) 1_000f / it else 1_609.344f / it
            }
            LineChart(
                if (metric) "Elevation (m)" else "Elevation (ft)",
                altitudes,
                androidx.compose.ui.graphics.Color(0xFF81C784)
            )
            LineChart(
                if (metric) "Speed (km/h)" else "Speed (mph)",
                speeds,
                androidx.compose.ui.graphics.Color(0xFF4DD0E1)
            )
            LineChart(
                if (metric) "Pace (sec/km)" else "Pace (sec/mi)",
                paces,
                androidx.compose.ui.graphics.Color(0xFFFFB74D)
            )
        }
        item {
            Text("Splits", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(12.dp))
            detail.splits.forEach { split ->
                Text(
                    "${split.index}. ${formatPace(split.averagePaceSecPerKm, metric)}",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }
        item {
            Text("Laps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(12.dp))
            if (detail.laps.isEmpty()) {
                Text("No laps marked", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
            } else {
                detail.laps.forEach { lap ->
                    Text(
                        "${lap.lapNumber}. ${formatDistance(lap.distanceMeters, metric)}  •  " +
                            formatPace(lap.averagePaceSecPerKm, metric),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    scope.launch {
                        val content = viewModel.gpx(activityId)
                        pendingExport = "activity-$activityId.gpx" to content
                        exportLauncher.launch(pendingExport!!.first)
                    }
                }) { Text("GPX") }
                Button(onClick = {
                    scope.launch {
                        val content = viewModel.json(activityId)
                        pendingExport = "activity-$activityId.json" to content
                        exportLauncher.launch(pendingExport!!.first)
                    }
                }) { Text("JSON") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val content = viewModel.gpx(activityId)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, content)
                        }
                        context.startActivity(Intent.createChooser(send, "Share activity"))
                    }
                }) { Text("Share") }
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete") }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete activity?") },
            text = { Text("This permanently removes the activity, route, splits, laps, and records from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        viewModel.delete(activityId)
                        confirmDelete = false
                        onBack()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

private fun formatDistance(meters: Double, metric: Boolean): String = if (metric) {
    if (meters >= 1_000.0) String.format(Locale.US, "%.2f km", meters / 1_000.0)
    else String.format(Locale.US, "%.0f m", meters)
} else {
    val feet = meters * 3.28084
    if (feet >= 5_280.0) String.format(Locale.US, "%.2f mi", feet / 5_280.0)
    else String.format(Locale.US, "%.0f ft", feet)
}

private fun formatPace(secondsPerKm: Double, metric: Boolean): String {
    val secondsPerUnit = if (metric) secondsPerKm else secondsPerKm * 1.609344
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
