package org.trailedger.core.export

import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.trailedger.core.model.ActivityDto
import org.trailedger.core.model.ActivityExport
import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySplit
import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsPointDto
import org.trailedger.core.model.LapDto
import org.trailedger.core.model.SplitDto

/** Versioned, Android-independent JSON format for backup, sharing and a future PWA. */
object JsonExporter {
    val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(
        summary: ActivitySummary,
        points: List<org.trailedger.core.model.GpsSample>,
        splits: List<ActivitySplit> = emptyList(),
        laps: List<ActivityLap> = emptyList()
    ): String = json.encodeToString(
        ActivityExport(
            activity = summary.toDto(),
            points = points.map { point ->
                GpsPointDto(
                    t = point.timestampMillis,
                    lat = point.latitude,
                    lon = point.longitude,
                    ele = point.altitudeMeters,
                    acc = point.accuracyMeters,
                    speed = point.speedMetersPerSecond,
                    bearing = point.bearingDegrees
                )
            },
            splits = splits.map {
                SplitDto(
                    kind = it.splitType,
                    index = it.index,
                    distanceMeters = it.distanceMeters,
                    durationMillis = it.durationMillis,
                    averagePaceSecPerKm = it.averagePaceSecPerKm,
                    elevationGainMeters = it.elevationGainMeters,
                    elevationLossMeters = it.elevationLossMeters
                )
            },
            laps = laps.map {
                LapDto(
                    number = it.lapNumber,
                    startTimeMillis = it.startTimeMillis,
                    endTimeMillis = it.endTimeMillis,
                    distanceMeters = it.distanceMeters,
                    durationMillis = it.durationMillis,
                    averagePaceSecPerKm = it.averagePaceSecPerKm,
                    elevationGainMeters = it.elevationGainMeters
                )
            }
        )
    )

    fun decode(raw: String): ActivityExport? = try {
        json.decodeFromString<ActivityExport>(raw)
    } catch (_: SerializationException) {
        null
    }

    private fun ActivitySummary.toDto() = ActivityDto(
        id = id,
        sportType = sportType.storageKey,
        title = title,
        startTimeMillis = startTimeMillis,
        endTimeMillis = endTimeMillis,
        elapsedTimeMillis = elapsedTimeMillis,
        movingTimeMillis = movingTimeMillis,
        distanceMeters = distanceMeters,
        averageSpeedMps = averageSpeedMps,
        maxSpeedMps = maxSpeedMps,
        averagePaceSecPerKm = averagePaceSecPerKm,
        elevationGainMeters = elevationGainMeters,
        elevationLossMeters = elevationLossMeters,
        caloriesKcal = caloriesKcal,
        averageAccuracyMeters = averageAccuracyMeters,
        maxAccuracyMeters = maxAccuracyMeters,
        notes = notes
    )
}
