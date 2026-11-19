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
        features.line(NAME)
            .setMinZoom(if (trailClass == TRACK) TRACK_MIN_ZOOM else MIN_ZOOM)
            .setAttr("class", trailClass)
            .setAttr("name", source.getString("name"))
            .setAttr("ref", source.getString("ref"))
            .setAttr("difficulty", difficulty?.value)
            .setAttr("difficulty_source", difficulty?.source)
            .setAttr("sac_scale", source.getString("sac_scale"))
            .setAttr("trail_visibility", source.getString("trail_visibility"))
            .setAttr("surface", source.getString("surface"))
            .setAttr("tracktype", source.getString("tracktype"))
            .setAttr("via_ferrata_scale", source.getString("via_ferrata_scale"))
            .setAttr("grade", grade?.grade?.value)
            .setAttr("grade_estimated", grade?.estimated)
            .setAttr("restricted", if (isRestricted(source)) true else null)
            .setAttr("bridge", if (source.hasTag("bridge", "yes", "boardwalk")) true else null)
            .setAttr("routes", HikingRoutes.refs(routes))
            .setAttr("route_ref", HikingRoutes.firstRef(routes))
            .setAttr("network", HikingRoutes.network(routes))
            .setAttr("route_name", HikingRoutes.name(routes))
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
        const val TRACK_MIN_ZOOM = 12

        private val URBAN_FOOTWAYS = setOf("sidewalk", "crossing", "access_aisle", "traffic_island")

        private val DENIED = setOf("no", "private")
        private val FOOT_ALLOWED = setOf("yes", "designated", "permissive")
    }
}
