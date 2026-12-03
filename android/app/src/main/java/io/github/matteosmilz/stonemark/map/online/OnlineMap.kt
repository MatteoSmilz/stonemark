package io.github.matteosmilz.stonemark.map.online

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.matteosmilz.stonemark.map.LocalMap
import io.github.matteosmilz.stonemark.map.local.TestAreas
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import org.maplibre.android.camera.CameraPosition

@Composable
fun OnlineMap(
    session: MapSession,
    modifier: Modifier = Modifier,
    camera: CameraPosition? = null,
    onOpenOfflineMaps: () -> Unit = {},
) {
    val state by session.state.collectAsState()
    when (val current = state) {
        OnlineState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carico il catalogo…")
        }
        is OnlineState.Ready -> ReadyScreen(current, session, camera, modifier, onOpenOfflineMaps)
        is OnlineState.Failed -> Box(modifier.fillMaxSize()) {
            LocalMap(TestAreas.CURRENT, camera = camera)
            Column(Modifier.statusBarsPadding().padding(Spacing.m)) {
                Banner(
                    "Mappa online non disponibile (${current.reason}): area di prova locale",
                    MaterialTheme.colorScheme.errorContainer,
                )
            }
        }
    }
}
