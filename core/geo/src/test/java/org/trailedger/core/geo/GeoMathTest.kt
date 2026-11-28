package org.trailedger.core.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {
    @Test
    fun haversine_matchesKnownEquatorDistance() {
        val distance = GeoMath.distanceMeters(0.0, 0.0, 0.0, 1.0)
        assertEquals(111_194.9, distance, 20.0)
    }

    @Test
    fun bearing_northIsZeroAndEastIsNinety() {
        assertEquals(0.0, GeoMath.bearingDegrees(0.0, 0.0, 1.0, 0.0), 0.001)
        assertEquals(90.0, GeoMath.bearingDegrees(0.0, 0.0, 0.0, 1.0), 0.001)
    }

    @Test
    fun tileRoundTrip_staysInsideTileBounds() {
        val (x, y) = GeoMath.tileXY(48.8566, 2.3522, 12)
        val bounds = GeoMath.tileBounds(x, y, 12)
        assertTrue(bounds.south <= 48.8566 && 48.8566 <= bounds.north)
        assertTrue(bounds.west <= 2.3522 && 2.3522 <= bounds.east)
    }

    @Test
    fun tileCount_respectsZoomScaleAndBudget() {
        assertEquals(4L, GeoMath.tileCount(2, 10, 10))
        assertEquals(20L, GeoMath.tileCount(2, 10, 11))
        assertTrue(GeoMath.tileCount(16, 14, 16) < 3_000L)
    }
}
