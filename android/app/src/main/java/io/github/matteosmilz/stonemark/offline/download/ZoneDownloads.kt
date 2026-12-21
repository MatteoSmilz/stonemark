package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.Zone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class DownloadProgress(val zoneId: String, val done: Long, val running: Boolean, val waitingForWifi: Boolean)

object ZoneDownloads {
    private const val TAG = "zone-download"
    private const val ZONE_TAG = "zone:"
    private const val RETRY_SECONDS = 30L
    private const val WIFI_TAG = "wait-wifi"

    fun enqueue(
        context: Context,
        catalog: Catalog,
        zone: Zone,
        waitForWifi: Boolean,
        replace: Boolean = false,
        update: Boolean = false,
    ) {
        val network = if (waitForWifi) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = OneTimeWorkRequestBuilder<ZoneDownloadWorker>()
            .setInputData(
                workDataOf(
                    ZoneDownloadWorker.KEY_ZONE to zone.id,
                    ZoneDownloadWorker.KEY_VERSION to catalog.version,
                    ZoneDownloadWorker.KEY_UPDATE to update,
                ),
            )
            .setConstraints(Constraints(requiredNetworkType = network))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .addTag(ZONE_TAG + zone.id)
            .apply { if (waitForWifi) addTag(WIFI_TAG) }
            .build()
        val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName(zone.id, catalog.version), policy, request)
    }

    fun enqueueUpdate(context: Context, latest: Catalog, zones: List<Zone>, waitForWifi: Boolean) {
        for (zone in zones) {
            enqueue(context, latest, zone, waitForWifi, update = true)
        }
    }

    fun cancel(context: Context, zoneId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(ZONE_TAG + zoneId)
    }

    fun active(context: Context): Flow<Map<String, DownloadProgress>> = infos(context).map { infos ->
        infos.filter { !it.state.isFinished }.mapNotNull { info ->
            val zoneId = zoneOf(info) ?: return@mapNotNull null
            val running = info.state == WorkInfo.State.RUNNING &&
                info.progress.getBoolean(ZoneDownloadWorker.KEY_RUNNING, false)
            zoneId to DownloadProgress(
                zoneId = zoneId,
                done = info.progress.getLong(ZoneDownloadWorker.KEY_DONE, 0L),
                running = running,
                waitingForWifi = WIFI_TAG in info.tags && info.state != WorkInfo.State.RUNNING,
            )
        }.toMap()
    }

    fun completed(context: Context): Flow<Int> = infos(context).map { infos ->
        infos.count { it.state == WorkInfo.State.SUCCEEDED }
    }

    private fun infos(context: Context) = WorkManager.getInstance(context).getWorkInfosByTagFlow(TAG)

    private fun zoneOf(info: WorkInfo) = info.tags.firstOrNull { it.startsWith(ZONE_TAG) }?.removePrefix(ZONE_TAG)

    private fun uniqueName(zoneId: String, version: String) = "zone-download-$zoneId-$version"
}
