# Catalogo e cartella pubblicata

Contratto tra la pipeline, che pubblica le mappe (`tiles/src/stonemark_tiles/osm/catalog.py`), e
l'app, che le legge (`android/…/catalog/`). Ogni modifica al formato va riportata qui e nelle due
parti.

## La cartella pubblicata

`stonemark-tiles publish <area>` prepara `build/<area>/publish/`, da caricare così com'è sull'hosting:

```
publish/
    catalog.json
    2026-11-27-3f9a1c2b/
        osm.pmtiles
        hillshade.pmtiles
        contours.pmtiles
        search/
            valle-d-aosta.sqlite
            piemonte.sqlite
            …
```

I file nella cartella della versione sono collegamenti fisici ai file dell'area (un secondo nome per lo
stesso contenuto, senza spazio in più). La pipeline sostituisce i suoi file invece di riscriverli, quindi
una versione pubblicata resta com'era anche dopo una nuova generazione, e le zone scaricate da lei
restano valide. `publish` tiene le ultime due versioni e cancella le cartelle più vecchie.

Prima di pubblicare, `publish` controlla che ogni file abbia gli zoom attesi (OSM 0–14, ombreggiatura
8–14, curve 11–13): un file di una generazione non finita ferma la pubblicazione.

## La versione

La versione è la **data** più le prime 8 cifre di un'**impronta** SHA-256 di tutti i file pubblicati
(mappe e indici). Due pubblicazioni con file diversi hanno sempre indirizzi diversi, anche nello
stesso giorno: le cache dell'app e le zone scaricate non mescolano mai i byte di due versioni, che nei
file PMTiles hanno contenuti diversi nelle stesse posizioni.

## `catalog.json`, versione 1

Il catalogo è compatto, senza spazi: per leggerlo, `jq . catalog.json`.

```json
{
  "schema": 1,
  "version": "2026-11-27-3f9a1c2b",
  "files": {
    "osm": { "url": "2026-11-27-3f9a1c2b/osm.pmtiles", "size": 1150000000, "sha256": "…" },
    "hillshade": { "url": "…", "size": 593000000, "sha256": "…" },
    "contours": { "url": "…", "size": 300000000, "sha256": "…" }
  },
  "zones": [
    {
      "id": "valle-d-aosta",
      "name": "Valle d'Aosta",
      "bounds": [6.8015, 45.467, 7.9395, 45.9877],
      "boundary": { "type": "Polygon", "coordinates": [[…]] },
      "download_size": 46000000,
      "search": { "url": "2026-11-27-3f9a1c2b/search/valle-d-aosta.sqlite", "size": 1100000, "sha256": "…" }
    }
  ],
  "attribution": ["© OpenStreetMap contributors (ODbL)", "TINITALY/1.1, INGV (CC BY 4.0)"]
}
```

| Campo | Significato |
|---|---|
| `schema` | versione del formato del catalogo; l'app rifiuta un catalogo con una versione che non conosce |
| `version` | versione della mappa (vedi sopra) |
| `versions` | le versioni ancora pubblicate, dalla più recente (questa compresa, al massimo due): l'app può restare su una versione precedente finché non ha aggiornato le sue zone |
| `files` | i tre file PMTiles: indirizzo, dimensione in byte, impronta SHA-256 |
| `zones` | le zone già pronte: le regioni di `regions.toml` con `zone = true` |
| `zones[].bounds` | ovest, sud, est, nord, in gradi |
| `zones[].label` | longitudine e latitudine del punto dove scrivere il nome: il più lontano dai bordi della parte più grande |
| `zones[].parent` | per un gruppo montuoso dentro un altro, l'identificativo del gruppo che lo contiene |
| `zones[].boundary` | il confine in GeoJSON (Polygon o MultiPolygon), semplificato a circa 200 m e con quattro decimali |
| `zones[].download_size` | il peso esatto dei tasselli della zona nei tre file, a tutti gli zoom |
| `zones[].search` | l'indice di ricerca della zona, se c'è |
| `attribution` | le attribuzioni delle sorgenti, da mostrare nell'app |
| `search_national` | l'indice di ricerca di tutta l'area, letto a pezzi con richieste a intervallo: `url`, `size`, `sha256`; formato in `docs/map/search.md` |

Gli indirizzi sono **relativi al catalogo**: lo stesso catalogo funziona su qualsiasi hosting, e sul
server locale di sviluppo.

## Compatibilità

- L'app ignora i campi che non conosce: si possono aggiungere campi senza cambiare `schema`.
- Un cambiamento incompatibile (un campo tolto o con un significato diverso) richiede di aumentare
  `schema`, e un'app che lo sappia leggere.
- `zones[].search` è facoltativo: i cataloghi pubblicati prima degli indici di ricerca non lo hanno.

## Nell'app

- Il catalogo viene scaricato all'apertura, e salvato (`files/catalog.json`): senza rete l'app usa
  l'ultimo salvato, perché le zone scaricate sono legate alla sua versione.
- Le zone scaricate stanno in `files/offline/<versione>/`; gli indici delle zone non scaricate,
  usati per la ricerca online, in `cache/search/<versione>/`.