package org.trailedger.fitness

import android.app.Application
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.trailedger.core.recording.RecordingNotification

class TrailLedgerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // MapLibre must be initialized before any MapView is created. TrailLedger
        // uses a user-configured style URL, so no API key is required.
        MapLibre.getInstance(this, null, WellKnownTileServer.MapLibre)
        RecordingNotification.createChannel(this)
    }
}
