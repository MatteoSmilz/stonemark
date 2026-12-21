package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import android.os.SystemClock
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.CatalogFile
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.offline.storage.OfflineFiles
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.OfflineException
import uniffi.stonemark_ffi.ZoneDownload
import uniffi.stonemark_ffi.ZoneDownloadListener
import uniffi.stonemark_ffi.ZoneFile
import uniffi.stonemark_ffi.ZoneKind
import uniffi.stonemark_ffi.ZoneRequest
import uniffi.stonemark_ffi.pruneOffline

object ZoneDownloader {
    const val TAG = "StonemarkOffline"
    const val SEARCH_LAYER = "search"

    private val lock = Mutex()

    fun directory(context: Context, version: String) = File(offlineRoot(context), version)

    fun offlineRoot(context: Context) = File(context.filesDir, "offline")

    fun searchIndex(context: Context, version: String, zone: Zone): File? {
        val name = zone.search?.url?.substringAfterLast('/') ?: return null
        return File(directory(context, version), "search/$name").takeIf { it.exists() }
    }

    suspend fun download(
        context: Context,
        client: CatalogClient,
        catalog: Catalog,
        zone: Zone,
        search: List<CatalogFile> = listOfNotNull(zone.search),
        onStarted: () -> Unit = {},
        onProgress: (Long) -> Unit = {},
    ): Boolean = lock.withLock {
        onStarted()
        withContext(Dispatchers.IO) {
            val files = catalog.files.map { (layer, file) ->
                ZoneFile(
                    layer = layer,
                    url = client.fileUrl(file).toString(),
                    size = file.size.toULong(),
                )
            }
            val request = ZoneRequest(
                zoneId = zone.id,
                zoneName = zone.name,
                kind = zoneKind(zone.kind),
                version = catalog.version,
                downloadSize = zone.downloadSize.toULong(),
                files = files,
                search = search.map { file ->
                    val name = file.url.substringAfterLast('/')
                    ZoneFile(
                        layer = "$SEARCH_LAYER:$name",
                        url = client.fileUrl(file).toString(),
                        size = file.size.toULong(),
                    )
                },
                boundaryGeojson = zone.boundary.toString(),
                maxZoom = zone.maxZoom?.toUByte(),
                offlineRoot = offlineRoot(context).absolutePath,
            )
            val download = ZoneDownload()
            val started = SystemClock.elapsedRealtime()
            Log.i(TAG, "${zone.id}: inizio")
            try {
                coroutineScope {
                    val watcher = launch {
                        try {
                            awaitCancellation()
                        } finally {
                            download.cancel()
                        }
                    }
                    try {
                        download.run(request, Listener(zone.id, onProgress))
                    } finally {
                        watcher.cancel()
                    }
                }
                OfflineFiles.reload()
                val seconds = (SystemClock.elapsedRealtime() - started) / 1000.0
                Log.i(TAG, "${zone.id}: completata in $seconds s")
                true
            } catch (error: OfflineException.Cancelled) {
                download.destroy()
                val freed = discardPartial(context, catalog.version)
                Log.i(TAG, "${zone.id}: annullata, liberati ${freed / MB} MB")
                throw CancellationException("download annullato")
            } catch (error: OfflineException) {
                Log.e(TAG, "${zone.id}: ${error.message}", error)
                false
            } finally {
                download.destroy()
            }
        }
    }
    private class Listener(private val zoneId: String, private val onTotal: (Long) -> Unit) : ZoneDownloadListener {
        private val doneByLayer = ConcurrentHashMap<String, Long>()
        private var lastLayer = ""
        private var lastPercent = -1L

        override fun onProgress(layer: String, done: ULong, total: ULong) {
            doneByLayer[layer] = done.toLong()
            onTotal(doneByLayer.values.sum())
            val percent = (done * 100uL / total.coerceAtLeast(1uL)).toLong()
            if (layer != lastLayer || percent != lastPercent) {
                lastLayer = layer
                lastPercent = percent
                Log.d(TAG, "$zoneId $layer: $percent% (${done / MB} / ${total / MB} MB)")
            }
        }
    }
    internal fun zoneKind(kind: String) = when (kind) {
        "group" -> ZoneKind.GROUP
        "area" -> ZoneKind.AREA
        "overview" -> ZoneKind.OVERVIEW
        else -> ZoneKind.REGION
    }

    private fun discardPartial(context: Context, version: String): ULong = try {
        pruneOffline(offlineRoot(context).absolutePath, version).also { OfflineFiles.reload() }
    } catch (error: OfflineException) {
        Log.w(TAG, "Pulizia dopo l'annullamento non riuscita", error)
        0uL
    }

    suspend fun <T> exclusive(block: suspend () -> T): T = lock.withLock { block() }

    private val MB = 1_048_576uL
}
