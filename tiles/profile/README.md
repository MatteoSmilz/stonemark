# profile

Profilo Planetiler di Stonemark: trasforma l'estratto OpenStreetMap
nei tasselli vettoriali della mappa (`osm.pmtiles`).

Lo schema dei dati prodotti (layer, zoom, attributi) è descritto in
`docs/map/schema.md`. La decisione di scrivere un profilo nostro è in
`docs/decisions/map-data-schema.md`.

## Comandi

    ./gradlew test          test
    ./gradlew installDist   compila il programma in build/install/stonemark-profile/

Di solito non serve lanciarlo a mano: la pipeline (`stonemark-tiles osm`)
lo compila e lo esegue. Dalla radice del progetto: `just check-profile` e `just osm`.
Il profilo riceve dalla pipeline l'opzione `--residential`: un file WKT con le aree residenziali
dell'area, usato per escludere i ristoranti nei paesi.

## Struttura

| Package | Contenuto |
|---|---|
| `tiles` | avvio (`Main.kt`, legge anche `--residential`) e profilo, che passa ogni oggetto OSM a tutti i layer |
| `tiles.layers` | l'interfaccia `Layer` |
| `tiles.layers.nature` | copertura del suolo, acqua, corsi d'acqua, cime |
| `tiles.layers.transport` | strade e impianti a fune |
| `tiles.layers.places` | località, punti di interesse, edifici; nomi di rifugi e malghe (`HutNames`), centri abitati (`Settlements`) |
| `tiles.layers.trails` | sentieri, difficoltà, percorsi numerati dalle relazioni OSM |
| `tiles.util` | lettura dei tag e unione delle linee, comuni a tutti i layer |

I test in `src/test/` seguono la stessa struttura; `TestFeatures` crea
oggetti OSM finti da passare al profilo.

## Kotlin o Java

Il profilo è in Kotlin. Un file è in Java solo dove l'API di Planetiler,
pensata per Java, lo rende più naturale: oggi `RouteInfo.java`, il record
delle relazioni dei percorsi. Ogni file Java spiega il perché in testa.

## Aggiungere un layer

1. Crea la classe nel package dell'argomento, implementando `Layer`.
2. Aggiungila alla lista in `StonemarkProfile.kt`.
3. Scrivi i test con `TestFeatures`: cosa entra nel layer e cosa no.
4. Descrivi il layer in `docs/map/schema.md`.
5. Rigenera l'area di test e annota il peso in `docs/map/profile-roadmap.md`.

Attenzione alle chiavi di ordinamento (`setSortKey`): devono restare entro
`FeatureGroup.SORT_KEY_MIN`/`MAX`. Fuori dal limite l'ordine diventa casuale
senza errori (vedi il test in `PeakLayerTest`).