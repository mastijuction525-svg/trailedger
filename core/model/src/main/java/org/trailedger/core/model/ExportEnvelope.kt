package org.trailedger.core.model

import kotlinx.serialization.Serializable

/**
 * Portable JSON representation of one activity. This schema is intentionally
 * versioned and Android-independent so a future web client can consume it.
 */
@Serializable
data class ActivityExport(
    val schemaVersion: Int = 2,
    val generator: String = "TrailLedger",
    val activity: ActivityDto,
    val points: List<GpsPointDto>,
    val splits: List<SplitDto> = emptyList(),
    val laps: List<LapDto> = emptyList()
)

@Serializable
data class ActivityDto(
    val id: Long,
    val sportType: String,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long?,
    val elapsedTimeMillis: Long,
    val movingTimeMillis: Long,
    val distanceMeters: Double,
    val averageSpeedMps: Double,
    val maxSpeedMps: Double,
    val averagePaceSecPerKm: Double,
    val elevationGainMeters: Double,
    val elevationLossMeters: Double,
    val caloriesKcal: Int,
    val averageAccuracyMeters: Float,
    val maxAccuracyMeters: Float,
    val notes: String
)

@Serializable
data class GpsPointDto(
    val t: Long,
    val lat: Double,
    val lon: Double,
    val ele: Double? = null,
    val acc: Float = 0f,
    val speed: Float? = null,
    val bearing: Float? = null,
    val moving: Boolean = true
)

@Serializable
data class SplitDto(
    val kind: String,
    val index: Int,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePaceSecPerKm: Double,
    val elevationGainMeters: Double,
    val elevationLossMeters: Double
)

@Serializable
data class LapDto(
    val number: Int,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePaceSecPerKm: Double,
    val elevationGainMeters: Double
)
