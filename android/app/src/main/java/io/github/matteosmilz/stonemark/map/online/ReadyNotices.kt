package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import io.github.matteosmilz.stonemark.tracking.Gap
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.history.clockTime

@Composable
internal fun ReadyNotices(
    state: OnlineState.Ready,
    gap: Gap?,
    snackbar: SnackbarHostState,
    onOpenOfflineMaps: () -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(gap) {
        val shown = gap ?: return@LaunchedEffect
        if (!Recording.notice(shown)) return@LaunchedEffect
        snackbar.showSnackbar(
            "La registrazione si è fermata dalle ${clockTime(shown.fromMs)} alle ${clockTime(shown.toMs)}",
            duration = SnackbarDuration.Long,
        )
    }

    LaunchedEffect(state) {
        if (!state.needsUpdate) return@LaunchedEffect
        val preferences = context.getSharedPreferences(UPDATE_PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getString(NOTIFIED_VERSION, null) == state.latest.version) return@LaunchedEffect
        preferences.edit().putString(NOTIFIED_VERSION, state.latest.version).apply()
        val result = snackbar.showSnackbar(
            message = "C'è una mappa più recente per le tue zone",
            actionLabel = "Vedi",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) onOpenOfflineMaps()
    }
}

private const val UPDATE_PREFERENCES = "updates"
private const val NOTIFIED_VERSION = "notified_version"
