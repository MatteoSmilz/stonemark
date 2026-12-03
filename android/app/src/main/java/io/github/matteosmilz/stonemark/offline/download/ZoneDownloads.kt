package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.offline.zones.labelPoint
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.ZoneKind

data class DownloadProgress(
    val zoneId: String,
    val name: String,
    val kind: ZoneKind,
    val boundary: String,
    val label: LatLng?,
    val done: Long,
    val total: Long,
    val running: Boolean,
)

object ZoneDownloads {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error ->
            Log.e(ZoneDownloader.TAG, "download interrotto da un errore", error)
        },
    )
    private val queue = Mutex()
    private val jobs = ConcurrentHashMap<String, Job>()

    private val mutableActive = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val active: StateFlow<Map<String, DownloadProgress>> = mutableActive.asStateFlow()

    private val mutableCompleted = MutableStateFlow(0)
    val completed: StateFlow<Int> = mutableCompleted.asStateFlow()

    fun enqueue(context: Context, client: CatalogClient, catalog: Catalog, zone: Zone) {
        if (jobs.containsKey(zone.id)) return
        val app = context.applicationContext
        set(
            zone.id,
            DownloadProgress(
                zoneId = zone.id,
                name = zone.name,
                kind = ZoneDownloader.zoneKind(zone.kind),
                boundary = zone.boundary.toString(),
                label = zone.labelPoint,
                done = 0,
                total = zone.downloadSize + (zone.search?.size ?: 0),
                running = false,
            ),
        )
        jobs[zone.id] = scope.launch {
            try {
                queue.withLock {
                    change(zone.id) { it.copy(running = true) }
                    val done = ZoneDownloader.download(app, client, catalog, zone) { bytes ->
                        change(zone.id) { it.copy(done = bytes) }
                    }
                    if (done) mutableCompleted.update { it + 1 }
                }
            } finally {
                jobs.remove(zone.id)
                mutableActive.update { it - zone.id }
            }
        }
    }

    fun cancel(zoneId: String) {
        jobs[zoneId]?.cancel()
    }

    private fun set(zoneId: String, progress: DownloadProgress) = mutableActive.update { it + (zoneId to progress) }

    private fun change(zoneId: String, edit: (DownloadProgress) -> DownloadProgress) =
        mutableActive.update { active -> active[zoneId]?.let { active + (zoneId to edit(it)) } ?: active }
}
