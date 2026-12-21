package io.github.matteosmilz.stonemark

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.map.local.MapBenchmark
import io.github.matteosmilz.stonemark.map.local.TestAreas
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.util.DevServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val source = mapSource()
        if (BuildConfig.PERFORMANCE_TEST && source is MapSource.Local) {
            Log.d(MapBenchmark.TAG, "area=${source.area.name}")
        }
        if (BuildConfig.TEST_AREAS) intent.getStringExtra("record")?.let(::recordCommand)
        if (savedInstanceState == null) askAboutDriving(intent)
        setContent {
            StonemarkTheme(darkTheme = false) {
                StonemarkApp(
                    source = source,
                    camera = requestedCamera(),
                    runBenchmark = BuildConfig.PERFORMANCE_TEST && intent.getBooleanExtra("benchmark", false),
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (BuildConfig.TEST_AREAS) intent.getStringExtra("record")?.let(::recordCommand)
        askAboutDriving(intent)
    }

    private fun mapSource(): MapSource {
        val requestedArea = intent.getStringExtra("area")
        if (BuildConfig.TEST_AREAS && requestedArea != null) {
            return MapSource.Local(TestAreas.byName(requestedArea))
        }
        return MapSource.Online(
            DevServer.url(BuildConfig.CATALOG_URL),
            downloadZone = intent.getStringExtra("download_zone"),
            updateZones = intent.getBooleanExtra("update_zones", false),
            checkUpdates = intent.getBooleanExtra("check_updates", false),
        )
    }

    private fun requestedCamera(): CameraPosition? {
        val lat = intent.getFloatExtra("lat", Float.NaN)
        val lon = intent.getFloatExtra("lon", Float.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val zoom = intent.getFloatExtra("zoom", Float.NaN).takeUnless { it.isNaN() } ?: DEFAULT_ZOOM
        return CameraPosition.Builder().target(LatLng(lat.toDouble(), lon.toDouble())).zoom(zoom.toDouble()).build()
    }

    private fun recordCommand(command: String) {
        when (command) {
            "start" -> Recording.start(this)
            "pause" -> Recording.pause(this)
            "resume" -> Recording.resume(this)
            "finish" -> Recording.finish(this)
            else -> Log.w("StonemarkTracking", "Comando sconosciuto: $command")
        }
    }

    private fun askAboutDriving(intent: Intent) {
        val since = intent.getLongExtra(Recording.EXTRA_DRIVING_SINCE, -1)
        if (since < 0) return
        intent.removeExtra(Recording.EXTRA_DRIVING_SINCE)
        Recording.requestFinish(since)
    }
}

private const val DEFAULT_ZOOM = 13f
