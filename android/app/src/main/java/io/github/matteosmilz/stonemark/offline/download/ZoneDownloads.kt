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

data class DownloadProgress(
    val zoneId: String,
    val done: Long,
    val running: Boolean,
)

object ZoneDownloads {
    private const val TAG = "zone-download"
    private const val ZONE_TAG = "zone:"
    private const val RETRY_SECONDS = 30L

    fun enqueue(context: Context, catalog: Catalog, zone: Zone) {
        val request = OneTimeWorkRequestBuilder<ZoneDownloadWorker>()
            .setInputData(workDataOf(ZoneDownloadWorker.KEY_ZONE to zone.id, ZoneDownloadWorker.KEY_VERSION to catalog.version))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .addTag(ZONE_TAG + zone.id)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName(zone.id), ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context, zoneId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(zoneId))
    }

    fun active(context: Context): Flow<Map<String, DownloadProgress>> = infos(context).map { infos ->
        infos.filter { !it.state.isFinished }.mapNotNull { info ->
            val zoneId = zoneOf(info) ?: return@mapNotNull null
            val running = info.state == WorkInfo.State.RUNNING &&
                info.progress.getBoolean(ZoneDownloadWorker.KEY_RUNNING, false)
            zoneId to DownloadProgress(zoneId, info.progress.getLong(ZoneDownloadWorker.KEY_DONE, 0L), running)
        }.toMap()
    }

    fun completed(context: Context): Flow<Int> = infos(context).map { infos ->
        infos.count { it.state == WorkInfo.State.SUCCEEDED }
    }

    private fun infos(context: Context) = WorkManager.getInstance(context).getWorkInfosByTagFlow(TAG)

    private fun zoneOf(info: WorkInfo) = info.tags.firstOrNull { it.startsWith(ZONE_TAG) }?.removePrefix(ZONE_TAG)

    private fun uniqueName(zoneId: String) = "zone-download-$zoneId"
}
