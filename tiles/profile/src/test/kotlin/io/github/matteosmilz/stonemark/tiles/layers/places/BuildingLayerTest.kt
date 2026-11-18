package io.github.matteosmilz.stonemark.tiles.layers.places

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuildingLayerTest {

    private fun building(tags: Map<String, Any>) = TestFeatures.area(BuildingLayer.NAME, tags)

    @Test
    fun `a building appears from zoom 12 without attributes`() {
        val features = building(mapOf("building" to "house", "name" to "Casa"))
        assertEquals(BuildingLayer.MIN_ZOOM, features.single().minZoom)
        assertTrue(features.single().getAttrsAtZoom(14).isEmpty())
    }

    @Test
    fun `building no is not a building`() {
        assertTrue(building(mapOf("building" to "no")).isEmpty())
    }

    @Test
    fun `a building mapped as a point is ignored`() {
        assertTrue(TestFeatures.point(BuildingLayer.NAME, mapOf("building" to "yes")).isEmpty())
    }
}
