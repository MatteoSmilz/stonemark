# Etichette della mappa

Font: Barlow Condensed (stretto: più nomi nello stesso spazio). Glifi in
`android/app/src/main/assets/glyphs/`, generati da `android/fonts/build-glyphs.sh`.

Tutte le etichette hanno un alone del colore dello sfondo (`#f6f2e8`), per il principio 1.

| Etichetta | Font | Colore | Da zoom |
|---|---|---|---|
| città, paesi, frazioni | SemiBold | `#18231e` | dati |
| località, case isolate | Medium Italic | `#4a5650` | dati |
| cime e colli (nome e quota) | Medium | `#5a4632` | dati |
| rifugi e bivacchi | Medium | `#8b3a1c` | 13 |
| numeri dei sentieri | Medium | `#c0392b` | 13 |
| corsi d'acqua | Medium Italic | `#3d7fb8` | 12 |

Priorità nelle collisioni, dalla più alta: località, numeri dei sentieri, corsi d'acqua,
cime, rifugi. Cime e rifugi perdono solo il nome (`text-optional`), mai il simbolo.