# docs

| Documento | Contenuto |
|---|---|
| [roadmap.md](roadmap.md) | fasi e stato del progetto |
| [architecture.md](architecture.md) | come è fatto il progetto: parti, dati, pipeline, app, core |
| [map/pipeline.md](map/pipeline.md) | come nasce la mappa, passo per passo, con gli schemi |
| [map/optimization.md](map/optimization.md) | come abbiamo ottimizzato velocità, peso e generazione, con i grafici |
| [development.md](development.md) | come si lavora sul progetto: ricette, server locale, zone di prova |
| [decisions/](decisions/) | decisioni importanti, con contesto e alternative scartate |
| [design/](design/) | principi, struttura delle schermate, ricerca, bozze, icona dell'app; `map/` per colori, sentieri, simboli ed etichette della mappa |
| [map/schema.md](map/schema.md) | schema dei dati della mappa: layer, zoom, attributi |
| [map/catalog.md](map/catalog.md) | il catalogo e la cartella pubblicata |
| [map/search.md](map/search.md) | l'indice di ricerca: cosa contiene, formato, ordinamento dei risultati |
| [map/profile-roadmap.md](map/profile-roadmap.md) | passaggio dallo schema OpenMapTiles al profilo Stonemark |
| [map/performance-roadmap.md](map/performance-roadmap.md) | ottimizzazione della velocità e del peso della mappa |
| [map/completion-roadmap.md](map/completion-roadmap.md) | cosa mancava alla mappa prima dell'ottimizzazione |
| [map/distribution-roadmap.md](map/distribution-roadmap.md) | come le mappe arrivano sul telefono: Italia, catalogo, zone offline, ricerca, aggiornamenti, hosting |

Decisioni:

| Decisione | |
|---|---|
| [map-data-schema.md](decisions/map-data-schema.md) | lo schema dei dati della mappa |
| [map-distribution-online.md](decisions/map-distribution-online.md) | mappa online di tutta l'Italia, zone offline a scelta |
| [offline-zones-sparse-copy.md](decisions/offline-zones-sparse-copy.md) | zone offline come copia parziale dei file online |
| [search-index-pipeline.md](decisions/search-index-pipeline.md) | indice di ricerca preparato dalla pipeline |
| [composite-osm-extracts.md](decisions/composite-osm-extracts.md) | estratti OSM composti, con margine oltre il confine |