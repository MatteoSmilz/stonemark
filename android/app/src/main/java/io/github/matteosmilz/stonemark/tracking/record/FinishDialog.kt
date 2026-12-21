package io.github.matteosmilz.stonemark.tracking.record

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.history.clockTime
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import io.github.matteosmilz.stonemark.tracking.ui.meters
import uniffi.stonemark_ffi.ProfilePoint

@Composable
fun FinishDialog(
    state: RecordingState.Active,
    drivingSinceMs: Long?,
    onFinish: (cutMs: Long?) -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    val elapsedMs = System.currentTimeMillis() - state.startedMs
    val distanceM = state.summary.stats.distanceM
    if (distanceM < SHORT_DISTANCE_M && elapsedMs < SHORT_TIME_MS) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Attività molto breve") },
            text = {
                Text(
                    "Hai registrato ${meters(distanceM)} m in ${elapsedMs / 1000} s: scartarla? " +
                        "Non comparirà tra le attività.",
                )
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { onFinish(null) }) { Text("Salva comunque") }
                    TextButton(onClick = onDiscard) { Text("Scarta") }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Continua a registrare") } },
        )
        return
    }
    if (drivingSinceMs == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Terminare l'attività?") },
            text = { Text("La registrazione si chiude e non si potrà riprendere.") },
            confirmButton = { TextButton(onClick = { onFinish(null) }) { Text("Termina") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Continua a registrare") } },
        )
        return
    }
    val drive = driveKilometers(state.summary.profile, drivingSinceMs)?.let { " (circa $it km)" }.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terminare l'attività?") },
        text = {
            Text("Dalle ${clockTime(drivingSinceMs)} sembri in auto$drive. Togliere questo tragitto dall'escursione?")
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onFinish(null) }) { Text("Tieni tutto") }
                TextButton(onClick = { onFinish(drivingSinceMs) }) { Text("Togli il tragitto") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

private fun driveKilometers(profile: List<ProfilePoint>, sinceMs: Long): String? {
    val last = profile.lastOrNull() ?: return null
    val start = profile.firstOrNull { it.timeMs >= sinceMs } ?: return null
    val meters = last.distanceM - start.distanceM
    return if (meters < 100) null else kilometers(meters)
}

private const val SHORT_DISTANCE_M = 100.0
private const val SHORT_TIME_MS = 2 * 60 * 1000L
