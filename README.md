# Stonemark

App Android gratuita e open source per l'escursionismo in montagna:
mappe offline, tracciamento delle uscite e pianificazione degli itinerari.

Stato del progetto: [roadmap](docs/roadmap.md).

## Com'è fatto

Un'app Android in Kotlin con la mappa disegnata da MapLibre, un core in Rust condiviso, e una
pipeline che prepara le mappe offline in formato PMTiles: OpenStreetMap con un profilo Planetiler
in Kotlin, ombreggiatura e curve di livello dal modello del terreno TINITALY in Python.
Tutti i dettagli in [docs/architecture.md](docs/architecture.md).

## Struttura

| Cartella | Contenuto |
|---|---|
| `android/` | l'app Android (Kotlin, Jetpack Compose, MapLibre) |
| `core/` | logica condivisa in Rust, usata dall'app tramite UniFFI |
| `tiles/` | pipeline che genera le mappe: profilo Planetiler (Kotlin) e terreno (Python, GDAL) |
| `docs/` | roadmap, decisioni, design, schema dei dati della mappa |

Ogni cartella ha il suo README con i dettagli.

## Sviluppo

I comandi più usati sono raccolti nel `justfile` (serve [just](https://just.systems)):

    just --list            elenco di tutti i comandi
    just check             tutti i controlli: core, pipeline, profilo
    just area              genera le mappe dell'area di test (Gran Paradiso)
    just push-area         copia le mappe sull'emulatore
    just run               installa e avvia l'app sull'emulatore

Requisiti, installazione e dettagli di ciascuna parte sono nel README della sua cartella.

## Come è sviluppato

Stonemark è sviluppato da MatteoSmilz con l'aiuto di Claude, l'assistente di Anthropic, usato per
discutere le scelte di progetto, scrivere e rivedere il codice e la documentazione fin dall'inizio.
Le decisioni, le prove sul campo e la responsabilità del codice restano dell'autore.

## Licenze

- Codice: MIT (vedi `LICENSE`).
- Dati della mappa: © OpenStreetMap contributors (ODbL).
- Modello del terreno: TINITALY/1.1, INGV (CC BY 4.0).
- Font Barlow: SIL Open Font License. Icone Lucide: ISC.

Le licenze complete di font e icone sono in `android/app/src/main/assets/licenses/`.