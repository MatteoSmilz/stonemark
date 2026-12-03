package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import uniffi.stonemark_ffi.ZoneKind
import uniffi.stonemark_ffi.downloadedZones

object Overview {
    const val KIND = "overview"

    suspend fun ensure(context: Context, client: CatalogClient, catalog: Catalog) {
        val zone = catalog.zones.find { it.kind == KIND } ?: return
        val root = ZoneDownloader.offlineRoot(context).absolutePath
        val present = downloadedZones(root).any { it.kind == ZoneKind.OVERVIEW && it.version == catalog.version }
        if (present) return
        Log.i(ZoneDownloader.TAG, "panoramica: scarico ${zone.downloadSize / 1_048_576} MB")
        ZoneDownloader.download(context, client, catalog, zone)
    }
}
