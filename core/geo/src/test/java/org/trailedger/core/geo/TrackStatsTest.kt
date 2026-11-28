package org.trailedger.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.trailedger.core.model.GpsSample

class TrackStatsTest {
    private fun sample(t: Long, lat: Double, lon: Double, speed: Float? = null, alt: Double? = null) =
        GpsSample(
            timestampMillis = t,
            latitude = lat,
            longitude = lon,
            altitudeMeters = alt,
            accuracyMeters = 5f,
            speedMetersPerSecond = speed,
            bearingDegrees = 90f
        )

    @Test
    fun distanceAndPace_areAccumulatedOnlyWhileMoving() {
        val stats = TrackStats()
        var snap = stats.add(sample(0L, 0.0, 0.0), isMoving = true)
        snap = stats.add(sample(10_000L, 0.0, 0.001, alt = 10.0), isMoving = true)
        assertEquals(111.19, snap.distanceMeters, 1.0)
        assertEquals(10_000L, snap.movingTimeMillis)
        assertTrue(snap.averagePaceSecPerKm > 80.0)
        assertTrue(snap.averageSpeedMps > 10.0)
    }

    @Test
    fun pausedSamples_doNotAddDistance() {
        val stats = TrackStats()
        stats.add(sample(0L, 0.0, 0.0), true)
        val snap = stats.add(sample(10_000L, 0.0, 0.001), false)
        assertEquals(0.0, snap.distanceMeters, 0.001)
        assertEquals(0L, snap.movingTimeMillis)
        // Elapsed wall-clock time still advances while paused.
        assertEquals(10_000L, snap.elapsedTimeMillis)
    }

    @Test
    fun lowAccuracySamples_areIgnored() {
        val stats = TrackStats()
        stats.add(sample(0L, 0.0, 0.0), true)
        val bad = sample(10_000L, 0.0, 1.0).copy(accuracyMeters = 200f)
        val snap = stats.add(bad, true)
        assertEquals(0.0, snap.distanceMeters, 0.001)
        assertEquals(1, snap.acceptedPointCount)
    }

    @Test
    fun elevationGainAndLoss_areSmoothed() {
        val stats = TrackStats(TrackStats.Config(altitudeSmoothingAlpha = 1.0, elevationThresholdMeters = 1.0))
        stats.add(sample(0L, 0.0, 0.0, alt = 100.0), true)
        stats.add(sample(1_000L, 0.0, 0.0001, alt = 105.0), true)
        val snap = stats.add(sample(2_000L, 0.0, 0.0002, alt = 100.0), true)
        assertTrue(snap.elevationGainMeters >= 4.9)
        assertTrue(snap.elevationLossMeters >= 4.9)
    }
}
