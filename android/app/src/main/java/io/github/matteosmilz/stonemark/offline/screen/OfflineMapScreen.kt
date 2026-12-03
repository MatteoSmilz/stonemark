package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.MapSession
import io.github.matteosmilz.stonemark.map.OnlineState
import io.github.matteosmilz.stonemark.offline.OfflineZones
import io.github.matteosmilz.stonemark.offline.Storage
import io.github.matteosmilz.stonemark.offline.ZoneItem
import io.github.matteosmilz.stonemark.ui.components.TopBar
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun OfflineMapsScreen(session: MapSession?, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopBar("Mappe offline", onBack = onBack)
        val state = session?.state?.collectAsState()?.value
        if (state is OnlineState.Ready) {
            Content(state)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Catalogo non disponibile", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class OfflineData(val zones: List<ZoneItem>, val storage: Storage)

@Composable
private fun Content(state: OnlineState.Ready) {
    val context = LocalContext.current
    val data by produceState<OfflineData?>(null, state) {
        value = withContext(Dispatchers.IO) {
            OfflineData(OfflineZones.load(context, state), OfflineZones.storage(context))
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.m),
    ) {
        val zones = data?.zones.orEmpty()
        ZonesMap(
            style = state.style,
            zones = zones,
            modifier = Modifier.fillMaxWidth().height(MAP_HEIGHT).clip(MaterialTheme.shapes.large),
        )
        data?.let { StorageRow(it.zones.size, it.storage, Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.m)) }
        SectionTitle("Scaricate", Modifier.padding(start = Spacing.xs, top = Spacing.s, bottom = Spacing.s))
        if (data != null && zones.isEmpty()) {
            EmptyZones(Modifier.padding(horizontal = Spacing.xs))
        } else {
            ZoneList(zones, Modifier.padding(bottom = Spacing.l))
        }
    }
}

private val MAP_HEIGHT = 300.dp
