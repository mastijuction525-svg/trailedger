package org.trailedger.core.export

import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsSample
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Generates GPX 1.1 with a small, documented TrailLedger extension namespace. */
object GpxExporter {
    const val EXTENSION_NAMESPACE = "https://trailedger.app/ns/gpx/1"
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun export(summary: ActivitySummary, points: List<GpsSample>): String {
        val sb = StringBuilder(4096)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"TrailLedger\" ")
        sb.append("xmlns=\"http://www.topografix.com/GPX/1/1\" ")
        sb.append("xmlns:tl=\"$EXTENSION_NAMESPACE\">\n")
        sb.append("  <metadata>\n")
        sb.append("    <name>${escape(summary.title.ifBlank { summary.sportType.label })}</name>\n")
        sb.append("    <time>${formatTime(summary.startTimeMillis)}</time>\n")
        sb.append("  </metadata>\n")
        sb.append("  <trk>\n")
        sb.append("    <name>${escape(summary.title.ifBlank { summary.sportType.label })}</name>\n")
        sb.append("    <type>${summary.sportType.storageKey}</type>\n")
        sb.append("    <trkseg>\n")
        points.forEach { point ->
            sb.append("      <trkpt lat=\"${point.latitude}\" lon=\"${point.longitude}\">\n")
            point.altitudeMeters?.let { sb.append("        <ele>$it</ele>\n") }
            sb.append("        <time>${formatTime(point.timestampMillis)}</time>\n")
            sb.append("        <extensions>\n")
            sb.append("          <tl:accuracy>${point.accuracyMeters}</tl:accuracy>\n")
            point.speedMetersPerSecond?.let { sb.append("          <tl:speed>$it</tl:speed>\n") }
            point.bearingDegrees?.let { sb.append("          <tl:bearing>$it</tl:bearing>\n") }
            sb.append("          <tl:provider>${escape(point.provider)}</tl:provider>\n")
            sb.append("        </extensions>\n")
            sb.append("      </trkpt>\n")
        }
        sb.append("    </trkseg>\n")
        sb.append("  </trk>\n")
        sb.append("</gpx>\n")
        return sb.toString()
    }

    fun formatTime(timestampMillis: Long): String = synchronized(timestampFormat) {
        timestampFormat.format(Date(timestampMillis))
    }

    fun escape(value: String): String = buildString(value.length + 16) {
        value.forEach { c ->
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(c)
            }
        }
    }
}
