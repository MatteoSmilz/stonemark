# tiles

Pipeline che genera le mappe dell'app in formato PMTiles, un'area alla volta.

- I dati OpenStreetMap passano dal profilo Planetiler di Stonemark (`profile/`, Kotlin).
- Ombreggiatura e curve di livello nascono dal modello del terreno TINITALY
  (pipeline Python, con GDAL).

Requisiti: uv, Java 21, GDAL.

## Aree

Le aree di test sono in `areas.toml`: per ognuna, il riquadro (ovest, sud, est, nord, in gradi)
e l'estratto OSM di Geofabrik da cui prendere i dati.

    uv run stonemark-tiles areas                    # elenco delle aree
    uv run stonemark-tiles area dolomiti-sesto      # tutti i file di un'area

Un file alla volta:

    uv run stonemark-tiles osm dolomiti-sesto        # dati OSM (profilo Stonemark)
    uv run stonemark-tiles hillshade dolomiti-sesto  # ombreggiatura
    uv run stonemark-tiles contours dolomiti-sesto   # curve di livello
    uv run stonemark-tiles dem dolomiti-sesto        # solo il modello del terreno ritagliato
    uv run stonemark-tiles fetch dolomiti-sesto      # solo i download

Dalla radice del progetto: `just area <nome>`, `just osm <nome>`.

## Regioni

Le regioni da distribuire sono in `regions.toml`: per ognuna il nome, il codice ISO 3166-2 e l'estratto
OSM. Si generano come le aree, con lo stesso comando:

    uv run stonemark-tiles area valle-d-aosta

La prima volta il confine della regione viene estratto da OSM e salvato in `build/<regione>/`
(`boundary.gpkg` e `boundary.poly`). Se questi file ci sono, la pipeline li usa: il modello del
terreno viene ritagliato sul confine allargato di 1 km, e Planetiler scrive solo i tasselli che
toccano la regione (`--polygon`). Le aree di prova non li hanno, e restano riquadri.

## Risultati

    build/<area>/
        osm.pmtiles         dati OSM (schema in docs/map/schema.md)
        hillshade.pmtiles   ombreggiatura, sole ombre
        contours.pmtiles    curve di livello, azzurre sui ghiacciai

Gli altri file nella cartella (GeoTIFF, GeoPackage, VRT, WKT, MBTiles) sono passaggi intermedi.

## Dati

Si scaricano da soli in `data/`, solo quelli che servono all'area:
- lo strumento `pmtiles`;
- l'estratto OpenStreetMap della ripartizione indicata in `areas.toml`;
- i poligoni del mare di tutto il mondo (`water-polygons-split-4326.zip`, circa 1 GB, una volta sola),
  da osmdata.openstreetmap.de, ricavati dalle linee di costa OSM;
- i riquadri TINITALY 1.1 che coprono l'area, in `data/dem/tinitaly/`. Oltre i 1000 km di est
  (UTM 32N) TINITALY usa un altro schema di nomi, non ancora supportato.

Né `data/` né `build/` vanno committate.

## Struttura

| Percorso | Contenuto |
|---|---|
| `src/stonemark_tiles/cli.py` | i comandi |
| `src/stonemark_tiles/common/` | configurazione, aree, riquadri, download, esecuzione di GDAL |
| `src/stonemark_tiles/terrain/` | TINITALY, modello del terreno, ombreggiatura, curve, ghiacciai |
| `src/stonemark_tiles/osm/` | profilo Stonemark e aree residenziali passate al profilo |
| `profile/` | il profilo Planetiler (vedi il suo README) |
| `tests/` | test della pipeline, con la stessa struttura di `src/` |

## Licenze dei dati

- OpenStreetMap: © OpenStreetMap contributors, licenza ODbL.
- TINITALY: Tarquini S., Isola I., Favalli M., Battistini A., Dotta G. (2023).
  TINITALY, a digital elevation model of Italy with a 10 meters cell size
  (Version 1.1). INGV. https://doi.org/10.13127/tinitaly/1.1 — licenza CC BY 4.0.

## Controlli prima del commit

    uv run ruff format
    uv run ruff check
    uv run pytest

Oppure, dalla radice del progetto, `just check-tiles`.