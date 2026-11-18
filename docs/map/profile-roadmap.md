# Roadmap del profilo Planetiler

Obiettivo: sostituire lo schema OpenMapTiles con un profilo nostro in Kotlin
(`tiles/profile/`), che produca tutti i dati OpenStreetMap della mappa.
Decisione: `docs/decisions/map-data-schema.md`. Schema dei dati: `schema.md`.

## Passi
- [x] 0. Progetto Gradle in Kotlin, profilo con il layer `water`, test
- [x] 1. Integrazione: comando `osm` della pipeline, ricette `just`, CI per `tiles/`
- [x] 2. `waterway`: fiumi e torrenti, per importanza
- [x] 3. `landcover`, con unione delle aree agli zoom bassi
- [x] 4. `road` e `aerialway`
- [x] 5. `place`, ordinato per importanza
- [x] 6. `peak`: notorietà, prominenza, quota; griglia agli zoom bassi
- [x] 7. `poi`
- [x] 8. `trail`: difficoltà CAI (stimata da SAC), percorsi numerati dalle relazioni
- [ ] 9. `route`: percorsi escursionistici interi (per "Esplora"); rinviato
- [x] 10. Nuovo stile dell'app sui nuovi layer
- [x] 11. Cambio: via OpenMapTiles, `planetiler.jar` e `trails.py`

Aggiunte dopo il cambio:
- [x] `building` e la classe `residential` della copertura del suolo
- [x] Rifugi, bivacchi e malghe riconosciuti anche dal nome (`HutNames`)
- [x] Ristoranti in paese esclusi: aree residenziali (dalla pipeline) e cerchi attorno ai centri abitati

## Pesi di `osm.pmtiles`
| Passo | Gran Paradiso |
|---|---|
| 1 (water) | 125 KB |
| 2 (waterway) | 645 KB |
| 3 (landcover) | 2,6 MB |
| 4 (road, aerialway) | 3,0 MB |
| 5 (place) | 3,0 MB |
| 6 (peak) | 3,1 MB |
| 7 (poi) | 3,2 MB |
| 8 (trail) | 4,0 MB |

Dolomiti di Sesto, con edifici e aree residenziali: 2,8 MB.

## Da tenere d'occhio
- Copertura del suolo pesante agli zoom 9–11 nelle Dolomiti (~100 KB per tassello):
  rivedere l'unione delle aree con gli estratti per regione.