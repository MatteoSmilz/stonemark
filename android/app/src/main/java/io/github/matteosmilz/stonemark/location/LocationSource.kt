package io.github.matteosmilz.stonemark.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock

class LocationSource(context: Context, private val onLocation: (Location) -> Unit) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var lastGpsAt = 0L

    private val listener = LocationListener { location ->
        val now = SystemClock.elapsedRealtime()
        if (location.provider == LocationManager.GPS_PROVIDER) {
            lastGpsAt = now
            onLocation(location)
        } else if (now - lastGpsAt > GPS_FRESH_MS) {
            onLocation(location)
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val available = PROVIDERS.filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        available.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let(onLocation)
        for (provider in available) {
            manager.requestLocationUpdates(provider, INTERVAL_MS, 0f, listener, Looper.getMainLooper())
        }
    }

    fun stop() = manager.removeUpdates(listener)

    private companion object {
        val PROVIDERS = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        const val INTERVAL_MS = 1_000L
        const val GPS_FRESH_MS = 10_000L
    }
}
