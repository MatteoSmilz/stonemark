package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.collection.FeatureGroup
import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PeakLayerTest {

    private fun peak(tags: Map<String, Any>) = TestFeatures.point(PeakLayer.NAME, tags)

    @Test
    fun `a named peak appears from zoom 9 with its elevation`() {
        val features = peak(mapOf("natural" to "peak", "name" to "Gran Paradiso", "ele" to "4061"))
        assertEquals(9, features[0].minZoom)
        assertEquals(4061, features[0].getAttrsAtZoom(14)["ele"])
    }

    @Test
    fun `an unnamed peak appears only from zoom 14`() {
        assertEquals(14, peak(mapOf("natural" to "peak", "ele" to "3200"))[0].minZoom)
    }

    @Test
    fun `an unnamed saddle is ignored`() {
        assertTrue(peak(mapOf("natural" to "saddle")).isEmpty())
    }

    @Test
    fun `a mountain pass is a saddle`() {
        val features = peak(mapOf("mountain_pass" to "yes", "name" to "Colle del Nivolet"))
        assertEquals(PeakLayer.SADDLE, features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a famous peak beats a higher subsidiary summit`() {
        val main = PeakLayer.importance(PeakLayer.PEAK, famous = true, prominence = null, ele = 4061)
        val subsidiary = PeakLayer.importance(PeakLayer.PEAK, famous = false, prominence = null, ele = 4090)
        assertTrue(main > subsidiary)
    }

    @Test
    fun `prominence beats elevation`() {
        val prominent = PeakLayer.importance(PeakLayer.PEAK, famous = false, prominence = 300, ele = 3000)
        val higher = PeakLayer.importance(PeakLayer.PEAK, famous = false, prominence = null, ele = 3500)
        assertTrue(prominent > higher)
    }

    @Test
    fun `any peak beats any saddle`() {
        val lowPeak = PeakLayer.importance(PeakLayer.PEAK, famous = false, prominence = null, ele = 1000)
        val famousSaddle = PeakLayer.importance(PeakLayer.SADDLE, famous = true, prominence = 500, ele = 3000)
        assertTrue(lowPeak > famousSaddle)
    }

    @Test
    fun `a peak drawn as an area is ignored`() {
        assertTrue(TestFeatures.area(PeakLayer.NAME, mapOf("natural" to "peak", "name" to "X")).isEmpty())
    }

    @Test
    fun `the highest possible importance fits in a sort key`() {
        val max = PeakLayer.importance(PeakLayer.PEAK, famous = true, prominence = 99_999, ele = 99_999)
        assertTrue(-max >= FeatureGroup.SORT_KEY_MIN, "importance $max does not fit a sort key")
    }

    @Test
    fun `a famous peak goes through the profile`() {
        val features = peak(
            mapOf(
                "natural" to "peak",
                "name" to "Gran Paradiso",
                "ele" to "4061",
                "prominence" to "1881",
                "wikidata" to "Q1372",
            ),
        )
        assertEquals(1, features.size)
        assertEquals(true, features.single().getAttrsAtZoom(14)["famous"])
    }

    @Test
    fun `a summit cross is kept`() {
        val features = TestFeatures.point(
            PeakLayer.NAME,
            mapOf(
                "natural" to "peak",
                "name" to "Monte Piana",
                "summit:cross" to "yes",
            ),
        )
        assertEquals(true, features.single().getAttrsAtZoom(14)["summit_cross"])
    }
}
