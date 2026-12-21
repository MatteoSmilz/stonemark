package io.github.matteosmilz.stonemark.tracking.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.ui.ElevationProfile
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.TouchTarget
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.ActivityInfo
import uniffi.stonemark_ffi.ActivitySummary

@Composable
fun TrimScreen(id: Long, session: MapSession?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by produceState<Pair<ActivityInfo, ActivitySummary>?>(null, id) {
        value = withContext(Dispatchers.IO) {
            val store = Activities.store(context)
            store.activity(id)?.let { it to store.summary(id) }
        }
    }
    var range by remember { mutableStateOf<ClosedFloatingPointRange<Float>?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val mapState = session?.state?.collectAsState()
    val style = (mapState?.value as? OnlineState.Ready)?.style

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(Spacing.xs),
        ) {
            IconButton(onClick = onBack) { Icon(StonemarkIcons.Back, contentDescription = "Indietro") }
            Text("Taglia l'attività", style = MaterialTheme.typography.titleLarge)
        }
        val (info, summary) = loaded ?: run {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val profile = summary.profile
        if (profile.size < 2) {
            Text("La traccia è troppo corta per tagliarla.", modifier = Modifier.padding(Spacing.l))
            return@Column
        }
        val last = profile.lastIndex.toFloat()
        val current = range ?: 0f..last
        val from = current.start.roundToInt()
        val to = current.endInclusive.roundToInt()
        val fromMs = if (from == 0) info.startedMs else profile[from].timeMs
        val toMs = if (to == profile.lastIndex) info.endedMs ?: profile.last().timeMs else profile[to].timeMs
        if (style != null && summary.track.isNotEmpty()) {
            ActivityMap(style, summary.track, Modifier.fillMaxWidth().height(MAP_HEIGHT), keep = fromMs..toMs)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier.navigationBarsPadding().padding(Spacing.l),
        ) {
            Text(
                "Sposta i due cursori sulla parte da tenere: il resto si toglie.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ElevationProfile(profile, keep = profile[from].distanceM..profile[to].distanceM)
            RangeSlider(value = current, onValueChange = { range = it }, valueRange = 0f..last)
            Text(
                "Dalle ${clockTime(fromMs)} alle ${clockTime(toMs)} · " +
                    "${kilometers(profile[to].distanceM - profile[from].distanceM)} km",
                style = MaterialTheme.typography.titleMedium,
            )
            Button(
                onClick = { confirming = true },
                enabled = from > 0 || to < profile.lastIndex,
                modifier = Modifier.fillMaxWidth().height(TouchTarget.primary),
            ) {
                Text("Taglia", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (confirming) {
            AlertDialog(
                onDismissRequest = { confirming = false },
                title = { Text("Tagliare l'attività?") },
                text = { Text("Le parti tolte non si possono recuperare.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirming = false
                        scope.launch {
                            withContext(Dispatchers.IO) { Activities.store(context).trim(id, fromMs, toMs) }
                            onBack()
                        }
                    }) { Text("Taglia") }
                },
                dismissButton = { TextButton(onClick = { confirming = false }) { Text("Annulla") } },
            )
        }
    }
}

private val MAP_HEIGHT = 240.dp
