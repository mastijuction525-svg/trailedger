package org.trailedger.core.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.trailedger.core.database.GpsPointEntity
import org.trailedger.core.database.RecordingSessionEntity
import org.trailedger.core.geo.GeoMath
import org.trailedger.core.geo.SplitCalculator
import org.trailedger.core.geo.TrackStats
import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySummary
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.NetworkStatus
import org.trailedger.core.model.PersonalRecord
import org.trailedger.core.model.SportType
import org.trailedger.core.model.UserSettings

/**
 * Owns recording state and statistics. No Android framework types are used here.
 */
class RecordingEngine(
    private val repository: RecordingRepository,
    private val settingsProvider: suspend () -> UserSettings = { repository.settings() },
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(RecordingUiState())
    val state: StateFlow<RecordingUiState> = _state

    private var stats = TrackStats()
    private var manualPaused = false
    private var autoPaused = false
    private var lowSpeedSince: Long? = null
    private var startTimeMillis = 0L
    private var sequence = 0
    private var settings = UserSettings()
    private var lastSample: GpsSample? = null
    private var lapNumber = 0
    private var lapStartTimeMillis = 0L
    private var lapStartDistance = 0.0
    private var lapStartMovingTimeMillis = 0L
    private var lapStartElevationGain = 0.0

    suspend fun start(sportType: SportType): Long {
        val current = _state.value
        if (current.recordingState != RecordingState.IDLE && current.activityId != null) {
            return checkNotNull(current.activityId)
        }
        settings = settingsProvider()
        stats.reset()
        manualPaused = false
        autoPaused = false
        lowSpeedSince = null
        startTimeMillis = clock()
        sequence = 0
        lastSample = null
        lapNumber = 0
        lapStartTimeMillis = startTimeMillis
        lapStartDistance = 0.0
        lapStartMovingTimeMillis = 0L
        lapStartElevationGain = 0.0
        val activityId = repository.createActivity(sportType, startTimeMillis)
        repository.setSession(
            RecordingSessionEntity(
                activityId = activityId,
                state = RecordingState.RECORDING.name,
                sportType = sportType.storageKey,
                startedAtMillis = startTimeMillis
            )
        )
        _state.value = RecordingUiState(
            recordingState = RecordingState.RECORDING,
            activityId = activityId,
            sportType = sportType,
            networkStatus = _state.value.networkStatus
        )
        return activityId
    }

    suspend fun handle(sample: GpsSample) {
        if (manualPaused || _state.value.recordingState == RecordingState.IDLE ||
            _state.value.recordingState == RecordingState.INTERRUPTED
        ) return

        val moving = evaluateMoving(sample)
        val effectiveMoving = if (autoPaused) false else moving
        val snapshot = stats.add(sample, effectiveMoving)
        lastSample = sample

        val activityId = _state.value.activityId
        if (activityId != null) {
            repository.insertPoint(activityId, sequence++, sample, snapshot.smoothedAltitudeMeters, effectiveMoving)
            repository.setSession(
                RecordingSessionEntity(
                    activityId = activityId,
                    state = _state.value.recordingState.name,
                    sportType = _state.value.sportType.storageKey,
                    startedAtMillis = startTimeMillis,
                    lastPointAtMillis = sample.timestampMillis,
                    lastLatitude = sample.latitude,
                    lastLongitude = sample.longitude
                )
            )
        }

        _state.value = _state.value.copy(
            stats = snapshot,
            lastSample = sample,
            message = if (autoPaused) "Auto-paused" else null
        )
    }

    private fun evaluateMoving(sample: GpsSample): Boolean {
        if (!settings.autoPauseEnabled) return true
        val speed = sample.speedMetersPerSecond?.toDouble() ?: return true
        val now = sample.timestampMillis
        if (speed >= settings.autoPauseSpeedThresholdMps) {
            lowSpeedSince = null
            if (autoPaused) {
                autoPaused = false
                _state.value = _state.value.copy(
                    recordingState = RecordingState.RECORDING,
                    message = "Resumed automatically"
                )
            }
            return true
        }
        if (lowSpeedSince == null) lowSpeedSince = now
        if (!autoPaused && now - (lowSpeedSince ?: now) >= settings.autoPauseDelayMillis) {
            autoPaused = true
            _state.value = _state.value.copy(
                recordingState = RecordingState.PAUSED,
                message = "Auto-paused"
            )
        }
        return false
    }

    /** Marks a lap from the cumulative statistics accumulated since the previous lap. */
    suspend fun recordLap(): ActivityLap? {
        val activityId = _state.value.activityId ?: return null
        if (_state.value.recordingState != RecordingState.RECORDING) return null
        val now = lastSample?.timestampMillis ?: clock()
        val current = stats.snapshot(now)
        val number = lapNumber + 1
        val lapDistance = (current.distanceMeters - lapStartDistance).coerceAtLeast(0.0)
        val lapMovingTime = (current.movingTimeMillis - lapStartMovingTimeMillis).coerceAtLeast(0L)
        val lap = ActivityLap(
            activityId = activityId,
            lapNumber = number,
            startTimeMillis = lapStartTimeMillis,
            endTimeMillis = now,
            distanceMeters = lapDistance,
            durationMillis = lapMovingTime,
            averagePaceSecPerKm = if (lapDistance > 0.0 && lapMovingTime > 0L) {
                lapMovingTime / 1_000.0 / (lapDistance / 1_000.0)
            } else 0.0,
            elevationGainMeters = (current.elevationGainMeters - lapStartElevationGain).coerceAtLeast(0.0)
        )
        repository.saveLap(lap)
        lapNumber = number
        lapStartTimeMillis = now
        lapStartDistance = current.distanceMeters
        lapStartMovingTimeMillis = current.movingTimeMillis
        lapStartElevationGain = current.elevationGainMeters
        _state.value = _state.value.copy(message = "Lap $number recorded")
        return lap
    }

    suspend fun pause() {
        if (_state.value.recordingState != RecordingState.RECORDING) return
        manualPaused = true
        _state.value = _state.value.copy(
            recordingState = RecordingState.PAUSED,
            message = "Paused manually"
        )
        persistSessionState()
    }

    suspend fun resume() {
        if (_state.value.recordingState != RecordingState.PAUSED) return
        manualPaused = false
        autoPaused = false
        lowSpeedSince = null
        _state.value = _state.value.copy(
            recordingState = RecordingState.RECORDING,
            message = "Recording"
        )
        persistSessionState()
    }

    suspend fun finish(interrupted: Boolean = false): ActivitySummary? {
        val id = _state.value.activityId ?: return null
        val snapshot = stats.snapshotForFinish()
        val now = clock()
        val sport = _state.value.sportType
        val summary = ActivitySummary(
            id = id,
            sportType = sport,
            startTimeMillis = startTimeMillis,
            endTimeMillis = now,
            elapsedTimeMillis = snapshot.elapsedTimeMillis,
            movingTimeMillis = snapshot.movingTimeMillis,
            distanceMeters = snapshot.distanceMeters,
            averageSpeedMps = snapshot.averageSpeedMps,
            maxSpeedMps = snapshot.maxSpeedMps,
            averagePaceSecPerKm = snapshot.averagePaceSecPerKm,
            elevationGainMeters = snapshot.elevationGainMeters,
            elevationLossMeters = snapshot.elevationLossMeters,
            minAltitudeMeters = snapshot.minAltitudeMeters,
            maxAltitudeMeters = snapshot.maxAltitudeMeters,
            caloriesKcal = calories(sport, settings.bodyWeightKg, snapshot.movingTimeMillis),
            averageAccuracyMeters = snapshot.averageAccuracyMeters,
            maxAccuracyMeters = snapshot.maxAccuracyMeters,
            pointCount = snapshot.pointCount,
            isActive = false,
            wasInterrupted = interrupted,
            createdAtMillis = startTimeMillis,
            updatedAtMillis = now
        )
        repository.updateActivity(summary)
        val entities = repository.pointEntities(id)
        val samples = entities.map { it.toSampleForReplay() }
        val movingIndexes = entities.mapIndexed { index, point -> index to point.isMoving }
            .filter { it.second }.map { it.first }.toSet()
        repository.saveSplits(
            SplitCalculator.calculate(
                activityId = id,
                samples = samples,
                movingSamples = movingIndexes,
                splitMeters = if (settings.useMetricUnits) 1_000.0 else 1_609.344,
                kind = if (settings.useMetricUnits) "km" else "mile"
            )
        )
        repository.saveRecords(personalRecords(id, sport, samples, now))
        repository.setSession(RecordingSessionEntity(state = RecordingState.IDLE.name))
        manualPaused = false
        autoPaused = false
        _state.value = RecordingUiState(
            recordingState = RecordingState.IDLE,
            networkStatus = _state.value.networkStatus,
            message = if (interrupted) "Interrupted activity saved" else "Activity saved"
        )
        return summary
    }

    /** Rebuilds in-memory state after the process was killed mid-recording. */
    suspend fun recover(session: RecordingSessionEntity, points: List<GpsPointEntity>) {
        settings = settingsProvider()
        stats.reset()
        startTimeMillis = session.startedAtMillis
        sequence = points.size
        lastSample = points.lastOrNull()?.toSampleForReplay()
        points.forEachIndexed { index, point ->
            val sample = point.toSampleForReplay()
            stats.add(sample, point.isMoving)
            if (index == 0) startTimeMillis = minOf(startTimeMillis, sample.timestampMillis)
        }
        val sport = SportType.fromStorageKey(session.sportType)
        val restoredActivityId = session.activityId ?: return
        val existingLaps = repository.laps(restoredActivityId)
        lapNumber = existingLaps.size
        lapStartTimeMillis = existingLaps.lastOrNull()?.endTimeMillis ?: startTimeMillis
        val current = stats.snapshotForFinish()
        lapStartDistance = current.distanceMeters
        lapStartMovingTimeMillis = current.movingTimeMillis
        lapStartElevationGain = current.elevationGainMeters
        _state.value = RecordingUiState(
            recordingState = RecordingState.INTERRUPTED,
            activityId = session.activityId,
            sportType = sport,
            stats = stats.snapshotForFinish(),
            lastSample = lastSample,
            message = "Recording was interrupted. Data was preserved."
        )
    }

    suspend fun resumeInterrupted(): Long? {
        val id = _state.value.activityId ?: return null
        manualPaused = false
        autoPaused = false
        lowSpeedSince = null
        _state.value = _state.value.copy(
            recordingState = RecordingState.RECORDING,
            message = "Recording continued"
        )
        persistSessionState()
        return id
    }

    fun updateEnvironment(gpsEnabled: Boolean, networkStatus: NetworkStatus, cachedChunks: Int, lastFix: Long?) {
        _state.value = _state.value.copy(
            gpsEnabled = gpsEnabled,
            networkStatus = networkStatus,
            cachedChunks = cachedChunks,
            lastFixAtMillis = lastFix
        )
    }

    fun updateCachedChunks(count: Int) {
        _state.value = _state.value.copy(cachedChunks = count)
    }

    private suspend fun persistSessionState() {
        val id = _state.value.activityId ?: return
        repository.setSession(
            RecordingSessionEntity(
                activityId = id,
                state = _state.value.recordingState.name,
                sportType = _state.value.sportType.storageKey,
                startedAtMillis = startTimeMillis,
                lastPointAtMillis = lastSample?.timestampMillis ?: 0L,
                lastLatitude = lastSample?.latitude,
                lastLongitude = lastSample?.longitude
            )
        )
    }

    private fun TrackStats.snapshotForFinish() = snapshot(lastTimestamp())

    private fun TrackStats.lastTimestamp(): Long = lastSample?.timestampMillis ?: clock()

    private fun calories(sport: SportType, weightKg: Double, movingTimeMillis: Long): Int {
        val met = when (sport) {
            SportType.RUNNING -> 9.8
            SportType.WALKING -> 4.3
            SportType.CYCLING -> 7.5
            SportType.HIKING -> 6.0
            SportType.OTHER -> 5.0
        }
        return (met * weightKg.coerceIn(20.0, 250.0) * movingTimeMillis / 3_600_000.0).toInt()
    }

    private fun personalRecords(
        activityId: Long,
        sport: SportType,
        samples: List<GpsSample>,
        achievedAt: Long
    ): List<PersonalRecord> {
        if (samples.size < 2) return emptyList()
        val buckets = SplitCalculator.DEFAULT_PR_DISTANCES
        val result = mutableListOf<PersonalRecord>()
        var cumulative = 0.0
        val started = samples.first().timestampMillis
        for (i in 1 until samples.size) {
            cumulative += GeoMath.distanceMeters(
                samples[i - 1].latitude, samples[i - 1].longitude,
                samples[i].latitude, samples[i].longitude
            )
            while (result.size < buckets.size && cumulative >= buckets[result.size]) {
                result += PersonalRecord(
                    activityId = activityId,
                    sportType = sport,
                    distanceMeters = buckets[result.size],
                    durationMillis = (samples[i].timestampMillis - started).coerceAtLeast(0L),
                    achievedAtMillis = achievedAt
                )
            }
        }
        return result
    }

    private fun GpsPointEntity.toSampleForReplay(): GpsSample = GpsSample(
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
}
