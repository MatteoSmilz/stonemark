package io.github.matteosmilz.stonemark.offline.zones

import android.content.Context
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import kotlin.math.cos
import uniffi.stonemark_ffi.AreaEstimator
import uniffi.stonemark_ffi.ZoneFile
import uniffi.stonemark_ffi.ZoneShape
import uniffi.stonemark_ffi.touchingZones

data class AreaBounds(val west: Double, val south: Double, val east: Double, val north: Double) {
    val bounds get() = listOf(west, south, east, north)
    val center get() = listOf((west + east) / 2, (south + north) / 2)

    val areaKm2: Double
        get() {
            val latitude = Math.toRadians((south + north) / 2)
            return (east - west) * KM_PER_DEGREE * cos(latitude) * (north - south) * KM_PER_DEGREE
        }

    fun geojson(): String =
        """{"type":"Polygon","coordinates":[[[$west,$south],[$east,$south],[$east,$north],[$west,$north],[$west,$south]]]}"""

    private companion object {
        const val KM_PER_DEGREE = 111.32
    }
}

data class AreaWeight(val total: Long, val download: Long, val regions: List<String>)

object AreaEstimates {
    const val MAX_AREA_KM2 = 5_000.0

    fun weigh(
        context: Context,
        estimator: AreaEstimator,
        client: CatalogClient,
        catalog: Catalog,
        area: AreaBounds,
    ): AreaWeight {
        val root = ZoneDownloader.offlineRoot(context)
        val files = catalog.files.map { (layer, file) ->
            ZoneFile(layer = layer, url = client.fileUrl(file).toString(), size = file.size.toULong())
        }
        val estimate = estimator.estimate(area.geojson(), files, root.absolutePath, catalog.version, MAX_ZOOM)

        val regions = catalog.zones.filter { it.kind == "region" }
        val touched = touchingZones(
            area.geojson(),
            regions.map { ZoneShape(id = it.id, boundaryGeojson = it.boundary.toString()) },
        )
        val searchDir = File(root, "${catalog.version}/search")
        val search = regions.filter { it.id in touched }.mapNotNull { it.search }
        val searchTotal = search.sumOf { it.size }
        val searchMissing = search.filterNot {
            File(searchDir, it.url.substringAfterLast('/')).exists()
        }.sumOf { it.size }

        return AreaWeight(
            total = estimate.total.toLong() + searchTotal,
            download = estimate.download.toLong() + searchMissing,
            regions = touched,
        )
    }

    private const val MAX_ZOOM: UByte = 14u
}
