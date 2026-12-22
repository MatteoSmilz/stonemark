package io.github.matteosmilz.stonemark.tracking.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.matteosmilz.stonemark.MainActivity
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.tracking.Recording
import io.github.matteosmilz.stonemark.tracking.history.clockTime
import io.github.matteosmilz.stonemark.tracking.history.whenAt
import java.util.Locale
import kotlin.math.roundToInt
import uniffi.stonemark_ffi.ActivityStats

class RecordingNotification(private val context: Context) {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(
                ALERTS_CHANNEL,
                "Avvisi della registrazione",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Una registrazione dimenticata: in auto, o ripartiti durante una pausa"
                enableVibration(true)
            },
        )
    }

    fun build(startedMs: Long, paused: Boolean, stats: ActivityStats?): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_footprints)
            .setContentTitle(if (paused) "Registrazione in pausa" else "Registrazione in corso")
            .setContentText(stats?.let(::summary) ?: "In attesa del GPS")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp())
            .addAction(
                0,
                if (paused) "Riprendi" else "Pausa",
                command(if (paused) RecordingService.ACTION_RESUME else RecordingService.ACTION_PAUSE),
            )
        if (!paused) builder.setUsesChronometer(true).setShowWhen(true).setWhen(startedMs)
        return builder.build()
    }

    fun update(startedMs: Long, paused: Boolean, stats: ActivityStats?) {
        try {
            NotificationManagerCompat.from(context).notify(ID, build(startedMs, paused, stats))
        } catch (_: SecurityException) {
        }
    }

    fun showInterrupted(stoppedMs: Long) {
        val shown = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_footprints)
            .setContentTitle("Registrazione interrotta")
            .setContentText("Si è fermata ${whenAt(stoppedMs)}: tocca per riprendere")
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(INTERRUPTED_ID, shown)
        } catch (_: SecurityException) {
        }
    }

    fun driving(sinceMs: Long) = alert(
        "Sembri in auto",
        "Ti muovi veloce dalle ${clockTime(sinceMs)}. Terminare l'escursione?",
        NotificationCompat.Action(0, "Termina…", openToFinishDriving(sinceMs)),
        NotificationCompat.Action(0, "Continua", command(RecordingService.ACTION_IGNORE_DRIVING)),
    )

    fun walkingInPause(sinceMs: Long) = alert(
        "Ti sei dimenticato di riprendere?",
        "La registrazione è in pausa, ma ti muovi dalle ${clockTime(sinceMs)}. " +
            "Riprendere da allora, da adesso, o restare in pausa?",
        NotificationCompat.Action(
            0,
            "Dalle ${clockTime(sinceMs)}",
            command(RecordingService.ACTION_RESUME_FROM, sinceMs),
        ),
        NotificationCompat.Action(0, "Da adesso", command(RecordingService.ACTION_RESUME)),
        NotificationCompat.Action(0, "Non riprendere", command(RecordingService.ACTION_STAY_PAUSED)),
    )
    fun drivingInPause() = alert(
        "In pausa e in auto",
        "Terminare l'escursione? Finirà dove l'hai messa in pausa.",
        NotificationCompat.Action(0, "Termina", command(RecordingService.ACTION_FINISH)),
        NotificationCompat.Action(0, "Ignora", command(RecordingService.ACTION_IGNORE_DRIVING)),
    )

    fun startForeground(service: Service, startedMs: Long, paused: Boolean): Boolean = try {
        val shown = build(startedMs, paused, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            service.startForeground(ID, shown, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            service.startForeground(ID, shown)
        }
        true
    } catch (error: Exception) {
        Log.e("StonemarkTracking", "Il servizio non può andare in primo piano", error)
        false
    }

    fun clearAlert() = NotificationManagerCompat.from(context).cancel(ALERT_ID)

    private fun alert(title: String, text: String, vararg actions: NotificationCompat.Action) {
        val builder = NotificationCompat.Builder(context, ALERTS_CHANNEL)
            .setSmallIcon(R.drawable.ic_footprints)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp())
            .setAutoCancel(true)
        actions.forEach(builder::addAction)
        try {
            NotificationManagerCompat.from(context).notify(ALERT_ID, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun openToFinishDriving(sinceMs: Long): PendingIntent = PendingIntent.getActivity(
        context,
        1,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(Recording.EXTRA_DRIVING_SINCE, sinceMs),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun clearInterrupted() = NotificationManagerCompat.from(context).cancel(INTERRUPTED_ID)

    private fun summary(stats: ActivityStats): String =
        String.format(Locale.ITALY, "%.1f km · salita %d m", stats.distanceM / 1000, stats.gainM.roundToInt())

    private fun command(action: String, timeMs: Long = 0): PendingIntent = PendingIntent.getService(
        context,
        action.hashCode(),
        Intent(context, RecordingService::class.java)
            .setAction(action)
            .putExtra(RecordingService.EXTRA_TIME, timeMs),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ID = 2_000_000
        private const val CHANNEL = "recording_v2"
        private const val OLD_CHANNEL = "recording"
        private const val INTERRUPTED_ID = ID + 1
        private const val ALERT_ID = ID + 2
        private const val ALERTS_CHANNEL = "recording_alerts"
    }
}
