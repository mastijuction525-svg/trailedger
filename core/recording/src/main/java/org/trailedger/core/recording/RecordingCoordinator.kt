package org.trailedger.core.recording

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.StateFlow
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.RecordingSessionEntity
import org.trailedger.core.model.SportType

/**
 * Single process-wide entry point for recording actions. The UI and the foreground
 * service both talk to this object, avoiding two owners of the same session.
 */
class RecordingCoordinator private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    val repository = RecordingRepository(database)
    val engine = RecordingEngine(repository)
    val state: StateFlow<RecordingUiState> = engine.state

    fun start(context: Context, sport: SportType) {
        val intent = Intent(appContext, RecordingService::class.java).apply {
            action = RecordingService.ACTION_START
            putExtra(RecordingService.EXTRA_SPORT, sport.storageKey)
        }
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
    }

    fun pause(context: Context) = send(context, RecordingService.ACTION_PAUSE)

    fun resume(context: Context) = send(context, RecordingService.ACTION_RESUME)

    fun finish(context: Context) = send(context, RecordingService.ACTION_FINISH)

    fun lap(context: Context) = send(context, RecordingService.ACTION_LAP)

    private fun send(context: Context, action: String) {
        androidx.core.content.ContextCompat.startForegroundService(
            context,
            Intent(appContext, RecordingService::class.java).apply { this.action = action }
        )
    }

    suspend fun recoverIfNeeded() {
        val session = repository.session() ?: return
        if (session.state != RecordingState.RECORDING.name && session.state != RecordingState.PAUSED.name) return
        val activityId = session.activityId ?: return repository.setSession(RecordingSessionEntity(state = RecordingState.IDLE.name))
        if (repository.getActivity(activityId)?.isActive != true) {
            repository.setSession(RecordingSessionEntity(state = RecordingState.IDLE.name))
            return
        }
        engine.recover(session, repository.pointEntities(activityId))
    }

    suspend fun resumeInterrupted(): Long? = engine.resumeInterrupted()

    suspend fun finishInterrupted() = engine.finish(interrupted = true)

    fun updateCachedChunks(count: Int) = engine.updateCachedChunks(count)

    fun updateEnvironment(gpsEnabled: Boolean, networkStatus: org.trailedger.core.model.NetworkStatus, lastFix: Long?) {
        engine.updateEnvironment(
            gpsEnabled = gpsEnabled,
            networkStatus = networkStatus,
            cachedChunks = engine.state.value.cachedChunks,
            lastFix = lastFix
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: RecordingCoordinator? = null

        fun get(context: Context): RecordingCoordinator = INSTANCE ?: synchronized(this) {
            INSTANCE ?: RecordingCoordinator(context).also { INSTANCE = it }
        }
    }
}
