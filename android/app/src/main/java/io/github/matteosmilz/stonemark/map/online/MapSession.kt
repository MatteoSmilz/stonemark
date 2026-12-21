package io.github.matteosmilz.stonemark.map.online

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.map.engine.MapSource
import io.github.matteosmilz.stonemark.offline.download.AutoUpdates
import io.github.matteosmilz.stonemark.offline.download.Overview
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import io.github.matteosmilz.stonemark.offline.download.ZoneUpdater
import io.github.matteosmilz.stonemark.util.Connectivity
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import uniffi.stonemark_ffi.chooseMapVersion
import uniffi.stonemark_ffi.downloadedZones

class MapSession(private val context: Context, val source: MapSource.Online) {
    private val mutableState = MutableStateFlow<OnlineState>(OnlineState.Loading)
    val state: StateFlow<OnlineState> = mutableState.asStateFlow()

    private val mutableRetrying = MutableStateFlow(false)
    val retrying: StateFlow<Boolean> = mutableRetrying.asStateFlow()

    var camera: CameraPosition? = null

    private var onZonesUpdated: () -> Unit = {}
    private val attempts = Mutex()

    suspend fun load(onZonesUpdated: () -> Unit) {
        this.onZonesUpdated = onZonesUpdated
        attempt()
    }

    suspend fun retry() {
        if (state.value !is OnlineState.Failed) return
        mutableRetrying.value = true
        try {
            attempt()
        } finally {
            mutableRetrying.value = false
        }
    }

    private suspend fun attempt() {
        if (!attempts.tryLock()) return
        try {
            val ready = try {
                loadOnlineState(context, source)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(ONLINE_TAG, "Catalogo non disponibile da ${source.catalogUrl}", error)
                fail(error.message ?: error.javaClass.simpleName)
                return
            }
            if (ready.saved && !hasOfflineMaps()) {
                Log.w(ONLINE_TAG, "Catalogo salvato ma nessuna mappa scaricata, e il server non risponde")
                fail("nessuna mappa scaricata")
                return
            }
            mutableState.value = ready
            if (!ready.saved) startupTasks(ready, onZonesUpdated)
        } finally {
            attempts.unlock()
        }
    }

    private fun fail(reason: String) {
        mutableState.value = OnlineState.Failed(reason, noNetwork = !Connectivity.isAvailable(context))
    }

    private suspend fun hasOfflineMaps(): Boolean = withContext(Dispatchers.IO) {
        downloadedZones(ZoneDownloader.offlineRoot(context).absolutePath).isNotEmpty()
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
