package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.Planetiler
import com.onthegomap.planetiler.config.Arguments
import java.nio.file.Path

fun main(args: Array<String>) {
    Planetiler.create(Arguments.fromArgsOrConfigFile(*args))
        .setProfile(StonemarkProfile())
        .addOsmSource("osm", Path.of("data", "osm.pbf"))
        .overwriteOutput(Path.of("build", "base.pmtiles"))
        .run()
}
