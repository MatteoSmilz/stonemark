package io.github.matteosmilz.stonemark.offline.zones

import android.content.Context
import android.os.StatFs
import android.system.Os
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.map.online.OnlineState
import io.github.matteosmilz.stonemark.offline.download.DownloadProgress
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import org.maplibre.android.geometry.LatLng
import uniffi.stonemark_ffi.ZoneKind
import uniffi.stonemark_ffi.downloadedZones

enum class ZoneStatus {
    DOWNLOADED,
    NEEDS_UPDATE,
    DOWNLOADING,
    QUEUED,
    WAITING_WIFI,
    AVAILABLE,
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
    val progress: Float? = null,
)

data class Storage(val used: Long, val free: Long)

data class PendingUpdate(val version: String, val zones: List<Zone>, val size: Long) {
    val visibleCount get() = zones.count { it.kind != "overview" }
}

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
                label = (state.catalog.zones + state.latest.zones).firstOrNull { it.id == id }?.labelPoint
                    ?: DrawnAreas.find(context, id)?.toZone()?.labelPoint,
            )
        }.sortedBy { it.name }
    }

    fun storage(context: Context): Storage {
        val used = ZoneDownloader.offlineRoot(context).walkTopDown()
            .filter { it.isFile }
            .sumOf { Os.stat(it.path).st_blocks * BLOCK_SIZE }
        return Storage(used = used, free = StatFs(context.filesDir.path).availableBytes)
    }

    fun pendingUpdate(context: Context, state: OnlineState.Ready): PendingUpdate? =
        if (state.catalog.version == state.latest.version) null else pendingUpdate(context, state.latest)

    fun pendingUpdate(context: Context, latest: Catalog): PendingUpdate? {
        val entries = downloadedZones(ZoneDownloader.offlineRoot(context).absolutePath)
        val ids = entries.map { it.id }.distinct()
        val missing = ids.filter { id -> entries.none { it.id == id && it.version == latest.version } }
        val zones = missing.mapNotNull { id -> ZoneLookup.find(context, latest, id)?.zone }
        if (zones.isEmpty()) return null
        return PendingUpdate(
            version = latest.version,
            zones = zones,
            size = zones.sumOf { it.downloadSize + (it.search?.size ?: 0) },
        )
    }

    fun allZonesIn(context: Context, version: String): Boolean {
        val entries = downloadedZones(ZoneDownloader.offlineRoot(context).absolutePath)
        return entries.map { it.id }.distinct().all { id -> entries.any { it.id == id && it.version == version } }
    }

    fun requiredSpace(size: Long): Long = size + size / 10 + PHONE_MARGIN

    private const val PHONE_MARGIN = 200L * 1024 * 1024
    private const val BLOCK_SIZE = 512L
}

val Zone.labelPoint: LatLng?
    get() = label?.let { (lon, lat) -> LatLng(lat, lon) }

fun withDownloads(zones: List<ZoneItem>, active: Collection<DownloadProgress>, known: List<Zone>): List<ZoneItem> {
    val running = active.mapNotNull { download ->
        val zone = known.find { it.id == download.zoneId } ?: return@mapNotNull null
        val total = zone.downloadSize + (zone.search?.size ?: 0)
        ZoneItem(
            id = zone.id,
            name = zone.name,
            kind = ZoneDownloader.zoneKind(zone.kind),
            size = total,
            downloadedAt = 0,
            status = when {
                download.running -> ZoneStatus.DOWNLOADING
                download.waitingForWifi -> ZoneStatus.WAITING_WIFI
                else -> ZoneStatus.QUEUED
            },
            boundary = zone.boundary.toString(),
            label = zone.labelPoint,
            progress = (download.done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f),
        )
    }
    val ids = running.map { it.id }.toSet()
    return (zones.filter { it.id !in ids } + running).sortedBy { it.name }
}
