# tiles

Pipeline che genera le mappe dell'app in formato PMTiles.

- I dati OpenStreetMap passano dal profilo Planetiler di Stonemark (`profile/`, Kotlin).
- Ombreggiatura e curve di livello nascono dal modello del terreno TINITALY
  (pipeline Python, con GDAL).

Requisiti: uv, Java 21, GDAL.

## Generare un'area

Tutti i file di un'area:

    uv run stonemark-tiles area gran-paradiso 7.10,45.40,7.50,45.65

Il riquadro si scrive come `ovest,sud,est,nord`, in gradi.
Dalla radice del progetto, `just area` genera l'area di test.

Un file alla volta:

    uv run stonemark-tiles osm gran-paradiso 7.10,45.40,7.50,45.65         # dati OSM (profilo Stonemark)
    uv run stonemark-tiles hillshade gran-paradiso 7.10,45.40,7.50,45.65   # ombreggiatura
    uv run stonemark-tiles contours gran-paradiso 7.10,45.40,7.50,45.65    # curve di livello
    uv run stonemark-tiles dem gran-paradiso 7.10,45.40,7.50,45.65         # solo il modello del terreno ritagliato

Comandi del vecchio schema, da togliere al passo 11 della roadmap del profilo:

    uv run stonemark-tiles build-area gran-paradiso 7.10,45.40,7.50,45.65  # dati OSM (OpenMapTiles)
    uv run stonemark-tiles trails gran-paradiso 7.10,45.40,7.50,45.65      # sentieri estratti con GDAL

## Risultati

Ogni area ha la sua cartella in `build/`:

    build/gran-paradiso/
        osm.pmtiles         dati OSM, profilo Stonemark (schema in docs/map/schema.md)
        hillshade.pmtiles   ombreggiatura del rilievo, sole ombre
        contours.pmtiles    curve di livello (ogni 20 m, direttrici ogni 100 m)
        base.pmtiles        vecchio schema OpenMapTiles (in uscita)
        trails.pmtiles      vecchi sentieri estratti con GDAL (in uscita)

Gli altri file nella cartella (GeoTIFF, GeoPackage, VRT, MBTiles) sono passaggi intermedi.

## Struttura

| Percorso | Contenuto |
|---|---|
| `src/stonemark_tiles/cli.py` | i comandi |
| `src/stonemark_tiles/common/` | configurazione, riquadri, download, esecuzione di GDAL |
| `src/stonemark_tiles/terrain/` | modello del terreno, ombreggiatura, curve di livello |
| `src/stonemark_tiles/osm/` | dati OpenStreetMap con il profilo Stonemark |
| `src/stonemark_tiles/legacy/` | vecchio schema OpenMapTiles e sentieri GDAL, da togliere |
| `profile/` | il profilo Planetiler (vedi il suo README) |
| `tests/` | test della pipeline, con la stessa struttura di `src/` |

## Dati

Si scaricano da soli in `data/`, alle versioni indicate in `src/stonemark_tiles/common/config.py`:
lo strumento `pmtiles`, l'estratto OpenStreetMap e (per il vecchio schema) Planetiler.

I riquadri TINITALY vanno scaricati a mano da https://tinitaly.pi.ingv.it
(area di download della versione 1.1) e messi, scompattati, in `data/dem/tinitaly/`.

Né `data/` né `build/` vanno committate.

## Licenze dei dati

- OpenStreetMap: © OpenStreetMap contributors, licenza ODbL.
- TINITALY: Tarquini S., Isola I., Favalli M., Battistini A., Dotta G. (2023).
  TINITALY, a digital elevation model of Italy with a 10 meters cell size
  (Version 1.1). INGV. https://doi.org/10.13127/tinitaly/1.1 — licenza CC BY 4.0.
- Il vecchio schema OpenMapTiles richiede in più l'attribuzione "© OpenMapTiles".

## Controlli prima del commit

    uv run ruff format
    uv run ruff check
    uv run pytest

Oppure, dalla radice del progetto, `just check-tiles`.