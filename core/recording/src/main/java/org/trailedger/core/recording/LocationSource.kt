package org.trailedger.core.recording

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.trailedger.core.model.GpsSample

data class LocationStatus(
    val providerEnabled: Boolean = false,
    val lastFixAtMillis: Long? = null,
    val hasPermission: Boolean = false
)

/**
 * Abstraction that lets tests feed synthetic samples instead of touching hardware.
 */
interface LocationSource {
    val locations: Flow<GpsSample>
    val status: StateFlow<LocationStatus>
    fun start(intervalMillis: Long, minDistanceMeters: Float)
    fun stop()
}

class FakeLocationSource : LocationSource {
    private val samples = kotlinx.coroutines.flow.MutableSharedFlow<GpsSample>(extraBufferCapacity = 64)
    private val _status = MutableStateFlow(LocationStatus(providerEnabled = true, hasPermission = true))

    override val locations: Flow<GpsSample> = samples
    override val status: StateFlow<LocationStatus> = _status

    fun emit(sample: GpsSample) {
        samples.tryEmit(sample)
    }

    override fun start(intervalMillis: Long, minDistanceMeters: Float) = Unit
    override fun stop() = Unit
}
