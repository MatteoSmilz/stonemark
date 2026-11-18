# android

L'app Stonemark per Android: Kotlin, Jetpack Compose e MapLibre Native.

## Requisiti

- Android Studio, con Android SDK e NDK `30.0.16248370`
- Java 21
- Rust (con rustup) e `cargo-ndk`: la build compila anche il core Rust

## Compilare e provare

Dalla radice del progetto:

    just push-area dolomiti-sesto   copia le mappe dell'area sull'emulatore
    just run                        accende l'emulatore se serve, installa e avvia l'app

L'area che l'app apre si sceglie in `map/TestAreas.kt` (`CURRENT`): provvisorio,
finché non arriva il catalogo delle regioni.

## Le mappe

L'app legge le mappe offline da file PMTiles nella sua cartella privata:

    files/maps/<area>/
        osm.pmtiles         dati OpenStreetMap
        hillshade.pmtiles   ombreggiatura
        contours.pmtiles    curve di livello

Lo stile è diviso in più file in `assets/styles/stonemark/`: `style.json` con le sorgenti, e in
`layers/` un file per ogni gruppo di layer, uniti in ordine alfabetico del nome (il numero
iniziale decide l'ordine di disegno e la priorità delle etichette). Lo unisce `MapStyle.kt`.
Le immagini usate dallo stile (motivi, simboli, croci) le registra `MapImages.kt`.

## Struttura

| Percorso | Contenuto |
|---|---|
| `app/src/main/java/.../map/` | mappa: schermata, stile, immagini, file offline, aree di test |
| `app/src/main/java/.../ui/theme/` | tema: colori, tipografia, forme, misure |
| `app/src/main/java/.../ui/icons/` | catalogo delle icone dell'interfaccia |
| `app/src/main/assets/styles/stonemark/` | stile della mappa |
| `app/src/main/assets/glyphs/` | glifi delle etichette (generati da `fonts/build-glyphs.sh`) |
| `app/src/main/assets/licenses/` | licenze di font e icone |
| `app/src/main/res/drawable/` | icone, simboli della mappa (`map_*`), motivi (`pattern_*`) |
| `fonts/` | script dei glifi della mappa |
| `icons/` | sorgenti delle icone, dell'icona dell'app e dei motivi della mappa |

Le scelte di design della mappa sono in `docs/design/map/`.