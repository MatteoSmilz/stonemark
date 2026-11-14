# tiles

Pipeline che genera le mappe dell'app in formato PMTiles dai dati OpenStreetMap.

Requisiti: uv, Java 21.

Generare l'area di test del Gran Paradiso:

    uv run stonemark-tiles build-area gran-paradiso 7.10,45.40,7.50,45.65

Preparare il modello del terreno (servono i riquadri TINITALY in `data/dem/tinitaly/`):

    uv run stonemark-tiles dem gran-paradiso 7.10,45.40,7.50,45.65

Generare l'ombreggiatura:

    uv run stonemark-tiles hillshade gran-paradiso 7.10,45.40,7.50,45.65

Il risultato è in `build/`. I dati scaricati sono in `data/`.
Nessuna delle due cartelle va committata.

Controlli prima del commit:

    uv run ruff format
    uv run ruff check
    uv run pytest