package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.CatalogStore
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.offline.zones.ZoneLookup
import io.github.matteosmilz.stonemark.util.formatVersionDate

class ZoneDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val zoneId = inputData.getString(KEY_ZONE) ?: return Result.failure()
        val version = inputData.getString(KEY_VERSION) ?: return Result.failure()
        val catalog =
            CatalogStore(applicationContext).load(version)?.let(CatalogClient::parse) ?: return Result.failure()
        val resolved = ZoneLookup.find(applicationContext, catalog, zoneId) ?: return Result.failure()
        val zone = resolved.zone
        val total = zone.downloadSize + resolved.search.sumOf { it.size }

        val notifications = DownloadNotifications(applicationContext)
        val cancel = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        setForeground(notifications.foregroundInfo(zone.id, zone.name, progress = null, cancel))
        setProgress(workDataOf(KEY_RUNNING to false, KEY_DONE to 0L))

        var lastPercent = -1
        val done = ZoneDownloader.download(
            applicationContext,
            CatalogClient(BuildConfig.CATALOG_URL),
            catalog,
            zone,
            search = resolved.search,
            onStarted = {
                setProgressAsync(workDataOf(KEY_RUNNING to true, KEY_DONE to 0L))
                setForegroundAsync(notifications.foregroundInfo(zone.id, zone.name, 0f, cancel))
            },
            onProgress = { bytes ->
                val fraction = (bytes.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
                val percent = (fraction * 100).toInt()
                if (percent != lastPercent) {
                    lastPercent = percent
                    setProgressAsync(workDataOf(KEY_RUNNING to true, KEY_DONE to bytes))
                    setForegroundAsync(notifications.foregroundInfo(zone.id, zone.name, fraction, cancel))
                }
            },
        )
        if (!done) return Result.retry()
        if (!inputData.getBoolean(KEY_UPDATE, false)) {
            notifications.completed(zone.id, zone.name)
        } else if (OfflineZones.allZonesIn(applicationContext, version)) {
            notifications.updated(formatVersionDate(version))
        }
        return Result.success()
    }

    companion object {
        const val KEY_ZONE = "zone"
        const val KEY_VERSION = "version"
        const val KEY_RUNNING = "running"
        const val KEY_DONE = "done"
        const val KEY_UPDATE = "update"
    }
}
