package org.trailedger.core.maps

import org.trailedger.core.geo.GeoMath
import org.trailedger.core.model.ChunkPlan
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.MapProviderDefinition
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Turns a position into small, budgeted offline chunks. Ring zoom is deliberately
 * capped so a 50 km radius never turns into a huge high-resolution download.
 */
object TilePlanner {
    data class Ring(
        val id: Int,
        val innerKm: Double,
        val outerKm: Double,
        val zoom: Int,
        val tileSpan: Int,
        val label: String
    )

    val RINGS = listOf(
        Ring(0, 0.0, 5.0, 14, 2, "Nearby, highest detail"),
        Ring(1, 5.0, 15.0, 12, 4, "Nearby, high priority"),
        Ring(2, 15.0, 30.0, 11, 4, "Medium priority"),
        Ring(3, 30.0, 50.0, 10, 4, "Background only")
    )

    fun plan(
        latitude: Double,
        longitude: Double,
        headingDegrees: Float?,
        radiusKm: Int,
        provider: MapProviderDefinition,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChunkPlan> {
        require(radiusKm > 0) { "Radius must be positive" }
        val plans = mutableListOf<ChunkPlan>()
        RINGS.forEach { ring ->
            if (ring.innerKm >= radiusKm) return@forEach
            val outerKm = min(ring.outerKm, radiusKm.toDouble())
            val maxZoom = min(ring.zoom + 1, provider.maxZoom)
            val totalTiles = GeoMath.tileCount(ring.tileSpan, ring.zoom, maxZoom)
            if (totalTiles > provider.maxTilesPerDownload || totalTiles == 0L) return@forEach

            val bounds = boundingBox(latitude, longitude, outerKm)
            val (startX, startY) = GeoMath.tileXY(bounds.north, bounds.west, ring.zoom)
            val (endX, endY) = GeoMath.tileXY(bounds.south, bounds.east, ring.zoom)
            val alignedStartX = startX - startX % ring.tileSpan
            val alignedStartY = startY - startY % ring.tileSpan

            var x = alignedStartX
            while (x <= endX) {
                var y = alignedStartY
                while (y <= endY) {
                    val chunkBounds = chunkBounds(x, y, ring.tileSpan, ring.zoom)
                    val centerLat = (chunkBounds.south + chunkBounds.north) / 2.0
                    val centerLon = (chunkBounds.west + chunkBounds.east) / 2.0
                    val distanceKm = GeoMath.distanceMeters(latitude, longitude, centerLat, centerLon) / 1_000.0
                    val diagonalKm = GeoMath.distanceMeters(
                        chunkBounds.south, chunkBounds.west, chunkBounds.north, chunkBounds.east
                    ) / 1_000.0
                    if (distanceKm <= outerKm + diagonalKm) {
                        val headingBonus = if (headingDegrees == null) 0.0 else {
                            val bearing = GeoMath.bearingDegrees(latitude, longitude, centerLat, centerLon)
                            val difference = ((bearing - headingDegrees + 540.0) % 360.0) - 180.0
                            (1.0 - difference.absoluteValue / 180.0).coerceIn(0.0, 1.0)
                        }
                        val chunk = MapChunk(
                            providerId = provider.id,
                            zoom = ring.zoom,
                            x = x,
                            y = y,
                            tileSpan = ring.tileSpan,
                            minZoom = ring.zoom,
                            maxZoom = maxZoom,
                            south = chunkBounds.south,
                            west = chunkBounds.west,
                            north = chunkBounds.north,
                            east = chunkBounds.east,
                            priorityRing = ring.id,
                            status = org.trailedger.core.model.ChunkStatus.QUEUED,
                            totalTiles = totalTiles.toInt(),
                            datasetVersion = provider.datasetVersion,
                            createdAtMillis = nowMillis,
                            updatedAtMillis = nowMillis
                        )
                        plans += ChunkPlan(
                            chunk = chunk,
                            score = ring.id * 1_000.0 + distanceKm * 20.0 - headingBonus * 150.0,
                            reason = ring.label
                        )
                    }
                    y += ring.tileSpan
                }
                x += ring.tileSpan
            }
        }
        return plans.sortedBy { it.score }
    }

    private fun boundingBox(latitude: Double, longitude: Double, radiusKm: Double): GeoMath.Bounds {
        val latDelta = radiusKm / 111.32
        val lonDelta = radiusKm / max(0.05, 111.32 * cos(Math.toRadians(latitude)))
        return GeoMath.Bounds(
            south = (latitude - latDelta).coerceIn(-85.0, 85.0),
            west = (longitude - lonDelta).coerceIn(-179.9, 179.9),
            north = (latitude + latDelta).coerceIn(-85.0, 85.0),
            east = (longitude + lonDelta).coerceIn(-179.9, 179.9)
        )
    }

    private fun chunkBounds(x: Int, y: Int, span: Int, zoom: Int): GeoMath.Bounds {
        val first = GeoMath.tileBounds(x, y, zoom)
        val last = GeoMath.tileBounds(x + span - 1, y + span - 1, zoom)
        return GeoMath.Bounds(
            south = min(first.south, last.south),
            west = min(first.west, last.west),
            north = max(first.north, last.north),
            east = max(first.east, last.east)
        )
    }
}
