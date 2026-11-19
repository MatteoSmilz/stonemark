# Sentieri sulla mappa

Tavole di confronto in `boards/`: `trails-options.webp` (tre stili proposti) e `trails-rule.webp`
(la regola scelta, ancora con alone e bordo bianco, poi tolti).

| Linea | Quando |
|---|---|
| continua | sentieri facili (`grade=easy`) e sterrate |
| tratteggiata | sentieri medi (`grade=medium`) |
| a puntini | sentieri difficili (`grade=hard`) |
| grigio chiaro, con piccole croci da vicino | sentieri vietati (`restricted`) |
| croci staccate rosse | vie ferrate |

La categoria è la peggiore tra difficoltà, visibilità del tracciato e terreno; i dettagli sono in
`docs/map/schema.md`. I sentieri abbandonati non sono disegnati.

Colore: `#c0392b` (rosso) se il sentiero ha un numero (`routes` o `ref`), `#3e4743` (antracite) se no.
Le vie ferrate sono sempre rosse.

La linea continua è più sottile e un po' trasparente: senza vuoti, a parità di spessore risulterebbe
il segno più evidente della mappa, mentre i sentieri facili e le sterrate sono i meno importanti da
far notare.

Numeri dei sentieri: dallo zoom 13, il primo numero (`route_ref`), di lato alla linea,
ripetuto ogni 200 pixel.

Scelte:
- niente alone dei percorsi numerati né bordo bianco: il colore basta;
- i tratti di percorso su strada (`class=road`) non hanno un segno proprio: resta la strada;
- le mulattiere non hanno un segno proprio: seguono la difficoltà come gli altri sentieri;
- la difficoltà non indicata ha un segno a sé, per non inventare un grado (principio 3).

Colori in `layers/60-trails.json` e, per le croci, in `MapImages.kt`.

Passerelle e ponti dei sentieri e delle sterrate: due linee sottili antracite ai lati, dallo zoom 14.
Guadi: simbolo con due onde azzurre attraversate dal sentiero, dallo zoom 14.