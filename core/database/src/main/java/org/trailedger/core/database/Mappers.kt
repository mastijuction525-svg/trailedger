package org.trailedger.core.database

import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySplit
import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.ChunkStatus
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.MapLayerKind
import org.trailedger.core.model.MapProviderDefinition
import org.trailedger.core.model.PersonalRecord
import org.trailedger.core.model.SportType
import org.trailedger.core.model.UserSettings

fun UserSettingsEntity.toDomain(): UserSettings = UserSettings(
    sportType = SportType.fromStorageKey(sportType),
    useMetricUnits = useMetricUnits,
    bodyWeightKg = bodyWeightKg,
    gpsIntervalMillis = gpsIntervalMillis,
    gpsMinDistanceMeters = gpsMinDistanceMeters,
    autoPauseEnabled = autoPauseEnabled,
    autoPauseSpeedThresholdMps = autoPauseSpeedThresholdMps,
    autoPauseDelayMillis = autoPauseDelayMillis,
    autoCacheRadiusKm = autoCacheRadiusKm,
    autoCacheEnabled = autoCacheEnabled,
    wifiOnlyDownloads = wifiOnlyDownloads,
    chargingOnlyDownloads = chargingOnlyDownloads,
    allowMobileDataDownloads = allowMobileDataDownloads,
    mapCacheQuotaMb = mapCacheQuotaMb,
    mapCacheTtlDays = mapCacheTtlDays,
    activeMapProviderId = activeMapProviderId,
    darkTheme = darkTheme
)

fun UserSettings.toEntity(updatedAt: Long): UserSettingsEntity = UserSettingsEntity(
    sportType = sportType.storageKey,
    useMetricUnits = useMetricUnits,
    bodyWeightKg = bodyWeightKg,
    gpsIntervalMillis = gpsIntervalMillis,
    gpsMinDistanceMeters = gpsMinDistanceMeters,
    autoPauseEnabled = autoPauseEnabled,
    autoPauseSpeedThresholdMps = autoPauseSpeedThresholdMps,
    autoPauseDelayMillis = autoPauseDelayMillis,
    autoCacheRadiusKm = autoCacheRadiusKm,
    autoCacheEnabled = autoCacheEnabled,
    wifiOnlyDownloads = wifiOnlyDownloads,
    chargingOnlyDownloads = chargingOnlyDownloads,
    allowMobileDataDownloads = allowMobileDataDownloads,
    mapCacheQuotaMb = mapCacheQuotaMb,
    mapCacheTtlDays = mapCacheTtlDays,
    activeMapProviderId = activeMapProviderId,
    darkTheme = darkTheme,
    updatedAtMillis = updatedAt
)

fun ActivityEntity.toDomain(): ActivitySummary = ActivitySummary(
    id = id,
    sportType = SportType.fromStorageKey(sportType),
    title = title,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    elapsedTimeMillis = elapsedTimeMillis,
    movingTimeMillis = movingTimeMillis,
    distanceMeters = distanceMeters,
    averageSpeedMps = averageSpeedMps,
    maxSpeedMps = maxSpeedMps,
    averagePaceSecPerKm = averagePaceSecPerKm,
    elevationGainMeters = elevationGainMeters,
    elevationLossMeters = elevationLossMeters,
    minAltitudeMeters = minAltitudeMeters,
    maxAltitudeMeters = maxAltitudeMeters,
    caloriesKcal = caloriesKcal,
    averageAccuracyMeters = averageAccuracyMeters,
    maxAccuracyMeters = maxAccuracyMeters,
    pointCount = pointCount,
    isActive = isActive,
    wasInterrupted = wasInterrupted,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun ActivitySummary.toEntity(): ActivityEntity = ActivityEntity(
    id = id,
    sportType = sportType.storageKey,
    title = title,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    elapsedTimeMillis = elapsedTimeMillis,
    movingTimeMillis = movingTimeMillis,
    distanceMeters = distanceMeters,
    averageSpeedMps = averageSpeedMps,
    maxSpeedMps = maxSpeedMps,
    averagePaceSecPerKm = averagePaceSecPerKm,
    elevationGainMeters = elevationGainMeters,
    elevationLossMeters = elevationLossMeters,
    minAltitudeMeters = minAltitudeMeters,
    maxAltitudeMeters = maxAltitudeMeters,
    caloriesKcal = caloriesKcal,
    averageAccuracyMeters = averageAccuracyMeters,
    maxAccuracyMeters = maxAccuracyMeters,
    pointCount = pointCount,
    isActive = isActive,
    wasInterrupted = wasInterrupted,
    notes = notes,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun GpsPointEntity.toSample(): GpsSample = GpsSample(
    timestampMillis = timestampMillis,
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    accuracyMeters = accuracyMeters,
    speedMetersPerSecond = speedMps,
    bearingDegrees = bearingDegrees,
    provider = provider,
    satelliteCount = satelliteCount
)

fun SplitEntity.toDomain(): ActivitySplit = ActivitySplit(
    activityId = activityId,
    splitType = splitType,
    index = splitIndex,
    distanceMeters = distanceMeters,
    durationMillis = durationMillis,
    averagePaceSecPerKm = averagePaceSecPerKm,
    averageSpeedMps = averageSpeedMps,
    elevationGainMeters = elevationGainMeters,
    elevationLossMeters = elevationLossMeters
)

fun LapEntity.toDomain(): ActivityLap = ActivityLap(
    id = id,
    activityId = activityId,
    lapNumber = lapNumber,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    distanceMeters = distanceMeters,
    durationMillis = durationMillis,
    averagePaceSecPerKm = averagePaceSecPerKm,
    elevationGainMeters = elevationGainMeters
)

fun ActivityLap.toEntity(): LapEntity = LapEntity(
    id = id,
    activityId = activityId,
    lapNumber = lapNumber,
    startTimeMillis = startTimeMillis,
    endTimeMillis = endTimeMillis,
    distanceMeters = distanceMeters,
    durationMillis = durationMillis,
    averagePaceSecPerKm = averagePaceSecPerKm,
    elevationGainMeters = elevationGainMeters
)

fun MapProviderEntity.toDomain(): MapProviderDefinition = MapProviderDefinition(
    id = id,
    name = name,
    layerKind = runCatching { MapLayerKind.valueOf(layerKind) }.getOrDefault(MapLayerKind.STREET),
    styleUrl = styleUrl,
    tileUrlTemplate = tileUrlTemplate,
    tileFormat = tileFormat,
    attribution = attribution,
    licenseName = licenseName,
    licenseUrl = licenseUrl,
    minZoom = minZoom,
    maxZoom = maxZoom,
    maxTilesPerDownload = maxTilesPerDownload,
    maxBytesPerDownload = maxBytesPerDownload,
    maxParallelRequests = maxParallelRequests,
    allowsOfflineDownload = allowsOfflineDownload,
    allowsBackgroundPrefetch = allowsBackgroundPrefetch,
    requiresApiKey = requiresApiKey,
    datasetVersion = datasetVersion,
    enabled = enabled
)

fun MapProviderDefinition.toEntity(): MapProviderEntity = MapProviderEntity(
    id = id,
    name = name,
    layerKind = layerKind.name,
    styleUrl = styleUrl,
    tileUrlTemplate = tileUrlTemplate,
    tileFormat = tileFormat,
    attribution = attribution,
    licenseName = licenseName,
    licenseUrl = licenseUrl,
    minZoom = minZoom,
    maxZoom = maxZoom,
    maxTilesPerDownload = maxTilesPerDownload,
    maxBytesPerDownload = maxBytesPerDownload,
    maxParallelRequests = maxParallelRequests,
    allowsOfflineDownload = allowsOfflineDownload,
    allowsBackgroundPrefetch = allowsBackgroundPrefetch,
    requiresApiKey = requiresApiKey,
    datasetVersion = datasetVersion,
    enabled = enabled
)

fun MapChunkEntity.toDomain(): MapChunk = MapChunk(
    id = id,
    providerId = providerId,
    zoom = zoom,
    x = x,
    y = y,
    tileSpan = tileSpan,
    minZoom = minZoom,
    maxZoom = maxZoom,
    south = south,
    west = west,
    north = north,
    east = east,
    priorityRing = priorityRing,
    status = runCatching { ChunkStatus.valueOf(status) }.getOrDefault(ChunkStatus.QUEUED),
    completedTiles = completedTiles,
    totalTiles = totalTiles,
    bytes = bytes,
    datasetVersion = datasetVersion,
    etag = etag,
    lastVerifiedAtMillis = lastVerifiedAtMillis,
    expiresAtMillis = expiresAtMillis,
    lastAccessedAtMillis = lastAccessedAtMillis,
    offlineRegionId = offlineRegionId,
    error = error,
    retryCount = retryCount,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun MapChunk.toEntity(): MapChunkEntity = MapChunkEntity(
    id = id,
    providerId = providerId,
    zoom = zoom,
    x = x,
    y = y,
    tileSpan = tileSpan,
    minZoom = minZoom,
    maxZoom = maxZoom,
    south = south,
    west = west,
    north = north,
    east = east,
    priorityRing = priorityRing,
    status = status.name,
    completedTiles = completedTiles,
    totalTiles = totalTiles,
    bytes = bytes,
    datasetVersion = datasetVersion,
    etag = etag,
    lastVerifiedAtMillis = lastVerifiedAtMillis,
    expiresAtMillis = expiresAtMillis,
    lastAccessedAtMillis = lastAccessedAtMillis,
    offlineRegionId = offlineRegionId,
    error = error,
    retryCount = retryCount,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun PersonalRecordEntity.toDomain(): PersonalRecord = PersonalRecord(
    id = id,
    activityId = activityId,
    sportType = SportType.fromStorageKey(sportType),
    distanceMeters = distanceMeters,
    durationMillis = durationMillis,
    achievedAtMillis = achievedAtMillis
)
