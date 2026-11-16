package io.github.matteosmilz.stonemark.tiles.layers.nature

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WaterLayerTest {

    private fun water(tags: Map<String, Any>) = TestFeatures.area(WaterLayer.NAME, tags)

    @Test
    fun `a lake goes into the water layer`() {
        val features = water(mapOf("natural" to "water"))
        assertEquals(1, features.size)
        assertEquals("lake", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a river area is classified as river`() {
        val features = water(mapOf("natural" to "water", "water" to "river"))
        assertEquals("river", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a forest is not water`() {
        assertTrue(water(mapOf("natural" to "wood")).isEmpty())
    }
}
