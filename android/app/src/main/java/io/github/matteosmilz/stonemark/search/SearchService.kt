package io.github.matteosmilz.stonemark.search

import android.content.Context
import android.util.Log
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import uniffi.stonemark_ffi.SearchEngine
import uniffi.stonemark_ffi.SearchException
import uniffi.stonemark_ffi.SearchHit

class SearchService(
    private val context: Context,
    private val client: CatalogClient,
    private val catalog: Catalog,
    private val offline: Boolean,
    private val http: OkHttpClient = OkHttpClient(),
) {
    private val lock = Mutex()
    private var engine: SearchEngine? = null
    private var enginePaths: List<String> = emptyList()

    suspend fun search(text: String, center: LatLng, visible: LatLngBounds): List<SearchHit> =
        withContext(Dispatchers.IO) {
            if (text.isBlank()) return@withContext emptyList()
            lock.withLock {
                val current = engineFor(indexes(visible)) ?: return@withLock emptyList()
                try {
                    current.search(text, center.longitude, center.latitude, LIMIT.toUInt())
                } catch (error: SearchException) {
                    Log.w(TAG, "Ricerca non riuscita", error)
                    emptyList()
                }
            }
        }

    private fun indexes(visible: LatLngBounds): List<File> {
        val downloaded = catalog.zones.mapNotNull { ZoneDownloader.searchIndex(context, catalog.version, it) }
        if (offline) return downloaded
        val online = catalog.zones
            .filter { it.search != null && ZoneDownloader.searchIndex(context, catalog.version, it) == null }
            .filter { overlaps(it, visible) }
            .mapNotNull { cachedIndex(it) }
        return downloaded + online
    }

    private fun engineFor(files: List<File>): SearchEngine? {
        val paths = files.map { it.absolutePath }.sorted()
        if (paths == enginePaths && engine != null) return engine
        engine?.destroy()
        engine = null
        enginePaths = paths
        if (paths.isEmpty()) return null
        engine = try {
            SearchEngine(paths)
        } catch (error: SearchException) {
            Log.w(TAG, "Indici di ricerca illeggibili: $paths", error)
            null
        }
        return engine
    }

    private fun cachedIndex(zone: Zone): File? {
        val file = zone.search ?: return null
        val target = File(context.cacheDir, "search/${catalog.version}/${file.url.substringAfterLast('/')}")
        if (target.exists() && target.length() == file.size) return target
        return try {
            download(client.fileUrl(file).toString(), file.size, target)
            target
        } catch (error: IOException) {
            Log.w(TAG, "Indice di ricerca di ${zone.id} non scaricato", error)
            null
        }
    }

    private fun download(url: String, size: Long, target: File) {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.tmp")
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("risposta vuota")
            temporary.outputStream().use { output -> body.byteStream().copyTo(output) }
        }
        if (temporary.length() != size) {
            temporary.delete()
            throw IOException("${temporary.length()} byte invece di $size")
        }
        temporary.renameTo(target)
    }

    private fun overlaps(zone: Zone, visible: LatLngBounds): Boolean {
        val (west, south, east, north) = zone.bounds
        return west <= visible.longitudeEast && east >= visible.longitudeWest &&
            south <= visible.latitudeNorth && north >= visible.latitudeSouth
    }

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
