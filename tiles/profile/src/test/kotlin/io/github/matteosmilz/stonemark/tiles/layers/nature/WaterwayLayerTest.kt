package io.github.matteosmilz.stonemark.tiles.layers.nature

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WaterwayLayerTest {

    private fun waterway(tags: Map<String, Any>) = TestFeatures.line(WaterwayLayer.NAME, tags)

    @Test
    fun `a river appears from zoom 8`() {
        val features = waterway(mapOf("waterway" to "river", "name" to "Dora Baltea"))
        assertEquals(1, features.size)
        assertEquals(8, features[0].minZoom)
        assertEquals("Dora Baltea", features[0].getAttrsAtZoom(14)["name"])
    }

    @Test
    fun `a stream appears only from zoom 12`() {
        val features = waterway(mapOf("waterway" to "stream"))
        assertEquals(12, features[0].minZoom)
    }

    @Test
    fun `an intermittent stream is marked`() {
        val features = waterway(mapOf("waterway" to "stream", "intermittent" to "yes"))
        assertEquals(true, features[0].getAttrsAtZoom(14)["intermittent"])
    }

    @Test
    fun `a dam is not a waterway line`() {
        assertTrue(waterway(mapOf("waterway" to "dam")).isEmpty())
    }

    @Test
    fun `a stream mapped as a point is ignored`() {
        assertTrue(TestFeatures.point(WaterwayLayer.NAME, mapOf("waterway" to "stream")).isEmpty())
    }
}
