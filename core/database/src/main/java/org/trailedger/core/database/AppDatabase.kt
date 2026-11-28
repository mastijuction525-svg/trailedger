package org.trailedger.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserSettingsEntity::class,
        ActivityEntity::class,
        GpsPointEntity::class,
        LapEntity::class,
        SplitEntity::class,
        MapProviderEntity::class,
        MapChunkEntity::class,
        DownloadJobEntity::class,
        RouteEntity::class,
        PersonalRecordEntity::class,
        AchievementEntity::class,
        BackupMetadataEntity::class,
        RecordingSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun gpsPointDao(): GpsPointDao
    abstract fun settingsDao(): SettingsDao
    abstract fun mapDao(): MapDao
    abstract fun miscDao(): MiscDao

    companion object {
        const val DATABASE_NAME = "trailedger.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }

        fun closeAndReset() {
            INSTANCE?.close()
            INSTANCE = null
        }
    }
}
