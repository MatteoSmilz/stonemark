package io.github.matteosmilz.stonemark.offline

import android.content.Context
import android.os.StatFs
import android.system.Os
import io.github.matteosmilz.stonemark.map.OnlineState
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.ZoneKind
import uniffi.stonemark_ffi.downloadedZones

enum class ZoneStatus {
    DOWNLOADED,
    NEEDS_UPDATE,
}

data class ZoneItem(
    val id: String,
    val name: String,
    val kind: ZoneKind,
    val size: Long,
    val downloadedAt: Long,
    val status: ZoneStatus,
    val boundary: String?,
    val label: LatLng?,
)

data class Storage(val used: Long, val free: Long)

object OfflineZones {

    fun load(context: Context, state: OnlineState.Ready): List<ZoneItem> {
        val entries = downloadedZones(ZoneDownloader.offlineRoot(context).absolutePath)
            .filter { it.kind != ZoneKind.OVERVIEW }
        return entries.groupBy { it.id }.map { (id, versions) ->
            val current = versions.find { it.version == state.catalog.version } ?: versions.maxBy { it.downloadedAt }
            val upToDate = state.catalog.version == state.latest.version ||
                versions.any { it.version == state.latest.version }
            ZoneItem(
                id = id,
                name = current.name,
                kind = current.kind,
                size = current.size.toLong(),
                downloadedAt = current.downloadedAt.toLong(),
                status = if (upToDate) ZoneStatus.DOWNLOADED else ZoneStatus.NEEDS_UPDATE,
                boundary = current.boundaryGeojson ?: state.catalog.zones.find { it.id == id }?.boundary?.toString(),
                label = (state.catalog.zones + state.latest.zones)
                    .firstOrNull { it.id == id }
                    ?.label
                    ?.let { (lon, lat) -> LatLng(lat, lon) },
            )
        }.sortedBy { it.name }
    }

    fun storage(context: Context): Storage {
        val used = ZoneDownloader.offlineRoot(context).walkTopDown()
            .filter { it.isFile }
            .sumOf { Os.stat(it.path).st_blocks * BLOCK_SIZE }
        return Storage(used = used, free = StatFs(context.filesDir.path).availableBytes)
    }

    private const val BLOCK_SIZE = 512L
}
