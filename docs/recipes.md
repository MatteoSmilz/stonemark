# Ricette di just

Tutte le ricette del `justfile`, raggruppate per cosa si vuole fare. L'elenco sempre aggiornato, con
i commenti presi dal justfile, è `just --list`; qui ci sono anche quando usarle e in che ordine.
Chi aggiunge o cambia una ricetta aggiorna anche questo file.

## L'app sull'emulatore o sul telefono
Le ricette che usano l'emulatore lo accendono da sole (`emu`). Con un telefono collegato via cavo
parlano con il telefono: l'emulatore va spento, o va scelto il dispositivo con `ANDROID_SERIAL`.

| Ricetta | Cosa fa |
|---|---|
| `emu` | accende l'emulatore se è spento e aspetta che Android sia pronto |
| `run` | installa e avvia l'app di sviluppo (Stonemark dev, `….stonemark.dev`) |
| `run-profile` | installa e avvia la build per le misure di velocità (stesso id dell'app di sviluppo) |
| `run-release` | installa e avvia la versione di rilascio, firmata e ridotta da R8 |
| `logs` / `logs-release` | i messaggi dell'app di sviluppo o di rilascio; l'app deve essere aperta |
| `stop-app` | chiude l'app di sviluppo senza far cadere l'emulatore |
| `screenshot nome lat lon zoom [area]` | apre l'app in un punto e salva `docs/map/img/<nome>.webp` |
| `geo lat lon` | sposta il GPS dell'emulatore; l'app deve avere la posizione attiva |
| `replay file [velocità] [opzioni]` | fa scorrere una traccia GPX sull'emulatore; senza orari, un punto ogni 5 s |
| `airplane on\|off` | accende o spegne la modalità aereo dell'emulatore |
| `reset-release` | cancella i dati della versione di rilascio, come appena installata |
| `apk` | prepara `dist/stonemark-<versione>.apk` per chi prova l'app e ne stampa l'impronta |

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