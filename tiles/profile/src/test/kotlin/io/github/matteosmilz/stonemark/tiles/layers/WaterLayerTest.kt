package io.github.matteosmilz.stonemark.tiles.layers

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WaterLayerTest {

    @Test
    fun `a lake goes into the water layer`() {
        val features = TestFeatures.area(mapOf("natural" to "water"))
        assertEquals(1, features.size)
        assertEquals(WaterLayer.NAME, features[0].layer)
        assertEquals("lake", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a river area is classified as river`() {
        val features = TestFeatures.area(mapOf("natural" to "water", "water" to "river"))
        assertEquals("river", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a forest is not water`() {
        assertTrue(TestFeatures.area(mapOf("natural" to "wood")).isEmpty())
    }
}
