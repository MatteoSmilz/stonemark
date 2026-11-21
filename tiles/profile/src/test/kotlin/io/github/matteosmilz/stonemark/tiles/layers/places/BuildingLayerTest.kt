package io.github.matteosmilz.stonemark.tiles.layers.places

import com.onthegomap.planetiler.TestUtils
import com.onthegomap.planetiler.reader.SimpleFeature
import io.github.matteosmilz.stonemark.tiles.StonemarkProfile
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
    private fun tinyBuilding(profile: StonemarkProfile) = TestUtils.processSourceFeature(
        SimpleFeature.create(TestUtils.rectangle(0.05, 0.05, 0.05002, 0.05002), mapOf("building" to "garage")),
        profile,
    ).filter { it.layer == BuildingLayer.NAME }

    @Test
    fun `a small building in a village needs one pixel at zoom 14`() {
        val village = StonemarkProfile(settlements = Settlements().apply { add("village", 0.05, 0.05) })
        val feature = tinyBuilding(village).single()
        assertEquals(BuildingLayer.MIN_PIXEL_SIZE_IN_VILLAGES, feature.getMinPixelSizeAtZoom(14))
    }

    @Test
    fun `a small building outside villages keeps the default size`() {
        val feature = tinyBuilding(StonemarkProfile()).single()
        assertTrue(feature.getMinPixelSizeAtZoom(14) < BuildingLayer.MIN_PIXEL_SIZE_IN_VILLAGES)
    }

}
