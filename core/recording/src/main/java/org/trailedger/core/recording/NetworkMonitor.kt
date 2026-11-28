package org.trailedger.core.recording

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.trailedger.core.model.NetworkStatus

/**
 * Connectivity is display-only. Recording never waits on this monitor.
 */
class NetworkMonitor(context: Context) {
    private val connectivityManager: ConnectivityManager? = context.getSystemService<ConnectivityManager>()
    private val _status = MutableStateFlow(NetworkStatus.UNKNOWN)
    val status: StateFlow<NetworkStatus> = _status

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            _status.value = NetworkStatus.ONLINE
        }

        override fun onLost(network: android.net.Network) {
            _status.value = NetworkStatus.OFFLINE
        }
    }

    fun start() {
        val manager = connectivityManager ?: return
        _status.value = if (manager.allNetworks.any { network ->
                manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        ) NetworkStatus.ONLINE else NetworkStatus.OFFLINE
        runCatching {
            manager.registerDefaultNetworkCallback(callback)
        }.onFailure {
            _status.value = NetworkStatus.UNKNOWN
        }
    }

    fun stop() {
        runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
    }
}
