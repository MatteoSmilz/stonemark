package io.github.matteosmilz.stonemark.tracking.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.matteosmilz.stonemark.tracking.Activities
import io.github.matteosmilz.stonemark.tracking.Recording
import uniffi.stonemark_ffi.TrackingException

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                val found = Activities.store(app).interrupted() ?: return@Thread
                val stopped = found.lastPointMs ?: found.info.startedMs
                if (System.currentTimeMillis() - stopped <= Recording.RESUME_WITHIN_MS) {
                    RecordingNotification(app).showInterrupted(stopped)
                }
            } catch (error: TrackingException) {
                Log.e(TAG, "Registrazione interrotta non controllabile", error)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private companion object {
        const val TAG = "StonemarkTracking"
    }
}
