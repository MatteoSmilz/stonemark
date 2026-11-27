# Architettura di Stonemark

Stonemark è un'app escursionistica per le montagne italiane, gratuita e open source, con mappe
che si vedono online e zone scaricabili per l'uso senza rete. Questo documento descrive come è
fatta: le parti del progetto, come i dati diventano la mappa sul telefono, e gli strumenti che
tengono tutto insieme. Le ragioni delle singole scelte sono nelle decisioni, in
[`decisions/`](decisions/); come si lavora sul progetto, giorno per giorno, in
[`development.md`](development.md).

## Le parti in breve

Il progetto è un unico repository con quattro parti:

| Cartella | Cosa | Linguaggi e strumenti principali |
|---|---|---|
| `android/` | l'app per Android | Kotlin, Jetpack Compose, MapLibre Native, OkHttp |
| `core/` | la logica condivisa, indipendente dalla piattaforma | Rust, UniFFI |
| `tiles/` | la pipeline che produce e pubblica le mappe | Python (uv, GDAL, GeoPandas), Kotlin (profilo Planetiler), osmium |
| `docs/` | roadmap, decisioni, design, contratti dei dati | Markdown |

Le mappe non vengono prodotte sul telefono: la pipeline le prepara in anticipo, per tutta l'Italia,
e le pubblica su un hosting di file statici. L'app le legge da lì, a pezzi, e ne tiene sul telefono
le zone scaricate.

## Dai dati al telefono

```mermaid
flowchart LR
    geofabrik[Estratti OSM<br/>Geofabrik] --> extract[Estratto composto<br/>osmium]
    extract --> python
    extract --> profile
    sea[Poligoni del mare] --> profile
    tinitaly[Terreno TINITALY 10 m] --> python
    python[Pipeline Python<br/>tiles/] -- aree costruite<br/>terreno difficile --> profile
    profile[Profilo Planetiler<br/>tiles/profile/] --> osmpm[osm.pmtiles]
    profile -- elementi con un nome --> python
    python -- curve --> contoursprofile[Profilo delle curve<br/>Planetiler]
    contoursprofile --> contours[contours.pmtiles]
    python --> hillshade[hillshade.pmtiles]
    python --> search[indici di ricerca<br/>SQLite]
    osmpm --> publish[publish<br/>catalogo]
    contours --> publish
    hillshade --> publish
    search --> publish
    publish --> hosting[Hosting statico]
    hosting --> app[App Android]
```

Ogni pubblicazione è fatta di tre file PMTiles per tutta l'area, un indice di ricerca per zona e un
catalogo:

| File | Contenuto | Formato |
|---|---|---|
| `osm.pmtiles` | dati OpenStreetMap: copertura del suolo, acqua, strade, sentieri, punti di interesse, nomi… | tasselli vettoriali (MVT), zoom 0–14 |
| `contours.pmtiles` | curve di livello, azzurre sui ghiacciai | tasselli vettoriali (MVT), zoom 11–13 |
| `hillshade.pmtiles` | ombreggiatura "solo ombre" | immagini WebP con trasparenza, zoom 8–14 |
| `search/<zona>.sqlite` | i nomi della zona, per la ricerca | SQLite con FTS5 |
| `catalog.json` | versione, indirizzi e pesi dei file, zone già pronte | JSON |

**PMTiles** è un formato a file unico per i tasselli, pensato per essere letto a pezzi con le
richieste HTTP a intervalli (range request): l'app non scarica mai un file intero, solo i pezzi che
le servono. I tasselli vettoriali sono nel formato **Mapbox Vector Tile (MVT)**. I contratti tra le
parti sono documentati a sé:

- lo schema dei dati, layer per layer, tra pipeline e stile: [`map/schema.md`](map/schema.md);
- il catalogo e la cartella pubblicata, tra pipeline e app: [`map/catalog.md`](map/catalog.md);
- l'indice di ricerca, tra pipeline e core: [`map/search.md`](map/search.md).

## Le sorgenti dei dati

| Sorgente | Cosa fornisce | Licenza |
|---|---|---|
| **OpenStreetMap**, estratti di Geofabrik: Italia, Svizzera, Austria, Slovenia, Rodano-Alpi, Provenza-Alpi-Costa Azzurra | tutto ciò che sta sulla mappa vettoriale e nella ricerca | ODbL, © OpenStreetMap contributors |
| **Poligoni del mare** di osmdata.openstreetmap.de | il mare, ricavato dalle linee di costa OSM | ODbL |
| **TINITALY 1.1** dell'INGV | il modello del terreno a 10 m, base di ombreggiatura e curve | CC BY 4.0 |

Tutto viene scaricato in automatico dalla pipeline, solo quando serve e solo una volta, in
`tiles/data/`. I riquadri di TINITALY vengono scelti in base all'area, compresi quelli oltre il fuso
UTM 32 (Puglia, Calabria, Sicilia); quelli che non esistono, solo mare, vengono annotati e non
riprovati.

## La pipeline: `tiles/`

La pipeline è un programma Python, gestito con **uv**, che si usa da riga di comando
(`stonemark-tiles`) o attraverso le ricette di `just`. Tre file di configurazione definiscono cosa
generare:

| File | Cosa definisce |
|---|---|
| `areas.toml` | le aree di prova: un riquadro e l'estratto da cui prendere i dati |
| `regions.toml` | le regioni, dal loro confine OSM (codici ISO 3166); `zone = true` per quelle da proporre come zone scaricabili; `italia` per tutta l'Italia |
| `extracts.toml` | gli estratti composti: più estratti di Geofabrik uniti e ritagliati su un confine con un margine |

### L'estratto composto

Gli estratti di Geofabrik sono ritagliati sul confine, e perdono i nodi che ci stanno sopra, come la
vetta del Cervino. La pipeline scarica l'Italia e i paesi confinanti, li unisce con **osmium** e li
ritaglia sul confine dell'Italia allargato di 10 km (strategia `smart`, che tiene interi gli oggetti
sul bordo). Lo stesso meccanismo servirà per avere un giorno tutte le Alpi.

### I dati OSM (Kotlin, Planetiler)

I dati OpenStreetMap passano dal **profilo di Stonemark**, un programma Kotlin costruito sulla
libreria **Planetiler**. Planetiler legge l'estratto e i poligoni del mare, chiama il profilo per ogni
oggetto, e scrive i tasselli. Il profilo decide cosa entra nella mappa, con quali attributi e da quale
zoom: un layer per file, raccolti in pacchetti per tema (`nature`, `transport`, `places`, `trails`,
`boundaries`).

Alcune regole hanno bisogno di sapere cosa c'è attorno a un oggetto, cosa che Planetiler non permette
mentre legge i dati uno per uno. Per quelle, la pipeline Python prepara prima delle aree e le passa al
profilo come file WKT:

- **aree costruite** (aree residenziali e gruppi di edifici), per riconoscere i ristoranti e i
  parcheggi in paese; calcolate a celle di 0,1 gradi, in parallelo su tutti i core;
- **terreno difficile** (roccia, ghiaione, ghiacciaio), per stimare la categoria dei sentieri che in
  OSM non hanno nessuna informazione.

Allo stesso modo, i sentieri numerati vengono dalle relazioni OSM dei percorsi, e i confini dalle
relazioni amministrative: Planetiler le legge in una prima passata, e nella seconda ogni tratto sa a
quali relazioni appartiene.

Il profilo scrive anche l'elenco degli **elementi con un nome**, con la stessa classe che hanno nei
tasselli: è la base dell'indice di ricerca, così mappa e ricerca usano le stesse regole.

Lo stesso programma ha un secondo profilo, **`--profile=contours`**, che scrive i tasselli delle curve
di livello dal GeoPackage preparato dalla pipeline: è molto più veloce di GDAL (minuti invece di ore
per l'Italia) e produce tasselli più leggeri.

### Il terreno (Python)

Ombreggiatura e curve di livello nascono dal modello del terreno, ritagliato sul confine dell'area
con un chilometro di margine, con **GDAL** per le elaborazioni raster e **GeoPandas** e **Shapely**
per le geometrie. I calcoli avvengono in UTM 32N, in metri; i file grandi sono BigTIFF.

- **Ombreggiatura**: un'ombreggiatura multidirezionale che disegna solo le ombre, trasparente dove il
  versante è in luce, arrotondata a 32 livelli, calcolata a blocchi per non tenere in memoria tutta
  l'immagine, e tagliata in tasselli WebP; gli zoom bassi, calcolati con `gdaladdo`, vengono
  riarrotondati agli stessi livelli. Lo stile la sovrappone alla copertura del suolo con un'opacità
  fissa.
- **Curve di livello**: ricavate con `gdal_contour` da una versione mediata del terreno, ripulite dalle
  piccole curve chiuse, ammorbidite con l'algoritmo di Chaikin e marcate dove attraversano un
  ghiacciaio OSM, a gruppi di centomila curve per non esaurire la memoria. Poi riproiettate in gradi e
  passate al profilo delle curve.

### La ricerca

Dall'elenco degli elementi con un nome, la pipeline sceglie le classi utili a chi cerca un posto in
montagna, con un peso per classe, toglie i doppioni, assegna ogni elemento alle zone che lo
contengono (con un chilometro di margine, perché le cime stanno sui confini) e scrive un database
SQLite per zona, con un indice **FTS5** che cerca per parole parziali, senza accenti, in più lingue.
Dettagli in [`map/search.md`](map/search.md).

### Ripresa e risorse

Ogni fase lunga produce un file intermedio, riusato se è più recente dei file da cui nasce e del
codice che lo produce, e scritto con un nome temporaneo rinominato solo alla fine: una generazione
interrotta riparte, con lo stesso comando, dalla fase che non aveva finito. La generazione completa
gira in una scatola di `systemd` con un limite di 24 GB di memoria, per non bloccare il PC; Planetiler
ha 16 GB. Durante la generazione una barra mostra la fase in corso, e il log completo, con i tempi di
ogni fase, va in `build/<area>/generate.log`.

### La pubblicazione

`stonemark-tiles publish <area>` controlla gli zoom di ogni file, calcola le impronte, e prepara
`build/<area>/publish/`: il catalogo e una cartella per la versione, con collegamenti ai file. La
versione è la data più un'impronta del contenuto, così due pubblicazioni diverse hanno sempre
indirizzi diversi e le cache non le confondono. Dettagli in [`map/catalog.md`](map/catalog.md).

Le scelte che pesano sulla dimensione dei dati (semplificazione, unione delle aree, attributi solo
agli zoom in cui servono, griglia dei punti, ombreggiatura arrotondata) sono documentate nella
[roadmap della velocità](map/performance-roadmap.md).

## L'app: `android/`

L'app è scritta in **Kotlin** con **Jetpack Compose** per l'interfaccia.

### La mappa

La mappa è disegnata da **MapLibre Native**, nella variante OpenGL ES (`android-sdk-opengl`), che
riceve uno stile e i tre file PMTiles e disegna la mappa direttamente sul telefono, con la scheda
grafica.

Lo stile è diviso in file, in `assets/styles/stonemark/`: `style.json` con le sorgenti, e in `layers/`
un file per ogni gruppo di layer. Il numero all'inizio del nome decide l'ordine di disegno e, per le
etichette, la priorità quando si sovrappongono. `MapStyle.kt` li unisce in uno stile unico. Le immagini
usate dallo stile sono Vector Drawable registrati da `MapImages.kt`; le etichette usano il font Barlow
Condensed.

Le scelte di design della mappa (colori, sentieri, simboli, etichette) sono in
[`design/map/`](design/map/).

### Da dove viene la mappa

| Caso | Sorgente |
|---|---|
| normale | **online**: l'app scarica il catalogo, e lo stile punta ai tre file online (`pmtiles://https://…`) |
| senza rete | l'ultimo **catalogo salvato**: le zone scaricate si vedono, il resto no |
| aperta con un'area (`--es area …`, benchmark e prove) | i file di un'**area di prova** copiati sul telefono |

Lo stile online viene scritto in un file, così MapLibre e le zone offline usano gli stessi indirizzi.

### Le zone offline

Una zona scaricata è una **copia parziale** dei file online: un file della stessa dimensione, con i
byte della zona (tasselli, intestazione, indici) nella loro posizione, e il resto vuoto, che sul disco
non occupa spazio. Accanto, l'elenco dei pezzi presenti. Le copie stanno in
`files/offline/<versione>/`, con l'indice di ricerca della zona in `search/`.

Un **intercettore OkHttp**, installato nel client di MapLibre, risponde alle richieste a pezzi di
MapLibre con i byte della copia, quando li ha tutti; le altre vanno su internet. Così online e offline
si fondono da soli, e dove la zona è scaricata la mappa non consuma dati. MapLibre è tenuto sempre
"connesso", perché senza rete terrebbe le richieste in attesa invece di farle partire. Perché non le
regioni offline di MapLibre: [`decisions/offline-zones-sparse-copy.md`](decisions/offline-zones-sparse-copy.md).

### La ricerca

L'app cerca negli indici delle zone scaricate e, online, in quelli delle zone che si stanno guardando,
scaricati nella cache. La ricerca vera la fa il core. Per ora l'interfaccia è una casella provvisoria,
solo nelle build di sviluppo.

### Il core Rust

La logica che non dipende dalla piattaforma sta in **Rust**, in `core/`, perché un giorno serva anche
all'app per iOS. **UniFFI** genera da Rust le interfacce Kotlin, e la build Android compila il core per
le architetture dei telefoni e dell'emulatore con `cargo-ndk`.

| Crate | Cosa fa |
|---|---|
| `stonemark-geo` | calcoli geografici: distanza, dislivello |
| `stonemark-offline` | le zone offline: lettura del formato PMTiles, tasselli di una zona, piano dei pezzi da scaricare, download con ripresa, copie parziali e loro lettura |
| `stonemark-search` | la ricerca negli indici: domanda in FTS5, candidati, punteggio (nome, classe, importanza, distanza), raggruppamento |
| `stonemark-ffi` | il collegamento con l'app: `ZoneDownload`, `OfflineStore`, `SearchEngine` |

Il core usa **ureq** per le richieste HTTP (con rustls per le connessioni cifrate) e **rusqlite**, con
SQLite compilato dentro la crate, per gli indici.

### Le build

| Build | Uso |
|---|---|
| `debug` | sviluppo quotidiano (`just run`): catalogo dal server locale, connessioni non cifrate solo verso `localhost`, casella di ricerca e log dell'intercettore |
| `profile` | misure di velocità: identica a `debug` ma non di debug, senza i controlli JNI che rallentano MapLibre; apre la mappa allo zoom 14 e può muoverla da sola per il benchmark |
| `release` | la versione da pubblicare (non ancora pronta: manca l'hosting) |

## Strumenti

- **just**: le ricette di tutti i giorni, dalla radice del progetto; `just --list` le elenca. Le più
  usate sono descritte in [`development.md`](development.md).
- **Server locale**: Caddy offre la cartella pubblicata di un'area, e `adb reverse` la rende
  raggiungibile dal telefono come `localhost:8080`, al posto dell'hosting.
- **Controlli**: `just check` esegue formattazione, analisi statica e test di tutte le parti; `just fix`
  corregge quello che può e poi controlla. Gli stessi controlli girano in CI su GitHub a ogni push.
- **Misure**: `just benchmark` misura velocità e peso sulle aree di prova, `just stats` il peso dei
  tasselli per layer e zoom; i risultati sono in [`map/performance.csv`](map/performance.csv).

## Versioni principali

| Componente | Versione |
|---|---|
| Planetiler | 0.10.2 |
| Java (profilo e app) | 21 |
| MapLibre Native per Android | 13.6.1, variante OpenGL ES |
| PMTiles (strumento) | 1.31.2 |
| Android NDK | 30.0.16248370 |
| UniFFI | 0.32 |

Le versioni delle altre dipendenze sono nei file delle singole parti: `gradle/libs.versions.toml`
per l'app, `tiles/profile/build.gradle.kts` per il profilo, `tiles/pyproject.toml` per la pipeline,
i `Cargo.toml` delle crate per il core.

## Dove cercare

| Cosa | Dove |
|---|---|
| Cosa c'è da fare | [`roadmap.md`](roadmap.md) |
| Come si lavora sul progetto | [`development.md`](development.md) |
| Perché una scelta | [`decisions/`](decisions/) |
| Come è fatto ogni layer dei dati | [`map/schema.md`](map/schema.md) |
| Il catalogo e la cartella pubblicata | [`map/catalog.md`](map/catalog.md) |
| L'indice di ricerca | [`map/search.md`](map/search.md) |
| Come appare la mappa, e perché | [`design/map/`](design/map/) |
| Velocità e peso della mappa | [`map/performance-roadmap.md`](map/performance-roadmap.md) |
| Come le mappe arrivano sul telefono | [`map/distribution-roadmap.md`](map/distribution-roadmap.md) |
| La mappa spiegata passo per passo | [`map/pipeline.md`](map/pipeline.md) |
| Come usare ogni parte | il README della sua cartella |