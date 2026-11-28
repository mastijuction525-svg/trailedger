package org.trailedger.core.maps

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.model.ChunkStatus
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.UserSettings

data class DownloadConstraints(
    val isOnline: Boolean,
    val isWifi: Boolean,
    val isCharging: Boolean,
    val settings: UserSettings
) {
    val allowed: Boolean
        get() {
            if (!isOnline) return false
            if (!isWifi && !settings.allowMobileDataDownloads) return false
            if (settings.wifiOnlyDownloads && !isWifi) return false
            if (settings.chargingOnlyDownloads && !isCharging) return false
            return true
        }

    val blockedReason: String
        get() = when {
            !isOnline -> "Offline"
            !isWifi && !settings.allowMobileDataDownloads -> "Mobile data not permitted"
            settings.wifiOnlyDownloads && !isWifi -> "Wi-Fi only"
            settings.chargingOnlyDownloads && !isCharging -> "Charging only"
            else -> ""
        }
}

/**
 * Policy-aware orchestration. Provider terms are checked before any network work.
 */
class MapCacheCoordinator(
    context: Context,
    private val repository: MapCacheRepository,
    private val store: MapLibreChunkStore
) {
    private val appContext = context.applicationContext
    private val progressScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun reportProgress(chunk: MapChunk, completedTiles: Int, total: Int, bytes: Long) {
        progressScope.launch {
            repository.update(
                chunk.copy(
                    completedTiles = completedTiles,
                    totalTiles = maxOf(total, chunk.totalTiles),
                    bytes = bytes
                )
            )
        }
    }

    suspend fun refreshNearby(
        latitude: Double,
        longitude: Double,
        headingDegrees: Float?,
        settings: UserSettings,
        constraints: DownloadConstraints,
        automatic: Boolean
    ): Result<Int> = runCatching {
        val provider = checkNotNull(repository.provider(settings.activeMapProviderId)) { "Map provider not configured" }
        check(provider.allowsOfflineDownload) { "Provider does not permit offline downloads" }
        if (automatic) {
            check(provider.allowsBackgroundPrefetch) {
                "Automatic background prefetch is not permitted by this provider's terms"
            }
        }
        check(constraints.allowed) { constraints.blockedReason }

        val plans = TilePlanner.plan(
            latitude = latitude,
            longitude = longitude,
            headingDegrees = headingDegrees,
            radiusKm = settings.autoCacheRadiusKm,
            provider = provider
        )
        var bytesUsed = repository.totalBytes()
        val quotaBytes = settings.mapCacheQuotaMb.toLong() * 1024L * 1024L
        val candidates = repository.savePlan(plans)
        var completed = 0

        for (candidate in candidates) {
            if (bytesUsed + estimateBytes(candidate) > quotaBytes) continue
            if (candidate.status == ChunkStatus.READY && !isExpired(candidate, settings)) continue
            val working = candidate.copy(
                status = ChunkStatus.DOWNLOADING,
                updatedAtMillis = System.currentTimeMillis()
            )
            repository.update(working)
            val result = store.download(working, provider) { completedTiles, total, bytes ->
                reportProgress(working, completedTiles, total, bytes)
            }
            result.fold(
                onSuccess = { regionId ->
                    bytesUsed += estimateBytes(working)
                    repository.update(
                        working.copy(
                            status = ChunkStatus.READY,
                            offlineRegionId = regionId,
                            completedTiles = working.totalTiles,
                            lastVerifiedAtMillis = System.currentTimeMillis(),
                            expiresAtMillis = System.currentTimeMillis() + settings.mapCacheTtlDays * 86_400_000L,
                            error = null,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                    completed++
                },
                onFailure = { error ->
                    repository.update(
                        working.copy(
                            status = ChunkStatus.FAILED,
                            error = error.message ?: "Download failed",
                            retryCount = working.retryCount + 1,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            )
        }
        completed
    }

    suspend fun downloadArea(
        latitude: Double,
        longitude: Double,
        radiusKm: Int,
        settings: UserSettings,
        constraints: DownloadConstraints
    ): Result<Int> = runCatching {
        val provider = checkNotNull(repository.provider(settings.activeMapProviderId)) { "Map provider not configured" }
        check(provider.allowsOfflineDownload) { "Provider does not permit offline downloads" }
        check(constraints.allowed) { constraints.blockedReason }
        val plans = TilePlanner.plan(latitude, longitude, null, radiusKm, provider)
        var completed = 0
        repository.savePlan(plans).forEach { chunk ->
            val working = chunk.copy(status = ChunkStatus.DOWNLOADING)
            repository.update(working)
            store.download(working, provider) { done, total, bytes ->
                reportProgress(working, done, total, bytes)
            }.fold(
                onSuccess = { id ->
                    repository.update(
                        working.copy(
                            status = ChunkStatus.READY,
                            offlineRegionId = id,
                            completedTiles = working.totalTiles,
                            lastVerifiedAtMillis = System.currentTimeMillis(),
                            expiresAtMillis = System.currentTimeMillis() + settings.mapCacheTtlDays * 86_400_000L,
                            error = null,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                    completed++
                },
                onFailure = { error ->
                    repository.update(
                        working.copy(
                            status = ChunkStatus.FAILED,
                            error = error.message ?: "Download failed",
                            retryCount = working.retryCount + 1,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            )
        }
        completed
    }

    suspend fun pauseAll(providerId: String) {
        repository.pendingRegions(providerId).forEach { runCatching { store.pause(it) } }
    }

    suspend fun resumeAll(providerId: String) {
        repository.pendingRegions(providerId).forEach { runCatching { store.resume(it) } }
    }

    suspend fun deleteProviderCache(providerId: String) {
        repository.pendingRegions(providerId).forEach { runCatching { store.delete(it) } }
        repository.clearProvider(providerId)
    }

    suspend fun revalidate(providerId: String) {
        repository.pendingRegions(providerId).forEach { runCatching { store.invalidate(it) } }
    }

    private fun isExpired(chunk: MapChunk, settings: UserSettings): Boolean {
        if (!settings.autoCacheEnabled) return false
        val expires = chunk.expiresAtMillis ?: return true
        return System.currentTimeMillis() >= expires
    }

    private fun estimateBytes(chunk: MapChunk): Long = chunk.totalTiles * 1_024L

    companion object {
        @Volatile
        private var INSTANCE: MapCacheCoordinator? = null

        fun get(context: Context): MapCacheCoordinator = INSTANCE ?: synchronized(this) {
            INSTANCE ?: run {
                val appContext = context.applicationContext
                val database = AppDatabase.get(appContext)
                val repository = MapCacheRepository(database)
                MapCacheCoordinator(appContext, repository, MapLibreChunkStore(appContext)).also { INSTANCE = it }
            }
        }
    }
}
