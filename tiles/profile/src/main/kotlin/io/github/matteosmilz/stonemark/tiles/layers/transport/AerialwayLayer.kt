package io.github.matteosmilz.stonemark.tiles.layers.transport

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.LineMerging

class AerialwayLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val aerialway = source.getString("aerialway") ?: return
        val lift = LIFTS[aerialway] ?: return
        features.line(NAME)
            .setMinZoom(lift.minZoom)
            .setAttr("class", lift.liftClass)
            .setAttr("name", source.getString("name"))
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        LineMerging.merge(items)

    private data class Lift(val liftClass: String, val minZoom: Int)

    companion object {
        const val NAME = "aerialway"

        private val DRAG_LIFT = Lift("drag_lift", 13)

        private val LIFTS = mapOf(
            "cable_car" to Lift("cable_car", 11),
            "gondola" to Lift("gondola", 11),
            "mixed_lift" to Lift("gondola", 11),
            "chair_lift" to Lift("chair_lift", 12),
            "drag_lift" to DRAG_LIFT,
            "goods" to Lift("goods", 13),
            "t-bar" to DRAG_LIFT,
            "j-bar" to DRAG_LIFT,
            "platter" to DRAG_LIFT,
            "rope_tow" to DRAG_LIFT,
        )
    }
}
