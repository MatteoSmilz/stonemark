# Schema dei dati della mappa

Contratto tra il profilo Planetiler (`tiles/profile/`), che produce `osm.pmtiles`,
e lo stile dell'app (`android/app/src/main/assets/styles/`), che lo disegna.
Ogni modifica a un layer nel profilo va riportata qui.

Altri file della mappa, prodotti dalla pipeline Python:
`hillshade.pmtiles` (ombreggiatura), `contours.pmtiles` (curve di livello).

## water

Aree d'acqua: laghi, bacini, fiumi larghi disegnati come area.

- Geometria: poligono
- Zoom: dal 6; a ogni zoom solo le aree grandi almeno 2 pixel
- Da OSM: `natural=water`, `landuse=reservoir`, `waterway=riverbank`

| Attributo | Valori | Significato |
|---|---|---|
| `class` | `lake`, `river` | `river` per `water=river` o `waterway=riverbank`, altrimenti `lake` |

## waterway

Corsi d'acqua come linee.
I tratti contigui con gli stessi attributi sono uniti in un'unica linea.

- Geometria: linea
- Da OSM: `waterway=river|canal|stream|ditch|drain`

| Tipo (`class`) | Zoom minimo |
|---|---|
| `river` | 8 |
| `canal` | 11 |
| `stream` | 12 |
| `ditch`, `drain` | 14 |

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di corso d'acqua |
| `name` | testo, può mancare | nome |
| `intermittent` | `true`, `false` | `true` se `intermittent=yes`: scorre solo in alcuni periodi |

## landcover

Copertura del suolo. Agli zoom inferiori al 14 le aree vicine della stessa classe sono unite.

- Geometria: poligono
- A ogni zoom solo le aree grandi almeno 2 pixel

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `glacier` | `natural=glacier` | 6 |
| `wood` | `natural=wood`, `landuse=forest` | 7 |
| `rock` | `natural=bare_rock` | 8 |
| `scree` | `natural=scree`, `natural=shingle` | 9 |
| `scrub` | `natural=scrub` | 9 |
| `heath` | `natural=heath` | 9 |
| `grassland` | `natural=grassland`, `landuse=meadow` | 9 |
| `grassland` | `landuse=grass` | 11 |
| `wetland` | `natural=wetland` | 10 |
| `farmland` | `landuse=farmland` | 10 |
| `farmland` | `landuse=orchard`, `landuse=vineyard` | 11 |

Unico attributo: `class`. Nessun nome, perché le aree con attributi diversi non si possono unire.

## road

Strade per importanza. I sentieri non sono qui: stanno nel layer `trail`.
I tratti contigui con gli stessi attributi sono uniti in un'unica linea.

- Geometria: linea

(tabella delle classi delle strade)

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | importanza della strada |
| `name` | testo, può mancare | nome |
| `ref` | testo, può mancare | numero della strada, es. `SS26` |
| `structure` | `bridge`, `tunnel`, oppure assente | ponte o galleria |
| `tracktype` | da `grade1` a `grade5`, solo per `track` | percorribilità della sterrata: da fondo compatto a traccia appena visibile |

## aerialway

Impianti a fune per persone. Le teleferiche per merci (`aerialway=goods`) sono escluse.
I tratti contigui con gli stessi attributi sono uniti.

- Geometria: linea

(tabella delle classi degli impianti)

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di impianto |
| `name` | testo, può mancare | nome |

## place

Nomi dei luoghi. Solo luoghi con un nome. Le località disegnate in OSM come aree
diventano un punto al loro interno.

- Geometria: punto
- Ordine nei tasselli: per importanza del tipo, poi per popolazione (i più importanti prima).
  Nello stile, quando due nomi si sovrappongono, MapLibre mostra il primo.

(tabella delle classi: class, da OSM, zoom minimo; senza la colonna dell'importanza)

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di luogo |
| `name` | testo | nome, come in OSM; in Valle d'Aosta può essere bilingue |
| `population` | numero intero, può mancare | abitanti |

## peak

Cime e colli. Solo punti: le cime disegnate in OSM come aree sono escluse.

- Geometria: punto
- Fino allo zoom 12, in ogni cella di 64 × 64 pixel restano al massimo 2 elementi, i più importanti.
- Ordine nei tasselli per importanza (i più importanti prima): cime prima dei colli; poi
  collegamento a Wikipedia/Wikidata; poi prominenza (tag `prominence`), se presente; poi quota.

(tabella delle classi: class, da OSM, zoom minimo)

| Attributo | Valori | Significato |
|---|---|---|
| `class` | `peak`, `saddle` | cima, oppure colle o passo |
| `name` | testo, può mancare (solo cime) | nome |
| `ele` | numero intero, può mancare | quota in metri |