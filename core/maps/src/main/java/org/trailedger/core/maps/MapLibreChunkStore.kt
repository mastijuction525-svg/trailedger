package org.trailedger.core.maps

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.MapProviderDefinition
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Bridges our chunk rows to MapLibre offline regions. All MapLibre calls are
 * marshalled to the main thread as required by its @UiThread API.
 */
class MapLibreChunkStore(context: Context) {
    private val offlineManager by lazy { OfflineManager.getInstance(context.applicationContext) }
    private var initialized = false

    /** MapLibre offline APIs are main-thread only, including first-time initialization. */
    private suspend fun ensureInitialized() = withContext(Dispatchers.Main) {
        if (initialized) return@withContext
        offlineManager.runPackDatabaseAutomatically(true)
        // Our per-chunk budget is much smaller than this global ceiling.
        offlineManager.setOfflineMapboxTileCountLimit(30_000L)
        initialized = true
    }

    suspend fun setGlobalTileLimit(limit: Long) = withContext(Dispatchers.Main) {
        ensureInitialized()
        offlineManager.setOfflineMapboxTileCountLimit(limit.coerceAtLeast(1_000L))
    }

    suspend fun download(
        chunk: MapChunk,
        provider: MapProviderDefinition,
        onProgress: (completed: Int, total: Int, bytes: Long) -> Unit
    ): Result<Long> = withContext(Dispatchers.Main) {
        ensureInitialized()
        runCatching {
            val region = if (chunk.offlineRegionId != null) {
                getRegion(checkNotNull(chunk.offlineRegionId))
            } else {
                createRegion(chunk, provider)
            }
            suspendCancellableCoroutine<Long> { continuation ->
                region.setObserver(object : OfflineRegion.OfflineRegionObserver {
                    override fun onStatusChanged(status: OfflineRegionStatus) {
                        onProgress(
                            status.completedTileCount.toInt(),
                            status.requiredResourceCount.toInt(),
                            status.completedResourceSize
                        )
                        if (status.isComplete && continuation.isActive) continuation.resume(region.id)
                    }

                    override fun onError(error: OfflineRegionError) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                IllegalStateException(error.message ?: "Offline download error")
                            )
                        }
                    }

                    override fun mapboxTileCountLimitExceeded(limit: Long) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                IllegalStateException("Offline tile limit exceeded: $limit")
                            )
                        }
                    }
                })
                region.setDownloadState(OfflineRegion.STATE_ACTIVE)
                region.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                    override fun onStatus(status: OfflineRegionStatus?) {
                        if (status?.isComplete == true && continuation.isActive) continuation.resume(region.id)
                    }

                    override fun onError(error: String?) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                IllegalStateException(error ?: "Unable to read region status")
                            )
                        }
                    }
                })
                continuation.invokeOnCancellation {
                    runCatching { region.setDownloadState(OfflineRegion.STATE_INACTIVE) }
                }
            }
        }
    }

    suspend fun pause(regionId: Long) = withContext(Dispatchers.Main) {
        ensureInitialized()
        getRegion(regionId).setDownloadState(OfflineRegion.STATE_INACTIVE)
    }

    suspend fun resume(regionId: Long) = withContext(Dispatchers.Main) {
        ensureInitialized()
        getRegion(regionId).setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    suspend fun invalidate(regionId: Long) = withContext(Dispatchers.Main) {
        ensureInitialized()
        val region = getRegion(regionId)
        suspendCancellableCoroutine<Unit> { continuation ->
            region.invalidate(object : OfflineRegion.OfflineRegionInvalidateCallback {
                override fun onInvalidate() {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(error: String) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(IllegalStateException(error))
                    }
                }
            })
        }
    }

    suspend fun delete(regionId: Long) = withContext(Dispatchers.Main) {
        ensureInitialized()
        val region = getRegion(regionId)
        suspendCancellableCoroutine<Unit> { continuation ->
            region.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(error: String) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(IllegalStateException(error))
                    }
                }
            })
        }
    }

    private suspend fun createRegion(
        chunk: MapChunk,
        provider: MapProviderDefinition
    ): OfflineRegion = suspendCancellableCoroutine { continuation ->
        val bounds = LatLngBounds.Builder()
            .include(LatLng(chunk.south, chunk.west))
            .include(LatLng(chunk.north, chunk.east))
            .build()
        val definition = OfflineTilePyramidRegionDefinition(
            provider.styleUrl,
            bounds,
            chunk.minZoom.toDouble(),
            chunk.maxZoom.toDouble(),
            1f
        )
        offlineManager.createOfflineRegion(
            definition,
            "chunk=${chunk.id};provider=${provider.id}".toByteArray(Charsets.UTF_8),
            object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) {
                    if (continuation.isActive) continuation.resume(offlineRegion)
                }

                override fun onError(error: String) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(IllegalStateException(error))
                    }
                }
            }
        )
    }

    private suspend fun getRegion(regionId: Long): OfflineRegion =
        suspendCancellableCoroutine { continuation ->
            offlineManager.getOfflineRegion(
                regionId,
                object : OfflineManager.GetOfflineRegionCallback {
                    override fun onRegion(offlineRegion: OfflineRegion) {
                        if (continuation.isActive) continuation.resume(offlineRegion)
                    }

                    override fun onRegionNotFound() {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IllegalStateException("Offline region not found"))
                        }
                    }

                    override fun onError(error: String) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IllegalStateException(error))
                        }
                    }
                }
            )
        }
}
