# android

L'app Stonemark per Android: Kotlin, Jetpack Compose e MapLibre Native.

## Requisiti

- Android Studio, con Android SDK e NDK `30.0.16248370`
- Java 21
- Rust (con rustup) e `cargo-ndk`: la build compila anche il core Rust

## Compilare e provare

Dalla radice del progetto:

    just run        accende l'emulatore se serve, installa e avvia l'app

Oppure da questa cartella: `./gradlew installDebug`.

## Le mappe

L'app legge le mappe offline da file PMTiles nella sua cartella privata:

        files/maps/<area>/
        osm.pmtiles         dati OpenStreetMap (profilo Stonemark)
        hillshade.pmtiles   ombreggiatura del rilievo
        contours.pmtiles    curve di livello

I file si generano con la pipeline in `tiles/` e si copiano sull'emulatore
con `just push-area`.

## Struttura

| Percorso | Contenuto |
|---|---|
| `app/src/main/java/.../map/` | schermata e componente mappa, stile, file offline |
| `app/src/main/java/.../ui/theme/` | tema: colori, tipografia, forme, misure |
| `app/src/main/java/.../ui/icons/` | catalogo delle icone dell'interfaccia |
| `app/src/main/assets/styles/` | stile della mappa (JSON MapLibre) |
| `app/src/main/assets/licenses/` | licenze di font e icone |
| `app/src/main/assets/glyphs/` | glifi delle etichette della mappa, generati da `fonts/build-glyphs.sh` |
| `app/src/main/res/font/` | font Barlow |
| `icons/` | sorgenti delle icone e dell'icona dell'app (vedi il README della cartella) |
