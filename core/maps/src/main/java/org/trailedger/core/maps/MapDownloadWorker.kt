package org.trailedger.core.maps

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.model.UserSettings

/** Background map prefetch. GPS recording never depends on this worker. */
class MapDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val database = AppDatabase.get(applicationContext)
        val settings = database.settingsDao().get()?.toDomain() ?: UserSettings()
        val repository = MapCacheRepository(database).also { it.seedDefaults() }
        val coordinator = MapCacheCoordinator.get(applicationContext)

        val latitude = inputData.getDouble(KEY_LATITUDE, Double.NaN)
        val longitude = inputData.getDouble(KEY_LONGITUDE, Double.NaN)
        val heading = inputData.getDouble(KEY_HEADING, Double.NaN)
            .takeUnless { it.isNaN() }
            ?.toFloat()
        if (latitude.isNaN() || longitude.isNaN()) return Result.success()

        val connectivity = applicationContext.getSystemService<ConnectivityManager>()
        val capabilities = connectivity?.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val battery = applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val constraints = DownloadConstraints(
            isOnline = isOnline,
            isWifi = isWifi,
            isCharging = plugged != 0,
            settings = settings
        )

        val result = coordinator.refreshNearby(
            latitude = latitude,
            longitude = longitude,
            headingDegrees = heading,
            settings = settings,
            constraints = constraints,
            automatic = true
        )
        return result.fold(
            onSuccess = {
                database.settingsDao().upsert(settings.toEntity(System.currentTimeMillis()))
                Result.success()
            },
            onFailure = { error ->
                if (runAttemptCount < 3 && error.message != "Offline") Result.retry() else Result.success()
            }
        )
    }

    companion object {
        const val KEY_LATITUDE = "latitude"
        const val KEY_LONGITUDE = "longitude"
        const val KEY_HEADING = "heading"
        const val WORK_NAME = "nearby_map_cache"

        fun enqueue(context: Context, latitude: Double, longitude: Double, heading: Float?) {
            val data = Data.Builder()
                .putDouble(KEY_LATITUDE, latitude)
                .putDouble(KEY_LONGITUDE, longitude)
                .apply { heading?.let { putDouble(KEY_HEADING, it.toDouble()) } }
                .build()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<MapDownloadWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
