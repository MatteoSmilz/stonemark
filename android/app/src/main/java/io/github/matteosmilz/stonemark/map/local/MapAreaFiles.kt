package io.github.matteosmilz.stonemark.map.local

import java.io.File

data class MapAreaFiles(
    val osm: File,
    val hillshade: File,
    val contours: File,
)
