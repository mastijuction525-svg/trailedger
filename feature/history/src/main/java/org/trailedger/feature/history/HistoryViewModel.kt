package org.trailedger.feature.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.GpsPointEntity
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.database.toSample
import org.trailedger.core.export.GpxExporter
import org.trailedger.core.export.GpxImporter
import org.trailedger.core.export.JsonExporter
import org.trailedger.core.geo.GeoMath
import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySplit
import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.PersonalRecord

data class ActivityDetail(
    val summary: ActivitySummary? = null,
    val points: List<GpsSample> = emptyList(),
    val splits: List<ActivitySplit> = emptyList(),
    val laps: List<ActivityLap> = emptyList(),
    val records: List<PersonalRecord> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.get(application)
    private val _detail = MutableStateFlow(ActivityDetail())
    val detail = _detail.asStateFlow()

    val activities = database.activityDao().observeAll().map { list ->
        list.map { it.toDomain() }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList()
    )

    val records = database.miscDao().observeRecords().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList()
    )

    val useMetricUnits = database.settingsDao().observe().map { it?.useMetricUnits ?: true }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        true
    )

    val styleUrl = database.settingsDao().observe().map { entity ->
        entity?.activeMapProviderId ?: "openfreemap"
    }.flatMapLatest { providerId ->
        database.mapDao().observeProviders().map { providers ->
            providers.firstOrNull { it.id == providerId }?.toDomain()?.styleUrl ?: DEFAULT_STYLE_URL
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DEFAULT_STYLE_URL)

    fun load(activityId: Long) = viewModelScope.launch {
        val summary = database.activityDao().get(activityId)?.toDomain() ?: return@launch
        val points = database.gpsPointDao().points(activityId).map { it.toSample() }
        val splits = database.miscDao().splits(activityId).map { it.toDomain() }
        val laps = database.miscDao().laps(activityId).map { it.toDomain() }
        _detail.value = ActivityDetail(
            summary = summary,
            points = points,
            splits = splits,
            laps = laps,
            records = records.value.filter { it.activityId == activityId }.map { it.toDomain() }
        )
    }

    suspend fun gpx(activityId: Long): String {
        val summary = requireNotNull(database.activityDao().get(activityId)) { "Activity not found" }.toDomain()
        val points = database.gpsPointDao().points(activityId).map { it.toSample() }
        return GpxExporter.export(summary, points)
    }

    suspend fun json(activityId: Long): String {
        val summary = requireNotNull(database.activityDao().get(activityId)) { "Activity not found" }.toDomain()
        val points = database.gpsPointDao().points(activityId).map { it.toSample() }
        val splits = database.miscDao().splits(activityId).map { it.toDomain() }
        val laps = database.miscDao().laps(activityId).map { it.toDomain() }
        return JsonExporter.encode(summary, points, splits, laps)
    }

    suspend fun delete(activityId: Long) {
        val activity = database.activityDao().get(activityId) ?: return
        database.gpsPointDao().deleteForActivity(activityId)
        database.miscDao().deleteSplits(activityId)
        database.miscDao().deleteLaps(activityId)
        database.miscDao().deleteRecords(activityId)
        database.miscDao().deleteAchievements(activityId)
        database.activityDao().delete(activity)
        _detail.value = ActivityDetail()
    }

    suspend fun importGpx(xml: String): Int {
        var imported = 0
        GpxImporter.parse(xml).forEach { track ->
            val now = System.currentTimeMillis()
            val id = database.activityDao().upsert(
                track.summary.copy(
                    title = track.summary.title.ifBlank { "Imported activity" },
                    createdAtMillis = now,
                    updatedAtMillis = now
                ).toEntity()
            )
            track.points.forEachIndexed { index, point ->
                database.gpsPointDao().insert(
                    GpsPointEntity(
                        activityId = id,
                        sequence = index,
                        timestampMillis = point.timestampMillis,
                        latitude = point.latitude,
                        longitude = point.longitude,
                        altitudeMeters = point.altitudeMeters,
                        smoothedAltitudeMeters = point.altitudeMeters,
                        accuracyMeters = point.accuracyMeters,
                        speedMps = point.speedMetersPerSecond,
                        bearingDegrees = point.bearingDegrees,
                        provider = point.provider,
                        isMoving = true,
                        geohash = GeoMath.geohash(point.latitude, point.longitude)
                    )
                )
            }
            imported++
        }
        return imported
    }

    companion object {
        private const val DEFAULT_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    }
}
