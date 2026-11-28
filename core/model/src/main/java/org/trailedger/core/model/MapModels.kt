package org.trailedger.core.model

/**
 * Declarative description of a map data source. Download policy is data, not code,
 * so a provider whose terms forbid prefetch can never be silently auto-downloaded.
 */
data class MapProviderDefinition(
    val id: String,
    val name: String,
    val layerKind: MapLayerKind,
    val styleUrl: String,
    val tileUrlTemplate: String? = null,
    val tileFormat: String = "pbf",
    val attribution: String,
    val licenseName: String,
    val licenseUrl: String,
    val minZoom: Int = 0,
    val maxZoom: Int = 16,
    val maxTilesPerDownload: Int = 3_000,
    val maxBytesPerDownload: Long = 50L * 1024L * 1024L,
    val maxParallelRequests: Int = 4,
    val allowsOfflineDownload: Boolean = true,
    val allowsBackgroundPrefetch: Boolean = false,
    val requiresApiKey: Boolean = false,
    val datasetVersion: String = "1",
    val enabled: Boolean = true
)

enum class MapLayerKind {
    STREET,
    SATELLITE,
    TERRAIN,
    CYCLING,
    HIKING,
    DARK
}

/**
 * A cached map region. Coordinates are Web Mercator XYZ tile coordinates at [zoom].
 * [tileSpan] describes how many x/y tiles this chunk covers.
 */
data class MapChunk(
    val id: Long = 0L,
    val providerId: String,
    val zoom: Int,
    val x: Int,
    val y: Int,
    val tileSpan: Int = 1,
    val minZoom: Int = zoom,
    val maxZoom: Int = zoom,
    val south: Double = 0.0,
    val west: Double = 0.0,
    val north: Double = 0.0,
    val east: Double = 0.0,
    val priorityRing: Int = 0,
    val status: ChunkStatus = ChunkStatus.QUEUED,
    val completedTiles: Int = 0,
    val totalTiles: Int = 0,
    val bytes: Long = 0L,
    val datasetVersion: String = "1",
    val etag: String? = null,
    val lastVerifiedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    val lastAccessedAtMillis: Long = 0L,
    val offlineRegionId: Long? = null,
    val error: String? = null,
    val retryCount: Int = 0,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

enum class ChunkStatus {
    QUEUED,
    DOWNLOADING,
    READY,
    PAUSED,
    FAILED,
    EXPIRED
}

/**
 * A planned chunk with its computed scheduling score. Lower score is higher priority.
 */
data class ChunkPlan(
    val chunk: MapChunk,
    val score: Double,
    val reason: String
)
