package io.github.matteosmilz.stonemark.tiles.utils

import java.nio.file.Files
import java.nio.file.Path
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.io.WKTReader

object WktAreas {

    fun read(path: String): List<Geometry> {
        if (path.isBlank()) return emptyList()
        val reader = WKTReader()
        return Files.readAllLines(Path.of(path))
            .filter { it.isNotBlank() }
            .map { reader.read(it) }
    }
}
