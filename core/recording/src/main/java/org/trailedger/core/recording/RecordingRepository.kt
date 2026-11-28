package org.trailedger.core.recording

import org.trailedger.core.database.ActivityDao
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.GpsPointDao
import org.trailedger.core.database.GpsPointEntity
import org.trailedger.core.database.MiscDao
import org.trailedger.core.database.RecordingSessionEntity
import org.trailedger.core.database.SettingsDao
import org.trailedger.core.database.SplitEntity
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.geo.GeoMath
import org.trailedger.core.model.ActivityLap
import org.trailedger.core.model.ActivitySplit
import org.trailedger.core.model.GpsSample
import org.trailedger.core.model.PersonalRecord
import org.trailedger.core.model.SportType
import org.trailedger.core.model.UserSettings

/** Database-facing part of recording, kept separate so the engine can be unit tested. */
class RecordingRepository(
    private val database: AppDatabase
) {
    private val activities: ActivityDao = database.activityDao()
    private val points: GpsPointDao = database.gpsPointDao()
    private val settingsDao: SettingsDao = database.settingsDao()
    private val misc: MiscDao = database.miscDao()

    suspend fun settings(): UserSettings = settingsDao.get()?.toDomain() ?: UserSettings()

    suspend fun createActivity(sport: SportType, startTimeMillis: Long): Long {
        val now = System.currentTimeMillis()
        return activities.upsert(
            org.trailedger.core.database.ActivityEntity(
                sportType = sport.storageKey,
                startTimeMillis = startTimeMillis,
                isActive = true,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun insertPoint(
        activityId: Long,
        sequence: Int,
        sample: GpsSample,
        smoothedAltitudeMeters: Double?,
        isMoving: Boolean
    ) {
        points.insert(
            GpsPointEntity(
                activityId = activityId,
                sequence = sequence,
                timestampMillis = sample.timestampMillis,
                latitude = sample.latitude,
                longitude = sample.longitude,
                altitudeMeters = sample.altitudeMeters,
                smoothedAltitudeMeters = smoothedAltitudeMeters,
                accuracyMeters = sample.accuracyMeters,
                speedMps = sample.speedMetersPerSecond,
                bearingDegrees = sample.bearingDegrees,
                provider = sample.provider,
                satelliteCount = sample.satelliteCount,
                isMoving = isMoving,
                geohash = GeoMath.geohash(sample.latitude, sample.longitude)
            )
        )
    }

    suspend fun updateActivity(summary: org.trailedger.core.model.ActivitySummary) {
        activities.update(summary.toEntity())
    }

    suspend fun getActivity(id: Long) = activities.get(id)
    suspend fun activeActivity() = activities.active()
    suspend fun pointEntities(activityId: Long): List<GpsPointEntity> = points.points(activityId)
    suspend fun nextSequence(activityId: Long): Int = points.maxSequence(activityId) + 1

    suspend fun setSession(session: RecordingSessionEntity) = misc.upsertSession(session)
    suspend fun session(): RecordingSessionEntity? = misc.session()

    suspend fun saveSplits(splits: List<ActivitySplit>) {
        splits.forEach { misc.upsertSplit(it.toEntity()) }
    }

    suspend fun saveLap(lap: ActivityLap) {
        misc.upsertLap(lap.toEntity())
    }

    suspend fun laps(activityId: Long): List<ActivityLap> = misc.laps(activityId).map { it.toDomain() }

    suspend fun saveRecords(records: List<PersonalRecord>) {
        records.forEach { misc.upsertRecord(it.toEntity()) }
    }

    suspend fun clearPoints(activityId: Long) = points.deleteForActivity(activityId)

    private fun ActivitySplit.toEntity() = SplitEntity(
        activityId = activityId,
        splitType = splitType,
        splitIndex = index,
        distanceMeters = distanceMeters,
        durationMillis = durationMillis,
        averagePaceSecPerKm = averagePaceSecPerKm,
        averageSpeedMps = averageSpeedMps,
        elevationGainMeters = elevationGainMeters,
        elevationLossMeters = elevationLossMeters
    )

    private fun PersonalRecord.toEntity() = org.trailedger.core.database.PersonalRecordEntity(
        id = id,
        activityId = activityId,
        sportType = sportType.storageKey,
        distanceMeters = distanceMeters,
        durationMillis = durationMillis,
        achievedAtMillis = achievedAtMillis
    )
}
