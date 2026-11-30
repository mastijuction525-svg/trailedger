package org.trailedger.feature.mapdata

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.annotation.RequiresPermission
import androidx.core.content.getSystemService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.toDomain
import org.trailedger.core.database.toEntity
import org.trailedger.core.maps.DefaultProviders
import org.trailedger.core.maps.DownloadConstraints
import org.trailedger.core.maps.MapCacheCoordinator
import org.trailedger.core.maps.MapCacheRepository
import org.trailedger.core.model.MapChunk
import org.trailedger.core.model.UserSettings

@OptIn(ExperimentalCoroutinesApi::class)
class MapDataViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.get(application)
    private val repository = MapCacheRepository(database)
    private val coordinator = MapCacheCoordinator.get(application)

    private val settingsFlow = database.settingsDao().observe().map { entity ->
        entity?.toDomain() ?: UserSettings()
    }

    val settings = settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        UserSettings()
    )

    val providers = repository.providers().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList()
    )

    val activeProvider = settings.flatMapLatest { current ->
        providers.map { list -> list.firstOrNull { it.id == current.activeMapProviderId } }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        null
    )

    val chunks = settings.flatMapLatest { current ->
        repository.chunks(current.activeMapProviderId)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList<MapChunk>()
    )

    private val _location = MutableStateFlow<Pair<Double, Double>?>(null)
    val location = _location.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repository.seedDefaults() }
                .onFailure { _message.value = it.message ?: "Unable to load map providers" }
        }
    }

    fun blockedReason(): String = constraints(settings.value).blockedReason

    @RequiresPermission(anyOf = [android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION])
    fun useCurrentLocation() {
        val manager = getApplication<Application>().getSystemService<LocationManager>() ?: run {
            _message.value = "Location service unavailable"
            return
        }
        val fix = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstNotNullOfOrNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
        if (fix == null) {
            _message.value = "No location fix yet. Acquire a GPS fix and try again."
            return
        }
        _location.value = fix.latitude to fix.longitude
        _message.value = "Using last known location: %.4f, %.4f".format(fix.latitude, fix.longitude)
    }

    fun setLocation(latitude: Double, longitude: Double) {
        _location.value = latitude to longitude
    }

    fun setActiveProvider(id: String) = updateSettings { copy(activeMapProviderId = id) }

    fun setRadius(km: Int) = updateSettings { copy(autoCacheRadiusKm = km.coerceIn(1, 50)) }

    fun setQuota(mb: Int) = updateSettings { copy(mapCacheQuotaMb = mb.coerceIn(256, 20_480)) }

    fun setTtl(days: Int) = updateSettings { copy(mapCacheTtlDays = days.coerceIn(1, 365)) }

    fun setWifiOnly(enabled: Boolean) = updateSettings {
        copy(wifiOnlyDownloads = enabled, allowMobileDataDownloads = if (enabled) false else allowMobileDataDownloads)
    }

    fun setChargingOnly(enabled: Boolean) = updateSettings { copy(chargingOnlyDownloads = enabled) }

    fun setMobileData(enabled: Boolean) = updateSettings {
        copy(allowMobileDataDownloads = enabled, wifiOnlyDownloads = if (enabled) false else wifiOnlyDownloads)
    }

    fun setAutomaticCache(enabled: Boolean) = updateSettings { copy(autoCacheEnabled = enabled) }

    fun addSatelliteSource(
        name: String,
        tileUrl: String,
        attribution: String,
        licenseUrl: String
    ) = viewModelScope.launch {
        val template = tileUrl.trim()
        if (!template.contains("{z}") || !template.contains("{x}") || !template.contains("{y}")) {
            _message.value = "Satellite tile URL must contain {z}, {x} and {y}"
            return@launch
        }
        if (!template.startsWith("https://", ignoreCase = true)) {
            _message.value = "Tile URL must use HTTPS; plain HTTP is blocked"
            return@launch
        }
        if (attribution.isBlank() || licenseUrl.isBlank()) {
            _message.value = "Attribution and license URL are required"
            return@launch
        }
        if (!licenseUrl.trim().startsWith("https://", ignoreCase = true)) {
            _message.value = "License URL must use HTTPS"
            return@launch
        }
        val provider = DefaultProviders.satelliteTemplateProvider(
            name = name.ifBlank { "Custom satellite" },
            tileUrl = template,
            attribution = attribution.trim(),
            licenseUrl = licenseUrl.trim()
        ).copy(enabled = true)
        runCatching {
            repository.addProvider(provider)
            database.settingsDao().upsert(
                settings.value.copy(activeMapProviderId = provider.id).toEntity(System.currentTimeMillis())
            )
        }.fold(
            onSuccess = { _message.value = "Satellite source added. Confirm its license before use." },
            onFailure = { _message.value = it.message ?: "Unable to add satellite source" }
        )
    }

    private fun updateSettings(transform: UserSettings.() -> UserSettings) = viewModelScope.launch {
        val updated = settings.value.transform()
        database.settingsDao().upsert(updated.toEntity(System.currentTimeMillis()))
    }

    fun downloadHere(radiusKm: Int) = viewModelScope.launch {
        val point = _location.value
        if (point == null) {
            _message.value = "Acquire a location fix first"
            return@launch
        }
        val current = settings.value
        val provider = activeProvider.value
        if (provider == null || !provider.allowsOfflineDownload) {
            _message.value = "Selected provider does not permit offline downloads"
            return@launch
        }
        val limits = constraints(current)
        if (!limits.allowed) {
            _message.value = limits.blockedReason
            return@launch
        }
        _busy.value = true
        _message.value = "Planning offline region…"
        val result = coordinator.downloadArea(
            latitude = point.first,
            longitude = point.second,
            radiusKm = radiusKm.coerceIn(1, 50),
            settings = current,
            constraints = limits
        )
        result.fold(
            onSuccess = { count -> _message.value = "Downloaded $count map chunks" },
            onFailure = { error -> _message.value = error.message ?: "Map download failed" }
        )
        _busy.value = false
    }

    fun pauseAll() = viewModelScope.launch {
        runCatching { coordinator.pauseAll(settings.value.activeMapProviderId) }
            .onFailure { _message.value = it.message ?: "Unable to pause downloads" }
    }

    fun resumeAll() = viewModelScope.launch {
        runCatching { coordinator.resumeAll(settings.value.activeMapProviderId) }
            .onFailure { _message.value = it.message ?: "Unable to resume downloads" }
    }

    fun revalidate() = viewModelScope.launch {
        runCatching { coordinator.revalidate(settings.value.activeMapProviderId) }
            .onSuccess { _message.value = "Revalidation queued" }
            .onFailure { _message.value = it.message ?: "Unable to revalidate" }
    }

    fun deleteCache() = viewModelScope.launch {
        _busy.value = true
        val providerId = settings.value.activeMapProviderId
        runCatching { coordinator.deleteProviderCache(providerId) }
            .onSuccess { _message.value = "Offline cache deleted" }
            .onFailure { _message.value = it.message ?: "Unable to delete cache" }
        _busy.value = false
    }

    private fun constraints(current: UserSettings): DownloadConstraints {
        val app = getApplication<Application>()
        val connectivity = app.getSystemService<ConnectivityManager>()
        val capabilities = connectivity?.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
        val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return DownloadConstraints(
            isOnline = isOnline,
            isWifi = isWifi,
            isCharging = plugged != 0,
            settings = current
        )
    }

    companion object {
        fun openLicense(context: Context, url: String) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            }
        }
    }
}
