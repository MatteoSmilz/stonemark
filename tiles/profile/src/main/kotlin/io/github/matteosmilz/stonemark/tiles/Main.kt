package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.Planetiler
import com.onthegomap.planetiler.config.Arguments
import io.github.matteosmilz.stonemark.tiles.contours.ContoursProfile
import io.github.matteosmilz.stonemark.tiles.layers.places.Settlements
import io.github.matteosmilz.stonemark.tiles.layers.trails.HardTerrain
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.SearchNamesFile
import io.github.matteosmilz.stonemark.tiles.utils.WktAreas
import java.nio.file.Path

fun main(args: Array<String>) {
    val arguments = Arguments.fromArgsOrConfigFile(*args)
    when (val profile = arguments.getString("profile", "quale mappa generare: osm oppure contours", "osm")) {
        "osm" -> runOsm(arguments)
        "contours" -> runContours(arguments)
        else -> error("Profilo sconosciuto: $profile (osm oppure contours)")
    }
}

private fun runOsm(arguments: Arguments) {
    val builtAreas = arguments.getString(
        "built_areas",
        "aree costruite in WKT (una per riga), per riconoscere i ristoranti in paese",
        "",
    )
    val hardTerrain = arguments.getString(
        "hard_terrain",
        "aree di roccia, ghiaione e ghiacciaio in WKT, per stimare il terreno dei sentieri senza dati",
        "",
    )
    val searchNames = arguments.getString(
        "search_names",
        "file in cui scrivere gli elementi con un nome, per l'indice di ricerca (vuoto: non scriverlo)",
        "",
    )
    val names = searchNames.takeIf { it.isNotEmpty() }?.let { SearchNamesFile(Path.of(it)) }
    val profile = StonemarkProfile(
        settlements = Settlements(WktAreas.read(builtAreas)),
        hardTerrain = HardTerrain(WktAreas.read(hardTerrain)),
        names = names ?: NameSink.NONE,
    )
    try {
        Planetiler.create(arguments)
            .setProfile(profile)
            .addOsmSource("osm", Path.of("data", "osm.pbf"))
            .addShapefileSource("water_polygons", Path.of("data", "water-polygons-split-4326.zip"))
            .overwriteOutput(Path.of("build", "base.pmtiles"))
            .run()
    } finally {
        names?.close()
    }
}

private fun runContours(arguments: Arguments) {
    Planetiler.create(arguments)
        .setProfile(ContoursProfile())
        .addGeoPackageSource("contours", Path.of("build", "contours.gpkg"), null)
        .overwriteOutput(Path.of("build", "contours.pmtiles"))
        .run()
}
