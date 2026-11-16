# Roadmap del profilo Planetiler

Obiettivo: sostituire lo schema OpenMapTiles con un profilo nostro in Kotlin
(`tiles/profile/`), che produca tutti i dati OpenStreetMap della mappa.
Decisione: `docs/decisions/map-data-schema.md`.

## Strategia
- Finché il profilo non è completo, l'app usa ancora `base.pmtiles` (OpenMapTiles).
- Il profilo produce un file separato, `osm.pmtiles`, controllato layer per layer.
- Il cambio avviene in un colpo solo, quando tutti i layer e il nuovo stile sono pronti.
- `docs/map/schema.md` descrive ogni layer: contenuto, zoom, attributi.
  È il contratto tra profilo e stile, e si aggiorna a ogni layer.
- Ogni file è in Kotlin, salvo dove l'API di Planetiler renderebbe il Kotlin
  meno leggibile del Java; la scelta è motivata a ogni file.

## Verifica di ogni layer
- test: oggetti OSM finti finiscono (o non finiscono) nel layer con gli attributi giusti;
- esame visivo su pmtiles.io dell'area del Gran Paradiso;
- peso del file annotato.

## Passi
- [x] 0. Progetto Gradle in Kotlin, profilo con il layer `water`, test
- [x] 1. Integrazione: comando `osm` della pipeline, ricette `just`, CI per `tiles/`, primo `schema.md`
- [x] 2. `waterway`: fiumi e torrenti, per importanza
- [x] 3. `landcover`: bosco, arbusti, prati, pascoli, roccia, ghiaioni, ghiacciai, zone umide; aree unite agli zoom bassi
- [x] 4. `road` e `aerialway`: strade per importanza; funivie, seggiovie, skilift
- [x] 5. `place`: città, paesi, frazioni, alpeggi, valli, con ordine di importanza
- [x] 6. `peak`: cime, colli e passi, con nome e quota; da lontano solo le principali
- [x] 7. `poi`: rifugi, bivacchi, ricoveri, sorgenti, fontane, parcheggi, punti panoramici, campeggi
- [x] 8. `trail`: tutti i sentieri dallo zoom 11, difficoltà, percorsi numerati dalle relazioni, vie ferrate; decisione SAC/CAI
- [ ] 9. `route`: percorsi escursionistici interi (per "Esplora"); rinviabile dopo il passo 11
- [ ] 10. Nuovo stile dell'app sui nuovi layer, con colori della difficoltà e simboli dei rifugi
- [ ] 11. Cambio: `osm.pmtiles` diventa la base; via OpenMapTiles, `planetiler.jar` e `trails.py`

## Pesi (Gran Paradiso)
| Passo | `osm.pmtiles` |
|---|---|
| 1 (water) | 125 KB |
| 2 (waterway) | 645 KB |
| 3 (landcover) | 2,6 MB |
| 4 (road, aerialway) | 3,0 MB |
| 5 (place) | 3,0 MB |
| 6 (peak) | 3,1 MB |
| 7 (poi) | 3,2 MB |
| 8 (trail) | 4,0 MB |