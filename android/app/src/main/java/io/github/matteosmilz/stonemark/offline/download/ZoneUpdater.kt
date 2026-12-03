package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import java.io.File
import uniffi.stonemark_ffi.OfflineException
import uniffi.stonemark_ffi.chooseMapVersion
import uniffi.stonemark_ffi.cleanupOffline
import uniffi.stonemark_ffi.downloadedZones

object ZoneUpdater {

    suspend fun update(context: Context, client: CatalogClient, latest: Catalog): Boolean {
        val root = ZoneDownloader.offlineRoot(context).absolutePath
        val zones = downloadedZones(root)
        val missing = zones.map { it.id }.distinct().filter { id ->
            zones.none { it.id == id && it.version == latest.version }
        }
        Log.i(TAG, "aggiornamento alla ${latest.version}: ${missing.size} zone ($missing)")
        for (id in missing) {
            val zone = latest.zones.find { it.id == id }
            if (zone == null) {
                Log.w(TAG, "$id non è più nel catalogo: resta nella sua versione")
                continue
            }
            if (!ZoneDownloader.download(context, client, latest, zone)) return false
        }
        return chooseMapVersion(root, latest.version, latest.versions).version == latest.version
    }

    fun cleanup(context: Context, inUse: String, latest: String) {
        val root = ZoneDownloader.offlineRoot(context)
        try {
            val removed = cleanupOffline(root.absolutePath, inUse, latest)
            if (removed.isNotEmpty()) Log.i(TAG, "pulizia: versioni cancellate $removed")
        } catch (error: OfflineException) {
            Log.w(TAG, "pulizia non riuscita", error)
            return
        }
        val keep = downloadedZones(root.absolutePath).map { it.version }.toSet() + inUse + latest
        File(context.filesDir, "catalogs").listFiles { file -> file.extension == "json" }
            ?.filter { it.nameWithoutExtension !in keep }
            ?.forEach { it.delete() }
        File(context.cacheDir, "search").listFiles()
            ?.filter { it.isDirectory && it.name !in keep }
            ?.forEach { it.deleteRecursively() }
    }

    private const val TAG = ZoneDownloader.TAG
}
