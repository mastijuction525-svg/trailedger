package org.trailedger.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val sportType: String = "running",
    val useMetricUnits: Boolean = true,
    val bodyWeightKg: Double = 70.0,
    val gpsIntervalMillis: Long = 1_000L,
    val gpsMinDistanceMeters: Float = 3f,
    val autoPauseEnabled: Boolean = true,
    val autoPauseSpeedThresholdMps: Float = 0.5f,
    val autoPauseDelayMillis: Long = 5_000L,
    val autoCacheRadiusKm: Int = 50,
    val autoCacheEnabled: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val chargingOnlyDownloads: Boolean = false,
    val allowMobileDataDownloads: Boolean = false,
    val mapCacheQuotaMb: Int = 2_048,
    val mapCacheTtlDays: Int = 30,
    val activeMapProviderId: String = "openfreemap",
    val darkTheme: Boolean = true,
    val updatedAtMillis: Long = 0L
)

@Entity(
    tableName = "activities",
    indices = [
        Index("startTimeMillis"),
        Index("isActive"),
        Index("sportType")
    ]
)
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sportType: String = "running",
    val title: String = "",
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long? = null,
    val elapsedTimeMillis: Long = 0L,
    val movingTimeMillis: Long = 0L,
    val distanceMeters: Double = 0.0,
    val averageSpeedMps: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val averagePaceSecPerKm: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val elevationLossMeters: Double = 0.0,
    val minAltitudeMeters: Double? = null,
    val maxAltitudeMeters: Double? = null,
    val caloriesKcal: Int = 0,
    val averageAccuracyMeters: Float = 0f,
    val maxAccuracyMeters: Float = 0f,
    val pointCount: Int = 0,
    val isActive: Boolean = false,
    val wasInterrupted: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

@Entity(
    tableName = "gps_points",
    indices = [
        Index("activityId", "sequence", unique = true),
        Index("activityId", "timestampMillis"),
        Index("geohash")
    ]
)
data class GpsPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val sequence: Int,
    val timestampMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val smoothedAltitudeMeters: Double?,
    val accuracyMeters: Float,
    val speedMps: Float?,
    val bearingDegrees: Float?,
    val provider: String,
    val satelliteCount: Int = 0,
    val isMoving: Boolean = true,
    val geohash: String = ""
)

@Entity(tableName = "activity_laps", indices = [Index("activityId", "lapNumber", unique = true)])
data class LapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val lapNumber: Int,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePaceSecPerKm: Double,
    val elevationGainMeters: Double
)

@Entity(tableName = "activity_splits", indices = [Index("activityId", "splitType", "splitIndex", unique = true)])
data class SplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val splitType: String,
    val splitIndex: Int,
    val distanceMeters: Double,
    val durationMillis: Long,
    val averagePaceSecPerKm: Double,
    val averageSpeedMps: Double,
    val elevationGainMeters: Double,
    val elevationLossMeters: Double
)

@Entity(tableName = "map_providers")
data class MapProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val layerKind: String,
    val styleUrl: String,
    val tileUrlTemplate: String?,
    val tileFormat: String,
    val attribution: String,
    val licenseName: String,
    val licenseUrl: String,
    val minZoom: Int,
    val maxZoom: Int,
    val maxTilesPerDownload: Int,
    val maxBytesPerDownload: Long,
    val maxParallelRequests: Int,
    val allowsOfflineDownload: Boolean,
    val allowsBackgroundPrefetch: Boolean,
    val requiresApiKey: Boolean,
    val datasetVersion: String,
    val enabled: Boolean
)

@Entity(
    tableName = "map_chunks",
    indices = [
        Index("providerId", "zoom", "x", "y", unique = true),
        Index("providerId", "status"),
        Index("priorityRing")
    ]
)
data class MapChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val providerId: String,
    val zoom: Int,
    val x: Int,
    val y: Int,
    val tileSpan: Int,
    val minZoom: Int,
    val maxZoom: Int,
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
    val priorityRing: Int,
    val status: String,
    val completedTiles: Int,
    val totalTiles: Int,
    val bytes: Long,
    val datasetVersion: String,
    val etag: String?,
    val lastVerifiedAtMillis: Long?,
    val expiresAtMillis: Long?,
    val lastAccessedAtMillis: Long,
    val offlineRegionId: Long?,
    val error: String?,
    val retryCount: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "download_jobs", indices = [Index("chunkId"), Index("state")])
data class DownloadJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val chunkId: Long,
    val priority: Double,
    val state: String,
    val attempts: Int,
    val nextRetryAtMillis: Long,
    val createdAtMillis: Long
)

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sportType: String,
    val geoJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "personal_records", indices = [Index("sportType", "distanceMeters", unique = true)])
data class PersonalRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val activityId: Long,
    val sportType: String,
    val distanceMeters: Double,
    val durationMillis: Long,
    val achievedAtMillis: Long
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val threshold: Double,
    val activityId: Long,
    val achievedAtMillis: Long
)

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtMillis: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val sha256: String,
    val fileName: String,
    val includesMaps: Boolean,
    val sizeBytes: Long
)

@Entity(tableName = "recording_session")
data class RecordingSessionEntity(
    @PrimaryKey val id: Int = 1,
    val activityId: Long? = null,
    val state: String = "IDLE",
    val sportType: String = "running",
    val startedAtMillis: Long = 0L,
    val lastPointAtMillis: Long = 0L,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val serviceGeneration: Long = 0L
)
