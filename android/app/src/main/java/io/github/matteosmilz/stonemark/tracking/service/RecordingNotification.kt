package io.github.matteosmilz.stonemark.tracking.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.matteosmilz.stonemark.MainActivity
import io.github.matteosmilz.stonemark.R
import io.github.matteosmilz.stonemark.tracking.history.whenAt
import java.util.Locale
import kotlin.math.roundToInt
import uniffi.stonemark_ffi.ActivityStats

class RecordingNotification(private val context: Context) {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Registrazione", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "L'escursione in registrazione"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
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

    fun clearInterrupted() = NotificationManagerCompat.from(context).cancel(INTERRUPTED_ID)

    private fun summary(stats: ActivityStats): String =
        String.format(Locale.ITALY, "%.1f km · salita %d m", stats.distanceM / 1000, stats.gainM.roundToInt())

    private fun command(action: String): PendingIntent = PendingIntent.getService(
        context,
        action.hashCode(),
        Intent(context, RecordingService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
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
    }
}
