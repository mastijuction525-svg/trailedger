package org.trailedger.core.export

import android.content.Context
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.UserSettingsEntity
import org.trailedger.core.database.toEntity
import org.trailedger.core.maps.MapCacheRepository
import org.trailedger.core.model.UserSettings
import java.io.File

/** Irreversible local deletion of all user activity, map cache and settings. */
class DataDeletion(
    private val context: Context,
    private val database: AppDatabase
) {
    suspend fun deleteEverything() {
        database.activityDao().deleteAll()
        database.gpsPointDao().deleteAll()
        database.miscDao().clearSplits()
        database.miscDao().clearLaps()
        database.miscDao().clearRecords()
        database.miscDao().clearAchievements()
        database.miscDao().clearRoutes()
        database.miscDao().clearBackups()
        database.miscDao().clearSessions()
        database.mapDao().clearAllChunks()
        database.mapDao().clearJobs()
        database.mapDao().clearProviders()
        MapCacheRepository(database).seedDefaults()
        database.settingsDao().upsert(UserSettings().toEntity(System.currentTimeMillis()))
        File(context.filesDir, "maps").deleteRecursively()
        File(context.cacheDir, "tiles").deleteRecursively()
    }

    suspend fun deleteActivity(activityId: Long) {
        val activity = database.activityDao().get(activityId) ?: return
        database.gpsPointDao().deleteForActivity(activityId)
        database.miscDao().deleteSplits(activityId)
        database.miscDao().deleteLaps(activityId)
        database.miscDao().deleteRecords(activityId)
        database.miscDao().deleteAchievements(activityId)
        database.activityDao().delete(activity)
    }
}
