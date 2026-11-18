# Glifi della mappa

Le etichette della mappa usano glifi SDF nel formato di MapLibre, generati dai font
Barlow Condensed (SemiBold, Medium, Medium Italic) di Google Fonts, licenza OFL.

    ./build-glyphs.sh

Serve `build_pbf_glyphs` (`cargo install build_pbf_glyphs`). I glifi vanno in
`app/src/main/assets/glyphs/<nome-font>/`, e il nome della cartella è quello usato nello stile
(`text-font`). La cartella viene rigenerata da zero a ogni esecuzione.