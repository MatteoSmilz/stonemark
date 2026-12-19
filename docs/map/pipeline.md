# Come nasce la mappa

Questo documento segue la mappa di Stonemark dall'inizio alla fine: dai dati di OpenStreetMap e dal
modello del terreno fino a quello che si vede sul telefono, online e senza rete. Per ogni passaggio:
cosa entra, cosa succede, cosa esce, e perché.

I dettagli tecnici di ogni formato sono nei documenti di riferimento: [`schema.md`](schema.md) per i
layer della mappa, [`catalog.md`](catalog.md) per il catalogo, [`search.md`](search.md) per la ricerca.
Come si lanciano i comandi è in [`development.md`](../development.md).

## Il quadro generale

```mermaid
flowchart TB
    subgraph sorgenti["1. Le sorgenti"]
        osm[OpenStreetMap<br/>estratti Geofabrik]
        sea[Poligoni del mare]
        dem[Terreno TINITALY<br/>10 m]
    end
    subgraph pipeline["2–5. La pipeline sul PC: tiles/"]
        extract[Estratto composto]
        osmdata[Dati OSM<br/>profilo Planetiler]
        terrain[Terreno: ombreggiatura,<br/>curve e quote]
        search[Indici di ricerca]
        publish[Pubblicazione<br/>e catalogo]
    end
    subgraph telefono["6. Sul telefono"]
        online[Mappa online]
        offline[Zone offline]
        find[Ricerca]
    end
    osm --> extract --> osmdata
    sea --> osmdata
    dem --> terrain
    extract --> terrain
    osmdata --> search
    osmdata --> publish
    terrain --> publish
    search --> publish
    publish --> online
    publish --> offline
    publish --> find
```

Il comando che fa tutti i passaggi della pipeline per un'area è uno solo, `just area <area>`; per
tutta l'Italia, `just area italia`, poi `just publish italia`.

## 1. Le sorgenti

| Sorgente | Cosa dà | Formato | Licenza |
|---|---|---|---|
| **OpenStreetMap** | sentieri, rifugi, cime, boschi, strade, nomi: tutto quello che sta sulla mappa vettoriale | estratti `.osm.pbf` di Geofabrik | ODbL |
| **Poligoni del mare** | il mare, ricavato dalle linee di costa OSM | shapefile di osmdata.openstreetmap.de | ODbL |
| **TINITALY 1.1** (INGV) | la quota di ogni punto d'Italia, ogni 10 metri | riquadri GeoTIFF di 50 × 50 km | CC BY 4.0 |

La pipeline scarica tutto da sola, la prima volta che serve, in `tiles/data/`.

![I riquadri di TINITALY](img/tinitaly-tiles.webp)

## 2. L'estratto composto

Gli estratti di Geofabrik sono ritagliati sul confine, e perdono i nodi che ci stanno sopra: la vetta
del Cervino mancava. La pipeline costruisce un estratto suo:

```mermaid
flowchart LR
    it[Italia] --> merge
    ch[Svizzera] --> merge
    at[Austria] --> merge
    si[Slovenia] --> merge
    fr[Francia alpina] --> merge
    merge[osmium merge<br/>unione] --> clip[osmium extract<br/>ritaglio sul confine<br/>dell'Italia + 10 km]
    clip --> out[italia.osm.pbf<br/>2,2 GB]
```

Gli oggetti presenti in più estratti, come i sentieri che attraversano il confine, vengono tenuti una
volta sola. Il ritaglio tiene interi gli oggetti che attraversano il bordo. La ricetta è in
`tiles/extracts.toml`, ed è pronta per coprire un giorno tutte le Alpi.

## 3. I dati OSM

### Prima di Planetiler: le aree di contesto

Alcune decisioni del profilo dipendono da cosa c'è attorno a un oggetto: un ristorante è un rifugio o
un locale di paese? Un sentiero senza dati passa su roccia? Planetiler legge gli oggetti uno alla volta
e non può saperlo, quindi la pipeline prepara due file di aree prima:

```mermaid
flowchart LR
    pbf[italia.osm.pbf] --> res[Aree residenziali<br/>+50 m]
    pbf --> bld[Edifici +40 m,<br/>fusi in macchie,<br/>almeno 15 edifici]
    res --> built[built-areas.wkt<br/>paesi]
    bld --> built
    pbf --> hard[Roccia, ghiaione,<br/>ghiacciaio]
    hard --> terrain[hard-terrain.wkt<br/>terreno difficile]
```

Le macchie degli edifici si calcolano per celle di 0,1 gradi, in parallelo su tutti i core.

![Gli edifici e le aree costruite che li raccolgono, in Versilia](img/built-areas.webp)

### Planetiler e il profilo di Stonemark

**Planetiler** legge l'estratto in due passate: nella prima memorizza le posizioni dei punti e le
relazioni (i percorsi escursionistici, i confini); nella seconda passa ogni oggetto al **profilo di
Stonemark**, che decide se va sulla mappa, in quale layer, con quali attributi e da quale zoom.

```mermaid
flowchart LR
    obj[Un oggetto OSM:<br/>tourism=alpine_hut<br/>name=Rifugio Vittorio Sella] --> layers
    subgraph layers[Il profilo: un layer per volta]
        poi[PoiLayer:<br/>classe alpine_hut,<br/>zoom 11]
    end
    layers --> tiles[Il punto nei tasselli<br/>dallo zoom 11 al 14]
    layers --> names[Una riga nell'elenco<br/>per la ricerca]
```

Il profilo ha un layer per ogni tipo di contenuto: copertura del suolo, acqua, corsi d'acqua, rilievo,
edifici, strade, ferrovie, impianti, sentieri, cime, punti di interesse, località, parchi, confini.
Planetiler poi taglia ogni oggetto sui tasselli di ogni zoom, lo semplifica in base allo zoom, e scrive
tutto in **`osm.pmtiles`**.

```mermaid
flowchart TB
    z8["Zoom 8: un tassello copre ~150 km<br/>solo boschi grandi, fiumi, città"]
    z11["Zoom 11: ~20 km<br/>sentieri numerati, rifugi, direttrici"]
    z14["Zoom 14: ~2,5 km<br/>ogni edificio, ogni sentiero, ogni sorgente"]
    z8 --> z11 --> z14
```

![La stessa zona agli zoom 9, 12 e 14](img/zoom-levels.webp)

Mentre scrive i tasselli, il profilo annota anche ogni elemento con un nome nell'elenco
`search-names.tsv`, con la stessa classe che ha sulla mappa.

## 4. Il terreno

Il terreno di TINITALY è una griglia di quote: un'immagine in cui ogni pixel non è un colore ma
un'altezza in metri. Da lì nascono l'ombreggiatura, le curve di livello e i tasselli delle quote.

```mermaid
flowchart LR
    tiles[Riquadri TINITALY] --> mosaic[Mosaico]
    mosaic --> crop[Ritaglio sul confine<br/>+ 1 km<br/>dem.tif]
    crop --> hs[Ombreggiatura]
    crop --> ct[Curve di livello]
    crop --> el[Quote]
```

### L'ombreggiatura

```mermaid
flowchart LR
    dem[dem.tif<br/>quote] --> gdaldem[gdaldem hillshade<br/>luce da più direzioni]
    gdaldem --> shadows[Solo ombre:<br/>colore fisso,<br/>trasparenza a 32 livelli]
    shadows --> z14[Tasselli WebP<br/>zoom 14]
    z14 --> lower[Zoom 13–4<br/>con gdaladdo]
    lower --> round[Zoom bassi<br/>riarrotondati]
    round --> pm[hillshade.pmtiles]
```

1. **`gdaldem`** calcola l'ombreggiatura con la luce da più direzioni, così nessun versante resta
   completamente nero;
2. le **ombre** diventano un colore fisso, marrone scuro, con una trasparenza che cresce con l'ombra:
   dove il versante è in luce, la mappa sotto resta com'è;
3. GDAL taglia l'immagine nei **tasselli dello zoom 14**, e calcola gli zoom più bassi facendo la media,
   fino allo zoom 4: sotto, l'Italia intera starebbe in pochi pixel;
4. gli zoom bassi vengono **riarrotondati** ai 32 livelli, che li rende tre volte più leggeri.

![Il terreno, l'ombreggiatura, le sole ombre sopra la mappa](img/hillshade-steps.webp)

### Le curve di livello

```mermaid
flowchart LR
    dem[dem.tif] --> avg[Terreno mediato<br/>a 20 m]
    avg --> contour[gdal_contour<br/>ogni 20 m e ogni 100 m]
    contour --> rings[Via le piccole<br/>curve chiuse]
    rings --> chaikin[Ammorbidite<br/>Chaikin]
    chaikin --> glacier[Tagliate sui<br/>ghiacciai OSM]
    glacier --> degrees[In gradi]
    degrees --> planetiler[Planetiler<br/>profilo delle curve]
    planetiler --> pm[contours.pmtiles]
```

1. il terreno viene **mediato a 20 metri**, perché le curve estratte da quello a 10 m sono troppo
   frastagliate;
2. **`gdal_contour`** traccia le curve ogni 20 m, e a parte le direttrici ogni 100 m;
3. le **piccole curve chiuse**, sotto i 200 m di lunghezza (500 m per le direttrici), spariscono: sono
   gobbe e conche che sulla mappa sarebbero solo macchie;
4. le curve vengono **ammorbidite** con l'algoritmo di Chaikin, che taglia gli angoli;
5. ogni curva viene **tagliata** dove entra ed esce da un ghiacciaio OSM, e i tratti sul ghiacciaio
   vengono segnati: sulla mappa saranno azzurri;
6. il **profilo delle curve** di Planetiler scrive i tasselli: direttrici agli zoom 11–12, tutte le curve
   al 13, senza quelle a quota zero, che nelle lagune sono un groviglio.

```mermaid
flowchart LR
    a["Curva estratta:<br/>a scalini"] --> b["Ammorbidita:<br/>angoli tagliati"] --> c["Sul ghiacciaio:<br/>tratto azzurro"]
```

![Le curve sotto la Grivola: direttrici, curve, tratti azzurri sui ghiacciai](img/contours.webp)

### Le quote

L'ombreggiatura e le curve sono fatte per essere guardate; le quote sono fatte per essere lette. Il
telefono non ha il terreno di TINITALY, e per sapere a che quota è un punto (quello in cui sei mentre
registri un'escursione, quello che tocchi sulla mappa) gli serve il terreno stesso, in pezzi piccoli
come la mappa. Così nasce **`elevation.pmtiles`**: tasselli raster in cui il colore di ogni pixel è
una quota.

```mermaid
flowchart LR
    dem[dem.tif<br/>10 m] --> z13[Quote allo zoom 13<br/>pixel di ~13 m<br/>media]
    z13 --> z12[Zoom 12<br/>media delle quote]
    z12 --> more[... fino allo zoom 4]
    z13 --> tiles[Tasselli 256 × 256<br/>quota nei colori<br/>WebP senza perdita]
    z12 --> tiles
    more --> tiles
    tiles --> pm[elevation.pmtiles]
```

1. **`gdalwarp`** porta il terreno in Web Mercator, la proiezione dei tasselli, alla risoluzione dello
   zoom 13 (pixel di circa 13 m alle nostre latitudini, vicini ai 10 m di TINITALY) e allineato alla
   griglia dei tasselli, facendo la **media delle quote**;
2. ogni zoom più basso nasce da quello sopra, sempre con la media **delle quote**, fino allo zoom 4;
3. ogni tassello è una finestra di 256 × 256 pixel di quel raster: la quota diventa un **colore**, con
   la codifica Terrain-RGB di Mapbox, e il tassello si salva in **WebP senza perdita**. I tasselli si
   calcolano in parallelo su tutti i core.

```mermaid
flowchart LR
    q["Quota: 2.345,6 m"] --> n["In decimetri,<br/>+ 100.000:<br/>123.456"]
    n --> c["In tre byte:<br/>R 1, G 226, B 64"]
    c --> back["Indietro:<br/>-10.000 + (R·65.536 + G·256 + B) · 0,1"]
```

Due tranelli, e come sono evitati:

- **niente compressione con perdita**: un colore cambiato di poco nel byte alto vuol dire centinaia di
  metri di errore;
- **niente media dei colori**: per l'ombreggiatura gli zoom bassi si fanno con `gdaladdo`, che media i
  pixel dell'immagine; qui non si può, perché la media di due colori non è il colore della media. Per
  questo ogni zoom nasce dalle quote dello zoom sopra, e solo alla fine diventa colore.

Dove il modello non ha dati, fuori dall'Italia, il pixel è nero: vuol dire "nessuna quota", e chi legge
il file lo riconosce.

Per l'Italia: **34.000 tasselli, 1,2 GB, circa 6 minuti**; una regione alpina ne pesa qualche decina di
MB. Il controllo è sulle cime, che in OSM hanno la quota ufficiale: sul Gran Paradiso il modello sta da
4 a 35 m sotto, perché un pixel di 13 m fa la media della punta con i pendii attorno. Una quota si
rilegge dai tasselli con `just elevation-at <lat> <lon> <area>`.

| Cima | Quota OSM | Quota del modello |
|---|---|---|
| Gran Paradiso | 4.061 | 4.057 |
| Grivola | 3.969 | 3.962 |
| Herbetet | 3.778 | 3.768 |
| Cresta Gastaldi | 3.894 | 3.859 |

Tutti i passaggi del terreno lavorano a pezzi (blocchi di immagine, gruppi di curve, tasselli), così
funzionano anche per l'Italia intera, e si riprendono dopo un'interruzione.

## 5. Ricerca e pubblicazione

### Gli indici di ricerca

```mermaid
flowchart LR
    tsv[search-names.tsv<br/>tutti i nomi] --> classes[Solo le classi utili,<br/>con un peso]
    classes --> dup[Via i doppioni]
    dup --> zones[Assegnati alle zone,<br/>+1 km]
    zones --> sqlite[Un database per zona<br/>SQLite FTS5]
```

Dall'elenco dei nomi scritto dal profilo, la pipeline tiene le classi utili a chi cerca un posto in
montagna (non le fermate degli autobus, non i fossi), toglie i doppioni, e divide gli elementi per
regione. Ogni regione ha il suo indice, da 3.000 a 47.000 nomi. Lo schema dei database è in
`search/schema.sql`, lo stesso che usano i test del core.

### La pubblicazione

```mermaid
flowchart LR
    files[osm, hillshade, contours,<br/>elevation, indici di ricerca] --> check[Controllo<br/>degli zoom]
    check --> hash[Impronte SHA-256]
    hash --> version[Versione:<br/>data + impronta]
    version --> zones[Peso esatto<br/>di ogni zona]
    zones --> catalog[catalog.json]
```

`just publish italia` prepara una cartella da caricare così com'è sull'hosting: il catalogo, e una
cartella con la versione, con i file dentro. La versione cambia ogni volta che cambia il contenuto, così
nessuna cache confonde due pubblicazioni.

## 6. Sul telefono

### La mappa online

```mermaid
sequenceDiagram
    participant App
    participant MapLibre
    participant Intercettore
    participant Hosting
    App->>Hosting: catalog.json
    Hosting-->>App: versione, indirizzi dei file
    App->>MapLibre: stile con i file online
    MapLibre->>Intercettore: byte 0–126 di osm.pmtiles (intestazione)
    Intercettore->>Hosting: richiesta a intervalli
    Hosting-->>MapLibre: 127 byte
    MapLibre->>Intercettore: byte dell'indice, poi dei tasselli visibili
    Intercettore->>Hosting: richieste a intervalli
    Hosting-->>MapLibre: solo i pezzi chiesti
```

L'app non scarica mai un file intero: MapLibre legge l'intestazione, poi l'indice, poi solo i tasselli
che deve disegnare.

### Le zone offline

Scaricare una zona vuol dire copiarne i pezzi sul telefono, **nella stessa posizione** in cui stanno nei
file online:

```mermaid
flowchart LR
    zone[Confine della zona] --> tiles[Tasselli che la toccano,<br/>a tutti gli zoom]
    tiles --> index[Posizione nei file:<br/>dall'indice PMTiles]
    index --> group[Pezzi vicini<br/>raggruppati]
    group --> download[~40 richieste<br/>per la Valle d'Aosta]
    download --> copy[Copia parziale:<br/>file della stessa dimensione,<br/>il resto vuoto]
```

```mermaid
flowchart LR
    subgraph online["osm.pmtiles online: 1,1 GB"]
        o1["intestazione"] --- o2["..."] --- o3["tasselli della<br/>Valle d'Aosta"] --- o4["... resto d'Italia ..."]
    end
    subgraph phone["Copia sul telefono: stessa dimensione, 14 MB occupati"]
        p1["intestazione"] --- p2["vuoto"] --- p3["tasselli della<br/>Valle d'Aosta"] --- p4["vuoto"]
    end
```

Poi un **intercettore**, dentro il client di rete di MapLibre, risponde a ogni richiesta:

```mermaid
flowchart TB
    req[MapLibre chiede<br/>un pezzo di un file] --> has{La copia locale<br/>ha tutti i byte?}
    has -- sì --> local[Risponde dalla copia:<br/>niente rete, niente dati]
    has -- no --> net[Lascia andare<br/>la richiesta su internet]
```

Così, dove la zona è scaricata, la mappa funziona senza rete, e anche con la rete non consuma dati; fuori
dalla zona, la mappa arriva da internet come sempre.

Una zona porta con sé anche i suoi tasselli delle **quote**: non si vedono sulla mappa, ma servono al core
per sapere la quota dei punti registrati durante un'escursione, anche senza rete.

![La Valle d'Aosta in modalità aereo: la zona scaricata e, attorno, la mappa vuota](img/offline-zone.webp)

### La ricerca

Il motore di ricerca sta nel core Rust. Cerca negli indici delle zone scaricate e, online, in quelli
delle zone che si stanno guardando, e ordina i risultati combinando quanto il nome corrisponde, il peso
della classe, l'importanza dell'elemento e la distanza dal centro della mappa.

![La ricerca: "griv" mentre si scrive](img/search.webp)

## Le immagini

Le immagini di questo documento vanno in `docs/map/img/`. Per catturare una schermata dall'emulatore e
convertirla in WebP (con `libwebp`, `sudo pacman -S libwebp`):

    cd ~/Documents/programmazione/stonemark/docs/map/img
    adb exec-out screencap -p > schermata.png
    cwebp -q 85 schermata.png -o <nome>.webp && rm schermata.png

| File | Cosa mostrare |
|---|---|
| `tinitaly-tiles.webp` | la mappa dei riquadri di TINITALY dal sito dell'INGV, quella con i nomi W e E |
| `built-areas.webp` | facoltativa: le aree costruite di una zona (per esempio le Apuane) aperte in QGIS sopra la mappa |
| `zoom-levels.webp` | la stessa zona, per esempio la Valle di Cogne, agli zoom 9, 12 e 14, affiancate |
| `hillshade-steps.webp` | facoltativa: il terreno in scala di grigi, l'ombreggiatura, le sole ombre sopra la mappa (QGIS) |
| `contours.webp` | le curve sotto la Grivola allo zoom 13, con i tratti azzurri sui ghiacciai |
| `offline-zone.webp` | la mappa in modalità aereo, a uno zoom in cui si vedono la Valle d'Aosta piena e il vuoto attorno |
| `search.webp` | la casella di ricerca con "griv" e i risultati |

Per mettere più schermate affiancate in un'immagine sola, con ImageMagick
(`sudo pacman -S imagemagick`): `magick a.png b.png c.png +append affiancate.png`.