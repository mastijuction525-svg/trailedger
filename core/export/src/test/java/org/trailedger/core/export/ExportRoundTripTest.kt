package org.trailedger.core.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.SportType

class ExportRoundTripTest {
    private val points = listOf(
        GpsSample(1_700_000_000_000L, 48.8566, 2.3522, 35.0, 5f, 3.2f, 90f, provider = "gps"),
        GpsSample(1_700_000_010_000L, 48.8567, 2.3532, 36.0, 6f, 3.4f, 91f, provider = "gps")
    )

    private val summary = ActivitySummary(
        id = 7L,
        sportType = SportType.RUNNING,
        title = "Morning run",
        startTimeMillis = points.first().timestampMillis,
        endTimeMillis = points.last().timestampMillis,
        elapsedTimeMillis = 10_000L,
        movingTimeMillis = 10_000L,
        distanceMeters = 75.0,
        averageSpeedMps = 3.3,
        maxSpeedMps = 3.4,
        averagePaceSecPerKm = 303.0,
        pointCount = 2
    )

    @Test
    fun gpxRoundTrip_preservesRouteAndTime() {
        val xml = GpxExporter.export(summary, points)
        assertTrue(xml.contains("<gpx version=\"1.1\""))
        assertTrue(xml.contains("tl:accuracy"))
        val imported = GpxImporter.parse(xml)
        assertEquals(1, imported.size)
        assertEquals(2, imported.first().points.size)
        assertEquals(points.first().latitude, imported.first().points.first().latitude, 0.000001)
        assertEquals(points.first().timestampMillis, imported.first().points.first().timestampMillis)
    }

    @Test
    fun gpxImport_parsesOffsetTimestamps() {
        val xml = """
            <gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><name>Offset</name><type>running</type><trkseg>
                <trkpt lat="48.8566" lon="2.3522"><time>2023-11-15T03:43:20+05:30</time></trkpt>
                <trkpt lat="48.8567" lon="2.3532"><time>2023-11-15T03:43:30+05:30</time></trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()
        val imported = GpxImporter.parse(xml)
        assertEquals(1, imported.size)
        assertEquals(1_700_000_000_000L, imported.first().points.first().timestampMillis)
        assertEquals(1_700_000_010_000L, imported.first().points.last().timestampMillis)
    }

    @Test
    fun jsonRoundTrip_preservesSummary() {
        val encoded = JsonExporter.encode(summary, points)
        val decoded = JsonExporter.decode(encoded)
        assertNotNull(decoded)
        assertEquals(7L, decoded!!.activity.id)
        assertEquals("running", decoded.activity.sportType)
        assertEquals(2, decoded.points.size)
        assertTrue(decoded.laps.isEmpty())
    }

    @Test
    fun jsonRoundTrip_preservesLaps() {
        val lap = ActivityLap(
            activityId = 7L,
            lapNumber = 2,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_010_000L,
            distanceMeters = 75.0,
            durationMillis = 10_000L,
            averagePaceSecPerKm = 222.2,
            elevationGainMeters = 3.0
        )
        val decoded = JsonExporter.decode(JsonExporter.encode(summary, points, laps = listOf(lap)))
        assertNotNull(decoded)
        assertEquals(1, decoded!!.laps.size)
        assertEquals(2, decoded.laps.first().number)
        assertEquals(75.0, decoded.laps.first().distanceMeters, 0.000001)
    }
}
