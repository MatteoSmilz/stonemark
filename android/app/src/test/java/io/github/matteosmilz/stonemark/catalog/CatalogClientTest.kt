package io.github.matteosmilz.stonemark.catalog

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CatalogClientTest {

    private val sample = """
        {"schema":1,"version":"2026-11-24",
         "files":{"osm":{"url":"2026-11-24/osm.pmtiles","size":17537784,"sha256":"af2f"}},
         "zones":[{"id":"valle-d-aosta","name":"Valle d'Aosta","bounds":[6.8,45.46,7.94,45.99],
                   "boundary":{"type":"Polygon","coordinates":[]},"download_size":63000000,
                   "something_new":true}],
         "attribution":["© OpenStreetMap contributors (ODbL)"]}
    """.trimIndent()

    @Test
    fun `a catalog is read, ignoring unknown fields`() {
        val catalog = CatalogClient.parse(sample)
        assertEquals("2026-11-24", catalog.version)
        assertEquals(63_000_000L, catalog.zones.single().downloadSize)
    }

    @Test
    fun `file urls are resolved against the catalog url`() {
        val client = CatalogClient("http://localhost:8080/catalog.json")
        val osm = CatalogClient.parse(sample).files.getValue("osm")
        assertEquals("http://localhost:8080/2026-11-24/osm.pmtiles", client.fileUrl(osm).toString())
    }

    @Test
    fun `an unsupported schema is rejected`() {
        assertThrows(IOException::class.java) {
            CatalogClient.parse(sample.replace("\"schema\":1", "\"schema\":2"))
        }
    }
}
