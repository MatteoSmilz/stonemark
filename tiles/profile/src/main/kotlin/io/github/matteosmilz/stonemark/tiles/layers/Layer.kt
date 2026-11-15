package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.reader.SourceFeature

interface Layer {
    fun process(source: SourceFeature, features: FeatureCollector)
}
