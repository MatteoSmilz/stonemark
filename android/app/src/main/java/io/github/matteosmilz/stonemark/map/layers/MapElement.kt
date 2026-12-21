package io.github.matteosmilz.stonemark.map.layers

enum class LayerSection(val title: String) {
    MAP("Mappa"),
    MOUNTAIN("In montagna"),
}

enum class MapElement(
    val title: String,
    val description: String,
    val section: LayerSection,
    val layerPrefixes: Set<String> = emptySet(),
    val sources: Set<String> = emptySet(),
    val sourceLayers: Set<String> = emptySet(),
) {
    HILLSHADE("Rilievo", "L'ombreggiatura delle montagne", LayerSection.MAP, sources = setOf("hillshade")),
    CONTOURS(
        "Curve di livello",
        "Ogni 20 m da vicino, ogni 100 m da lontano",
        LayerSection.MAP,
        sources = setOf("contours"),
    ),
    TRAILS("Sentieri e ferrate", "Con i numeri dei percorsi", LayerSection.MAP, sourceLayers = setOf("trail")),
    ROADS("Strade e ferrovie", "Anche le funicolari", LayerSection.MAP, sourceLayers = setOf("road", "railway")),
    BUILDINGS("Edifici", "Case, baite, isolati", LayerSection.MAP, sourceLayers = setOf("building")),
    POIS(
        "Altri punti di interesse",
        "Sorgenti, parcheggi, cappelle e altri luoghi",
        LayerSection.MAP,
        sourceLayers = setOf("poi"),
    ),
    PLACES("Nomi dei luoghi", "Città, paesi, frazioni e località", LayerSection.MAP, sourceLayers = setOf("place")),
    BOUNDARIES("Confini", "Di stato e di regione", LayerSection.MAP, sourceLayers = setOf("boundary")),
    HUTS(
        "Rifugi e bivacchi",
        "Rifugi custoditi, bivacchi e ricoveri",
        LayerSection.MOUNTAIN,
        layerPrefixes = setOf("poi-hut"),
    ),
    LIFTS(
        "Impianti di risalita",
        "Funivie, cabinovie, seggiovie, skilift e le loro stazioni",
        LayerSection.MOUNTAIN,
        layerPrefixes = setOf("poi-lift"),
        sourceLayers = setOf("aerialway"),
    ),
    PEAKS("Cime e colli", "Con le quote", LayerSection.MOUNTAIN, sourceLayers = setOf("peak")),
    ;

    companion object {
        fun of(id: String, source: String?, sourceLayer: String?): MapElement? =
            entries.firstOrNull { element -> element.layerPrefixes.any(id::startsWith) }
                ?: entries.firstOrNull { source in it.sources || sourceLayer in it.sourceLayers }
    }
}
