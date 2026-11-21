# Etichette della mappa

Font: Barlow Condensed (stretto: più nomi nello stesso spazio). Glifi in
`android/app/src/main/assets/glyphs/`, generati da `android/fonts/build-glyphs.sh`.
Tutte le etichette hanno un alone del colore dello sfondo (`#f6f2e8`), per il principio 1.

| Etichetta | Font | Colore | Quando |
|---|---|---|---|
| città, paesi, frazioni | SemiBold | `#18231e` | allo zoom dei dati |
| località, case isolate | Medium Italic | `#4a5650` | allo zoom dei dati |
| cime e colli (nome e quota) | Medium | `#5a4632` | allo zoom dei dati, sotto il simbolo |
| rifugi, stazioni dei treni | Medium | `#8b3a1c` | dallo zoom 12 (simbolo dall'11) |
| bivacchi, casette vuote | Medium | `#8b3a1c` | dallo zoom 13 (simbolo dal 12) |
| numeri dei sentieri | Medium | `#c0392b` | dallo zoom 13, di lato, ogni 200 px |
| corsi d'acqua | Medium Italic | `#3d7fb8` | dallo zoom 12, lungo la linea |
| quote delle direttrici | Medium | `#9a6f45`, `#4f97c8` sui ghiacciai | dallo zoom 13, lungo la curva, ogni 500 px |
| valli, creste, dorsali | Medium Italic | `#6b5b4a` | dallo zoom 12, lungo la linea o nel punto |
| gruppi montuosi | Medium Italic, maiuscolo spaziato | `#6b5b4a` | dallo zoom 9 |
| laghi, golfi, mari | Medium Italic | `#3d7fb8` | secondo la dimensione; mari dal 5, più grandi e spaziati |
| ghiacciai | Medium Italic | `#4f97c8` | secondo la dimensione, dall'11 |
| fermate degli autobus | Medium | `#8b3a1c` | dallo zoom 15 (simbolo dal 14) |

Priorità nelle collisioni, dalla più alta: località, numeri dei sentieri, corsi d'acqua,
punti di interesse, cime. Punti di interesse e cime perdono solo il nome (`text-optional`), mai il simbolo.
Priorità nelle collisioni, dalla più alta: città, paesi, villaggi e frazioni; numeri dei sentieri; corsi
d'acqua; punti di interesse; località e case isolate; cime; nomi del terreno e dell'acqua; quote delle
curve. Le località minori cedono ai punti di interesse: un rifugio vince sul nome del prato accanto.