package org.trailedger.core.maps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.DownloadJobEntity
import org.trailedger.core.database.MapDao
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.model.ChunkPlan
import org.trailedger.core.model.ChunkStatus
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.MapProviderDefinition

class MapCacheRepository(private val database: AppDatabase) {
    private val dao: MapDao = database.mapDao()

    fun providers(): Flow<List<MapProviderDefinition>> = dao.observeProviders().map { list ->
        list.map { it.toDomain() }
    }

    fun chunks(providerId: String): Flow<List<MapChunk>> = dao.observeChunks(providerId).map { list ->
        list.map { it.toDomain() }
    }

    suspend fun seedDefaults() {
        DefaultProviders.openFreeMap.forEach { provider ->
            if (dao.provider(provider.id) == null) dao.upsertProvider(provider.toEntity())
        }
    }

    suspend fun provider(id: String): MapProviderDefinition? = dao.provider(id)?.toDomain()

    suspend fun addProvider(provider: MapProviderDefinition) {
        dao.upsertProvider(provider.toEntity())
    }

    suspend fun savePlan(plans: List<ChunkPlan>): List<MapChunk> {
        val saved = mutableListOf<MapChunk>()
        plans.forEach { plan ->
            val existing = dao.chunkAt(plan.chunk.providerId, plan.chunk.zoom, plan.chunk.x, plan.chunk.y)
            val chunk = if (existing == null) {
                val id = dao.upsertChunk(plan.chunk.toEntity())
                plan.chunk.copy(id = id)
            } else {
                val refreshed = plan.chunk.copy(
                    id = existing.id,
                    status = runCatching { ChunkStatus.valueOf(existing.status) }
                        .getOrDefault(ChunkStatus.QUEUED)
                )
                dao.upsertChunk(refreshed.toEntity())
                refreshed
            }
            if (chunk.status == ChunkStatus.QUEUED) {
                dao.upsertJob(
                    DownloadJobEntity(
                        chunkId = chunk.id,
                        priority = plan.score,
                        state = "QUEUED",
                        attempts = 0,
                        nextRetryAtMillis = 0L,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
            }
            saved += chunk
        }
        return saved
    }

    suspend fun update(chunk: MapChunk) = dao.updateChunk(chunk.toEntity())

    suspend fun clearProvider(providerId: String) {
        dao.clearJobs()
        dao.clearChunks(providerId)
    }

    suspend fun totalBytes(): Long = dao.totalBytes()

    suspend fun pendingRegions(providerId: String): List<Long> = dao.regionIds(providerId)
}
