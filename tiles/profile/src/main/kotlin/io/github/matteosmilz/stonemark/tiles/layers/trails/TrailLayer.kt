package io.github.matteosmilz.stonemark.tiles.layers.trails

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging

class TrailLayer(private val hardTerrain: HardTerrain = HardTerrain()) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine() || isAbandoned(source)) return
        val routes = source.relationInfo(RouteInfo::class.java).map { it.relation() }
        val trailClass = classify(source, routes) ?: return
        val difficulty = if (trailClass == VIA_FERRATA) {
            Difficulty.VIA_FERRATA
        } else {
            Difficulty.of(source.getString("cai_scale"), source.getString("sac_scale"))
        }
        val grade = if (trailClass == PATH) grade(source, difficulty) else null
        val ref = source.getString("ref")?.trim()?.takeIf { it.isNotEmpty() }
        val numbered = routes.isNotEmpty() || ref != null
        features.line(NAME)
            .setMinZoom(minZoom(trailClass, numbered))
            .setPixelTolerance(PIXEL_TOLERANCE)
            .setAttr("class", trailClass)
            .setAttr("grade", grade?.grade?.value)
            .setAttr("numbered", if (numbered) true else null)
            .setAttr("restricted", if (isRestricted(source)) true else null)
            .setAttr("bridge", if (source.hasTag("bridge", "yes", "boardwalk")) true else null)
            .setAttrWithMinzoom("route_ref", HikingRoutes.firstRef(routes) ?: ref, LABEL_ZOOM)
            .setAttrWithMinzoom("name", source.getString("name"), DETAIL_ZOOM)
            .setAttrWithMinzoom("ref", ref, DETAIL_ZOOM)
            .setAttrWithMinzoom("difficulty", difficulty?.value, DETAIL_ZOOM)
            .setAttrWithMinzoom("difficulty_source", difficulty?.source, DETAIL_ZOOM)
            .setAttrWithMinzoom("sac_scale", source.getString("sac_scale"), DETAIL_ZOOM)
            .setAttrWithMinzoom("trail_visibility", source.getString("trail_visibility"), DETAIL_ZOOM)
            .setAttrWithMinzoom("surface", source.getString("surface"), DETAIL_ZOOM)
            .setAttrWithMinzoom("tracktype", source.getString("tracktype"), DETAIL_ZOOM)
            .setAttrWithMinzoom("via_ferrata_scale", source.getString("via_ferrata_scale"), DETAIL_ZOOM)
            .setAttrWithMinzoom("grade_estimated", grade?.estimated, DETAIL_ZOOM)
            .setAttrWithMinzoom("routes", HikingRoutes.refs(routes), DETAIL_ZOOM)
            .setAttrWithMinzoom("network", HikingRoutes.network(routes), DETAIL_ZOOM)
            .setAttrWithMinzoom("route_name", HikingRoutes.name(routes), DETAIL_ZOOM)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    private fun classify(source: SourceFeature, routes: List<RouteInfo>): String? = when {
        source.hasTag("highway", "via_ferrata") -> VIA_FERRATA
        source.hasTag("highway", "path", "bridleway") -> PATH
        source.hasTag("highway", "footway") && source.getString("footway") !in URBAN_FOOTWAYS -> PATH
        source.hasTag("highway", "track") -> TRACK
        routes.isNotEmpty() && source.hasTag("highway") -> ROAD
        else -> null
    }

    private fun minZoom(trailClass: String, numbered: Boolean): Int = when {
        trailClass == TRACK -> TRACK_MIN_ZOOM
        trailClass == PATH && !numbered -> UNNUMBERED_MIN_ZOOM
        else -> MIN_ZOOM
    }

    private fun grade(source: SourceFeature, difficulty: Difficulty.Grade?): TrailGrade.Result {
        TrailGrade.of(difficulty?.value, source.getString("trail_visibility"), source.getString("surface"))
            ?.let { return TrailGrade.Result(it, estimated = false) }
        if (hardTerrain.coversMostOf(source.latLonGeometry())) {
            return TrailGrade.Result(TrailGrade.Grade.HARD, estimated = true)
        }
        val byType = if (source.hasTag("highway", "footway", "bridleway")) {
            TrailGrade.Grade.EASY
        } else {
            TrailGrade.Grade.MEDIUM
        }
        return TrailGrade.Result(byType, estimated = true)
    }

    private fun isAbandoned(source: SourceFeature): Boolean =
        source.hasTag("disused", "yes") || source.hasTag("abandoned", "yes")

    private fun isRestricted(source: SourceFeature): Boolean {
        val foot = source.getString("foot")
        return when {
            foot in FOOT_ALLOWED -> false
            foot in DENIED -> true
            else -> source.getString("access") in DENIED
        }
    }

    companion object {
        const val NAME = "trail"
        const val PATH = "path"
        const val TRACK = "track"
        const val VIA_FERRATA = "via_ferrata"
        const val ROAD = "road"

        const val MIN_ZOOM = 11
        const val UNNUMBERED_MIN_ZOOM = 12
        const val TRACK_MIN_ZOOM = 12
        const val LABEL_ZOOM = 13
        const val DETAIL_ZOOM = 14
        private const val PIXEL_TOLERANCE = 0.25
        private val URBAN_FOOTWAYS = setOf("sidewalk", "crossing", "access_aisle", "traffic_island")

        private val DENIED = setOf("no", "private")
        private val FOOT_ALLOWED = setOf("yes", "designated", "permissive")
    }
}
