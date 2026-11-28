package org.trailedger.fitness

import android.app.Application
import org.trailedger.core.recording.RecordingNotification

class TrailLedgerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        RecordingNotification.createChannel(this)
    }
}
