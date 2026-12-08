package io.github.matteosmilz.stonemark.map.engine

import io.github.matteosmilz.stonemark.map.local.TestAreas

sealed interface MapSource {
    data class Local(val area: TestAreas.Area) : MapSource

    data class Online(
        val catalogUrl: String,
        val downloadZone: String? = null,
        val updateZones: Boolean = false,
        val checkUpdates: Boolean = false,
    ) : MapSource
}
