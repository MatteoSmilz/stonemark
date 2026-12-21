package io.github.matteosmilz.stonemark.tracking.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Gap
import io.github.matteosmilz.stonemark.tracking.GpsStatus
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.RecordingState
import java.util.concurrent.Executors
import uniffi.stonemark_ffi.ActivityInfo
import uniffi.stonemark_ffi.PressureSample
import uniffi.stonemark_ffi.RecordedPoint
import uniffi.stonemark_ffi.TrackingException

class RecordingService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val store by lazy { Activities.store(this) }
    private lateinit var notification: RecordingNotification
    private var recorder: LocationRecorder? = null
    private var pressure: PressureRecorder? = null

    @Volatile
    private var activity: ActivityInfo? = null

    @Volatile
    private var paused = false

    @Volatile
    private var visible = false

    @Volatile
    private var gap: Gap? = null

    @Volatile
    private var drivingSinceMs: Long? = null

    private var drivingNotified = false
    private var drivingIgnored = false
    private var pauseDrivingNotified = false
    private var walkingNotified = false
    private var walkingDismissed = false
    private var stillSinceMs: Long? = null

    private val visibility = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) = setVisible(true)

        override fun onStop(owner: LifecycleOwner) = setVisible(false)
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        notification = RecordingNotification(this)
        notification.clearInterrupted()
        ProcessLifecycleOwner.get().lifecycle.addObserver(visibility)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        val action = intent?.action
        val time = intent?.getLongExtra(EXTRA_TIME, 0L) ?: 0L
        executor.execute {
            try {
                when (action) {
                    ACTION_START -> begin()
                    ACTION_PAUSE -> pause()
                    ACTION_RESUME -> resume()
                    ACTION_RESUME_FROM -> resumeFrom(time)
                    ACTION_STAY_PAUSED -> stayPaused()
                    ACTION_IGNORE_DRIVING -> ignoreDriving()
                    ACTION_FINISH -> finish()
                    ACTION_FINISH_AT -> finishAt(time)
                    ACTION_DISCARD -> discard()
                    else -> resumeAfterRestart()
                }
            } catch (error: TrackingException) {
                Log.e(TAG, "Comando $action non riuscito", error)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        ProcessLifecycleOwner.get().lifecycle.removeObserver(visibility)
        executor.execute { stopRecorder() }
        executor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun enterForeground(): Boolean = try {
        val shown = notification.build(activity?.startedMs ?: System.currentTimeMillis(), paused, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(RecordingNotification.ID, shown, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(RecordingNotification.ID, shown)
        }
        true
    } catch (error: Exception) {
        Log.e(TAG, "Il servizio non può andare in primo piano", error)
        false
    }

    private fun begin() {
        if (activity != null) return
        val id = try {
            store.start(System.currentTimeMillis())
        } catch (_: TrackingException.AlreadyRecording) {
            resumeAfterRestart()
            return
        }
        activity = store.activity(id)
        paused = false
        drivingNotified = false
        drivingIgnored = false
        resetPauseAlerts()
        fullRecording()
        refresh()
        Log.i(TAG, "Attività $id: inizio")
    }

    private fun pause() {
        val current = activity ?: return
        if (paused) return
        store.pause(current.id, System.currentTimeMillis())
        paused = true
        resetPauseAlerts()
        lightRecording()
        refresh()
    }

    private fun resume() {
        val current = activity ?: return
        if (!paused) return
        val now = System.currentTimeMillis()
        openPauseStart(current.id)?.let { store.deletePoints(current.id, it, now) }
        store.resume(current.id, now)
        backToRecording()
    }

    private fun resumeFrom(sinceMs: Long) {
        val current = activity ?: return
        if (!paused) return
        val pauseStart = openPauseStart(current.id) ?: return
        val since = sinceMs.coerceAtLeast(pauseStart)
        store.deletePoints(current.id, pauseStart, since)
        store.resume(current.id, since)
        backToRecording()
    }

    private fun backToRecording() {
        paused = false
        resetPauseAlerts()
        notification.clearAlert()
        fullRecording()
        refresh()
    }

    private fun stayPaused() {
        walkingDismissed = true
        recorder?.setLight(true)
        notification.clearAlert()
    }

    private fun ignoreDriving() {
        drivingIgnored = true
        notification.clearAlert()
    }

    private fun finish() {
        val current = activity
        if (current != null) {
            stopRecorder()
            store.finish(current.id, System.currentTimeMillis())
            Log.i(TAG, "Attività ${current.id}: fine")
        }
        activity = null
        paused = false
        gap = null
        notification.clearAlert()
        Recording.publish(RecordingState.Idle)
        stopEverything()
    }

    private fun discard() {
        val current = activity ?: return
        stopRecorder()
        store.delete(current.id)
        Log.i(TAG, "Attività ${current.id}: scartata")
        activity = null
        paused = false
        gap = null
        drivingSinceMs = null
        notification.clearAlert()
        Recording.publish(RecordingState.Idle)
        stopEverything()
    }

    private fun finishAt(cutMs: Long) {
        val current = activity ?: return
        finish()
        store.trim(current.id, current.startedMs, cutMs)
        Log.i(TAG, "Attività ${current.id}: tolto quello che viene dopo $cutMs")
    }

    private fun resumeAfterRestart() {
        val current = store.current()
        if (current == null) {
            stopEverything()
            return
        }
        activity = current
        paused = store.pauses(current.id).lastOrNull()?.let { it.endMs == null } ?: false
        if (paused) {
            lightRecording()
        } else {
            coverGap(current.id)
            fullRecording()
        }
        refresh()
        Log.i(TAG, "Attività ${current.id}: ripresa dopo l'interruzione")
    }

    private fun coverGap(id: Long) {
        val last = store.lastPointMs(id) ?: return
        val now = System.currentTimeMillis()
        if (now - last < GAP_AS_PAUSE_MS) return
        store.pause(id, last)
        store.resume(id, now)
        gap = Gap(last, now)
        Log.i(TAG, "Attività $id: ${(now - last) / 1000} s senza registrazione, segnati come pausa")
    }

    private fun openPauseStart(id: Long): Long? = store.pauses(id).lastOrNull()?.takeIf { it.endMs == null }?.startMs

    private fun fullRecording() {
        recorder?.setLight(false) ?: run {
            recorder = LocationRecorder(this, executor, visible, false, ::save).also { it.start() }
        }
        if (pressure == null) {
            pressure = PressureRecorder.create(this, executor, visible, ::savePressure)?.also { it.start() }
        }
    }

    private fun lightRecording() {
        pressure?.stop()
        pressure = null
        recorder?.setLight(true) ?: run {
            recorder = LocationRecorder(this, executor, visible, true, ::save).also { it.start() }
        }
    }

    private fun stopRecorder() {
        recorder?.stop()
        recorder = null
        pressure?.stop()
        pressure = null
        Recording.publishGps(GpsStatus())
    }

    private fun setVisible(value: Boolean) {
        visible = value
        executor.execute {
            recorder?.setVisible(value)
            pressure?.setVisible(value)
        }
    }

    private fun save(points: List<RecordedPoint>) {
        val current = activity ?: return
        try {
            store.addPoints(current.id, points)
            checkAlerts(current.id)
            refresh()
            checkAlerts(current.id)
        } catch (error: TrackingException) {
            Log.e(TAG, "${points.size} punti non salvati", error)
        }
    }

    private fun savePressure(samples: List<PressureSample>) {
        val current = activity ?: return
        try {
            store.addPressure(current.id, samples)
        } catch (error: TrackingException) {
            Log.e(TAG, "${samples.size} campioni di pressione non salvati", error)
        }
    }

    private fun checkAlerts(id: Long) {
        val alerts = store.alerts(id)
        drivingSinceMs = if (paused) null else alerts.drivingSinceMs
        if (!paused) {
            val since = alerts.drivingSinceMs ?: return
            if (drivingNotified || drivingIgnored) return
            drivingNotified = true
            notification.driving(since)
            return
        }
        if (alerts.drivingInPauseSinceMs != null) {
            if (!pauseDrivingNotified && !drivingIgnored) {
                pauseDrivingNotified = true
                notification.drivingInPause()
            }
            return
        }
        val walking = alerts.walkingInPauseSinceMs
        if (walking == null) {
            if (walkingNotified || walkingDismissed) {
                val now = System.currentTimeMillis()
                val since = stillSinceMs ?: now.also { stillSinceMs = it }
                if (now - since >= REARM_AFTER_MS) {
                    walkingNotified = false
                    walkingDismissed = false
                    stillSinceMs = null
                    recorder?.setLight(true)
                }
            }
            return
        }
        stillSinceMs = null
        if (walkingNotified || walkingDismissed) return
        walkingNotified = true
        recorder?.setLight(false)
        notification.walkingInPause(walking)
    }

    private fun resetPauseAlerts() {
        pauseDrivingNotified = false
        walkingNotified = false
        walkingDismissed = false
        stillSinceMs = null
    }

    private fun refresh() {
        val current = activity ?: return
        val summary = store.summary(current.id)
        Recording.publish(RecordingState.Active(current.id, current.startedMs, paused, summary, gap, drivingSinceMs))
        notification.update(current.startedMs, paused, summary.stats)
    }

    private fun stopEverything() {
        main.post {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        const val ACTION_START = "io.github.matteosmilz.stonemark.recording.START"
        const val ACTION_PAUSE = "io.github.matteosmilz.stonemark.recording.PAUSE"
        const val ACTION_RESUME = "io.github.matteosmilz.stonemark.recording.RESUME"
        const val ACTION_RESUME_FROM = "io.github.matteosmilz.stonemark.recording.RESUME_FROM"
        const val ACTION_STAY_PAUSED = "io.github.matteosmilz.stonemark.recording.STAY_PAUSED"
        const val ACTION_IGNORE_DRIVING = "io.github.matteosmilz.stonemark.recording.IGNORE_DRIVING"
        const val ACTION_FINISH = "io.github.matteosmilz.stonemark.recording.FINISH"
        const val ACTION_FINISH_AT = "io.github.matteosmilz.stonemark.recording.FINISH_AT"
        const val ACTION_DISCARD = "io.github.matteosmilz.stonemark.recording.DISCARD"

        const val EXTRA_TIME = "time"

        private const val TAG = "StonemarkTracking"
        private const val GAP_AS_PAUSE_MS = 2 * 60 * 1000L
        private const val REARM_AFTER_MS = 3 * 60 * 1000L

        @Volatile
        var running = false
            private set

        fun send(context: Context, action: String, timeMs: Long = 0) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java).setAction(action).putExtra(EXTRA_TIME, timeMs),
            )
        }
    }
}
