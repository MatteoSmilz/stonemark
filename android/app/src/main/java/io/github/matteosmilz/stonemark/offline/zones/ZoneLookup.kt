package io.github.matteosmilz.stonemark.offline.zones

import android.content.Context
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogFile
import io.github.matteosmilz.stonemark.catalog.Zone

data class ResolvedZone(val zone: Zone, val search: List<CatalogFile>)

object ZoneLookup {

    fun find(context: Context, catalog: Catalog, id: String): ResolvedZone? {
        catalog.zones.find { it.id == id }?.let { return ResolvedZone(it, listOfNotNull(it.search)) }
        return DrawnAreas.find(context, id)?.let { ResolvedZone(it.toZone(), it.searchFiles(catalog)) }
    }

    fun all(context: Context, catalog: Catalog): List<Zone> =
        catalog.zones + DrawnAreas.load(context).map { it.toZone() }
}
