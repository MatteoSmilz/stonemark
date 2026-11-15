package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.TestUtils
import com.onthegomap.planetiler.reader.SimpleFeature
import io.github.matteosmilz.stonemark.tiles.StonemarkProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WaterLayerTest {

    private val profile = StonemarkProfile()

    private fun process(tags: Map<String, Any>) =
        TestUtils.processSourceFeature(SimpleFeature.create(TestUtils.rectangle(0.0, 0.1), tags), profile)

    @Test
    fun `a lake goes into the water layer`() {
        val features = process(mapOf("natural" to "water"))
        assertEquals(1, features.size)
        assertEquals(WaterLayer.NAME, features[0].layer)
        assertEquals("lake", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a river area is classified as river`() {
        val features = process(mapOf("natural" to "water", "water" to "river"))
        assertEquals("river", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a forest is not water`() {
        assertTrue(process(mapOf("natural" to "wood")).isEmpty())
    }
}
