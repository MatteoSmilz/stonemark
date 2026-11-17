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

## poi

Punti di interesse per chi va in montagna. Le aree (es. rifugi disegnati come edifici)
diventano un punto al loro interno.

- Geometria: punto
- Ordine nei tasselli: nell'ordine della tabella (rifugi prima, cartelli per ultimi).

(tabella delle classi)

`shelter` esclude `shelter_type=public_transport|picnic_shelter|field_shelter|sun_shelter|gazebo|changing_rooms`.

(tabella degli attributi)

`drinkable`: `true`/`false` se indicato in OSM con `drinking_water=yes/no`;
`true` per `drinking_water` (fontana) se non indicato; altrimenti assente.

## trail

Sentieri, mulattiere e vie ferrate. I tratti contigui con gli stessi attributi sono uniti.
I percorsi escursionistici sono le relazioni OSM `type=route` con `route=hiking|foot`.

- Geometria: linea
- Zoom: dall'11

| `class` | Da OSM |
|---|---|
| `path` | `highway=path`, `highway=bridleway`, `highway=footway` (escluso `footway=sidewalk|crossing|access_aisle|traffic_island`) |
| `via_ferrata` | `highway=via_ferrata` |
| `road` | qualsiasi `highway` che fa parte di un percorso escursionistico (es. una sterrata del sentiero 1) |

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di tracciato |
| `name` | testo, può mancare | nome del tratto |
| `ref` | testo, può mancare | numero scritto sul singolo tratto |
| `route_ref` | testo, può mancare | numero da mostrare sulla mappa: il primo dei percorsi in ordine naturale (numeri prima, in ordine numerico; poi sigle) |
| `difficulty` | `T`, `E`, `EE`, `EEA`, può mancare | difficoltà nella scala CAI |
| `difficulty_source` | `cai`, `sac`, `via_ferrata`, può mancare | `cai`: da `cai_scale`; `sac`: stimata da `sac_scale`; `via_ferrata`: EEA per definizione |
| `sac_scale` | valori OSM, può mancare | difficoltà SAC originale |
| `trail_visibility` | valori OSM, può mancare | visibilità del tracciato, da `excellent` a `no` |
| `via_ferrata_scale` | testo, può mancare | grado della via ferrata, come in OSM |
| `routes` | testo, può mancare | numeri dei percorsi escursionistici del tratto, ordinati, separati da `;` (es. `1;AV2`) |
| `network` | `iwn`, `nwn`, `rwn`, `lwn`, può mancare | rete più importante tra quelle dei percorsi |
| `route_name` | testo, può mancare | nome del percorso, solo se il tratto appartiene a un percorso soltanto |

Stima della difficoltà da `sac_scale`:

| `sac_scale` | SAC | `difficulty` |
|---|---|---|
| `hiking` | T1 | `T` |
| `mountain_hiking` | T2 | `E` |
| `demanding_mountain_hiking` | T3 | `EE` |
| `alpine_hiking` | T4 | `EE` |
| `demanding_alpine_hiking` | T5 | `EEA` |
| `difficult_alpine_hiking` | T6 | `EEA` |

## contours.pmtiles

Curve di livello dal modello del terreno TINITALY, prodotte dalla pipeline Python.

| Layer | Zoom | Contenuto |
|---|---|---|
| `contour_index` | 11–12 | solo le direttrici (ogni 100 m) |
| `contour` | dal 13 | tutte le curve (ogni 20 m) |

| Attributo | Valori | Significato |
|---|---|---|
| `ele` | numero | quota in metri |
| `glacier` | `true`, `false` | `true` per i tratti su un ghiacciaio OSM (`natural=glacier`) |