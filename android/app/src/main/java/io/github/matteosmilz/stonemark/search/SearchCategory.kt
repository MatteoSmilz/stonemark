package io.github.matteosmilz.stonemark.search

import androidx.annotation.DrawableRes
import io.github.matteosmilz.stonemark.R
import uniffi.stonemark_ffi.SearchHit

enum class SearchCategory(@DrawableRes val icon: Int) {
    SUMMIT(R.drawable.ic_mountain),
    HUT(R.drawable.ic_house),
    WATER(R.drawable.ic_droplet),
    PLACE(R.drawable.ic_building),
    TRANSPORT(R.drawable.ic_train_front),
    NATURE(R.drawable.ic_trees),
    OTHER(R.drawable.ic_map_pin);

    companion object {
        fun of(hit: SearchHit): SearchCategory = when {
            hit.layer == "peak" || hit.featureClass in setOf("ridge", "arete", "cliff") -> SUMMIT
            hit.featureClass in setOf("alpine_hut", "wilderness_hut", "farm_hut", "shelter", "camp_site") -> HUT
            hit.featureClass in setOf("spring", "drinking_water", "waterfall", "lake", "river", "stream", "canal", "sea", "bay") -> WATER
            hit.layer == "place" -> PLACE
            hit.featureClass in setOf("train_station", "lift_station", "bus_stop", "parking") -> TRANSPORT
            hit.layer == "park" || hit.featureClass in setOf("valley", "mountain_range", "glacier") -> NATURE
            else -> OTHER
        }
    }
}
