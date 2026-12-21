package io.github.matteosmilz.stonemark.tracking.history

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.map.online.MapSession
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.ui.icons.StonemarkIcons
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.ActivityInfo
import uniffi.stonemark_ffi.ActivitySummary
import uniffi.stonemark_ffi.TrackingException

private sealed interface Loaded {
    data object Loading : Loaded

    data object Missing : Loaded

    data class Ready(val info: ActivityInfo, val summary: ActivitySummary) : Loaded
}

@Composable
fun ActivityScreen(id: Long, session: MapSession?, onBack: () -> Unit, onTrim: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recording by Recording.state.collectAsState()
    val finished = recording !is RecordingState.Active || (recording as RecordingState.Active).id != id
    var changes by remember { mutableIntStateOf(0) }
    val loaded by produceState<Loaded>(Loaded.Loading, id, finished, changes) {
        value = withContext(Dispatchers.IO) {
            try {
                val store = Activities.store(context)
                store.activity(id)?.let { Loaded.Ready(it, store.summary(id)) } ?: Loaded.Missing
            } catch (error: TrackingException) {
                Log.e(TAG, "Attività $id non leggibile", error)
                Loaded.Missing
            }
        }
    }
    val mapState = session?.state?.collectAsState()
    val style = (mapState?.value as? OnlineState.Ready)?.style
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var selected by remember(id) { mutableStateOf<Int?>(null) }
    val places by produceState<ActivityPlaces?>(null, (loaded as? Loaded.Ready)?.summary) {
        val ready = loaded as? Loaded.Ready
        value = ready?.let { ActivityPlaces.of(context, it.summary) }
    }

    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(GpxExport.MIME)) { uri ->
        val ready = loaded as? Loaded.Ready
        if (uri == null || ready == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                GpxExport.save(context, uri, id, activityTitle(ready.info))
                Toast.makeText(context, "Traccia salvata", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Log.e(TAG, "Salvataggio dell'attività $id non riuscito", error)
                Toast.makeText(context, "Salvataggio non riuscito", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val shown = loaded
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Header(
            title = (shown as? Loaded.Ready)?.let { activityTitle(it.info) }.orEmpty(),
            actions = shown is Loaded.Ready,
            onBack = onBack,
            onRename = { renaming = true },
            onDelete = { deleting = true },
            onShare = {
                val ready = shown as? Loaded.Ready ?: return@Header
                scope.launch {
                    try {
                        GpxExport.share(context, id, activityTitle(ready.info))
                    } catch (error: TrackingException) {
                        Log.e(TAG, "Esportazione dell'attività $id non riuscita", error)
                        Toast.makeText(context, "Esportazione non riuscita", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSave = {
                (shown as? Loaded.Ready)?.let { saveAs.launch(GpxExport.fileName(activityTitle(it.info))) }
            },
            onTrim,
        )
        when (shown) {
            Loaded.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            Loaded.Missing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Attività non trovata")
            }

            is Loaded.Ready -> {
                if (style != null && shown.summary.track.isNotEmpty()) {
                    val marker = selected
                        ?.let { shown.summary.profile.getOrNull(it) }
                        ?.let { positionAt(shown.summary.track, it.timeMs) }
                    ActivityMap(style, shown.summary.track, Modifier.fillMaxWidth().height(MAP_HEIGHT), marker = marker)
                }
                ActivityDetails(shown.info, shown.summary, places, selected, { selected = it }, Modifier.weight(1f))
            }
        }
    }

    val ready = shown as? Loaded.Ready
    if (renaming && ready != null) {
        RenameDialog(
            current = ready.info.name,
            placeholder = defaultTitle(ready.info.startedMs),
            onDismiss = { renaming = false },
            onSave = { name ->
                renaming = false
                scope.launch {
                    withContext(Dispatchers.IO) { Activities.store(context).rename(id, name) }
                    changes++
                }
            },
        )
    }
    if (deleting) {
        DeleteDialog(
            onDismiss = { deleting = false },
            onDelete = {
                deleting = false
                scope.launch {
                    withContext(Dispatchers.IO) { Activities.store(context).delete(id) }
                    onBack()
                }
            },
        )
    }
}

@Composable
private fun Header(
    title: String,
    actions: Boolean,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onTrim: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Spacing.xs, vertical = Spacing.xs),
    ) {
        IconButton(onClick = onBack) { Icon(StonemarkIcons.Back, contentDescription = "Indietro") }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actions) {
            ExportMenu(onShare = onShare, onSave = onSave)
            MoreMenu(onRename = onRename, onTrim = onTrim, onDelete = onDelete)
        }
    }
}

@Composable
private fun ExportMenu(onShare: () -> Unit, onSave: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(StonemarkIcons.Share, contentDescription = "Esporta la traccia in GPX")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Condividi…") }, onClick = {
                open = false
                onShare()
            })
            DropdownMenuItem(text = { Text("Salva nel telefono…") }, onClick = {
                open = false
                onSave()
            })
        }
    }
}

@Composable
private fun MoreMenu(onRename: () -> Unit, onTrim: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(StonemarkIcons.More, contentDescription = "Altre azioni") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Rinomina") }, onClick = {
                open = false
                onRename()
            })
            DropdownMenuItem(text = { Text("Taglia…") }, onClick = {
                open = false
                onTrim()
            })
            DropdownMenuItem(text = { Text("Elimina") }, onClick = {
                open = false
                onDelete()
            })
        }
    }
}

private val MAP_HEIGHT = 280.dp
private const val TAG = "StonemarkTracking"
