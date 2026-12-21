package io.github.matteosmilz.stonemark.tiles.layers.boundaries

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoundaryLayerTest {

    private fun boundary(tags: Map<String, Any>, vararg levels: Int) = TestFeatures.lineInRelations(
        BoundaryLayer.NAME,
        tags,
        levels.mapIndexed { i, level ->
            BoundaryInfo(i.toLong(), level)
        },
    )

    @Test
    fun `a country border is visible from zoom 0`() {
        val features = boundary(emptyMap(), Boundaries.COUNTRY)
        assertEquals("country", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(0, features.single().minZoom)
    }

    @Test
    fun `a segment of both a region and a country is a country border`() {
        assertEquals(
            "country",
            boundary(emptyMap(), Boundaries.REGION, Boundaries.COUNTRY)[0].getAttrsAtZoom(14)["class"],
        )
    }

    @Test
    fun `a region border appears from zoom 7`() {
        val features = boundary(emptyMap(), Boundaries.REGION)
        assertEquals("region", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(7, features.single().minZoom)
    }

    @Test
    fun `maritime borders are not drawn`() {
        assertTrue(boundary(mapOf("maritime" to "yes"), Boundaries.COUNTRY).isEmpty())
    }

    @Test
    fun `a line in no boundary is not a border`() {
        assertTrue(TestFeatures.line(BoundaryLayer.NAME, mapOf("highway" to "path")).isEmpty())
    }
}
