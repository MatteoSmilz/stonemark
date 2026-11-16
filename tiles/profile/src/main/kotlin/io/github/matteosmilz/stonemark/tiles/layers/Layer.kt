package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature

interface Layer {

    val name: String

    fun process(source: SourceFeature, features: FeatureCollector)

    fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> = items
}
