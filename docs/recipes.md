## L'app sull'emulatore o sul telefono

Con un telefono collegato via USB, `adb` usa quello; altrimenti l'emulatore, che `emu` accende.

| Ricetta | Cosa fa |
|---|---|
| `emu` | accende l'emulatore se è spento e aspetta che Android sia pronto |
| `run` | installa la build di debug e la riavvia |
| `run-profile` | installa la build per le prove di velocità (non di debug) e la riavvia |
| `run-release` | installa la versione di rilascio, firmata con la chiave vera, e la riavvia |
| `stop-app` | chiude l'app senza far cadere l'emulatore |
| `logs` | i messaggi dell'app di sviluppo, compresi quelli di MapLibre (l'app deve essere aperta) |
| `logs-release` | i messaggi della versione di rilascio (l'app deve essere aperta) |
| `geo lat lon` | mette l'emulatore in un punto, come se il GPS lo trovasse lì |
| `airplane on\|off` | accende o spegne la modalità aereo dell'emulatore |
| `record start\|pause\|resume\|finish` | comanda la registrazione senza la schermata (build di sviluppo) |
| `replay file [velocità] [opzioni]` | fa scorrere una traccia GPX sull'emulatore; senza orari, un punto ogni 5 s |
| `activity-stats` | le statistiche dell'ultima attività, con il barometro e senza |
| `screenshot nome lat lon zoom [area]` | una schermata della mappa: con un'area di prova dai suoi file, altrimenti online (serve `serve`) |
| `reset-release` | cancella i dati della versione di rilascio, come appena installata |
| `apk` | prepara `dist/stonemark-<versione>.apk` per chi prova l'app e ne stampa l'impronta |
| `capture nome [cartella]` | cattura lo schermo così com'è in WebP, per i documenti (di solito `docs/app/img`) |

Nota: `serve` passa da `adb reverse`, non dalla rete del telefono. Per provare la schermata "senza
rete" serve la modalità aereo con `serve` spento.

## Generare le mappe
Per un'area di prova o una regione; senza nome, l'area di prova (Gran Paradiso). Le generazioni
girano con un limite di 24 GB di memoria: con 32 GB di RAM, una alla volta.

| Ricetta | Cosa fa |
|---|---|
| `areas` | elenca le aree di prova e le regioni |
| `area [nome]` | genera tutto: dati OSM, ricerca, ombreggiatura, curve |
| `osm [nome]` | solo `osm.pmtiles` e l'elenco degli elementi con un nome |
| `search [nome]` | solo gli indici di ricerca, uno per zona (dopo `osm`) |
| `hillshade [nome]` | solo l'ombreggiatura |
| `contours [nome]` | solo le curve di livello (l'Italia intera: circa 1 ora e 20) |
| `elevation [nome]` | solo i tasselli del terreno (quote, Terrain-RGB, zoom 4–13) |
| `elevation-at lat lon [nome]` | la quota del terreno in un punto, letta dai tasselli: per controllo |
| `update-osm [nome]` | aggiorna gli estratti OSM con le modifiche giornaliere di Geofabrik |
| `refresh [nome]` | la rigenerazione periodica: `update-osm`, `area`, `publish` (l'Italia: circa 3 ore) |
| `sizes [nome]` | peso dei file `.pmtiles` di un'area, o di tutte |
| `stats [nome]` | statistiche dei tasselli per layer e zoom (il tassello più pesante) |
| `doc-images [nomi]` | rifà le immagini dei documenti dai file della pipeline |

## Aree di prova
Per provare la mappa senza catalogo né server, solo nell'app di sviluppo.

| Ricetta | Cosa fa |
|---|---|
| `push-area [nome]` | copia i `.pmtiles` di un'area sull'emulatore e controlla che siano interi |
| `open [nome]` | apre l'app su un'area di prova |

## Pubblicare e servire le mappe
L'ordine tipico dopo una generazione: `publish`, prova in locale con `serve` e l'app di sviluppo,
poi `upload`.

| Ricetta | Cosa fa |
|---|---|
| `publish [nome]` | prepara la cartella da pubblicare: controlli, catalogo, versione |
| `serve [nome]` | offre la cartella pubblicata dal PC a `localhost:8080`, per l'app di sviluppo |
| `upload [nome]` | carica su R2: prima le versioni, poi il catalogo, poi toglie le versioni vecchie |
| `deploy-server` | pubblica il Worker che serve le mappe da R2 |
| `download-zone zona` | apre l'app di sviluppo e scarica una zona del catalogo |
| `update-zones` | apre l'app di sviluppo e aggiorna le zone alla versione nuova |
| `check-updates` | fa partire subito il controllo automatico degli aggiornamenti |
| `reset-offline` | toglie all'app di sviluppo zone, cataloghi salvati e download in coda |

## Controlli
| Ricetta | Cosa fa |
|---|---|
| `fix` | corregge quello che può e controlla tutto: da lanciare prima di ogni commit |
| `check` | tutti i controlli, senza correggere niente (come la CI) |
| `fix-core` / `check-core` | core Rust: formattazione, clippy, test |
| `fix-tiles` / `check-tiles` | pipeline e script Python: ruff, test |
| `check-profile` | test del profilo Planetiler |
| `fmt` | solo la formattazione di core e pipeline |
| `check-android` | formato del Kotlin e APK di debug, come la CI (veloce se `run` è appena passato) |
| `fix-android` | corregge il formato del Kotlin dell'app, poi compila l'APK |
| `fix-profile` | corregge il formato del profilo Planetiler, poi lo controlla |
| `check-lengths` | la lunghezza massima dei file per linguaggio; limiti ed eccezioni in `scripts/check/file_lengths.toml` |

## Misure
| Ricetta | Cosa fa |
|---|---|
| `measure [area]` | velocità della mappa su un'area (build profile già installata) |
| `benchmark etichetta` | tutte le aree di prova, 3 volte, risultati in `docs/map/performance.csv` |
| `benchmark-nogen etichetta` | come `benchmark`, senza rigenerare i dati: per confrontare build dell'app |
| `benchmark-quick etichetta [area]` | misura rapida su un'area sola (di solito le Apuane) |
| `performance` | i risultati delle misure, in tabella |
| `hut-coverage pbf` | quanti rifugi e bivacchi hanno telefono, sito, posti, gestore, orari, quota |
| `lift-stations pbf` | quanti estremi degli impianti hanno una stazione: sul nodo, vicina, nessuna |