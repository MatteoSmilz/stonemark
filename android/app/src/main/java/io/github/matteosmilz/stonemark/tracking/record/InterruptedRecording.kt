package io.github.matteosmilz.stonemark.tracking.record

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.history.activityTitle
import io.github.matteosmilz.stonemark.tracking.history.whenAt
import io.github.matteosmilz.stonemark.tracking.service.RecordingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.InterruptedActivity

suspend fun findInterrupted(context: Context): InterruptedActivity? {
    if (RecordingService.running || Recording.state.value is RecordingState.Active) return null
    return withContext(Dispatchers.IO) { Activities.store(context).interrupted() }
}

fun isRecent(interrupted: InterruptedActivity): Boolean =
    System.currentTimeMillis() - stoppedAt(interrupted) <= Recording.RESUME_WITHIN_MS

private fun stoppedAt(interrupted: InterruptedActivity): Long = interrupted.lastPointMs ?: interrupted.info.startedMs

@Composable
fun InterruptedDialog(
    interrupted: InterruptedActivity,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrazione interrotta") },
        text = {
            Text(
                "${activityTitle(interrupted.info)} si è fermata ${whenAt(stoppedAt(interrupted))} e non è " +
                    "ripartita. Riprendendo, il tempo in cui è rimasta ferma conta come pausa; terminando, " +
                    "l'attività si chiude a quell'ora.",
            )
        },
        confirmButton = { TextButton(onClick = onResume) { Text("Riprendi") } },
        dismissButton = { TextButton(onClick = onFinish) { Text("Termina") } },
    )
}
