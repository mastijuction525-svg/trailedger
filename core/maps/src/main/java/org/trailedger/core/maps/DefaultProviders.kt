package org.trailedger.core.maps

import android.net.Uri
import org.trailedger.core.model.MapLayerKind
import org.trailedger.core.model.MapProviderDefinition

/**
 * Default sources. OpenFreeMap explicitly permits bounded offline downloads but
 * does not permit unlimited automatic background prefetch, so that flag stays false.
 * Attribution text is shown in the UI and in the MapLibre style.
 */
object DefaultProviders {
    private const val ATTRIBUTION = "OpenFreeMap © OpenMapTiles Data from OpenStreetMap"
    private const val LICENSE = "https://openfreemap.org/tos/"
    private const val BASE = "https://tiles.openfreemap.org/styles/"

    val openFreeMap = listOf(
        MapProviderDefinition(
            id = "openfreemap",
            name = "OpenFreeMap Liberty",
            layerKind = MapLayerKind.STREET,
            styleUrl = "${BASE}liberty",
            tileFormat = "pbf",
            attribution = ATTRIBUTION,
            licenseName = "MIT / ODbL",
            licenseUrl = LICENSE,
            minZoom = 0,
            maxZoom = 16,
            maxTilesPerDownload = 3_000,
            maxBytesPerDownload = 50L * 1024L * 1024L,
            maxParallelRequests = 4,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        ),
        MapProviderDefinition(
            id = "openfreemap-dark",
            name = "OpenFreeMap Dark",
            layerKind = MapLayerKind.DARK,
            styleUrl = "${BASE}fiord",
            tileFormat = "pbf",
            attribution = ATTRIBUTION,
            licenseName = "MIT / ODbL",
            licenseUrl = LICENSE,
            maxZoom = 16,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        ),
        MapProviderDefinition(
            id = "openfreemap-terrain",
            name = "OpenFreeMap Positron",
            layerKind = MapLayerKind.TERRAIN,
            styleUrl = "${BASE}positron",
            tileFormat = "pbf",
            attribution = ATTRIBUTION,
            licenseName = "MIT / ODbL",
            licenseUrl = LICENSE,
            maxZoom = 16,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        ),
        MapProviderDefinition(
            id = "openfreemap-cycling",
            name = "OpenFreeMap Cycling",
            layerKind = MapLayerKind.CYCLING,
            styleUrl = "${BASE}liberty",
            tileFormat = "pbf",
            attribution = ATTRIBUTION,
            licenseName = "MIT / ODbL",
            licenseUrl = LICENSE,
            maxZoom = 16,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        ),
        MapProviderDefinition(
            id = "openfreemap-hiking",
            name = "OpenFreeMap Hiking",
            layerKind = MapLayerKind.HIKING,
            styleUrl = "${BASE}liberty",
            tileFormat = "pbf",
            attribution = ATTRIBUTION,
            licenseName = "MIT / ODbL",
            licenseUrl = LICENSE,
            maxZoom = 16,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        )
    )

    /**
     * Satellite imagery is intentionally not bundled: licensing varies by provider.
     * Users add their own legally usable raster source in Map Data Sources.
     */
    fun satelliteTemplateProvider(name: String, tileUrl: String, attribution: String, licenseUrl: String) =
        MapProviderDefinition(
            id = "custom-satellite",
            name = name,
            layerKind = MapLayerKind.SATELLITE,
            styleUrl = rasterStyleUrl(tileUrl, attribution),
            tileUrlTemplate = tileUrl,
            tileFormat = "png",
            attribution = attribution,
            licenseName = "User-provided",
            licenseUrl = licenseUrl,
            maxZoom = 18,
            allowsOfflineDownload = true,
            allowsBackgroundPrefetch = false
        )

    /** Builds a minimal MapLibre raster style so MapLibre can cache user-supplied imagery. */
    private fun rasterStyleUrl(tileUrl: String, attribution: String): String {
        val style = """
            {
              "version": 8,
              "sources": {
                "satellite": {
                  "type": "raster",
                  "tiles": ["${escapeJson(tileUrl)}"],
                  "tileSize": 256,
                  "attribution": "${escapeJson(attribution)}"
                }
              },
              "layers": [
                { "id": "satellite", "type": "raster", "source": "satellite" }
              ]
            }
        """.trimIndent()
        return "data:application/json;charset=utf-8,${Uri.encode(style)}"
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        value.forEach { c ->
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }
}
