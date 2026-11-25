package io.github.matteosmilz.stonemark

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.map.MapBenchmark
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.map.MapScreen
import io.github.matteosmilz.stonemark.map.MapSource
import io.github.matteosmilz.stonemark.map.TestAreas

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
                MapScreen(
                    source = source,
                    runBenchmark = BuildConfig.PERFORMANCE_TEST && intent.getBooleanExtra("benchmark", false),
                )
            }
        }
    }

    private fun mapSource(): MapSource {
        val requestedArea = intent.getStringExtra("area")
        return when {
            requestedArea != null -> MapSource.Local(TestAreas.byName(requestedArea))
            BuildConfig.CATALOG_URL.isNotEmpty() ->
                MapSource.Online(BuildConfig.CATALOG_URL, intent.getStringExtra("download_zone"))
            else -> MapSource.Local(TestAreas.CURRENT)
        }
    }
}
