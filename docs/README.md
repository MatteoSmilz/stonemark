# docs

Per cominciare:

| Documento | Contenuto |
|---|---|
| [roadmap.md](roadmap.md) | fasi e stato del progetto |
| [architecture.md](architecture.md) | come è fatto il progetto: parti, dati, pipeline, app, core |
| [development.md](development.md) | come si lavora sul progetto: server locale, zone di prova |
| [recipes.md](recipes.md) | tutte le ricette di `just`, per cosa si vuole fare |

L'app e il rilascio:

| Documento | Contenuto |
|---|---|
| [app/release-roadmap.md](app/release-roadmap.md) | cosa manca perché l'app la possa usare chiunque (fase 4) |
| [app/release.md](app/release.md) | versione di rilascio, chiave di firma, R8, server e costi |
| [app/device-test.md](app/device-test.md) | come provare l'app su un telefono vero, con la lista di controllo |
| [app/tester-guide.md](app/tester-guide.md) | guida per chi prova l'app |
| [app/tracking-roadmap.md](app/tracking-roadmap.md) | il tracciamento delle escursioni (fase 5) |
| [design/](design/) | principi, struttura delle schermate, ricerca, bozze, icona dell'app; `map/` per colori, sentieri, simboli ed etichette della mappa |

La mappa:

| Documento | Contenuto |
|---|---|
| [map/pipeline.md](map/pipeline.md) | come nasce la mappa, passo per passo, con gli schemi |
| [map/schema.md](map/schema.md) | schema dei dati della mappa: layer, zoom, attributi, id |
| [map/catalog.md](map/catalog.md) | il catalogo e la cartella pubblicata |
| [map/search.md](map/search.md) | l'indice di ricerca: cosa contiene, formato, indice nazionale, ordinamento dei risultati |
| [map/offline-zones-roadmap.md](map/offline-zones-roadmap.md) | le zone offline: regioni, aree disegnate, gruppi montuosi, download, aggiornamenti |
| [map/optimization.md](map/optimization.md) | come abbiamo ottimizzato velocità, peso e generazione, con i grafici |

Decisioni, con contesto e alternative scartate ([decisions/](decisions/)):

| Decisione | |
|---|---|
| [map-data-schema.md](decisions/map-data-schema.md) | lo schema dei dati della mappa |
| [map-distribution-online.md](decisions/map-distribution-online.md) | mappa online di tutta l'Italia, zone offline a scelta |
| [offline-zones-sparse-copy.md](decisions/offline-zones-sparse-copy.md) | zone offline come copia parziale dei file online |
| [search-index-pipeline.md](decisions/search-index-pipeline.md) | indice di ricerca preparato dalla pipeline |
| [composite-osm-extracts.md](decisions/composite-osm-extracts.md) | estratti OSM composti, con margine oltre il confine |

Roadmap concluse, per la storia:

| Documento | Contenuto |
|---|---|
| [map/profile-roadmap.md](map/profile-roadmap.md) | passaggio dallo schema OpenMapTiles al profilo Stonemark |
| [map/completion-roadmap.md](map/completion-roadmap.md) | cosa mancava alla mappa prima dell'ottimizzazione |
| [map/performance-roadmap.md](map/performance-roadmap.md) | ottimizzazione della velocità e del peso della mappa |
| [map/distribution-roadmap.md](map/distribution-roadmap.md) | come le mappe arrivano sul telefono: Italia, catalogo, zone offline, ricerca, aggiornamenti, hosting |