package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.FeatureMerge
import com.onthegomap.planetiler.VectorTile

object LineMerging {

    private const val MIN_LENGTH = 0.5
    private const val TOLERANCE = 0.1
    private const val BUFFER = 4.0

    fun merge(items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        FeatureMerge.mergeLineStrings(items, MIN_LENGTH, TOLERANCE, BUFFER)
}
