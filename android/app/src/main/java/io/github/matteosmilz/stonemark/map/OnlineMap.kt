package io.github.matteosmilz.stonemark.map

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlin.coroutines.cancellation.CancellationException
import org.maplibre.android.camera.CameraPosition

@Composable
fun OnlineMap(
    source: MapSource.Online,
    modifier: Modifier = Modifier,
    camera: CameraPosition? = null,
    onOpenOfflineMaps: () -> Unit = {},
) {
    val context = LocalContext.current
    val state by produceState<OnlineState>(OnlineState.Loading, source) {
        value = try {
            loadOnlineState(context, source)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(ONLINE_TAG, "Catalogo non disponibile da ${source.catalogUrl}", error)
            OnlineState.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    when (val current = state) {
        OnlineState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carico il catalogo…")
        }
        is OnlineState.Ready -> ReadyScreen(current, source, camera, modifier, onOpenOfflineMaps)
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
