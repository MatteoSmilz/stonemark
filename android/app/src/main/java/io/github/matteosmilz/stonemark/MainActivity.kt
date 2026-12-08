package io.github.matteosmilz.stonemark

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.matteosmilz.stonemark.map.local.MapBenchmark
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.map.local.TestAreas
import io.github.matteosmilz.stonemark.util.DevServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val source = mapSource()
        if (BuildConfig.PERFORMANCE_TEST && source is MapSource.Local) {
            Log.d(MapBenchmark.TAG, "area=${source.area.name}")
        }
        setContent {
            StonemarkTheme {
                StonemarkApp(
                    source = source,
                    camera = requestedCamera(),
                    runBenchmark = BuildConfig.PERFORMANCE_TEST && intent.getBooleanExtra("benchmark", false),
                )
            }
        }
    }

    private fun mapSource(): MapSource {
        val requestedArea = intent.getStringExtra("area")
        return when {
            requestedArea != null -> MapSource.Local(TestAreas.byName(requestedArea))
            BuildConfig.CATALOG_URL.isNotEmpty() -> MapSource.Online(
                DevServer.url(BuildConfig.CATALOG_URL),
                downloadZone = intent.getStringExtra("download_zone"),
                updateZones = intent.getBooleanExtra("update_zones", false),
                checkUpdates = intent.getBooleanExtra("check_updates", false),
            )
            else -> MapSource.Local(TestAreas.CURRENT)
        }
    }

    private fun requestedCamera(): CameraPosition? {
        val lat = intent.getFloatExtra("lat", Float.NaN)
        val lon = intent.getFloatExtra("lon", Float.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val zoom = intent.getFloatExtra("zoom", Float.NaN).takeUnless { it.isNaN() } ?: DEFAULT_ZOOM
        return CameraPosition.Builder().target(LatLng(lat.toDouble(), lon.toDouble())).zoom(zoom.toDouble()).build()
    }
}

private const val DEFAULT_ZOOM = 13f
