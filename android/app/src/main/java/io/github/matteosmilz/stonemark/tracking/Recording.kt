package io.github.matteosmilz.stonemark.tracking

import android.content.Context
import io.github.matteosmilz.stonemark.tracking.service.RecordingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.stonemark_ffi.ActivitySummary

sealed interface RecordingState {
    data object Idle : RecordingState

    data class Active(
        val id: Long,
        val startedMs: Long,
        val paused: Boolean,
        val summary: ActivitySummary,
    ) : RecordingState
}

object Recording {
    private val mutableState = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = mutableState.asStateFlow()

    fun start(context: Context) = RecordingService.send(context, RecordingService.ACTION_START)

    fun pause(context: Context) = RecordingService.send(context, RecordingService.ACTION_PAUSE)

    fun resume(context: Context) = RecordingService.send(context, RecordingService.ACTION_RESUME)

    fun finish(context: Context) = RecordingService.send(context, RecordingService.ACTION_FINISH)

    internal fun publish(state: RecordingState) {
        mutableState.value = state
    }
}
