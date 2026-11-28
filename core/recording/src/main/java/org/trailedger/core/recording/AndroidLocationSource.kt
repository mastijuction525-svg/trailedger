package org.trailedger.core.recording

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.core.content.getSystemService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.trailedger.core.model.GpsSample

/**
 * Uses the platform LocationManager only. No Google Play Services dependency.
 */
class AndroidLocationSource(private val context: Context) : LocationSource {
    private val manager: LocationManager? = context.getSystemService<LocationManager>()
    private val _status = MutableStateFlow(LocationStatus())
    private val _locations = MutableSharedFlow<GpsSample>(extraBufferCapacity = 64)
    private var active = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            _status.value = _status.value.copy(lastFixAtMillis = location.time)
            _locations.tryEmit(location.toSample())
        }

        @Deprecated("Deprecated by the platform", ReplaceWith("onProviderDisabled(provider)"))
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) {
            _status.value = _status.value.copy(providerEnabled = true)
        }

        override fun onProviderDisabled(provider: String) {
            _status.value = _status.value.copy(providerEnabled = false)
        }
    }

    override val locations: Flow<GpsSample> = _locations.asSharedFlow()
    override val status: StateFlow<LocationStatus> = _status

    @SuppressLint("MissingPermission")
    override fun start(intervalMillis: Long, minDistanceMeters: Float) {
        val locationManager = manager ?: return
        active = true
        _status.value = _status.value.copy(providerEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
        runCatching {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                intervalMillis.coerceAtLeast(250L),
                minDistanceMeters.coerceAtLeast(0f),
                listener
            )
        }
    }

    @SuppressLint("MissingPermission")
    override fun stop() {
        active = false
        manager?.let { runCatching { it.removeUpdates(listener) } }
    }

    fun refreshPermission(granted: Boolean) {
        _status.value = _status.value.copy(hasPermission = granted)
    }

    val isActive: Boolean get() = active

    private fun Location.toSample(): GpsSample = GpsSample(
        timestampMillis = time,
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = if (hasAltitude()) altitude else null,
        accuracyMeters = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
        speedMetersPerSecond = if (hasSpeed() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) speed else null,
        bearingDegrees = if (hasBearing()) bearing else null,
        provider = provider ?: LocationManager.GPS_PROVIDER
    )
}
