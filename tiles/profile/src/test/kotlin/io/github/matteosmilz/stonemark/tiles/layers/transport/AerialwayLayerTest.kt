package io.github.matteosmilz.stonemark.tiles.layers.transport

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals

class AerialwayLayerTest {

    private fun aerialway(tags: Map<String, Any>) = TestFeatures.line(AerialwayLayer.NAME, tags)

    @Test
    fun `a cable car appears from zoom 11`() {
        val features = aerialway(mapOf("aerialway" to "cable_car", "name" to "Funivia"))
        assertEquals("cable_car", features[0].getAttrsAtZoom(14)["class"])
        assertEquals(11, features[0].minZoom)
    }

    @Test
    fun `all drag lifts share one class`() {
        for (type in listOf("drag_lift", "t-bar", "j-bar", "platter", "rope_tow")) {
            val features = aerialway(mapOf("aerialway" to type))
            assertEquals("drag_lift", features[0].getAttrsAtZoom(14)["class"], type)
        }
    }

    @Test
    fun `goods ropeways have their own class`() {
        val features = aerialway(mapOf("aerialway" to "goods"))
        assertEquals("goods", features[0].getAttrsAtZoom(14)["class"])
        assertEquals(13, features[0].minZoom)
    }
}
