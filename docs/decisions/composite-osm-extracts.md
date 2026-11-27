# Estratti OSM composti, con margine oltre il confine

Data: novembre 2026. Stato: in uso.

## Contesto
Gli estratti di Geofabrik sono ritagliati sul confine, e perdono i nodi che ci stanno sopra: la vetta del
Cervino mancava sia nell'estratto del Nord-Ovest sia in quello dell'Italia, e la mappa finiva sul bordo
del ritaglio. Il progetto punta un giorno a coprire tutte le Alpi.

## Decisione
Un estratto composto (`tiles/extracts.toml`) unisce più estratti di Geofabrik con osmium e li ritaglia
sul confine di alcune regioni o stati, allargato di un margine. L'Italia è l'Italia più Svizzera,
Austria, Slovenia e Francia alpina, ritagliate a 10 km oltre il confine.

## Alternative
- Gli estratti di Geofabrik così come sono: perdono le cime di confine.
- Un margine fisso scritto nel codice per l'Italia: non servirebbe per le Alpi.

## Conseguenze
- Circa 5 GB da scaricare (gli estratti vanno scaricati lo stesso giorno, per non avere versioni diverse
  degli stessi oggetti), cinque minuti per unire e ritagliare.
- Per le Alpi basterà una voce in `extracts.toml` e una in `regions.toml`.