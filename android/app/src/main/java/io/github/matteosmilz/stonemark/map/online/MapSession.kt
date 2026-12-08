package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.offline.download.AutoUpdates
import io.github.matteosmilz.stonemark.offline.download.Overview
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import io.github.matteosmilz.stonemark.offline.download.ZoneUpdater
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import uniffi.stonemark_ffi.chooseMapVersion

class MapSession(private val context: Context, val source: MapSource.Online) {
    private val mutableState = MutableStateFlow<OnlineState>(OnlineState.Loading)
    val state: StateFlow<OnlineState> = mutableState.asStateFlow()

    var camera: CameraPosition? = null

    suspend fun load(onZonesUpdated: () -> Unit) {
        val ready = try {
            loadOnlineState(context, source)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(ONLINE_TAG, "Catalogo non disponibile da ${source.catalogUrl}", error)
            mutableState.value = OnlineState.Failed(error.message ?: error.javaClass.simpleName)
            return
        }
        mutableState.value = ready
        if (!ready.saved) startupTasks(ready, onZonesUpdated)
    }

    private suspend fun startupTasks(state: OnlineState.Ready, onZonesUpdated: () -> Unit) {
        Overview.ensure(context, state.client, state.catalog)
        if (source.checkUpdates) AutoUpdates.checkNow(context)
        val zoneId = source.downloadZone
        if (zoneId != null) {
            val zone = state.catalog.zones.find { it.id == zoneId }
            if (zone == null) {
                Log.e(ZoneDownloader.TAG, "Zona $zoneId non presente nel catalogo")
            } else {
                ZoneDownloader.download(context, state.client, state.catalog, zone)
            }
        }
        if (source.updateZones && state.catalog.version != state.latest.version) {
            if (ZoneUpdater.update(context, state.client, state.latest)) {
                Log.i(ONLINE_TAG, "Zone aggiornate alla ${state.latest.version}: ricarico l'app")
                onZonesUpdated()
            } else {
                Log.w(ONLINE_TAG, "Aggiornamento non completo: resta la versione ${state.catalog.version}")
            }
        }
    }

    suspend fun refreshIfUpdated() {
        val current = state.value as? OnlineState.Ready ?: return
        val root = ZoneDownloader.offlineRoot(context).absolutePath
        val choice = withContext(Dispatchers.IO) {
            chooseMapVersion(root, current.latest.version, current.latest.versions)
        }
        if (choice.version == current.catalog.version) return
        Log.i(ONLINE_TAG, "Zone passate alla versione ${choice.version}: ricarico la mappa")
        mutableState.value = loadOnlineState(context, source)
    }
}
