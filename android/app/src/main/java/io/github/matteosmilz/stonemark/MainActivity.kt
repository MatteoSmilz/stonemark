package io.github.matteosmilz.stonemark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import io.github.matteosmilz.stonemark.map.MapScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StonemarkTheme {
                MapScreen()
            }
        }
    }
}
