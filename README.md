# Stonemark

App Android gratuita e open source per l'escursionismo in montagna:
mappe offline, tracciamento delle uscite e pianificazione degli itinerari.

## Stato

In preparazione la prima versione di prova (0.1), solo per l'Italia. Oggi l'app fa:

- la mappa escursionistica con sentieri, rifugi, cime, ombreggiatura e curve di livello;
- le mappe offline: regioni, gruppi montuosi o un'area disegnata, scaricate in background e aggiornate
  in automatico;
- la ricerca di cime, rifugi e località su tutta Italia, anche senza rete nelle zone scaricate;
- il pannello di dettaglio di un luogo, con quota, contatti dei rifugi e coordinate.

Non ancora: il tracciamento delle uscite e la pianificazione degli itinerari. Dettagli nella
[roadmap](docs/roadmap.md).

## Provare l'app

Per ora l'APK si riceve direttamente dall'autore. Come installarla e cosa provare:
[guida per chi prova l'app](docs/app/tester-guide.md).

## Com'è fatto

Un'app Android in Kotlin con la mappa disegnata da MapLibre, un core in Rust condiviso, e una
pipeline che prepara le mappe offline in formato PMTiles: OpenStreetMap con un profilo Planetiler
in Kotlin, ombreggiatura e curve di livello dal modello del terreno TINITALY in Python. Le mappe
sono servite da Cloudflare R2 attraverso un piccolo Worker.
Tutti i dettagli in [docs/architecture.md](docs/architecture.md).

## Struttura

| Cartella | Contenuto |
|---|---|
| `android/` | l'app Android (Kotlin, Jetpack Compose, MapLibre) |
| `core/` | logica condivisa in Rust, usata dall'app tramite UniFFI |
| `tiles/` | pipeline che genera le mappe: profilo Planetiler (Kotlin) e terreno (Python, GDAL) |
| `server/` | il Worker di Cloudflare che serve le mappe dal bucket R2 |
| `docs/` | roadmap, decisioni, design, schema dei dati della mappa |

Ogni cartella ha il suo README con i dettagli.

## Sviluppo

I comandi più usati sono raccolti nel `justfile` (serve [just](https://just.systems)):

    just --list            elenco di tutti i comandi
    just check             tutti i controlli: core, pipeline, profilo
    just area              genera le mappe dell'area di test (Gran Paradiso)
    just push-area         copia le mappe sull'emulatore
    just run               installa e avvia l'app di sviluppo sull'emulatore
    just serve italia      offre le mappe dal PC all'app di sviluppo
    just run-release       installa e avvia la versione di rilascio
    just upload italia     pubblica le mappe su R2

Tutte le ricette, con quando usarle: [docs/recipes.md](docs/recipes.md).
Requisiti, installazione e dettagli di ciascuna parte sono nel README della sua cartella.

Requisiti, installazione e dettagli di ciascuna parte sono nel README della sua cartella.
La versione di rilascio, la chiave di firma e il server sono descritti in
[docs/app/release.md](docs/app/release.md).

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