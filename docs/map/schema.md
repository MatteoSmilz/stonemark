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