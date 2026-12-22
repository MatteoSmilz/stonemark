package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.location.LocationAccess
import io.github.matteosmilz.stonemark.location.hasPreciseLocation
import io.github.matteosmilz.stonemark.offline.download.rememberNotificationAccess
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.record.InterruptedDialog
import io.github.matteosmilz.stonemark.tracking.record.findInterrupted
import io.github.matteosmilz.stonemark.tracking.record.isRecent
import io.github.matteosmilz.stonemark.tracking.service.RecordingNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.InterruptedActivity

internal class RecordingStarter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val begin: () -> Unit,
) {
    var interrupted by mutableStateOf<InterruptedActivity?>(null)
        private set

    fun start() {
        scope.launch {
            val found = findInterrupted(context)
            if (found != null) handle(found) else begin()
        }
    }

    fun handle(found: InterruptedActivity) {
        if (isRecent(found)) begin() else interrupted = found
    }

    fun resumeInterrupted() {
        interrupted = null
        begin()
    }

    fun dismiss() {
        interrupted = null
    }

    fun finishInterrupted(onFinished: (Long) -> Unit) {
        val found = interrupted ?: return
        interrupted = null
        scope.launch {
            withContext(Dispatchers.IO) { Activities.store(context).finishInterrupted(found.info.id) }
            RecordingNotification(context).clearInterrupted()
            onFinished(found.info.id)
        }
    }
}

@Composable
internal fun rememberRecordingStarter(
    location: LocationAccess,
    snackbar: SnackbarHostState,
    onStarted: () -> Unit,
): RecordingStarter {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifications = rememberNotificationAccess(
        title = "La registrazione",
        text = "Stonemark ti mostra una notifica con tempo e distanza, e i pulsanti per la pausa, " +
            "anche con lo schermo spento.",
    )
    val begin: () -> Unit = {
        location.request {
            if (!hasPreciseLocation(context)) {
                scope.launch {
                    snackbar.showSnackbar(
                        "Per registrare serve la posizione precisa: consentila nelle impostazioni dell'app",
                    )
                }
            } else {
                notifications.request {
                    Recording.start(context)
                    onStarted()
                }
            }
        }
    }
    val currentBegin by rememberUpdatedState(begin)
    val starter = remember { RecordingStarter(context, scope) { currentBegin() } }
    LaunchedEffect(Unit) {
        delay(INTERRUPTED_CHECK_DELAY_MS)
        findInterrupted(context)?.let(starter::handle)
    }
    return starter
}

@Composable
internal fun InterruptedPrompt(starter: RecordingStarter, onActivityFinished: (Long) -> Unit) {
    val found = starter.interrupted ?: return
    InterruptedDialog(
        interrupted = found,
        onResume = starter::resumeInterrupted,
        onFinish = { starter.finishInterrupted(onActivityFinished) },
        onDismiss = starter::dismiss,
    )
}

private const val INTERRUPTED_CHECK_DELAY_MS = 1_500L
