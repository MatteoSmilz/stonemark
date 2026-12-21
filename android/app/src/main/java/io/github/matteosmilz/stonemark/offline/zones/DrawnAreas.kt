package io.github.matteosmilz.stonemark.offline.zones

import android.content.Context
import io.github.matteosmilz.stonemark.catalog.Catalog
import io.github.matteosmilz.stonemark.catalog.CatalogFile
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

@Serializable
data class DrawnArea(
    val id: String,
    val name: String,
    val boundary: String,
    val bounds: List<Double>,
    val label: List<Double>,
    val regions: List<String>,
    val size: Long,
) {
    fun toZone(): Zone = Zone(
        id = id,
        name = name,
        bounds = bounds,
        boundary = Json.parseToJsonElement(boundary).jsonObject,
        label = label,
        downloadSize = size,
        kind = KIND,
    )

    fun searchFiles(catalog: Catalog): List<CatalogFile> =
        regions.mapNotNull { region -> catalog.zones.find { it.id == region }?.search }

    companion object {
        const val KIND = "area"
        const val ID_PREFIX = "area-"
    }
}

object DrawnAreas {
    private const val FILE = "areas.json"
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    @Synchronized
    fun load(context: Context): List<DrawnArea> {
        val file = file(context)
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString<List<DrawnArea>>(file.readText())
        } catch (_: kotlinx.serialization.SerializationException) {
            emptyList()
        }
    }

    fun find(context: Context, id: String): DrawnArea? = load(context).find { it.id == id }

    @Synchronized
    fun save(context: Context, area: DrawnArea) = write(context, load(context).filter { it.id != area.id } + area)

    @Synchronized
    fun remove(context: Context, id: String) {
        val areas = load(context)
        if (areas.none { it.id == id }) return
        write(context, areas.filter { it.id != id })
    }

    private fun write(context: Context, areas: List<DrawnArea>) {
        val file = file(context)
        if (areas.isEmpty()) {
            file.delete()
            return
        }
        file.parentFile?.mkdirs()
        val temporary = File("${file.path}.tmp")
        temporary.writeText(json.encodeToString(areas))
        temporary.renameTo(file)
    }

    private fun file(context: Context) = File(ZoneDownloader.offlineRoot(context), FILE)
}
