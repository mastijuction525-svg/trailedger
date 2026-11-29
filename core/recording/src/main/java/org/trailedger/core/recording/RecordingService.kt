package org.trailedger.core.recording

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.trailedger.core.model.NetworkStatus
import org.trailedger.core.model.SportType

class RecordingService : Service() {
    private val coordinator: RecordingCoordinator get() = RecordingCoordinator.get(this)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    // Service field initializers run before attachBaseContext(); creating these
    // helpers there would pass a Context whose base context is still null.
    private lateinit var locationSource: AndroidLocationSource
    private lateinit var networkMonitor: NetworkMonitor

    override fun onCreate() {
        super.onCreate()
        locationSource = AndroidLocationSource(this)
        networkMonitor = NetworkMonitor(this)
        RecordingNotification.createChannel(this)
        startForegroundWithType(RecordingNotification.build(this, coordinator.state.value, notificationIntents()))
        networkMonitor.start()

        scope.launch {
            locationSource.locations.collect { sample ->
                coordinator.engine.handle(sample)
            }
        }
        scope.launch {
            combine(locationSource.status, networkMonitor.status) { gps, network ->
                coordinator.updateEnvironment(gps.providerEnabled, network, gps.lastFixAtMillis)
            }.collect { }
        }
        scope.launch {
            coordinator.state.collect { state ->
                if (state.recordingState != RecordingState.IDLE) {
                    RecordingNotification.publish(
                        this@RecordingService,
                        RecordingNotification.build(this@RecordingService, state, notificationIntents())
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> scope.launch {
                if (coordinator.state.value.recordingState != RecordingState.IDLE) return@launch
                val sport = SportType.fromStorageKey(intent.getStringExtra(EXTRA_SPORT))
                val settings = coordinator.repository.settings()
                locationSource.start(settings.gpsIntervalMillis, settings.gpsMinDistanceMeters)
                coordinator.engine.start(sport)
            }

            ACTION_PAUSE -> scope.launch { coordinator.engine.pause() }
            ACTION_RESUME -> scope.launch { coordinator.engine.resume() }
            ACTION_LAP -> scope.launch { coordinator.engine.recordLap() }
            ACTION_FINISH -> scope.launch {
                coordinator.engine.finish()
                locationSource.stop()
                stopForegroundCompat()
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (::locationSource.isInitialized) locationSource.stop()
        if (::networkMonitor.isInitialized) networkMonitor.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notificationIntents(): RecordingNotification.Intents {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        val content = if (launchIntent != null) {
            android.app.PendingIntent.getActivity(this, 10, launchIntent, flags)
        } else {
            RecordingNotification.pendingServiceIntent(this, ACTION_START, 10)
        }
        return RecordingNotification.Intents(
            contentIntent = content,
            pauseIntent = RecordingNotification.pendingServiceIntent(this, ACTION_PAUSE, 11),
            resumeIntent = RecordingNotification.pendingServiceIntent(this, ACTION_RESUME, 12),
            lapIntent = RecordingNotification.pendingServiceIntent(this, ACTION_LAP, 14),
            finishIntent = RecordingNotification.pendingServiceIntent(this, ACTION_FINISH, 13)
        )
    }

    private fun startForegroundWithType(notification: Notification) {
        ServiceCompat.startForeground(
            this,
            RecordingNotification.NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    companion object {
        const val ACTION_START = "org.trailedger.recording.START"
        const val ACTION_PAUSE = "org.trailedger.recording.PAUSE"
        const val ACTION_RESUME = "org.trailedger.recording.RESUME"
        const val ACTION_LAP = "org.trailedger.recording.LAP"
        const val ACTION_FINISH = "org.trailedger.recording.FINISH"
        const val EXTRA_SPORT = "org.trailedger.recording.SPORT"

        fun start(context: Context, sport: SportType = SportType.RUNNING) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_SPORT, sport.storageKey)
                }
            )
        }
    }
}
