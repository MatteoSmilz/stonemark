package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.Planetiler
import com.onthegomap.planetiler.config.Arguments
import io.github.matteosmilz.stonemark.tiles.layers.places.BuiltAreas
import io.github.matteosmilz.stonemark.tiles.layers.places.Settlements
import java.nio.file.Path

fun main(args: Array<String>) {
    val arguments = Arguments.fromArgsOrConfigFile(*args)
    val builtAreas = arguments.getString(
        "built_areas",
        "aree costruite in WKT (una per riga), per riconoscere i ristoranti in paese",
        "",
    )
    val settlements = Settlements(BuiltAreas.read(builtAreas))
    Planetiler.create(arguments)
        .setProfile(StonemarkProfile(settlements))
        .addOsmSource("osm", Path.of("data", "osm.pbf"))
        .addShapefileSource("water_polygons", Path.of("data", "water-polygons-split-4326.zip"))
        .overwriteOutput(Path.of("build", "base.pmtiles"))
        .run()
}
