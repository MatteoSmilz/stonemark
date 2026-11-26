package io.github.matteosmilz.stonemark.tiles.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchNamesFileTest {

    @Test
    fun `a line has every column, with dots as decimal separators and alternative names joined`() {
        val name = SearchName(
            osmType = 'n', osmId = 42, layer = "peak", featureClass = "peak",
            name = "Grivola", otherNames = listOf("Gran Becca", "La Grivola"),
            lon = 7.2577, lat = 45.5961, ele = 3969, importance = 1_000_396,
        )
        assertEquals(
            "n\t42\tpeak\tpeak\tGrivola\tGran Becca|La Grivola\t7.257700\t45.596100\t3969\t\t1000396",
            SearchNamesFile.line(name),
        )
    }

    @Test
    fun `tabs and separators inside a name do not break the columns`() {
        val name = SearchName('w', 1, "poi", "alpine_hut", "Rifugio\tSella|Nuovo", emptyList(), 7.0, 45.0)
        assertEquals("Rifugio Sella Nuovo", SearchNamesFile.line(name).split("\t")[4])
    }
}
