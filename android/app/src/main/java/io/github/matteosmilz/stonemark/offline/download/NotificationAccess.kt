package io.github.matteosmilz.stonemark.offline.download

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

class NotificationAccess(val request: (then: () -> Unit) -> Unit)

@Composable
fun rememberNotificationAccess(
    title: String = "Avanzamento dei download",
    text: String = "Stonemark ti mostra una notifica con l'avanzamento, così puoi chiudere l'app mentre la zona si scarica.",
): NotificationAccess {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.invoke()
        pending = null
    }

    pending?.let { action ->
        AlertDialog(
            onDismissRequest = {
                pending = null
                action()
            },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    markAsked(context)
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Continua") }
            },
            dismissButton = {
                TextButton(onClick = {
                    markAsked(context)
                    pending = null
                    action()
                }) { Text("Non ora") }
            },
        )
    }

    return NotificationAccess { then ->
        if (needsAsking(context)) pending = then else then()
    }
}

private fun needsAsking(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
        !preferences(context).getBoolean(ASKED, false)

private fun markAsked(context: Context) = preferences(context).edit().putBoolean(ASKED, true).apply()

private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

private const val PREFERENCES = "notifications"
private const val ASKED = "asked"
