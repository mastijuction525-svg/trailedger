package org.trailedger.core.export

import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.SportType
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.NodeList
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

/** Imports GPX 1.1 tracks into portable domain models. */
object GpxImporter {
    data class ImportedTrack(val summary: ActivitySummary, val points: List<GpsSample>)

    fun parse(xml: String): List<ImportedTrack> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            safeFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            safeFeature("http://xml.org/sax/features/external-general-entities", false)
            safeFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        val document: Document = factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        val tracks = document.getElementsByTagNameNS("*", "trk")
        val result = mutableListOf<ImportedTrack>()
        for (i in 0 until tracks.length) {
            val track = tracks.item(i) as? Element ?: continue
            val name = firstText(track, "name") ?: "Imported activity"
            val sport = firstText(track, "type")?.let { SportType.fromStorageKey(it) } ?: SportType.OTHER
            val points = mutableListOf<GpsSample>()
            val segments = track.getElementsByTagNameNS("*", "trkseg")
            for (s in 0 until segments.length) {
                val segment = segments.item(s) as? Element ?: continue
                val pointNodes: NodeList = segment.getElementsByTagNameNS("*", "trkpt")
                for (p in 0 until pointNodes.length) {
                    val node = pointNodes.item(p) as? Element ?: continue
                    val lat = node.getAttribute("lat").toDoubleOrNull() ?: continue
                    val lon = node.getAttribute("lon").toDoubleOrNull() ?: continue
                    val ele = firstText(node, "ele")?.toDoubleOrNull()
                    val time = parseTime(firstText(node, "time"))
                    val accuracy = firstText(node, "accuracy")?.toFloatOrNull() ?: 20f
                    val speed = firstText(node, "speed")?.toFloatOrNull()
                    val bearing = firstText(node, "bearing")?.toFloatOrNull()
                    points += GpsSample(
                        timestampMillis = time,
                        latitude = lat,
                        longitude = lon,
                        altitudeMeters = ele,
                        accuracyMeters = accuracy,
                        speedMetersPerSecond = speed,
                        bearingDegrees = bearing,
                        provider = firstText(node, "provider") ?: "imported"
                    )
                }
            }
            if (points.isEmpty()) continue
            val start = points.first().timestampMillis
            val end = points.last().timestampMillis
            result += ImportedTrack(
                summary = ActivitySummary(
                    title = name,
                    sportType = sport,
                    startTimeMillis = start,
                    endTimeMillis = end,
                    elapsedTimeMillis = (end - start).coerceAtLeast(0L),
                    movingTimeMillis = (end - start).coerceAtLeast(0L),
                    pointCount = points.size,
                    createdAtMillis = System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                ),
                points = points
            )
        }
        return result
    }

    private fun DocumentBuilderFactory.safeFeature(name: String, value: Boolean) {
        runCatching { setFeature(name, value) }
    }

    private fun firstText(element: Element, localName: String): String? {
        val nodes = element.getElementsByTagNameNS("*", localName)
        return if (nodes.length > 0) nodes.item(0).textContent?.trim()?.takeIf { it.isNotEmpty() } else null
    }

    private val timeParsers = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"
    ).map { pattern ->
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    private fun parseTime(value: String?): Long {
        if (value.isNullOrBlank()) return System.currentTimeMillis()
        return timeParsers.firstNotNullOfOrNull { parser ->
            synchronized(parser) { runCatching { parser.parse(value) }.getOrNull() }?.time
        } ?: System.currentTimeMillis()
    }
}
