package io.github.matteosmilz.stonemark.tracking.history

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.ActivitySummary
import uniffi.stonemark_ffi.NearbyPlace
import uniffi.stonemark_ffi.PlaceRole
import uniffi.stonemark_ffi.SearchEngine
import uniffi.stonemark_ffi.SearchException

internal data class ActivityPlaces(val start: NearbyPlace?, val end: NearbyPlace?, val highest: NearbyPlace?) {
    fun route(): String? = when {
        start != null && end != null && start.osm == end.osm -> "${start.name} · ad anello"
        start != null && end != null -> "${start.name} → ${end.name}"
        start != null -> "Partenza: ${start.name}"
        end != null -> "Arrivo: ${end.name}"
        else -> null
    }

    companion object {
        suspend fun of(context: Context, summary: ActivitySummary): ActivityPlaces? = withContext(Dispatchers.IO) {
            val paths = searchFiles(context)
            val segments = summary.track.filter { it.lat.isNotEmpty() }
            if (paths.isEmpty() || segments.isEmpty()) return@withContext null
            try {
                SearchEngine(paths, null).use { engine ->
                    val first = segments.first()
                    val last = segments.last()
                    val highest = summary.insights.highest?.let { positionAt(summary.track, it.timeMs) }
                    ActivityPlaces(
                        start = engine.placeNear(first.lon.first(), first.lat.first(), PlaceRole.ENDPOINT),
                        end = engine.placeNear(last.lon.last(), last.lat.last(), PlaceRole.ENDPOINT),
                        highest = highest?.let { (lat, lon) -> engine.placeNear(lon, lat, PlaceRole.SUMMIT) },
                    )
                }
            } catch (error: SearchException) {
                Log.w(TAG, "Nomi dei luoghi non disponibili", error)
                null
            }
        }

        private fun searchFiles(context: Context): List<String> = ZoneDownloader.offlineRoot(context)
            .listFiles()
            .orEmpty()
            .flatMap { version ->
                File(version, "search").listFiles { file -> file.extension == "sqlite" }.orEmpty().asList()
            }
            .map { it.absolutePath }
            .sorted()

        private const val TAG = "StonemarkTracking"
    }
}
