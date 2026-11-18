package io.github.matteosmilz.stonemark.tiles.layers.places

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.cos
import kotlin.math.hypot
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.strtree.STRtree
import kotlin.collections.get

class Settlements {

    private data class Settlement(val lon: Double, val lat: Double, val radiusMeters: Double)

    private val collected = ConcurrentLinkedQueue<Settlement>()

    private val index: STRtree by lazy {
        STRtree().also { tree ->
            for (settlement in collected) {
                tree.insert(Envelope(settlement.lon, settlement.lon, settlement.lat, settlement.lat), settlement)
            }
            tree.build()
        }
    }

    fun add(placeClass: String?, lon: Double, lat: Double) {
        val radius = RADIUS_METERS[placeClass] ?: return
        collected.add(Settlement(lon, lat, radius))
    }

    fun contains(lon: Double, lat: Double): Boolean {
        val search = Envelope(lon, lon, lat, lat)
        search.expandBy(MAX_RADIUS_METERS / metersPerLonDegree(lat), MAX_RADIUS_METERS / METERS_PER_LAT_DEGREE)
        return index.query(search).any { candidate ->
            val settlement = candidate as Settlement
            distanceMeters(lon, lat, settlement.lon, settlement.lat) <= settlement.radiusMeters
        }
    }

    companion object {
        private val RADIUS_METERS = mapOf(
            "city" to 1_500.0,
            "town" to 1_500.0,
            "village" to 600.0,
            "hamlet" to 250.0,
        )
        private val MAX_RADIUS_METERS = RADIUS_METERS.values.max()

        private const val METERS_PER_LAT_DEGREE = 111_320.0

        private fun metersPerLonDegree(lat: Double) = METERS_PER_LAT_DEGREE * cos(Math.toRadians(lat))

        internal fun distanceMeters(lon1: Double, lat1: Double, lon2: Double, lat2: Double): Double {
            val dx = (lon2 - lon1) * metersPerLonDegree((lat1 + lat2) / 2)
            val dy = (lat2 - lat1) * METERS_PER_LAT_DEGREE
            return hypot(dx, dy)
        }
    }
}
