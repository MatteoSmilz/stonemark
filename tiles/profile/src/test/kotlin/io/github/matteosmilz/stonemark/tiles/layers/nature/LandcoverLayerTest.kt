package io.github.matteosmilz.stonemark.tiles.layers.nature

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LandcoverLayerTest {

    private fun landcover(tags: Map<String, Any>) = TestFeatures.area(LandcoverLayer.NAME, tags)

    @Test
    fun `a glacier appears from zoom 6`() {
        val features = landcover(mapOf("natural" to "glacier"))
        assertEquals(1, features.size)
        assertEquals("glacier", features[0].getAttrsAtZoom(14)["class"])
        assertEquals(6, features[0].minZoom)
    }

    @Test
    fun `forest and wood are the same class`() {
        val forest = landcover(mapOf("landuse" to "forest"))
        val wood = landcover(mapOf("natural" to "wood"))
        assertEquals(forest[0].getAttrsAtZoom(14)["class"], wood[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `scree is not rock`() {
        assertEquals("scree", landcover(mapOf("natural" to "scree"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `urban grass appears later than meadows`() {
        val grass = landcover(mapOf("landuse" to "grass"))[0]
        val meadow = landcover(mapOf("landuse" to "meadow"))[0]
        assertTrue(grass.minZoom > meadow.minZoom)
    }

    @Test
    fun `buildings are not landcover`() {
        assertTrue(landcover(mapOf("building" to "yes")).isEmpty())
    }

    @Test
    fun `residential areas are landcover`() {
        assertEquals("residential", landcover(mapOf("landuse" to "residential"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `quarries are landcover`() {
        assertEquals("quarry", landcover(mapOf("landuse" to "quarry"))[0].getAttrsAtZoom(14)["class"])
    }
}
