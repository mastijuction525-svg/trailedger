package org.trailedger.core.geo

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

object GeoMath {
    const val EARTH_RADIUS_METERS = 6_371_008.8

    private fun Double.toRadians(): Double = this * PI / 180.0

    data class Bounds(val south: Double, val west: Double, val north: Double, val east: Double)

    /** Great-circle distance in meters. */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1).toRadians()
        val dLon = (lon2 - lon1).toRadians()
        val a = sin(dLat / 2).pow(2) +
            cos(lat1.toRadians()) * cos(lat2.toRadians()) * sin(dLon / 2).pow(2)
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /** Initial bearing in degrees clockwise from north. */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = lat1.toRadians()
        val phi2 = lat2.toRadians()
        val lambdaDelta = (lon2 - lon1).toRadians()
        val y = sin(lambdaDelta) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(lambdaDelta)
        return ((atan2(y, x) * 180.0 / PI) + 360.0) % 360.0
    }

    /** Point at [distanceMeters] from origin along [bearingDegrees]. */
    fun destination(
        latitude: Double,
        longitude: Double,
        bearingDegrees: Double,
        distanceMeters: Double
    ): Pair<Double, Double> {
        val angular = distanceMeters / EARTH_RADIUS_METERS
        val bearing = bearingDegrees.toRadians()
        val phi1 = latitude.toRadians()
        val lambda1 = longitude.toRadians()
        val phi2 = asin(
            sin(phi1) * cos(angular) + cos(phi1) * sin(angular) * cos(bearing)
        )
        val lambda2 = lambda1 + atan2(
            sin(bearing) * sin(angular) * cos(phi1),
            cos(angular) - sin(phi1) * sin(phi2)
        )
        return Math.toDegrees(phi2) to Math.toDegrees(lambda2)
    }

    fun tileXY(latitude: Double, longitude: Double, zoom: Int): Pair<Int, Int> {
        val scale = (1L shl zoom).toDouble()
        val latClamped = latitude.coerceIn(-85.05112878, 85.05112878)
        val lonClamped = longitude.coerceIn(-180.0, 180.0)
        val x = floor((lonClamped + 180.0) / 360.0 * scale).toInt()
        val latRad = latClamped.toRadians()
        val y = floor((1.0 - ln(kotlin.math.tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / PI) / 2.0 * scale).toInt()
        val max = scale.toInt() - 1
        return x.coerceIn(0, max) to y.coerceIn(0, max)
    }

    fun tileBounds(x: Int, y: Int, zoom: Int): Bounds {
        val scale = (1L shl zoom).toDouble()
        val west = x / scale * 360.0 - 180.0
        val east = (x + 1) / scale * 360.0 - 180.0
        val north = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y / scale))))
        val south = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * (y + 1) / scale))))
        return Bounds(south, west, north, east)
    }

    /** Coarse geohash used only as a database index for spatial lookups. */
    fun geohash(latitude: Double, longitude: Double, precision: Int = 8): String {
        val alphabet = "0123456789bcdefghjkmnpqrstuvwxyz"
        var even = true
        var bit = 4
        var bits = 0
        var latMin = -90.0
        var latMax = 90.0
        var lonMin = -180.0
        var lonMax = 180.0
        val result = StringBuilder(precision)
        while (result.length < precision) {
            if (even) {
                val mid = (lonMin + lonMax) / 2.0
                if (longitude >= mid) {
                    bits = bits or (1 shl bit)
                    lonMin = mid
                } else {
                    lonMax = mid
                }
            } else {
                val mid = (latMin + latMax) / 2.0
                if (latitude >= mid) {
                    bits = bits or (1 shl bit)
                    latMin = mid
                } else {
                    latMax = mid
                }
            }
            even = !even
            bit--
            if (bit < 0) {
                result.append(alphabet[bits])
                bits = 0
                bit = 4
            }
        }
        return result.toString()
    }

    /** Number of XYZ tiles needed for a square [span] x [span] chunk over a zoom range. */
    fun tileCount(span: Int, minZoom: Int, maxZoom: Int): Long {
        if (span <= 0 || maxZoom < minZoom) return 0L
        val maxSpan = sqrt(MAX_TILES_PER_ZOOM.toDouble()).toLong()
        var total = 0L
        for (zoom in minZoom..maxZoom) {
            val levelSpan = (span.toLong() shl (zoom - minZoom)).coerceAtMost(maxSpan)
            total += levelSpan * levelSpan
        }
        return total
    }

    private const val MAX_TILES_PER_ZOOM = 1_024L

    private fun sinh(value: Double): Double = (Math.exp(value) - Math.exp(-value)) / 2.0
}
