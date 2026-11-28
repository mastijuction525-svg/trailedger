package org.trailedger.core.model

/**
 * Domain representation of one finished or in-progress activity.
 */
data class ActivitySummary(
    val id: Long = 0L,
    val sportType: SportType = SportType.RUNNING,
    val title: String = "",
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long? = null,
    val elapsedTimeMillis: Long = 0L,
    val movingTimeMillis: Long = 0L,
    val distanceMeters: Double = 0.0,
    val averageSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val averagePaceSecPerKm: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val elevationLossMeters: Double = 0.0,
    val minAltitudeMeters: Double? = null,
    val maxAltitudeMeters: Double? = null,
    val caloriesKcal: Int = 0,
    val averageAccuracyMeters: Float = 0f,
    val maxAccuracyMeters: Float = 0f,
    val pointCount: Int = 0,
    val isActive: Boolean = false,
    val wasInterrupted: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

/**
 * One computed split. [splitType] is "km" or "mile".
 */
data class ActivitySplit(
    val activityId: Long,
    val splitType: String,
    val index: Int,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePaceSecPerKm: Double,
    val averageSpeedMps: Double,
    val elevationGainMeters: Double,
    val elevationLossMeters: Double
)

data class PersonalRecord(
    val id: Long = 0L,
    val activityId: Long = 0L,
    val sportType: SportType = SportType.RUNNING,
    val distanceMeters: Double = 0.0,
    val durationMillis: Long = 0L,
    val achievedAtMillis: Long = 0L
)

/**
 * User-marked lap. Distance and duration are relative to the previous lap,
 * so laps remain meaningful when auto-pause stops the moving clock.
 */
data class ActivityLap(
    val id: Long = 0L,
    val activityId: Long = 0L,
    val lapNumber: Int = 1,
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val distanceMeters: Double = 0.0,
    val durationMillis: Long = 0L,
    val averagePaceSecPerKm: Double = 0.0,
    val elevationGainMeters: Double = 0.0
)
