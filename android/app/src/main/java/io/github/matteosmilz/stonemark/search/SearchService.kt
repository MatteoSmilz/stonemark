package io.github.matteosmilz.stonemark.search

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.NationalIndexFile
import uniffi.stonemark_ffi.NationalSearch
import uniffi.stonemark_ffi.SearchEngine
import uniffi.stonemark_ffi.SearchException
import uniffi.stonemark_ffi.SearchHit
import uniffi.stonemark_ffi.ZoneKind
import uniffi.stonemark_ffi.downloadedZones

sealed interface SearchScope {
    data object Everywhere : SearchScope

    data class Zones(val names: List<String>, val reason: Reason) : SearchScope

    enum class Reason {
        SEARCHING_EVERYWHERE,
        OFFLINE,
        NEEDS_MORE_LETTERS,
        UNAVAILABLE,
    }
}

data class SearchResults(val hits: List<SearchHit>, val scope: SearchScope)

class SearchService(
    private val context: Context,
    private val client: CatalogClient,
    private val catalog: Catalog,
    private val offline: Boolean,
) {
    private val lock = Mutex()
    private var engine: SearchEngine? = null
    private var enginePaths: List<String>? = null
    val areaName: String = catalog.zones.find { it.kind == "overview" }?.name ?: "l'area"

    init {
        File(context.cacheDir, "search").deleteRecursively()
    }

    private val national: NationalIndexFile? =
        catalog.searchNational?.takeIf { !offline }?.let { file ->
            NationalIndexFile(
                url = client.fileUrl(file).toString(),
                cacheDir = File(context.cacheDir, "search-national/${catalog.version}").absolutePath,
            )
        }

    suspend fun searchLocal(text: String, near: LatLng?): SearchResults =
        run(text, near) { engine, lon, lat -> engine.search(text, lon, lat, LIMIT.toUInt()) }

    suspend fun search(text: String, near: LatLng?): SearchResults =
        run(text, near) { engine, lon, lat -> engine.searchAll(text, lon, lat, LIMIT.toUInt()) }

    suspend fun classLabel(featureClass: String): String? = withContext(Dispatchers.IO) {
        lock.withLock { engine()?.classLabel(featureClass) }
    }

    private suspend fun run(
        text: String,
        near: LatLng?,
        call: (SearchEngine, Double?, Double?) -> uniffi.stonemark_ffi.SearchResults,
    ): SearchResults = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext SearchResults(emptyList(), SearchScope.Everywhere)
        lock.withLock {
            val current = engine() ?: return@withLock SearchResults(emptyList(), scope(NationalSearch.NotUsed))
            try {
                val results = call(current, near?.longitude, near?.latitude)
                SearchResults(results.hits, scope(results.national))
            } catch (error: SearchException) {
                Log.w(TAG, "Ricerca non riuscita", error)
                SearchResults(emptyList(), scope(NationalSearch.NotUsed))
            }
        }
    }

    private fun scope(national: NationalSearch): SearchScope {
        if (national is NationalSearch.Searched) return SearchScope.Everywhere
        val reason = when {
            national is NationalSearch.NeedsMoreLetters -> SearchScope.Reason.NEEDS_MORE_LETTERS
            national is NationalSearch.Unavailable -> SearchScope.Reason.UNAVAILABLE
            this.national == null -> SearchScope.Reason.OFFLINE
            else -> SearchScope.Reason.SEARCHING_EVERYWHERE
        }
        return SearchScope.Zones(zoneNames(), reason)
    }

    private fun engine(): SearchEngine? {
        val paths = searchDir().listFiles { file -> file.extension == "sqlite" }
            .orEmpty()
            .map { it.absolutePath }
            .sorted()
        if (paths == enginePaths) return engine
        engine?.close()
        engine = null
        enginePaths = paths
        if (paths.isEmpty() && national == null) return null
        engine = try {
            SearchEngine(paths, national)
        } catch (error: SearchException) {
            Log.w(TAG, "Indici di ricerca illeggibili: $paths", error)
            null
        }
        return engine
    }

    private fun searchDir() = File(ZoneDownloader.offlineRoot(context), "${catalog.version}/search")

    private fun zoneNames(): List<String> =
        downloadedZones(ZoneDownloader.offlineRoot(context).absolutePath)
            .filter { it.version == catalog.version && it.kind != ZoneKind.OVERVIEW }
            .map { it.name }
            .distinct()
            .sorted()

    companion object {
        private const val TAG = "StonemarkSearch"
        private const val LIMIT = 20

        fun zoomFor(hit: SearchHit): Double = when (hit.featureClass) {
            "city" -> 11.0
            "town", "mountain_range", "national_park", "regional_park", "sea" -> 12.0
            "village", "lake", "glacier", "valley", "river" -> 13.0
            "alpine_hut", "wilderness_hut", "farm_hut", "shelter", "spring", "drinking_water", "chapel",
            "shrine", "ruins", "cave", "waterfall", "ford", "parking", "camp_site" -> 15.0
            else -> 14.0
        }
    }
}
