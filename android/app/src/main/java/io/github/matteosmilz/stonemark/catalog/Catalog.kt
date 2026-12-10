package io.github.matteosmilz.stonemark.catalog

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class Catalog(
    val schema: Int,
    val version: String,
    val versions: List<String> = emptyList(),
    val files: Map<String, CatalogFile>,
    @SerialName("search_national") val searchNational: CatalogFile? = null,
    val zones: List<Zone>,
    val attribution: List<String>,
)

@Serializable
data class CatalogFile(
    val url: String,
    val size: Long,
    val sha256: String,
)

@Serializable
data class Zone(
    val id: String,
    val name: String,
    val bounds: List<Double>,
    val boundary: JsonObject,
    val label: List<Double>? = null,
    @SerialName("download_size") val downloadSize: Long,
    val search: CatalogFile? = null,
    val kind: String = "region",
    @SerialName("max_zoom") val maxZoom: Int? = null,
    val parent: String? = null,
)
