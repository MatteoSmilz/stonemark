package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.Planetiler
import com.onthegomap.planetiler.config.Arguments
import io.github.matteosmilz.stonemark.tiles.layers.places.ResidentialAreas
import io.github.matteosmilz.stonemark.tiles.layers.places.Settlements
import java.nio.file.Path

fun main(args: Array<String>) {
    val arguments = Arguments.fromArgsOrConfigFile(*args)
    val residential = arguments.getString(
        "residential",
        "aree residenziali in WKT (una per riga), per riconoscere i ristoranti in paese",
        "",
    )
    val settlements = Settlements(ResidentialAreas.read(residential))
    Planetiler.create(arguments)
        .setProfile(StonemarkProfile(settlements))
        .addOsmSource("osm", Path.of("data", "osm.pbf"))
        .overwriteOutput(Path.of("build", "base.pmtiles"))
        .run()
}
