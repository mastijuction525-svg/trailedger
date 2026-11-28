package org.trailedger.core.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.trailedger.core.model.SportType
import kotlin.math.floor

object RecordingNotification {
    const val CHANNEL_ID = "trailedger_recording"
    const val NOTIFICATION_ID = 1001

    data class Intents(
        val contentIntent: PendingIntent,
        val pauseIntent: PendingIntent,
        val resumeIntent: PendingIntent,
        val lapIntent: PendingIntent,
        val finishIntent: PendingIntent
    )

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Activity recording",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live recording status and controls"
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(
        context: Context,
        state: RecordingUiState,
        intents: Intents
    ): Notification {
        val title = when (state.recordingState) {
            RecordingState.RECORDING -> "${label(state.sportType)} in progress"
            RecordingState.PAUSED -> "Activity paused"
            RecordingState.INTERRUPTED -> "Activity interrupted"
            RecordingState.IDLE -> "TrailLedger"
        }
        val network = when (state.networkStatus) {
            org.trailedger.core.model.NetworkStatus.ONLINE -> "ONLINE"
            org.trailedger.core.model.NetworkStatus.OFFLINE -> "OFFLINE"
            org.trailedger.core.model.NetworkStatus.UNKNOWN -> "MAP STATUS UNKNOWN"
        }
        val text = buildString {
            append(formatDistance(state.stats.distanceMeters))
            append("  •  ")
            append(formatPace(state.stats.averagePaceSecPerKm))
            append("  •  ")
            append(network)
            if (!state.gpsEnabled) append("  •  GPS OFF")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_recording)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(intents.contentIntent)
            .addAction(
                if (state.recordingState == RecordingState.PAUSED) R.drawable.ic_stat_resume
                else R.drawable.ic_stat_pause,
                if (state.recordingState == RecordingState.PAUSED) "Resume" else "Pause",
                if (state.recordingState == RecordingState.PAUSED) intents.resumeIntent else intents.pauseIntent
            )
        if (state.recordingState == RecordingState.RECORDING) {
            builder.addAction(R.drawable.ic_stat_lap, "Lap", intents.lapIntent)
        }
        return builder
            .addAction(R.drawable.ic_stat_stop, "Finish", intents.finishIntent)
            .build()
    }

    fun publish(context: Context, notification: Notification) {
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    fun pendingServiceIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, RecordingService::class.java).apply { this.action = action }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getService(context, requestCode, intent, flags)
    }

    private fun label(sport: SportType): String = sport.label

    fun formatDistance(meters: Double): String =
        if (meters >= 1_000.0) String.format(java.util.Locale.US, "%.2f km", meters / 1_000.0)
        else String.format(java.util.Locale.US, "%.0f m", meters)

    fun formatPace(secondsPerKm: Double): String {
        if (secondsPerKm <= 0.0 || secondsPerKm.isInfinite()) return "--:-- /km"
        val total = floor(secondsPerKm).toLong()
        return String.format(java.util.Locale.US, "%d:%02d /km", total / 60L, total % 60L)
    }
}
