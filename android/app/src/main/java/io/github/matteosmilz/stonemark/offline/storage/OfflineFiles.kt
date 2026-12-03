package io.github.matteosmilz.stonemark.offline.storage

import android.content.Context
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil
import uniffi.stonemark_ffi.OfflineStore

object OfflineFiles {
    @Volatile
    private var store: OfflineStore? = null

    fun install(context: Context, client: CatalogClient, catalog: Catalog) {
        MapLibre.getInstance(context.applicationContext)
        val newStore = OfflineStore(ZoneDownloader.directory(context, catalog.version).absolutePath)
        val files = catalog.files.values.associate { file ->
            val url = client.fileUrl(file)
            url.toString() to url.pathSegments.last()
        }
        val http = OkHttpClient.Builder().addInterceptor(OfflineInterceptor(files, newStore)).build()
        HttpRequestUtil.setOkHttpClient(http)
        MapLibre.setConnected(true)
        store = newStore
    }

    fun reload() {
        store?.reload()
    }
}
