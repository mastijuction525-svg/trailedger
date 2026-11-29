package org.trailedger.feature.settings

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.export.BackupManager
import org.trailedger.core.export.DataDeletion
import org.trailedger.core.maps.MapCacheRepository
import org.trailedger.core.model.UserSettings
import org.trailedger.core.recording.RecordingCoordinator
import org.trailedger.core.recording.RecordingState
import java.io.File

data class StorageInfo(
    val databaseBytes: Long = 0L,
    val mapBytes: Long = 0L,
    val backups: Int = 0
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.get(application)
    private val backupManager = BackupManager(application, database)
    private val deletion = DataDeletion(application, database)
    private val mapRepository = MapCacheRepository(database)
    private val recording = RecordingCoordinator.get(application)

    private val settingsFlow = database.settingsDao().observe().map { entity ->
        entity?.toDomain() ?: UserSettings()
    }

    val settings = settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        UserSettings()
    )

    private val _storage = MutableStateFlow(StorageInfo())
    val storage = _storage.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch { refreshStorage() }
    }

    fun setUnits(metric: Boolean) = updateSettings { copy(useMetricUnits = metric) }

    fun setBodyWeight(kg: Double) = updateSettings { copy(bodyWeightKg = kg.coerceIn(20.0, 250.0)) }

    fun setGpsInterval(millis: Long) = updateSettings { copy(gpsIntervalMillis = millis.coerceIn(250L, 10_000L)) }

    fun setGpsMinDistance(meters: Float) = updateSettings { copy(gpsMinDistanceMeters = meters.coerceIn(0f, 30f)) }

    fun setAutoPause(enabled: Boolean) = updateSettings { copy(autoPauseEnabled = enabled) }

    fun setAutoPauseThreshold(mps: Float) = updateSettings {
        copy(autoPauseSpeedThresholdMps = mps.coerceIn(0.1f, 5f))
    }

    fun setAutoPauseDelay(millis: Long) = updateSettings { copy(autoPauseDelayMillis = millis.coerceIn(1_000L, 60_000L)) }

    fun setDarkTheme(enabled: Boolean) = updateSettings { copy(darkTheme = enabled) }

    private fun updateSettings(transform: UserSettings.() -> UserSettings) = viewModelScope.launch {
        val updated = settings.value.transform()
        database.settingsDao().upsert(updated.toEntity(System.currentTimeMillis()))
    }

    fun refreshStorage() = viewModelScope.launch {
        val mapBytes = runCatching { mapRepository.totalBytes() }.getOrDefault(0L)
        val backups = runCatching { database.miscDao().observeBackups().first().size }.getOrDefault(0)
        val dbBytes = runCatching {
            val path = database.openHelper.writableDatabase.path ?: return@runCatching 0L
            listOf(File(path), File("$path-wal"), File("$path-shm")).sumOf { file ->
                if (file.exists()) file.length() else 0L
            }
        }.getOrDefault(0L)
        _storage.value = StorageInfo(dbBytes, mapBytes, backups)
    }

    fun createBackup(destination: Uri, includeMaps: Boolean) = viewModelScope.launch {
        _message.value = null
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val dir = File(app.cacheDir, "backup-staging").apply { mkdirs() }
                val file = File(dir, "trailedger-backup-${System.currentTimeMillis()}.zip")
                val metadata = backupManager.create(file, includeMaps)
                val output = app.contentResolver.openOutputStream(destination)
                    ?: error("Unable to write to the selected location")
                output.use { stream -> file.inputStream().use { it.copyTo(stream) } }
                database.miscDao().upsertBackup(metadata)
                file.delete()
            }
        }
        result.fold(
            onSuccess = {
                refreshStorage()
                _message.value = "Backup saved. Keep it somewhere private."
            },
            onFailure = { _message.value = it.message ?: "Backup failed" }
        )
    }

    fun restoreBackup(source: Uri) = viewModelScope.launch {
        _message.value = null
        if (recording.state.value.recordingState != RecordingState.IDLE) {
            _message.value = "Finish or discard the current recording before restoring"
            return@launch
        }
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val file = File(
                    getApplication<Application>().cacheDir,
                    "restore-${System.currentTimeMillis()}.zip"
                )
                getApplication<Application>().contentResolver.openInputStream(source)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to read selected backup")
                backupManager.restore(file).getOrThrow()
                file.delete()
            }
        }
        result.fold(
            onSuccess = {
                _message.value = "Restore complete. Restarting…"
                restartApp()
            },
            onFailure = { _message.value = it.message ?: "Restore failed" }
        )
    }

    private fun restartApp() {
        val app = getApplication<Application>()
        val launchIntent = app.packageManager.getLaunchIntentForPackage(app.packageName)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            app,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = app.getSystemService(AlarmManager::class.java)
        runCatching {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + 300L,
                pendingIntent
            )
        }
        Toast.makeText(app, "Restore complete. Restarting TrailLedger…", Toast.LENGTH_SHORT).show()
        Handler(Looper.getMainLooper()).postDelayed({
            android.os.Process.killProcess(android.os.Process.myPid())
        }, 800L)
    }

    fun deleteEverything() = viewModelScope.launch {
        val state = recording.state.value.recordingState
        if (state != RecordingState.IDLE) {
            _message.value = "Finish or discard the current recording before deleting all data"
            return@launch
        }
        val result = runCatching {
            withContext(Dispatchers.IO) { deletion.deleteEverything() }
        }
        result.fold(
            onSuccess = {
                refreshStorage()
                _message.value = "All local activities, map data and settings were deleted"
            },
            onFailure = { _message.value = it.message ?: "Deletion failed" }
        )
    }

    companion object {
        fun formatBytes(bytes: Long): String = when {
            bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
