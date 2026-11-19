package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer

class ReliefLayer : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        if (!source.canBeLine()) return
        val relief = classify(source) ?: return
        features.line(NAME)
            .setMinZoom(relief.minZoom)
            .setAttr("class", relief.reliefClass)
            .setAttr("name", source.getString("name"))
    }

    private fun classify(source: SourceFeature): Relief? = when {
        source.hasTag("natural", "cliff") -> CLIFF
        source.hasTag("natural", "arete") -> ARETE
        source.hasTag("natural", "ridge") -> RIDGE
        source.hasTag("natural", "valley") -> VALLEY
        else -> null
    }

    private data class Relief(val reliefClass: String, val minZoom: Int)

    companion object {
        const val NAME = "relief"

        private val CLIFF = Relief("cliff", 13)
        private val ARETE = Relief("arete", 12)
        private val RIDGE = Relief("ridge", 12)
        private val VALLEY = Relief("valley", 12)
    }
}
