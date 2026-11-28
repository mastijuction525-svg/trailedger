package org.trailedger.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE id = :id")
    fun observe(id: Long): Flow<ActivityEntity?>

    @Query("SELECT * FROM activities WHERE id = :id")
    suspend fun get(id: Long): ActivityEntity?

    @Query("SELECT * FROM activities WHERE isActive = 1 ORDER BY startTimeMillis DESC LIMIT 1")
    suspend fun active(): ActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(activity: ActivityEntity): Long

    @Update
    suspend fun update(activity: ActivityEntity)

    @Delete
    suspend fun delete(activity: ActivityEntity)

    @Query("DELETE FROM activities")
    suspend fun deleteAll()
}

@Dao
interface GpsPointDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(point: GpsPointEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(points: List<GpsPointEntity>)

    @Query("SELECT * FROM gps_points WHERE activityId = :activityId ORDER BY sequence ASC")
    suspend fun points(activityId: Long): List<GpsPointEntity>

    @Query("SELECT * FROM gps_points WHERE activityId = :activityId ORDER BY sequence ASC")
    fun observePoints(activityId: Long): Flow<List<GpsPointEntity>>

    @Query("SELECT COUNT(*) FROM gps_points WHERE activityId = :activityId")
    suspend fun count(activityId: Long): Int

    @Query("SELECT COALESCE(MAX(sequence), -1) FROM gps_points WHERE activityId = :activityId")
    suspend fun maxSequence(activityId: Long): Int

    @Query("DELETE FROM gps_points WHERE activityId = :activityId")
    suspend fun deleteForActivity(activityId: Long)

    @Query("DELETE FROM gps_points")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun observe(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun get(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)
}

@Dao
interface MapDao {
    @Query("SELECT * FROM map_providers WHERE enabled = 1 ORDER BY name ASC")
    fun observeProviders(): Flow<List<MapProviderEntity>>

    @Query("SELECT * FROM map_providers WHERE id = :id")
    suspend fun provider(id: String): MapProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(provider: MapProviderEntity)

    @Query("SELECT * FROM map_chunks WHERE providerId = :providerId ORDER BY priorityRing ASC, updatedAtMillis DESC")
    fun observeChunks(providerId: String): Flow<List<MapChunkEntity>>

    @Query("SELECT * FROM map_chunks WHERE id = :id")
    suspend fun chunk(id: Long): MapChunkEntity?

    @Query("SELECT * FROM map_chunks WHERE providerId = :providerId AND zoom = :zoom AND x = :x AND y = :y LIMIT 1")
    suspend fun chunkAt(providerId: String, zoom: Int, x: Int, y: Int): MapChunkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunk(chunk: MapChunkEntity): Long

    @Update
    suspend fun updateChunk(chunk: MapChunkEntity)

    @Query("DELETE FROM map_chunks WHERE providerId = :providerId")
    suspend fun clearChunks(providerId: String)

    @Query("DELETE FROM map_providers")
    suspend fun clearProviders()

    @Query("DELETE FROM map_chunks")
    suspend fun clearAllChunks()

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM map_chunks")
    suspend fun totalBytes(): Long

    @Query("SELECT offlineRegionId FROM map_chunks WHERE providerId = :providerId AND offlineRegionId IS NOT NULL")
    suspend fun regionIds(providerId: String): List<Long>

    @Query("SELECT * FROM download_jobs ORDER BY priority ASC, createdAtMillis ASC")
    suspend fun queuedJobs(): List<DownloadJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: DownloadJobEntity): Long

    @Query("DELETE FROM download_jobs WHERE chunkId = :chunkId")
    suspend fun deleteJobsForChunk(chunkId: Long)

    @Query("DELETE FROM download_jobs")
    suspend fun clearJobs()
}

@Dao
interface MiscDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSplit(split: SplitEntity)

    @Query("SELECT * FROM activity_splits WHERE activityId = :activityId ORDER BY splitIndex ASC")
    suspend fun splits(activityId: Long): List<SplitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLap(lap: LapEntity)

    @Query("SELECT * FROM activity_laps WHERE activityId = :activityId ORDER BY lapNumber ASC")
    suspend fun laps(activityId: Long): List<LapEntity>

    @Query("SELECT * FROM personal_records ORDER BY durationMillis ASC")
    fun observeRecords(): Flow<List<PersonalRecordEntity>>

    @Query("SELECT * FROM personal_records WHERE sportType = :sportType AND distanceMeters = :distance LIMIT 1")
    suspend fun record(sportType: String, distance: Double): PersonalRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: PersonalRecordEntity)

    @Query("SELECT * FROM recording_session WHERE id = 1")
    fun observeSession(): Flow<RecordingSessionEntity?>

    @Query("SELECT * FROM recording_session WHERE id = 1")
    suspend fun session(): RecordingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: RecordingSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackup(meta: BackupMetadataEntity)

    @Query("SELECT * FROM backup_metadata ORDER BY createdAtMillis DESC")
    fun observeBackups(): Flow<List<BackupMetadataEntity>>

    @Query("DELETE FROM activity_splits WHERE activityId = :activityId")
    suspend fun deleteSplits(activityId: Long)

    @Query("DELETE FROM gps_points WHERE activityId = :activityId")
    suspend fun deletePoints(activityId: Long)

    @Query("DELETE FROM activity_laps WHERE activityId = :activityId")
    suspend fun deleteLaps(activityId: Long)

    @Query("DELETE FROM personal_records WHERE activityId = :activityId")
    suspend fun deleteRecords(activityId: Long)

    @Query("DELETE FROM achievements WHERE activityId = :activityId")
    suspend fun deleteAchievements(activityId: Long)

    @Query("DELETE FROM activity_splits")
    suspend fun clearSplits()

    @Query("DELETE FROM activity_laps")
    suspend fun clearLaps()

    @Query("DELETE FROM personal_records")
    suspend fun clearRecords()

    @Query("DELETE FROM achievements")
    suspend fun clearAchievements()

    @Query("DELETE FROM routes")
    suspend fun clearRoutes()

    @Query("DELETE FROM backup_metadata")
    suspend fun clearBackups()

    @Query("DELETE FROM recording_session")
    suspend fun clearSessions()
}
