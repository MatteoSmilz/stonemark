package io.github.matteosmilz.stonemark.tiles.utils

import java.io.BufferedWriter
import java.io.Closeable
import java.nio.file.Files
import java.nio.file.Path

fun interface NameSink {
    fun record(name: SearchName)

    companion object {
        val NONE = NameSink { }
    }
}

class SearchNamesFile(path: Path) :
    NameSink,
    Closeable {
    private val writer: BufferedWriter = Files.newBufferedWriter(path)

    init {
        writer.write(COLUMNS.joinToString("\t"))
        writer.newLine()
    }

    override fun record(name: SearchName) {
        val line = line(name)
        synchronized(writer) {
            writer.write(line)
            writer.newLine()
        }
    }

    override fun close() {
        synchronized(writer) { writer.close() }
    }

    companion object {
        val COLUMNS = listOf(
            "osm_type", "osm_id", "layer", "class", "name", "other_names",
            "lon", "lat", "ele", "population", "importance",
        )

        fun line(name: SearchName): String = listOf(
            name.osmType.toString(),
            name.osmId.toString(),
            name.layer,
            name.featureClass,
            clean(name.name),
            name.otherNames.joinToString("|") { clean(it) },
            "%.6f".format(java.util.Locale.ROOT, name.lon),
            "%.6f".format(java.util.Locale.ROOT, name.lat),
            name.ele?.toString().orEmpty(),
            name.population?.toString().orEmpty(),
            name.importance.toString(),
        ).joinToString("\t")

        private fun clean(text: String) = text.replace(Regex("""[\t\r\n|]"""), " ").trim()
    }
}
