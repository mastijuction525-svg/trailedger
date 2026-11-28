package org.trailedger.core.model

/**
 * All user preferences. Persisted as a single row; safe defaults are defined here.
 */
data class UserSettings(
    val sportType: SportType = SportType.RUNNING,
    val useMetricUnits: Boolean = true,
    val bodyWeightKg: Double = 70.0,
    val gpsIntervalMillis: Long = 1_000L,
    val gpsMinDistanceMeters: Float = 3f,
    val autoPauseEnabled: Boolean = true,
    val autoPauseSpeedThresholdMps: Float = 0.5f,
    val autoPauseDelayMillis: Long = 5_000L,
    val autoCacheRadiusKm: Int = 50,
    val autoCacheEnabled: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val chargingOnlyDownloads: Boolean = false,
    val allowMobileDataDownloads: Boolean = false,
    val mapCacheQuotaMb: Int = 2_048,
    val mapCacheTtlDays: Int = 30,
    val activeMapProviderId: String = OpenFreeMapProviderId,
    val darkTheme: Boolean = true
) {
    companion object {
        const val OpenFreeMapProviderId = "openfreemap"
    }
}

/**
 * Observed connectivity state shown in the live UI. This never gates recording.
 */
enum class NetworkStatus {
    ONLINE,
    OFFLINE,
    UNKNOWN
}
