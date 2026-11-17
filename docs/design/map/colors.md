# Colori della mappa

## Copertura del suolo

Scelta: tavolozza **B · Topografica** (confronto in `palette-options.webp`).

Motivi:
- tinte ben separate (verde, giallo, oliva, grigio, azzurro): restano distinguibili
  anche sotto l'ombreggiatura, a differenza della tavolozza precedente, tutta chiara;
- abbastanza chiare da lasciare il sentiero rosso come elemento più visibile (principio 1);
- roccia e ghiaione distinti: sono i terreni più importanti in alta quota.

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

I valori usati davvero sono in `android/app/src/main/assets/styles/stonemark/layers/`:
questa tabella va aggiornata se cambiano.

## Motivi di roccia e ghiaione

Scelta: roccia con tratti brevi e fitti (variante 3b delle tavole "Mappa – motivi"),
ghiaione con puntini piccoli e fitti. Dallo zoom 12. Generati da
`android/icons/map-patterns/generate_patterns.py`.

## Curve di livello

Colore `#9a6f45`. Curve normali più leggere, direttrici (ogni 100 m) più marcate;
opacità e spessore crescono con lo zoom. Valori in `layers/30-contours.json`.

## Da fare
- Curve di livello azzurre sui ghiacciai (provate nella tavolozza, da fare nella pipeline).
- Motivi per roccia e ghiaione.