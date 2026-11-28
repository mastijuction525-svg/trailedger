package org.trailedger.core.model

/**
 * Immutable, Android-independent location sample used by the recording engine.
 */
data class GpsSample(
    val timestampMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val accuracyMeters: Float,
    val speedMetersPerSecond: Float?,
    val bearingDegrees: Float?,
    val provider: String = "gps",
    val satelliteCount: Int = 0
) {
    val hasUsableAccuracy: Boolean get() = accuracyMeters <= MAX_USABLE_ACCURACY_METERS

    companion object {
        const val MAX_USABLE_ACCURACY_METERS = 50f
    }
}
