package io.github.matteosmilz.stonemark.map

import android.os.SystemClock
import android.util.Log
import java.util.Locale
import org.maplibre.android.maps.MapLibreMap

object FpsMonitor {
    const val TAG = "StonemarkFps"

    private const val INTERVAL_MS = 250L

    private var lastLog = 0L

    fun attach(map: MapLibreMap) {
        map.setOnFpsChangedListener { fps ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastLog >= INTERVAL_MS) {
                lastLog = now
                Log.d(TAG, String.format(Locale.ROOT, "fps %.1f", fps))
            }
        }
    }
}
