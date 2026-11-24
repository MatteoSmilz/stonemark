package io.github.matteosmilz.stonemark.map

import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogClient

data class MapSources(
    val osm: String,
    val hillshade: String,
    val contours: String,
) {
    companion object {
        fun local(files: MapAreaFiles) = MapSources(
            osm = "pmtiles://file://${files.osm.absolutePath}",
            hillshade = "pmtiles://file://${files.hillshade.absolutePath}",
            contours = "pmtiles://file://${files.contours.absolutePath}",
        )

        fun online(client: CatalogClient, catalog: Catalog): MapSources {
            fun url(layer: String) = "pmtiles://${client.fileUrl(catalog.files.getValue(layer))}"
            return MapSources(osm = url("osm"), hillshade = url("hillshade"), contours = url("contours"))
        }
    }
}
