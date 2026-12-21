package io.github.matteosmilz.stonemark.tracking.history

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.ui.clock
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.tracking.ui.rememberElapsedMs
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import io.github.matteosmilz.stonemark.ui.theme.StonemarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.ActivityEntry
import uniffi.stonemark_ffi.TrackingException

@Composable
fun ActivitiesScreen(onOpen: (Long) -> Unit, onOpenMap: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val recording by Recording.state.collectAsState()
    val ongoing = recording as? RecordingState.Active
    val entries by produceState<List<ActivityEntry>?>(null, ongoing == null) {
        value = withContext(Dispatchers.IO) {
            try {
                Activities.store(context).history()
            } catch (error: TrackingException) {
                Log.e(TAG, "Storico non leggibile", error)
                emptyList()
            }
        }
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Text(
            "Attività",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
        )
        val shown = entries
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.l)) {
            ongoing?.let { item(key = "ongoing") { OngoingCard(it, onOpenMap) } }
            when {
                shown == null -> item(key = "loading") { Loading() }

                shown.isEmpty() && ongoing == null -> item(key = "empty") { Empty() }

                else -> shown.groupBy { monthTitle(it.info.startedMs) }.forEach { (month, group) ->
                    item(key = month) { MonthHeader(month) }
                    items(group, key = { it.info.id }) { entry ->
                        ActivityRow(entry, onClick = { onOpen(entry.info.id) })
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(start = Spacing.l + 40.dp + Spacing.m),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OngoingCard(state: RecordingState.Active, onClick: () -> Unit) {
    val elapsedMs = rememberElapsedMs(state.startedMs)
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            modifier = Modifier.padding(Spacing.m),
        ) {
            Box(Modifier.size(12.dp).background(StonemarkTheme.colors.recording, CircleShape))
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.paused) "Registrazione in pausa" else "Registrazione in corso",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "${clock(elapsedMs)} · ${kilometers(state.summary.stats.distanceM)} km",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text("Mappa", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MonthHeader(month: String) {
    Text(
        month,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.xs),
    )
}

@Composable
private fun Loading() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
    ) {
        CircularProgressIndicator()
        Text("Calcolo le statistiche…", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Empty() {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
    ) {
        Icon(
            StonemarkIcons.TabActivities,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(48.dp),
        )
        Text("Ancora nessuna escursione", style = MaterialTheme.typography.titleMedium)
        Text(
            "Sulla mappa, il pallino rosso fa partire la registrazione della prima.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

private const val TAG = "StonemarkTracking"
