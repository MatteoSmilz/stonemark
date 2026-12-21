package io.github.matteosmilz.stonemark.map.online

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.maplibre.android.camera.CameraPosition

@Composable
fun OnlineMap(
    session: MapSession,
    modifier: Modifier = Modifier,
    camera: CameraPosition? = null,
    onOpenOfflineMaps: () -> Unit = {},
    onActivityFinished: (Long) -> Unit = {},
) {
    val state by session.state.collectAsState()
    when (val current = state) {
        OnlineState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carico il catalogo…")
        }

        is OnlineState.Ready -> ReadyScreen(current, session, camera, modifier, onOpenOfflineMaps, onActivityFinished)

        is OnlineState.Failed -> FirstLaunchScreen(session, current, modifier)
    }
}
