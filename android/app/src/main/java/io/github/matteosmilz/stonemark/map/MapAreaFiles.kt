package io.github.matteosmilz.stonemark.map

import java.io.File

data class MapAreaFiles(
    val base: File,
    val trails: File,
    val hillshade: File,
    val contours: File,
)
