package io.github.matteosmilz.stonemark.map.details

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap as MapController
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point

sealed interface Elevation {
    data class Known(val meters: Int) : Elevation
    data class About(val meters: Int, val rough: Boolean) : Elevation
    data class Above(val meters: Int) : Elevation
    data class Below(val meters: Int) : Elevation
}

object ContourElevation {
    private val CONTOUR_LAYERS = arrayOf("contour", "contour-index", "contour-index-overview")
    private const val PEAK_SOURCE = "osm"
    private const val PEAK_SOURCE_LAYER = "peak"
    private const val ELEVATION = "ele"
    private const val SEARCH_METERS = 400.0
    private const val MAX_METERS = 300.0
    private const val ON_LINE_METERS = 3.0
    private const val DETAILED_ZOOM = 13.0
    private const val METERS_PER_DEGREE_LAT = 110_574.0
    private const val METERS_PER_DEGREE_LON = 111_320.0

    private data class Nearest(val distance: Double, val dx: Double, val dy: Double)

    fun estimate(map: MapController, at: LatLng): Elevation? {
        val screen = map.projection.toScreenLocation(at)
        val radius = (SEARCH_METERS / map.projection.getMetersPerPixelAtLatitude(at.latitude)).toFloat()
        val box = RectF(screen.x - radius, screen.y - radius, screen.x + radius, screen.y + radius)

        val byElevation = HashMap<Int, Nearest>()
        for (feature in map.queryRenderedFeatures(box, *CONTOUR_LAYERS)) {
            if (!feature.hasNonNullValueForProperty(ELEVATION)) continue
            val ele = feature.getNumberProperty(ELEVATION).toInt()
            for (line in lines(feature.geometry())) {
                val candidate = nearestOnLine(at, line) ?: continue
                if (byElevation[ele]?.let { candidate.distance < it.distance } != false) byElevation[ele] = candidate
            }
        }

        val (first, nearest) = byElevation.minByOrNull { it.value.distance }?.toPair() ?: return null
        if (nearest.distance > MAX_METERS) return null
        val rough = map.cameraPosition.zoom < DETAILED_ZOOM
        if (nearest.distance < ON_LINE_METERS) return Elevation.About(first, rough)

        val (second, other) = byElevation.filterKeys { it != first }.minByOrNull { it.value.distance }?.toPair()
            ?: return null
        if (opposite(nearest, other)) {
            val meters = first + (second - first) * nearest.distance / (nearest.distance + other.distance)
            return Elevation.About(meters.roundToInt(), rough)
        }
        if (second > first) return Elevation.Below(first)
        return summit(map, at, first, abs(first - second), nearest, rough) ?: Elevation.Above(first)
    }

    private fun summit(
        map: MapController,
        at: LatLng,
        contour: Int,
        interval: Int,
        toContour: Nearest,
        rough: Boolean,
    ): Elevation? {
        val source = map.style?.getSourceAs<VectorSource>(PEAK_SOURCE) ?: return null
        val (ele, toPeak) = source.querySourceFeatures(arrayOf(PEAK_SOURCE_LAYER), Expression.has(ELEVATION))
            .mapNotNull { feature ->
                val point = feature.geometry() as? Point ?: return@mapNotNull null
                val ele = feature.getNumberProperty(ELEVATION)?.toDouble() ?: return@mapNotNull null
                if (ele <= contour || ele > contour + interval * MAX_SUMMIT_INTERVALS) return@mapNotNull null
                val (dx, dy) = local(at, point)
                Pair(ele, Nearest(hypot(dx, dy), dx, dy))
            }
            .filter { (_, toPeak) -> toPeak.distance <= SEARCH_METERS }
            .minByOrNull { (_, toPeak) -> toPeak.distance }
            ?: return null
        if (toPeak.distance < ON_LINE_METERS) return Elevation.About(ele.roundToInt(), rough)
        if (!opposite(toContour, toPeak)) return null
        val meters = contour + (ele - contour) * toContour.distance / (toContour.distance + toPeak.distance)
        return Elevation.About(meters.roundToInt(), rough)
    }

    private fun opposite(a: Nearest, b: Nearest) = a.dx * b.dx + a.dy * b.dy < 0

    private fun lines(geometry: Geometry?): List<List<Point>> = when (geometry) {
        is LineString -> listOf(geometry.coordinates())
        is MultiLineString -> geometry.coordinates()
        else -> emptyList()
    }

    private fun local(at: LatLng, point: Point): Pair<Double, Double> {
        val scale = cos(Math.toRadians(at.latitude)) * METERS_PER_DEGREE_LON
        return (point.longitude() - at.longitude) * scale to (point.latitude() - at.latitude) * METERS_PER_DEGREE_LAT
    }

    private fun nearestOnLine(at: LatLng, line: List<Point>): Nearest? {
        var best: Nearest? = null
        for (index in 0 until line.size - 1) {
            val (ax, ay) = local(at, line[index])
            val (bx, by) = local(at, line[index + 1])
            val (dx, dy) = bx - ax to by - ay
            val length = dx * dx + dy * dy
            val t = if (length == 0.0) 0.0 else (-(ax * dx + ay * dy) / length).coerceIn(0.0, 1.0)
            val (px, py) = ax + t * dx to ay + t * dy
            val distance = hypot(px, py)
            if (best == null || distance < best.distance) best = Nearest(distance, px, py)
        }
        return best
    }
}

private const val MAX_SUMMIT_INTERVALS = 4
