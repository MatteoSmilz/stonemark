package io.github.matteosmilz.stonemark.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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

class LocationAccess(val granted: Boolean, private val ask: (then: () -> Unit) -> Unit) {
    fun request(then: () -> Unit = {}) = ask(then)
}

@Composable
fun rememberLocationAccess(onGranted: () -> Unit): LocationAccess {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasLocationPermission(context)) }
    var explaining by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var then by remember { mutableStateOf<() -> Unit>({}) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        granted = result.values.any { it }
        if (granted) {
            onGranted()
            then()
        } else if (context.findActivity()?.shouldShowRequestPermissionRationale(FINE) == false) {
            denied = true
        }
        then = {}
    }

    if (explaining) {
        AlertDialog(
            onDismissRequest = {
                explaining = false
                then = {}
            },
            title = { Text("La tua posizione") },
            text = {
                Text(
                    "Stonemark usa la posizione per mostrarti dove sei sulla mappa, anche senza rete. " +
                        "Resta sul telefono: non viene inviata a nessuno.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    explaining = false
                    launcher.launch(arrayOf(FINE, COARSE))
                }) { Text("Continua") }
            },
            dismissButton = {
                TextButton(onClick = {
                    explaining = false
                    then = {}
                }) { Text("Non ora") }
            },
        )
    }

    if (denied) {
        AlertDialog(
            onDismissRequest = { denied = false },
            title = { Text("Posizione non consentita") },
            text = { Text("Per vedere dove sei, consenti la posizione a Stonemark nelle impostazioni dell'app.") },
            confirmButton = {
                TextButton(onClick = {
                    denied = false
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }) { Text("Apri impostazioni") }
            },
            dismissButton = { TextButton(onClick = { denied = false }) { Text("Non ora") } },
        )
    }

    return LocationAccess(granted) { action ->
        if (hasLocationPermission(context)) {
            granted = true
            onGranted()
            action()
        } else {
            then = action
            explaining = true
        }
    }
}

fun hasLocationPermission(context: Context): Boolean =
    listOf(FINE, COARSE).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

fun hasPreciseLocation(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, FINE) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val FINE = Manifest.permission.ACCESS_FINE_LOCATION
private const val COARSE = Manifest.permission.ACCESS_COARSE_LOCATION
