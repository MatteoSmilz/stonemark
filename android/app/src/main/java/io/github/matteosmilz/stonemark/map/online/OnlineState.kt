package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.CatalogStore
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.map.engine.MapSources
import io.github.matteosmilz.stonemark.map.engine.MapStyle
import io.github.matteosmilz.stonemark.offline.storage.OfflineFiles
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import io.github.matteosmilz.stonemark.offline.download.ZoneUpdater
import kotlin.coroutines.cancellation.CancellationException
import org.maplibre.android.maps.Style
import uniffi.stonemark_ffi.chooseMapVersion

internal const val ONLINE_TAG = "StonemarkOnline"

sealed interface OnlineState {
    data object Loading : OnlineState
    data class Ready(
        val catalog: Catalog,
        val latest: Catalog,
        val client: CatalogClient,
        val styleUrl: String,
        val style: Style.Builder,
        val saved: Boolean,
        val needsUpdate: Boolean,
    ) : OnlineState
    data class Failed(val reason: String, val noNetwork: Boolean) : OnlineState
}

internal suspend fun loadOnlineState(context: Context, source: MapSource.Online): OnlineState.Ready {
    val client = CatalogClient(source.catalogUrl)
    val store = CatalogStore(context)
    val (latest, saved) = try {
        val text = client.fetchText()
        val catalog = CatalogClient.parse(text)
        store.save(text, catalog.version)
        catalog to false
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        val text = store.loadLatest() ?: throw error
        Log.w(ONLINE_TAG, "Catalogo non raggiungibile, uso quello salvato", error)
        CatalogClient.parse(text) to true
    }
    val choice = chooseMapVersion(ZoneDownloader.offlineRoot(context).absolutePath, latest.version, latest.versions)
    val catalog = if (choice.version == latest.version) {
        latest
    } else {
        store.load(choice.version)?.let(CatalogClient::parse) ?: latest
    }
    Log.i(
        ONLINE_TAG,
        "Versione in uso ${catalog.version}" +
            (if (choice.needsUpdate) ", zone da aggiornare alla ${latest.version}" else "") +
            (if (!choice.availableOnline) ", non più pubblicata" else ""),
    )
    ZoneUpdater.cleanup(context, inUse = catalog.version, latest = latest.version)
    OfflineFiles.install(context, client, catalog)
    val (styleUrl, style) = MapStyle.inFile(context, MapSources.online(client, catalog))
    return OnlineState.Ready(catalog, latest, client, styleUrl, style, saved, choice.needsUpdate)
}
