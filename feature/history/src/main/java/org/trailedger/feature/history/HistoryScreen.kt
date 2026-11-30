package org.trailedger.feature.history

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.trailedger.core.designsystem.BrandHeader
import org.trailedger.core.designsystem.PremiumCard
import org.trailedger.core.designsystem.PrimaryActionButton
import org.trailedger.core.designsystem.SectionLabel
import org.trailedger.core.designsystem.StatusPill
import org.trailedger.core.model.SportType
import org.trailedger.feature.live.LiveMapView
import java.util.Calendar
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
    var sportFilter by remember { mutableStateOf("All") }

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

    val weekStartMillis = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val weeklyActivities = activities.filter { it.startTimeMillis >= weekStartMillis }
    val weeklyDistance = weeklyActivities.sumOf { it.distanceMeters }
    val filters = listOf("All") + SportType.entries.map { it.label }
    val visibleActivities = if (sportFilter == "All") {
        activities
    } else {
        activities.filter { it.sportType.label == sportFilter }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            BrandHeader(
                kicker = "ACTIVITY FEED",
                title = "History",
                subtitle = "Your recent efforts, all in one place."
            )
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryCard(
                    label = "DISTANCE",
                    value = formatDistance(weeklyDistance, metric),
                    modifier = Modifier.weight(1f)
                )
                SummaryCard(
                    label = "ACTIVITIES",
                    value = weeklyActivities.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                SummaryCard(
                    label = "BESTS",
                    value = "Personal records: ${records.size}",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(18.dp))
            PrimaryActionButton(
                text = "Import GPX",
                onClick = { importLauncher.launch("*/*") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        message?.let {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                )
            ) {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { label ->
                FilterChip(
                    selected = sportFilter == label,
                    onClick = { sportFilter = label },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 44.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "ACTIVITIES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PremiumCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        SectionLabel("Milestones")
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AchievementBadge(
                                label = "First outing",
                                unlocked = activities.isNotEmpty(),
                                glyph = "1",
                                modifier = Modifier.weight(1f)
                            )
                            AchievementBadge(
                                label = "10K club",
                                unlocked = activities.any { it.distanceMeters >= 10_000.0 },
                                glyph = "10",
                                modifier = Modifier.weight(1f)
                            )
                            AchievementBadge(
                                label = "Weekly rhythm",
                                unlocked = weeklyActivities.size >= 3,
                                glyph = "3",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            if (visibleActivities.isEmpty()) {
                item {
                    PremiumCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    "◎",
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "No activities yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Import a GPX file or record a session to get started.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            items(visibleActivities, key = { it.id }) { activity ->
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedId = activity.id },
                    accent = activity.id == visibleActivities.firstOrNull()?.id
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sportInitial(activity.sportType.label),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                activity.title.ifBlank { activity.sportType.label },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(text = activity.sportType.label, active = true)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${formatDistance(activity.distanceMeters, metric)}  •  " +
                                        formatPace(activity.averagePaceSecPerKm, metric),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                    .format(java.util.Date(activity.startTimeMillis)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "›",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.heightIn(min = 100.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(100.dp)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AchievementBadge(
    label: String,
    unlocked: Boolean,
    glyph: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.heightIn(min = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = if (unlocked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            }
        ) {
            Text(
                glyph,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (unlocked) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2
        )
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
    var replayIndex by remember { mutableStateOf(0) }
    var replayPlaying by remember { mutableStateOf(false) }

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
    LaunchedEffect(detail.points.size) {
        replayIndex = (detail.points.size - 1).coerceAtLeast(0)
        replayPlaying = false
    }
    LaunchedEffect(replayPlaying, detail.points.size) {
        if (!replayPlaying || detail.points.size < 2) return@LaunchedEffect
        val frameDelay = (8_000L / detail.points.size).coerceIn(8L, 90L)
        while (replayIndex < detail.points.lastIndex) {
            delay(frameDelay)
            replayIndex++
        }
        replayPlaying = false
    }

    val summary = detail.summary
    if (summary == null) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            PremiumCard {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Loading activity…", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Back") }
                }
            }
        }
        return
    }

    val formattedDate = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        .format(java.util.Date(summary.startTimeMillis))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Back") }
                        Text(
                            summary.sportType.label.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        summary.title.ifBlank { summary.sportType.label },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "${formatDistance(summary.distanceMeters, metric)}  •  " +
                            formatPace(summary.averagePaceSecPerKm, metric),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (summary.wasInterrupted) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Saved after interruption",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            PremiumCard {
                Column(Modifier.fillMaxWidth()) {
                    LiveMapView(
                        points = detail.points.take(replayIndex + 1),
                        current = detail.points.getOrNull(replayIndex),
                        styleUrl = styleUrl,
                        threeD = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                            .height(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    if (detail.points.size > 1) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (replayIndex >= detail.points.lastIndex) replayIndex = 0
                                replayPlaying = !replayPlaying
                            }) {
                                if (replayPlaying) {
                                    Text(
                                        "Ⅱ",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play replay",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            SectionLabel("Route replay", Modifier.weight(1f))
                            Text(
                                "${replayIndex + 1}/${detail.points.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Slider(
                            value = replayIndex.toFloat(),
                            onValueChange = { replayIndex = it.toInt().coerceIn(0, detail.points.lastIndex) },
                            valueRange = 0f..detail.points.lastIndex.toFloat(),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip("DISTANCE", formatDistance(summary.distanceMeters, metric))
                StatChip("PACE", formatPace(summary.averagePaceSecPerKm, metric))
                StatChip("TIME", formatDuration(summary.movingTimeMillis))
                StatChip("ELEVATION", formatDistance(summary.elevationGainMeters, metric))
            }
        }
        item {
            val altitudes = detail.points.mapNotNull { it.altitudeMeters?.toFloat() }
                .map { if (metric) it else it * 3.28084f }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                LineChart(
                    if (metric) "Elevation (m)" else "Elevation (ft)",
                    altitudes,
                    Color(0xFF81C784)
                )
            }
        }
        item {
            val speedsMps = detail.points.mapNotNull { it.speedMetersPerSecond }
            val speeds = speedsMps.map { (if (metric) it * 3.6f else it * 2.23694f) }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                LineChart(
                    if (metric) "Speed (km/h)" else "Speed (mph)",
                    speeds,
                    Color(0xFF4DD0E1)
                )
            }
        }
        item {
            val speedsMps = detail.points.mapNotNull { it.speedMetersPerSecond }
            val paces = speedsMps.filter { it > 0f }.map {
                if (metric) 1_000f / it else 1_609.344f / it
            }
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                LineChart(
                    if (metric) "Pace (sec/km)" else "Pace (sec/mi)",
                    paces,
                    Color(0xFFFFB74D)
                )
            }
        }
        if (detail.records.isNotEmpty()) {
            item {
                PremiumCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        SectionLabel("Personal bests")
                        Spacer(Modifier.height(12.dp))
                        detail.records.forEach { record ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        "★",
                                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "${record.sportType.label}  •  ${formatDistance(record.distanceMeters, metric)}  •  " +
                                        formatPace(
                                            if (record.distanceMeters > 0.0) {
                                                (record.durationMillis / 1_000.0) / (record.distanceMeters / 1_000.0)
                                            } else 0.0,
                                            metric
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "Splits",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    if (detail.splits.isEmpty()) {
                        Text(
                            "No splits recorded",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.splits.forEachIndexed { index, split ->
                            DetailRow(
                                text = "${split.index}. ${formatPace(split.averagePaceSecPerKm, metric)}",
                                showDivider = index != detail.splits.lastIndex
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "Laps",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    if (detail.laps.isEmpty()) {
                        Text(
                            "No laps marked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.laps.forEachIndexed { index, lap ->
                            DetailRow(
                                text = "${lap.lapNumber}. ${formatDistance(lap.distanceMeters, metric)}  •  " +
                                    formatPace(lap.averagePaceSecPerKm, metric),
                                showDivider = index != detail.laps.lastIndex
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "ACTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val content = viewModel.gpx(activityId)
                                    pendingExport = "activity-$activityId.gpx" to content
                                    exportLauncher.launch(pendingExport!!.first)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("GPX") }
                        Button(
                            onClick = {
                                scope.launch {
                                    val content = viewModel.json(activityId)
                                    pendingExport = "activity-$activityId.json" to content
                                    exportLauncher.launch(pendingExport!!.first)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("JSON") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val content = viewModel.gpx(activityId)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, content)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share activity"))
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Share") }
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                            )
                        ) { Text("Delete") }
                    }
                }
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
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.heightIn(min = 76.dp)
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun DetailRow(text: String, showDivider: Boolean) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
            )
        }
    }
}

private fun sportInitial(label: String): String =
    label.firstOrNull()?.uppercaseChar()?.toString() ?: "A"

private fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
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
