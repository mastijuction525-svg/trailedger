package org.trailedger.core.recording

import org.trailedger.core.geo.TrackStats
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.NetworkStatus
import org.trailedger.core.model.SportType

enum class RecordingState {
    IDLE,
    RECORDING,
    PAUSED,
    INTERRUPTED
}

data class RecordingUiState(
    val recordingState: RecordingState = RecordingState.IDLE,
    val activityId: Long? = null,
    val sportType: SportType = SportType.RUNNING,
    val stats: TrackStats.Snapshot = TrackStats.Snapshot(),
    val gpsEnabled: Boolean = false,
    val lastFixAtMillis: Long? = null,
    val networkStatus: NetworkStatus = NetworkStatus.UNKNOWN,
    val cachedChunks: Int = 0,
    val lastSample: GpsSample? = null,
    val message: String? = null
)
