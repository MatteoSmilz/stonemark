package io.github.matteosmilz.stonemark.tracking.service

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import io.github.matteosmilz.stonemark.tracking.GpsStatus
import io.github.matteosmilz.stonemark.tracking.Recording
import java.util.concurrent.Executor
import uniffi.stonemark_ffi.RecordedPoint

class LocationRecorder(
    context: Context,
    private val executor: Executor,
    private var visible: Boolean,
    private var light: Boolean,
    private val onPoints: (List<RecordedPoint>) -> Unit,
) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val buffer = ArrayList<RecordedPoint>()
    private var lastFlushMs = SystemClock.elapsedRealtime()

    private val listener = object : LocationListenerCompat {
        override fun onLocationChanged(location: Location) {
            publish(location)
            buffer.add(point(location))
            val every = if (visible && !light) FLUSH_VISIBLE_MS else FLUSH_HIDDEN_MS
            if (SystemClock.elapsedRealtime() - lastFlushMs >= every) flush()
        }

        override fun onLocationChanged(locations: List<Location>) {
            locations.lastOrNull()?.let(::publish)
            locations.mapTo(buffer, ::point)
            flush()
        }

        override fun onProviderEnabled(provider: String) {
            Recording.publishGps(Recording.gps.value.copy(enabled = true))
        }

        override fun onProviderDisabled(provider: String) {
            Recording.publishGps(Recording.gps.value.copy(enabled = false))
        }
    }

    fun start() {
        val enabled = LocationManagerCompat.isLocationEnabled(manager) &&
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        Recording.publishGps(GpsStatus(enabled = enabled))
        request()
    }

    fun setVisible(value: Boolean) {
        if (value == visible) return
        visible = value
        restart()
        if (value) flush()
    }

    fun setLight(value: Boolean) {
        if (value == light) return
        light = value
        restart()
    }

    fun stop() {
        LocationManagerCompat.removeUpdates(manager, listener)
        flush()
    }

    private fun restart() {
        LocationManagerCompat.removeUpdates(manager, listener)
        request()
    }

    private fun flush() {
        if (buffer.isNotEmpty()) {
            onPoints(buffer.toList())
            buffer.clear()
        }
        lastFlushMs = SystemClock.elapsedRealtime()
    }

    private fun publish(location: Location) {
        Recording.publishGps(
            GpsStatus(
                enabled = true,
                fixElapsedMs = location.elapsedRealtimeNanos / 1_000_000,
                accuracyM = if (location.hasAccuracy()) location.accuracy else null,
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private fun request() {
        val interval = if (light) LIGHT_INTERVAL_MS else INTERVAL_MS
        val request = LocationRequestCompat.Builder(interval)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(interval)
            .setMaxUpdateDelayMillis(if (visible && !light) 0 else BATCH_MS)
            .build()
        LocationManagerCompat.requestLocationUpdates(
            manager,
            LocationManager.GPS_PROVIDER,
            request,
            executor,
            listener,
        )
    }

    private companion object {
        const val INTERVAL_MS = 2_000L
        const val LIGHT_INTERVAL_MS = 10_000L

        const val BATCH_MS = 60_000L

        const val FLUSH_VISIBLE_MS = 10_000L
        const val FLUSH_HIDDEN_MS = 60_000L
    }
}

private fun point(location: Location) = RecordedPoint(
    timeMs = location.time,
    lat = location.latitude,
    lon = location.longitude,
    accuracyM = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
    gpsEleM = elevation(location),
    speedMps = if (location.hasSpeed()) location.speed.toDouble() else null,
)

private fun elevation(location: Location): Double? = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && location.hasMslAltitude() ->
        location.mslAltitudeMeters

    location.hasAltitude() -> location.altitude

    else -> null
}
