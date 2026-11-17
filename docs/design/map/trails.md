# Sentieri sulla mappa

Confronti sulla tela di design: tavole "Mappa – difficoltà dei sentieri" e "Mappa – sentieri, regola scelta".

| Linea | Quando |
|---|---|
| continua | sentieri T |
| tratteggiata | sentieri E |
| a puntini | sentieri EE ed EEA |
| tratteggio corto e sottile | difficoltà non indicata |
| croci staccate | vie ferrate |

Colore: `#c0392b` (rosso) se il sentiero ha un numero (`routes` o `ref`), `#3e4743` (antracite) se no.
Le vie ferrate sono sempre rosse: sono itinerari identificati anche quando in OSM manca il numero.

Scelte:
- niente alone dei percorsi numerati né bordo bianco: il colore basta;
- i tratti di percorso su strada (`class=road`) non hanno un segno proprio: resta la strada;
- la difficoltà non indicata ha un segno a sé, per non inventare un grado (principio 3).
- le mulattiere non hanno un segno proprio: seguono la difficoltà come gli altri sentieri.

I colori stanno nello stile (`layers/60-trails.json`) e, per le croci, in `MapImages.kt`.