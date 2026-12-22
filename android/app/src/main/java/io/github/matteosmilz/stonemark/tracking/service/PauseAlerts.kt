package io.github.matteosmilz.stonemark.tracking.service

import uniffi.stonemark_ffi.RecordingAlerts

internal class PauseAlerts(private val sink: Sink, private val clock: () -> Long = System::currentTimeMillis) {
    interface Sink {
        fun driving(sinceMs: Long)

        fun drivingInPause()

        fun walkingInPause(sinceMs: Long)

        fun lightGps(light: Boolean)
    }

    private var drivingNotified = false
    private var drivingIgnored = false
    private var pauseDrivingNotified = false
    private var walkingNotified = false
    private var walkingDismissed = false
    private var stillSinceMs: Long? = null

    fun start() {
        drivingNotified = false
        drivingIgnored = false
        resetPause()
    }

    fun resetPause() {
        pauseDrivingNotified = false
        walkingNotified = false
        walkingDismissed = false
        stillSinceMs = null
    }

    fun ignoreDriving() {
        drivingIgnored = true
    }

    fun stayPaused() {
        walkingDismissed = true
    }

    fun check(found: RecordingAlerts, paused: Boolean) {
        if (!paused) {
            val since = found.drivingSinceMs ?: return
            if (drivingNotified || drivingIgnored) return
            drivingNotified = true
            sink.driving(since)
            return
        }
        if (found.drivingInPauseSinceMs != null) {
            if (!pauseDrivingNotified && !drivingIgnored) {
                pauseDrivingNotified = true
                sink.drivingInPause()
            }
            return
        }
        val walking = found.walkingInPauseSinceMs
        if (walking == null) {
            rearmWhenStill()
            return
        }
        stillSinceMs = null
        if (walkingNotified || walkingDismissed) return
        walkingNotified = true
        sink.lightGps(false)
        sink.walkingInPause(walking)
    }

    private fun rearmWhenStill() {
        if (!walkingNotified && !walkingDismissed) return
        val now = clock()
        val since = stillSinceMs ?: now.also { stillSinceMs = it }
        if (now - since < REARM_AFTER_MS) return
        walkingNotified = false
        walkingDismissed = false
        stillSinceMs = null
        sink.lightGps(true)
    }

    private companion object {
        const val REARM_AFTER_MS = 3 * 60 * 1000L
    }
}
