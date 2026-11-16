# tiles

Pipeline che genera le mappe dell'app in formato PMTiles, a partire dai dati
OpenStreetMap e dal modello del terreno TINITALY.

Requisiti: uv, Java 21, GDAL.

## Generare un'area

Tutti i file di un'area in una volta:

    uv run stonemark-tiles area gran-paradiso 7.10,45.40,7.50,45.65

Il riquadro si scrive come `ovest,sud,est,nord`, in gradi.

Oppure un file alla volta:

    uv run stonemark-tiles build-area gran-paradiso 7.10,45.40,7.50,45.65   # dati OSM
    uv run stonemark-tiles hillshade gran-paradiso 7.10,45.40,7.50,45.65    # ombreggiatura
    uv run stonemark-tiles contours gran-paradiso 7.10,45.40,7.50,45.65     # curve di livello
    uv run stonemark-tiles osm gran-paradiso 7.10,45.40,7.50,45.65          # dati OSM (profilo Stonemark)

Durante il passaggio dal vecchio schema al profilo Stonemark, `base.pmtiles` (OpenMapTiles)
e `osm.pmtiles` (profilo) convivono. Vedi `docs/map/profile-roadmap.md`.

Solo il modello del terreno, ritagliato sull'area (passaggio intermedio, utile per controlli):

    uv run stonemark-tiles dem gran-paradiso 7.10,45.40,7.50,45.65

## Risultati

Ogni area ha la sua cartella in `build/`:

    build/gran-paradiso/
        base.pmtiles        dati OpenStreetMap
        hillshade.pmtiles   ombreggiatura del rilievo
        contours.pmtiles    curve di livello (ogni 20 m, direttrici ogni 100 m)

Gli altri file nella cartella (GeoTIFF, GeoPackage, VRT) sono passaggi intermedi:
all'app servono solo i tre `.pmtiles`.

## Dati

Planetiler, lo strumento `pmtiles` e l'estratto OpenStreetMap vengono scaricati
automaticamente in `data/`, alle versioni indicate in `src/stonemark_tiles/config.py`.

I riquadri TINITALY vanno scaricati a mano da
https://tinitaly.pi.ingv.it (area di download della versione 1.1)
e messi in `data/dem/tinitaly/`, scompattati.

Né `data/` né `build/` vanno committate: si rigenerano con i comandi qui sopra.

## Licenze dei dati

- OpenStreetMap: © OpenStreetMap contributors, licenza ODbL.
- TINITALY: Tarquini S., Isola I., Favalli M., Battistini A., Dotta G. (2023).
  TINITALY, a digital elevation model of Italy with a 10 meters cell size
  (Version 1.1). INGV. https://doi.org/10.13127/tinitaly/1.1 — licenza CC BY 4.0.

Entrambe richiedono l'attribuzione, che compare nella mappa dell'app.

## Controlli prima del commit

    uv run ruff format
    uv run ruff check
    uv run pytest