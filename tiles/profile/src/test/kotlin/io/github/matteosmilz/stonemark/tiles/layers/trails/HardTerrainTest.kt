package io.github.matteosmilz.stonemark.tiles.layers.trails

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.locationtech.jts.io.WKTReader

class HardTerrainTest {

    private val reader = WKTReader()
    private val scree = reader.read("POLYGON ((0 0, 10 0, 10 10, 0 10, 0 0))")
    private val terrain = HardTerrain(listOf(scree))

    @Test
    fun `a path mostly on scree is on hard terrain`() {
        assertTrue(terrain.coversMostOf(reader.read("LINESTRING (2 5, 14 5)")))
    }

    @Test
    fun `a path mostly outside is not`() {
        assertFalse(terrain.coversMostOf(reader.read("LINESTRING (8 5, 20 5)")))
    }

    @Test
    fun `no areas means no hard terrain`() {
        assertFalse(HardTerrain().coversMostOf(reader.read("LINESTRING (2 5, 4 5)")))
    }
}
