package io.github.matteosmilz.stonemark.tracking

import android.content.Context
import io.github.matteosmilz.stonemark.tracking.service.RecordingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.stonemark_ffi.ActivitySummary

data class Gap(val fromMs: Long, val toMs: Long)

data class FinishRequest(val drivingSinceMs: Long?)

data class GpsStatus(val enabled: Boolean = true, val fixElapsedMs: Long? = null, val accuracyM: Float? = null)

sealed interface RecordingState {
    data object Idle : RecordingState

    data class Active(
        val id: Long,
        val startedMs: Long,
        val paused: Boolean,
        val summary: ActivitySummary,
        val gap: Gap? = null,
        val drivingSinceMs: Long? = null,
    ) : RecordingState
}

object Recording {
    const val RESUME_WITHIN_MS = 60 * 60 * 1000L

    const val EXTRA_DRIVING_SINCE = "driving_since"

    private val mutableState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutableState.asStateFlow()

    private var noticed: Gap? = null

    private val mutableFinishRequest = MutableStateFlow<FinishRequest?>(null)
    val finishRequest: StateFlow<FinishRequest?> = mutableFinishRequest.asStateFlow()

    private val mutableGps = MutableStateFlow(GpsStatus())
    val gps: StateFlow<GpsStatus> = mutableGps.asStateFlow()

    fun requestFinish(drivingSinceMs: Long?) {
        mutableFinishRequest.value = FinishRequest(drivingSinceMs)
    }

    fun clearFinishRequest() {
        mutableFinishRequest.value = null
    }

    fun start(context: Context) = RecordingService.send(context, RecordingService.ACTION_START)

    fun pause(context: Context) = RecordingService.send(context, RecordingService.ACTION_PAUSE)

    fun resume(context: Context) = RecordingService.send(context, RecordingService.ACTION_RESUME)

    fun finish(context: Context, cutMs: Long? = null) = if (cutMs == null) {
        RecordingService.send(context, RecordingService.ACTION_FINISH)
    } else {
        RecordingService.send(context, RecordingService.ACTION_FINISH_AT, cutMs)
    }

    fun discard(context: Context) = RecordingService.send(context, RecordingService.ACTION_DISCARD)

    fun notice(gap: Gap): Boolean = (gap != noticed).also { noticed = gap }

    internal fun publish(state: RecordingState) {
        mutableState.value = state
    }

    internal fun publishGps(status: GpsStatus) {
        mutableGps.value = status
    }
}
