# Colori della mappa

Tavole di confronto in `boards/`: `palette-options.webp` (tavolozza), `patterns-options.webp` e
`patterns-options-2.webp` (motivi di roccia e ghiaione).

## Copertura del suolo

Scelta: tavolozza **B · Topografica**. Tinte ben separate, che restano distinguibili sotto
l'ombreggiatura, abbastanza chiare da lasciare i sentieri in primo piano (principio 1).

| Classe | Colore |
|---|---|
| sfondo | `#f6f2e8` |
| `glacier` | `#d6eaf8`, bordo `#7fb3d5` |
| `rock` | `#d3cbc0` |
| `scree` | `#e3ddd2` |
| `heath` | `#dcd9a1` |
| `grassland` | `#e2edc0` |
| `scrub` | `#c3dc9a` |
| `wood` | `#a9cf8f` |
| `wetland` | `#c7e2db` |
| `farmland` | `#f1e8c4` |
| `residential` | `#e6dcec` |
| `quarry` | `#efede9`, righe diagonali `#9a9286`, bordo `#8f887d` |

## Edifici

Viola come le carte Kompass: `#b49bc9`, bordo `#9a7fb3`. Sopra l'ombreggiatura, quindi pieni
anche sui versanti in ombra. Dallo zoom 12 (isolati, un po' trasparenti), dal 14 case singole.

## Motivi di roccia e ghiaione

Dallo zoom 12. Roccia: tratti brevi e fitti (variante 3b). Ghiaione: puntini piccoli e fitti. Cave: righe diagonali a 45° (variante B della tavola "Mappa – cave"), dallo zoom 12; bordo continuo dall'11.
Generati da `android/icons/map-patterns/generate_patterns.py`.

## Curve di livello

Marrone `#9a6f45`, azzurro `#4f97c8` sui ghiacciai. Curve normali leggere,
direttrici (ogni 100 m) più marcate; opacità e spessore crescono con lo zoom.

I valori usati davvero sono in `android/app/src/main/assets/styles/stonemark/layers/`:
questo documento va aggiornato se cambiano.

## Ferrovie

Linea scura `#3a3a3a` con tratteggio bianco al centro dallo zoom 11 (stile Kompass); binari di
servizio più sottili; gallerie con il tratteggio grigio delle gallerie stradali.

## Confini e parchi

Confine di stato: viola `#7b3f80`, tratto e punto. Confine di regione: `#8a6b8f`, tratteggiato, più sottile.
Parchi: fascia verde `#4c9a2a` trasparente lungo il bordo, con il bordo tratteggiato `#3e7d22`; nome
in corsivo verde. Tutti sotto le curve di livello.