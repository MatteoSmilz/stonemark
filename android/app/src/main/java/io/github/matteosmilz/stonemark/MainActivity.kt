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
import io.github.matteosmilz.stonemark.map.TestAreas

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val area = TestAreas.byName(intent.getStringExtra("area"))
        if (BuildConfig.PERFORMANCE_TEST) {
            Log.d(MapBenchmark.TAG, "area=${area.name}")
        }
        setContent {
            StonemarkTheme {
                MapScreen(
                    area = area,
                    runBenchmark = BuildConfig.PERFORMANCE_TEST && intent.getBooleanExtra("benchmark", false),
                )
            }
        }
    }
}
