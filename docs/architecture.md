# Architettura di Stonemark

Stonemark è un'app escursionistica offline per le montagne italiane, gratuita e open source.
Questo documento descrive come è fatta: le parti del progetto, come i dati diventano la mappa
sul telefono, e gli strumenti che tengono tutto insieme. Le ragioni delle singole scelte sono
nelle decisioni, in [`decisions/`](decisions/).

## Le parti in breve

Il progetto è un unico repository con quattro parti:

| Cartella | Cosa | Linguaggi e strumenti principali |
|---|---|---|
| `android/` | l'app per Android | Kotlin, Jetpack Compose, MapLibre Native |
| `core/` | la logica condivisa, indipendente dalla piattaforma | Rust, UniFFI |
| `tiles/` | la pipeline che produce le mappe | Python (uv, GDAL, GeoPandas), Kotlin (profilo Planetiler) |
| `docs/` | roadmap, decisioni, design, schema dei dati | Markdown |

Le mappe non vengono prodotte sul telefono: la pipeline le prepara in anticipo, area per area,
e l'app le legge da file offline.

## Dai dati alla mappa

```mermaid
flowchart LR
    osm[Estratti OSM<br/>Geofabrik] --> profile
    sea[Poligoni del mare<br/>osmdata.openstreetmap.de] --> profile
    osm --> python
    tinitaly[Modello del terreno<br/>TINITALY 10 m] --> python
    python[Pipeline Python<br/>tiles/] -- aree costruite<br/>terreno difficile --> profile
    profile[Profilo Planetiler<br/>tiles/profile/] --> osmpm[osm.pmtiles]
    python --> hillshade[hillshade.pmtiles]
    python --> contours[contours.pmtiles]
    osmpm --> app[App Android<br/>MapLibre]
    hillshade --> app
    contours --> app
```

Ogni area produce tre file PMTiles, che l'app legge senza connessione:

| File | Contenuto | Formato dei tasselli |
|---|---|---|
| `osm.pmtiles` | dati OpenStreetMap: copertura del suolo, acqua, strade, sentieri, punti di interesse, nomi… | vettoriali (MVT), zoom 0–14 |
| `contours.pmtiles` | curve di livello, azzurre sui ghiacciai | vettoriali (MVT), zoom 11–13 |
| `hillshade.pmtiles` | ombreggiatura "solo ombre" | immagini WebP con trasparenza, zoom 9–14 |

Oggi i file si generano per area e si copiano sul telefono a mano. Il piano è di generarli per tutta
l'Italia, pubblicarli online e farli leggere all'app direttamente da internet, con il download delle
sole zone che servono offline: vedi [`map/distribution-roadmap.md`](map/distribution-roadmap.md).

**PMTiles** è un formato a file unico per i tasselli: un solo file per area, letto direttamente
dal telefono senza un server. I tasselli vettoriali sono nel formato **Mapbox Vector Tile (MVT)**,
lo standard delle mappe vettoriali. Lo schema dei dati, layer per layer, è in
[`map/schema.md`](map/schema.md).

## Le sorgenti dei dati

| Sorgente | Cosa fornisce | Licenza |
|---|---|---|
| **OpenStreetMap**, estratti regionali di Geofabrik (Nord-Ovest, Nord-Est, Centro, Sud, Isole) | tutto ciò che sta sulla mappa vettoriale | ODbL, © OpenStreetMap contributors |
| **Poligoni del mare** di osmdata.openstreetmap.de | il mare, ricavato dalle linee di costa OSM | ODbL |
| **TINITALY 1.1** dell'INGV | il modello del terreno a 10 m, base di ombreggiatura e curve | CC BY 4.0 |

Tutto viene scaricato in automatico dalla pipeline, solo quando serve e solo una volta, in
`tiles/data/`. I riquadri di TINITALY vengono scelti in base all'area.

## La pipeline: `tiles/`

La pipeline è un programma Python, gestito con **uv**, che si usa da riga di comando
(`stonemark-tiles`) o attraverso le ricette di `just`. Le aree di prova sono definite in
`tiles/areas.toml`, con il loro riquadro e l'estratto OSM da cui prendere i dati.

### Il terreno (Python)

Ombreggiatura e curve di livello nascono dal modello del terreno, con **GDAL** per le elaborazioni
raster e **GeoPandas** e **Shapely** per le geometrie. Tutti i calcoli avvengono in UTM 32N, in
metri; la conversione nella proiezione delle mappe web avviene solo alla fine, quando si scrivono
i tasselli.

- **Ombreggiatura**: un'ombreggiatura che disegna solo le ombre, trasparente dove il versante è in
  luce, quantizzata a 32 livelli e compressa in WebP. Lo stile la sovrappone alla copertura del
  suolo con un'opacità fissa.
- **Curve di livello**: ricavate con `gdal_contour` da una versione leggermente sfumata del terreno,
  ammorbidite con l'algoritmo di Chaikin, ripulite dalle curve chiuse più piccole (piccole gobbe e
  conche), marcate dove attraversano un ghiacciaio OSM. Direttrici ogni 100 m agli zoom 11–12,
  tutte le curve ogni 20 m dal 13.

### I dati OSM (Kotlin, Planetiler)

I dati OpenStreetMap passano dal **profilo di Stonemark**, un programma Kotlin costruito sulla
libreria **Planetiler**. Planetiler legge l'estratto OSM e i poligoni del mare, chiama il profilo
per ogni oggetto, e scrive i tasselli. Il profilo decide cosa entra nella mappa, con quali
attributi e da quale zoom: un layer per file, raccolti in pacchetti per tema
(`nature`, `transport`, `places`, `trails`, `boundaries`).

Alcune regole hanno bisogno di sapere cosa c'è attorno a un oggetto, cosa che Planetiler non
permette mentre legge i dati uno per uno. Per quelle, la pipeline Python prepara prima delle
aree e le passa al profilo come file WKT:

- **aree costruite** (aree residenziali e gruppi di edifici), per riconoscere i ristoranti e i
  parcheggi in paese;
- **terreno difficile** (roccia, ghiaione, ghiacciaio), per stimare la categoria dei sentieri che
  in OSM non hanno nessuna informazione.

Allo stesso modo, i sentieri numerati vengono dalle relazioni OSM dei percorsi, e i confini dalle
relazioni amministrative: Planetiler le legge in una prima passata, e nella seconda ogni tratto sa
a quali relazioni appartiene.

Le scelte che pesano sulla dimensione dei dati (semplificazione, unione delle aree, attributi solo
agli zoom in cui servono, griglia dei punti) sono documentate nella
[roadmap della velocità](map/performance-roadmap.md).

## L'app: `android/`

L'app è scritta in **Kotlin** con **Jetpack Compose** per l'interfaccia.

### La mappa

La mappa è disegnata da **MapLibre Native**, nella variante OpenGL ES (`android-sdk-opengl`).
MapLibre riceve uno stile, cioè la descrizione di come disegnare ogni layer dei dati, e i tre file
PMTiles dell'area, e disegna la mappa direttamente sul telefono, con la scheda grafica.

Lo stile è diviso in file, in `assets/styles/stonemark/`: `style.json` con le sorgenti, e in
`layers/` un file per ogni gruppo di layer. Il numero all'inizio del nome decide l'ordine di
disegno e, per le etichette, la priorità quando si sovrappongono. `MapStyle.kt` li unisce in uno
stile unico all'apertura della mappa. Le immagini usate dallo stile, cioè simboli, motivi di roccia
e ghiaione, croci delle ferrate, sono Vector Drawable registrati da `MapImages.kt`. Le etichette
usano il font Barlow Condensed, convertito nei glifi che MapLibre si aspetta.

Le scelte di design della mappa (colori, sentieri, simboli, etichette) sono in
[`design/map/`](design/map/).

### Il core Rust

La logica che non dipende dalla piattaforma sta in **Rust**, in `core/`, perché un giorno possa
servire anche all'app per iOS. **UniFFI** genera da Rust le interfacce Kotlin, e la build Android
compila il core per le architetture dei telefoni e dell'emulatore con `cargo-ndk`.

### Le build

| Build | Uso |
|---|---|
| `debug` | sviluppo quotidiano (`just run`) |
| `profile` | misure di velocità: identica a `debug` ma non di debug, senza i controlli JNI che rallentano MapLibre; apre la mappa allo zoom 14 e può muoverla da sola per il benchmark (`just run-profile`) |
| `release` | la versione da pubblicare (non ancora pronta) |

## Strumenti

- **just**: le ricette di tutti i giorni, dalla radice del progetto. `just --list` le elenca.
- **Emulatore Android**: con la grafica del PC (`-gpu host`) e senza salvataggi rapidi, acceso da
  `just emu`. Le mappe di un'area si copiano con `just push-area`, e l'app si apre su un'area con
  `just open`.
- **Misure**: `just benchmark` misura velocità e peso su tutte le aree di prova, `just stats` il
  peso dei tasselli per layer e zoom; i risultati sono in [`map/performance.csv`](map/performance.csv).
- **Controlli**: `just check` esegue formattazione, analisi statica e test di tutte le parti
  (`cargo fmt`, `clippy` e i test per Rust; `ruff` e `pytest` per Python; i test JUnit del profilo).
  Gli stessi controlli girano in CI su GitHub a ogni push.

## Versioni principali

| Componente | Versione |
|---|---|
| Planetiler | 0.10.2 |
| Java (profilo e app) | 21 |
| MapLibre Native per Android | 13.6.1, variante OpenGL ES |
| PMTiles (strumento) | 1.31.2 |
| Android NDK | 30.0.16248370 |

Le versioni delle altre dipendenze sono nei file delle singole parti: `gradle/libs.versions.toml`
per l'app, `tiles/profile/build.gradle.kts` per il profilo, `tiles/pyproject.toml` per la pipeline,
`core/Cargo.toml` per il core.

## Dove cercare

| Cosa | Dove |
|---|---|
| Cosa c'è da fare | [`roadmap.md`](roadmap.md) |
| Perché una scelta | [`decisions/`](decisions/) |
| Come è fatto ogni layer dei dati | [`map/schema.md`](map/schema.md) |
| Come appare la mappa, e perché | [`design/map/`](design/map/) |
| Cosa manca alla mappa | [`map/completion-roadmap.md`](map/completion-roadmap.md) |
| Velocità e peso della mappa | [`map/performance-roadmap.md`](map/performance-roadmap.md) |
| Come le mappe arrivano sul telefono | [`map/distribution-roadmap.md`](map/distribution-roadmap.md) |
| Come usare ogni parte | il README della sua cartella |