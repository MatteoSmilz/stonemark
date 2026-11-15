# Schema dei dati della mappa

Data: novembre 2026. Stato: accettata.

## Contesto
La mappa di base usava lo schema OpenMapTiles (generato con Planetiler). Limiti emersi:
- non decidiamo noi da che zoom compaiono gli elementi (es. sentieri solo da z13–14);
- mancano dati essenziali: difficoltà, rifugi con dettagli, sorgenti, percorsi numerati;
- contiene dati inutili per noi (edifici, confini, numeri civici) che appesantiscono i file;
- richiede l'attribuzione a OpenMapTiles.

## Decisione
- Tutti i dati da OpenStreetMap, sentieri e percorsi numerati compresi: schema nostro,
  scritto come profilo Planetiler in Kotlin (`tiles/profile/`), al posto di OpenMapTiles.
- Ombreggiatura e curve di livello: pipeline Python con GDAL, come già oggi.
  La pipeline lancia anche il profilo e organizza i file prodotti.

## Alternative scartate
- Restare su OpenMapTiles: i limiti sopra restano.
- Schema YAML di Planetiler: non supporta le relazioni dei percorsi escursionistici.
- Tutto in Python con GDAL: semplificazione agli zoom bassi scadente e lentezza su aree grandi.

## Conseguenze
- Un progetto Gradle in più, in Kotlin come l'app.
- Lo stile dell'app va riscritto sui nuovi layer.
- I sentieri oggi estratti con GDAL (`trails.py`) passano nel profilo; il modulo Python verrà tolto.
- L'OSM viene letto una sola volta per area.