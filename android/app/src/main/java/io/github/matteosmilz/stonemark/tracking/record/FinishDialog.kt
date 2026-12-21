package io.github.matteosmilz.stonemark.tracking.record

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.matteosmilz.stonemark.tracking.RecordingState
import io.github.matteosmilz.stonemark.tracking.history.clockTime
import io.github.matteosmilz.stonemark.tracking.ui.kilometers
import uniffi.stonemark_ffi.ProfilePoint

@Composable
fun FinishDialog(
    state: RecordingState.Active,
    drivingSinceMs: Long?,
    onFinish: (cutMs: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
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
