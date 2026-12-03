package io.github.matteosmilz.stonemark.map.local

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.Locale
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

object MapBenchmark {
    const val TAG = "StonemarkBenchmark"

    private const val STEP_MS = 1_000L
    private const val STEP_PIXELS = 700f
    private const val JANK_MS = 50L

    private val MOVES = List(3) { -STEP_PIXELS to 0f } + List(3) { 0f to -STEP_PIXELS } +
        List(3) { STEP_PIXELS to 0f } + List(3) { 0f to STEP_PIXELS }

    fun run(mapView: MapView, map: MapLibreMap) {
        val frames = mutableListOf<Long>()
        val listener = MapView.OnDidFinishRenderingFrameListener { _, _, _ ->
            frames += SystemClock.elapsedRealtime()
        }
        val handler = Handler(Looper.getMainLooper())
        mapView.addOnDidFinishRenderingFrameListener(listener)

        MOVES.forEachIndexed { index, (dx, dy) ->
            handler.postDelayed({ map.scrollBy(dx, dy, STEP_MS) }, index * STEP_MS)
        }
        handler.postDelayed({
            mapView.removeOnDidFinishRenderingFrameListener(listener)
            report(frames)
        }, MOVES.size * STEP_MS)
    }

    private fun report(frames: List<Long>) {
        if (frames.size < 2) {
            Log.d(TAG, "result frames=${frames.size}")
            return
        }
        val gaps = frames.zipWithNext { a, b -> b - a }
        val seconds = (frames.last() - frames.first()) / 1000.0
        val fps = (frames.size - 1) / seconds
        Log.d(
            TAG,
            String.format(
                Locale.ROOT,
                "result fps=%.0f worst_ms=%d janky=%d",
                fps,
                gaps.max(),
                gaps.count { it > JANK_MS },
            ),
        )
    }
}
