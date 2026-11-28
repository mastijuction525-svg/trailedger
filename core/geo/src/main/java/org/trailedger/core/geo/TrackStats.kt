package org.trailedger.core.geo

import org.trailedger.core.model.GpsSample

/**
 * Pure, deterministic statistics accumulator. Android has no dependency here, so
 * the recording behaviour can be tested on a JVM with synthetic samples.
 */
class TrackStats(
    private val config: Config = Config()
) {
    data class Config(
        val minUsableAccuracyMeters: Float = GpsSample.MAX_USABLE_ACCURACY_METERS,
        val maxPlausibleSpeedMps: Double = 35.0,
        val altitudeSmoothingAlpha: Double = 0.35,
        val elevationThresholdMeters: Double = 2.0
    )

    data class Snapshot(
        val distanceMeters: Double = 0.0,
        val elapsedTimeMillis: Long = 0L,
        val movingTimeMillis: Long = 0L,
        val averageSpeedMps: Double = 0.0,
        val maxSpeedMps: Double = 0.0,
        val averagePaceSecPerKm: Double = 0.0,
        val elevationGainMeters: Double = 0.0,
        val elevationLossMeters: Double = 0.0,
        val minAltitudeMeters: Double? = null,
        val maxAltitudeMeters: Double? = null,
        val smoothedAltitudeMeters: Double? = null,
        val averageAccuracyMeters: Float = 0f,
        val maxAccuracyMeters: Float = 0f,
        val pointCount: Int = 0,
        val acceptedPointCount: Int = 0
    )

    private var firstTimestamp: Long? = null
    private var lastAccepted: GpsSample? = null
    private var distance = 0.0
    private var movingTime = 0L
    private var gain = 0.0
    private var loss = 0.0
    private var maxSpeed = 0.0
    private var smoothedAltitude: Double? = null
    private var minAltitude: Double? = null
    private var maxAltitude: Double? = null
    private var accuracySum = 0.0
    private var maxAccuracy = 0f
    private var acceptedCount = 0
    private var totalCount = 0

    fun add(sample: GpsSample, isMoving: Boolean): Snapshot {
        totalCount++
        if (sample.accuracyMeters > config.minUsableAccuracyMeters) return snapshot(sample.timestampMillis)

        if (firstTimestamp == null) firstTimestamp = sample.timestampMillis
        val previous = lastAccepted
        if (previous != null) {
            val deltaTime = (sample.timestampMillis - previous.timestampMillis).coerceAtLeast(0L)
            val deltaDistance = GeoMath.distanceMeters(
                previous.latitude, previous.longitude,
                sample.latitude, sample.longitude
            )
            val plausible = deltaTime == 0L || deltaDistance / (deltaTime / 1000.0) <= config.maxPlausibleSpeedMps
            if (plausible) {
                if (isMoving && deltaTime > 0L) {
                    distance += deltaDistance
                    movingTime += deltaTime
                    val derivedSpeed = deltaDistance / (deltaTime / 1000.0)
                    val instantaneous = sample.speedMetersPerSecond?.toDouble() ?: derivedSpeed
                    maxSpeed = maxOf(maxSpeed, instantaneous)
                }
                updateAltitude(sample.altitudeMeters)
            }
        } else {
            updateAltitude(sample.altitudeMeters)
        }

        accuracySum += sample.accuracyMeters.toDouble()
        maxAccuracy = maxOf(maxAccuracy, sample.accuracyMeters)
        acceptedCount++
        lastAccepted = sample
        return snapshot(sample.timestampMillis)
    }

    private fun updateAltitude(altitude: Double?) {
        if (altitude == null) return
        minAltitude = minAltitude?.let { minOf(it, altitude) } ?: altitude
        maxAltitude = maxAltitude?.let { maxOf(it, altitude) } ?: altitude
        val current = smoothedAltitude
        if (current == null) {
            smoothedAltitude = altitude
        } else {
            val alpha = config.altitudeSmoothingAlpha.coerceIn(0.0, 1.0)
            val updated = current + alpha * (altitude - current)
            val delta = updated - current
            if (delta > config.elevationThresholdMeters) gain += delta
            else if (delta < -config.elevationThresholdMeters) loss += -delta
            smoothedAltitude = updated
        }
    }

    fun snapshot(nowTimeMillis: Long = firstTimestamp ?: 0L): Snapshot {
        val elapsed = firstTimestamp?.let { maxOf(0L, nowTimeMillis - it) } ?: 0L
        val avgSpeed = if (movingTime > 0L) distance / (movingTime / 1000.0) else 0.0
        val pace = if (distance > 0.0 && movingTime > 0L) movingTime / 1000.0 / (distance / 1000.0) else 0.0
        return Snapshot(
            distanceMeters = distance,
            elapsedTimeMillis = elapsed,
            movingTimeMillis = movingTime,
            averageSpeedMps = avgSpeed,
            maxSpeedMps = maxSpeed,
            averagePaceSecPerKm = pace,
            elevationGainMeters = gain,
            elevationLossMeters = loss,
            minAltitudeMeters = minAltitude,
            maxAltitudeMeters = maxAltitude,
            smoothedAltitudeMeters = smoothedAltitude,
            averageAccuracyMeters = if (acceptedCount > 0) (accuracySum / acceptedCount).toFloat() else 0f,
            maxAccuracyMeters = maxAccuracy,
            pointCount = totalCount,
            acceptedPointCount = acceptedCount
        )
    }

    fun reset() {
        firstTimestamp = null
        lastAccepted = null
        distance = 0.0
        movingTime = 0L
        gain = 0.0
        loss = 0.0
        maxSpeed = 0.0
        smoothedAltitude = null
        minAltitude = null
        maxAltitude = null
        accuracySum = 0.0
        maxAccuracy = 0f
        acceptedCount = 0
        totalCount = 0
    }
}
