package org.trailedger.feature.live

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toSample
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.SportType
import org.trailedger.core.model.UserSettings
import org.trailedger.core.recording.RecordingCoordinator

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModel(application: Application) : AndroidViewModel(application) {
    private val coordinator = RecordingCoordinator.get(application)
    private val database = AppDatabase.get(application)

    val recordingState = coordinator.state

    val settings = database.settingsDao().observe().map { entity ->
        entity?.toDomain() ?: UserSettings()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UserSettings())

    val styleUrl = settings.flatMapLatest { current ->
        database.mapDao().observeProviders().map { providers ->
            providers.firstOrNull { it.id == current.activeMapProviderId }
                ?.toDomain()
                ?.styleUrl
                ?: DEFAULT_STYLE_URL
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DEFAULT_STYLE_URL)

    val routePoints = coordinator.state.flatMapLatest { state ->
        val activityId = state.activityId
        if (activityId == null) {
            flowOf(emptyList<GpsSample>())
        } else {
            database.gpsPointDao().observePoints(activityId).map { points -> points.map { it.toSample() } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun start(sport: SportType) = coordinator.start(getApplication(), sport)
    fun pause() = coordinator.pause(getApplication())
    fun resume() = coordinator.resume(getApplication())
    fun lap() = coordinator.lap(getApplication())
    fun finish() = coordinator.finish(getApplication())

    fun recoverIfNeeded() = viewModelScope.launch { coordinator.recoverIfNeeded() }

    fun resumeInterrupted() = viewModelScope.launch { coordinator.resumeInterrupted() }

    fun finishInterrupted() = viewModelScope.launch { coordinator.finishInterrupted() }

    companion object {
        private const val DEFAULT_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    }
}
