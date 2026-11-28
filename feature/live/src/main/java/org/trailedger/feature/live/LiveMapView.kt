package org.trailedger.feature.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.trailedger.core.model.GpsSample

private class MapHolder {
    var view: MapView? = null
    var map: MapLibreMap? = null
    var styleReady = false
    var currentStyleUrl: String? = null
    var polyline: Polyline? = null
    var marker: Marker? = null

    fun applyStyle(styleUrl: String, points: List<GpsSample>, current: GpsSample?) {
        if (currentStyleUrl == styleUrl && styleReady) return
        val map = map ?: run {
            currentStyleUrl = styleUrl
            return
        }
        currentStyleUrl = styleUrl
        styleReady = false
        map.setStyle(Style.Builder().fromUri(styleUrl)) {
            styleReady = true
            update(points, current)
        }
    }

    fun update(points: List<GpsSample>, current: GpsSample?) {
        val map = map
        if (map == null || !styleReady) return
        val positions = points.map { LatLng(it.latitude, it.longitude) }

        polyline?.let { runCatching { map.removeAnnotation(it) } }
        polyline = if (positions.size >= 2) {
            map.addPolyline(
                PolylineOptions()
                    .addAll(positions)
                    .color(0xFF4DD0E1.toInt())
                    .width(4f)
            )
        } else null

        marker?.let { runCatching { map.removeAnnotation(it) } }
        marker = current?.let { sample ->
            map.addMarker(
                MarkerOptions()
                    .position(LatLng(sample.latitude, sample.longitude))
                    .title("You")
            )
        }
    }
}

/**
 * MapLibre map with route line and user marker. Map rendering is independent of
 * GPS recording; failures here never stop the service.
 */
@Composable
fun LiveMapView(
    points: List<GpsSample>,
    current: GpsSample?,
    styleUrl: String,
    modifier: Modifier = Modifier
) {
    val holder = remember { MapHolder() }
    val lifecycleOwner = LocalLifecycleOwner.current

    AndroidView(
        modifier = modifier,
        factory = { context ->
            MapView(context).apply {
                holder.view = this
                onCreate(null)
                getMapAsync { map ->
                    holder.map = map
                    map.uiSettings.setAttributionEnabled(true)
                    holder.applyStyle(styleUrl, points, current)
                }
            }
        },
        update = {
            holder.applyStyle(styleUrl, points, current)
            holder.update(points, current)
        },
        onRelease = { view ->
            view.onPause()
            view.onStop()
            view.onDestroy()
            holder.view = null
            holder.map = null
            holder.styleReady = false
            holder.currentStyleUrl = null
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> holder.view?.onStart()
                Lifecycle.Event.ON_RESUME -> holder.view?.onResume()
                Lifecycle.Event.ON_PAUSE -> holder.view?.onPause()
                Lifecycle.Event.ON_STOP -> holder.view?.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
