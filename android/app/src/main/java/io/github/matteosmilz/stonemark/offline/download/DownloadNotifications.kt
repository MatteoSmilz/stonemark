package io.github.matteosmilz.stonemark.offline.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import io.github.matteosmilz.stonemark.MainActivity
import io.github.matteosmilz.stonemark.R

class DownloadNotifications(private val context: Context) {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Download delle mappe", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "L'avanzamento delle zone offline che si stanno scaricando"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    fun foregroundInfo(zoneId: String, name: String, progress: Float?, cancel: PendingIntent): ForegroundInfo {
        val percent = ((progress ?: 0f) * 100).toInt()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle(if (progress == null) "In attesa: $name" else "Scarico $name")
            .setContentText(if (progress == null) "Parte dopo le altre zone" else "$percent%")
            .setProgress(100, percent, progress == null)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .addAction(0, "Annulla", cancel)
            .build()
        val id = notificationId(zoneId)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    fun completed(zoneId: String, name: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("$name è pronta senza rete")
            .setContentText("Mappa, rilievo, curve e ricerca, anche in modalità aereo")
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        try {
            manager.notify(notificationId(zoneId) + DONE_OFFSET, notification)
        } catch (_: SecurityException) {
        }
    }

    fun updated(versionDate: String) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("Mappe aggiornate al $versionDate")
            .setContentText("Le tue zone offline hanno i dati più recenti")
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        try {
            manager.notify(UPDATED_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notificationId(zoneId: String) = NOTIFICATION_BASE + (zoneId.hashCode() and 0xFFFF)

    private companion object {
        private const val CHANNEL = "zone-downloads_v2"
        private const val OLD_CHANNEL = "zone-downloads"
        const val NOTIFICATION_BASE = 1_000_000
        const val DONE_OFFSET = 100_000
        const val UPDATED_ID = 999_999
    }
}
