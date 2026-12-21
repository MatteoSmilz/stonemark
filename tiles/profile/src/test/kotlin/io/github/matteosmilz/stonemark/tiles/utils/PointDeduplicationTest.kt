package io.github.matteosmilz.stonemark.tiles.utils

import com.onthegomap.planetiler.VectorTile
import kotlin.test.Test
import kotlin.test.assertEquals
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory

class PointDeduplicationTest {

    private fun tilePoint(attrs: Map<String, Any>, x: Double, y: Double) = VectorTile.Feature(
        "test",
        1,
        VectorTile.encodeGeometry(GeometryFactory().createPoint(Coordinate(x, y))),
        attrs,
    )

    private fun byClassAndName(item: VectorTile.Feature): Any? =
        item.tags()["name"]?.let { name -> item.tags()["class"] to name }

    @Test
    fun `a hut mapped as a point and as a building becomes one`() {
        val node = tilePoint(mapOf("class" to "alpine_hut", "name" to "Rifugio Brioschi"), 100.0, 100.0)
        val building = tilePoint(mapOf("class" to "alpine_hut", "name" to "Rifugio Brioschi"), 103.0, 101.0)
        assertEquals(
            listOf(node),
            PointDeduplication.dropDuplicates(listOf(node, building), 14, 150.0, ::byClassAndName),
        )
    }

    @Test
    fun `same name but different class are both kept`() {
        val hut = tilePoint(mapOf("class" to "alpine_hut", "name" to "Lavaredo"), 100.0, 100.0)
        val fountain = tilePoint(mapOf("class" to "drinking_water", "name" to "Lavaredo"), 101.0, 100.0)
        assertEquals(2, PointDeduplication.dropDuplicates(listOf(hut, fountain), 14, 150.0, ::byClassAndName).size)
    }

    @Test
    fun `unnamed points are never duplicates`() {
        val a = tilePoint(mapOf("class" to "spring"), 100.0, 100.0)
        val b = tilePoint(mapOf("class" to "spring"), 100.0, 100.0)
        assertEquals(2, PointDeduplication.dropDuplicates(listOf(a, b), 14, 150.0, ::byClassAndName).size)
    }

    @Test
    fun `a pixel at zoom 14 is a few metres`() {
        assertEquals(6.8, PointDeduplication.metersPerPixel(14), 0.2)
    }
}
