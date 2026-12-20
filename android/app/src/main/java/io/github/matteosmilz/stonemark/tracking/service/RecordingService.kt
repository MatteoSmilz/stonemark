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

    private val visibility = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) = setVisible(true)

        override fun onStop(owner: LifecycleOwner) = setVisible(false)
    }

    override fun onCreate() {
        super.onCreate()
        notification = RecordingNotification(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(visibility)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        val action = intent?.action
        executor.execute {
            try {
                when (action) {
                    ACTION_START -> begin()
                    ACTION_PAUSE -> pause()
                    ACTION_RESUME -> resume()
                    ACTION_FINISH -> finish()
                    else -> resumeAfterRestart()
                }
            } catch (error: TrackingException) {
                Log.e(TAG, "Comando $action non riuscito", error)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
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
        startRecorder()
        refresh()
        Log.i(TAG, "Attività $id: inizio")
    }

    private fun pause() {
        val current = activity ?: return
        if (paused) return
        stopRecorder()
        store.pause(current.id, System.currentTimeMillis())
        paused = true
        refresh()
    }

    private fun resume() {
        val current = activity ?: return
        if (!paused) return
        store.resume(current.id, System.currentTimeMillis())
        paused = false
        startRecorder()
        refresh()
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
        Recording.publish(RecordingState.Idle)
        stopEverything()
    }

    private fun resumeAfterRestart() {
        val current = store.current()
        if (current == null) {
            stopEverything()
            return
        }
        activity = current
        paused = store.pauses(current.id).lastOrNull()?.let { it.endMs == null } ?: false
        if (!paused) startRecorder()
        refresh()
        Log.i(TAG, "Attività ${current.id}: ripresa dopo la chiusura del processo")
    }

    private fun startRecorder() {
        recorder = LocationRecorder(this, executor, visible, ::save).also { it.start() }
        pressure = PressureRecorder.create(this, executor, visible, ::savePressure)?.also { it.start() }
        if (pressure == null) Log.i(TAG, "Nessun barometro: quota dal terreno o dal GPS")
    }

    private fun stopRecorder() {
        recorder?.stop()
        recorder = null
        pressure?.stop()
        pressure = null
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
            refresh()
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

    private fun refresh() {
        val current = activity ?: return
        val summary = store.summary(current.id)
        Recording.publish(RecordingState.Active(current.id, current.startedMs, paused, summary))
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
        const val ACTION_FINISH = "io.github.matteosmilz.stonemark.recording.FINISH"
        private const val TAG = "StonemarkTracking"

        fun send(context: Context, action: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java).setAction(action),
            )
        }
    }
}
