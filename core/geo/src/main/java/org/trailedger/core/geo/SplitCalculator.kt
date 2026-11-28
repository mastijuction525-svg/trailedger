package org.trailedger.core.geo

import org.trailedger.core.model.ActivitySplit
import org.trailedger.core.model.GpsSample
import kotlin.math.floor

/**
 * Computes distance-based splits from recorded samples. Auto-pause gaps are
 * excluded because only moving samples are passed in.
 */
object SplitCalculator {
    fun calculate(
        activityId: Long,
        samples: List<GpsSample>,
        movingSamples: Set<Int>,
        splitMeters: Double,
        kind: String = "km"
    ): List<ActivitySplit> {
        if (samples.size < 2 || splitMeters <= 0.0) return emptyList()
        val result = mutableListOf<ActivitySplit>()
        var splitStart = samples.first()
        var accumulated = 0.0
        var gain = 0.0
        var loss = 0.0
        var previousAltitude: Double? = splitStart.altitudeMeters

        for (i in 1 until samples.size) {
            val current = samples[i]
            val previous = samples[i - 1]
            val isMoving = i in movingSamples || movingSamples.isEmpty()
            val segment = GeoMath.distanceMeters(
                previous.latitude, previous.longitude, current.latitude, current.longitude
            )
            if (isMoving) {
                accumulated += segment
                val altitude = current.altitudeMeters
                if (altitude != null && previousAltitude != null) {
                    val delta = altitude - previousAltitude
                    if (delta > 2.0) gain += delta else if (delta < -2.0) loss += -delta
                }
                if (altitude != null) previousAltitude = altitude
            }

            while (accumulated >= splitMeters) {
                val overshoot = accumulated - splitMeters
                val duration = current.timestampMillis - splitStart.timestampMillis
                val index = result.size + 1
                result += ActivitySplit(
                    activityId = activityId,
                    splitType = kind,
                    index = index,
                    distanceMeters = splitMeters,
                    durationMillis = duration.coerceAtLeast(0L),
                    averagePaceSecPerKm = if (splitMeters > 0.0 && duration > 0L) {
                        duration / 1000.0 / (splitMeters / 1000.0)
                    } else 0.0,
                    averageSpeedMps = if (duration > 0L) splitMeters / (duration / 1000.0) else 0.0,
                    elevationGainMeters = gain,
                    elevationLossMeters = loss
                )
                accumulated = overshoot
                gain = 0.0
                loss = 0.0
                splitStart = current.copy(timestampMillis = current.timestampMillis - (duration * overshoot / splitMeters).toLong())
            }
        }
        return result
    }

    /** Standard PR buckets in meters. */
    val DEFAULT_PR_DISTANCES = listOf(
        1_000.0, 1_609.344, 5_000.0, 10_000.0, 21_097.5, 42_195.0
    )

    fun bucketLabel(distanceMeters: Double): String = when (floor(distanceMeters)) {
        1_000.0 -> "1 km"
        1_609.0 -> "1 mile"
        5_000.0 -> "5 km"
        10_000.0 -> "10 km"
        21_097.0 -> "Half marathon"
        42_195.0 -> "Marathon"
        else -> "${(distanceMeters / 1000.0).toString().take(5)} km"
    }
}
