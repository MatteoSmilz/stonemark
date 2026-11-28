package io.github.matteosmilz.stonemark.offline

import android.content.Context
import android.os.SystemClock
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.Zone
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.OfflineException
import uniffi.stonemark_ffi.ZoneDownload
import uniffi.stonemark_ffi.ZoneDownloadListener
import uniffi.stonemark_ffi.ZoneFile
import uniffi.stonemark_ffi.ZoneRequest
import uniffi.stonemark_ffi.downloadedZones

object ZoneDownloader {
    const val TAG = "StonemarkOffline"
    const val SEARCH_LAYER = "search"

    fun directory(context: Context, version: String) = File(offlineRoot(context), version)

    fun offlineRoot(context: Context) = File(context.filesDir, "offline")

    fun searchIndex(context: Context, version: String, zone: Zone): File? {
        val name = zone.search?.url?.substringAfterLast('/') ?: return null
        return File(directory(context, version), "search/$name").takeIf { it.exists() }
    }

    suspend fun download(context: Context, client: CatalogClient, catalog: Catalog, zone: Zone) =
        withContext(Dispatchers.IO) {
            val files = catalog.files.map { (layer, file) ->
                ZoneFile(layer = layer, url = client.fileUrl(file).toString(), size = file.size.toULong())
            }
            val request = ZoneRequest(
                zoneId = zone.id,
                zoneName = zone.name,
                version = catalog.version,
                downloadSize = zone.downloadSize.toULong(),
                files = files,
                search = zone.search?.let { file ->
                    ZoneFile(layer = SEARCH_LAYER, url = client.fileUrl(file).toString(), size = file.size.toULong())
                },
                boundaryGeojson = zone.boundary.toString(),
                offlineRoot = offlineRoot(context).absolutePath,
            )
            val download = ZoneDownload()
            coroutineContext.job.invokeOnCompletion { download.cancel() }
            val started = SystemClock.elapsedRealtime()
            Log.i(TAG, "${zone.id}: inizio")
            try {
                download.run(request, Listener(zone.id))
                OfflineFiles.reload()
                downloadedZones(offlineRoot(context).absolutePath).forEach { entry ->
                    Log.i(TAG, "registro: ${entry.id} versione ${entry.version}, ${entry.size / MB} MB")
                }
            } catch (error: OfflineException) {
                Log.e(TAG, "${zone.id}: ${error.message}", error)
            } finally {
                download.destroy()
            }
        }

    private class Listener(private val zoneId: String) : ZoneDownloadListener {
        private var lastLayer = ""
        private var lastPercent = -1L

        override fun onProgress(layer: String, done: ULong, total: ULong) {
            val percent = (done * 100uL / total.coerceAtLeast(1uL)).toLong()
            if (layer != lastLayer || percent != lastPercent) {
                lastLayer = layer
                lastPercent = percent
                Log.d(TAG, "$zoneId $layer: $percent% (${done / MB} / ${total / MB} MB)")
            }
        }
    }

    private val MB = 1_048_576uL
}
