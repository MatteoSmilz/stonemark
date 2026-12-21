# Elenca le aree di prova e le regioni
[group('mappe')]
areas:
    cd tiles && uv run stonemark-tiles areas

# Genera tutto per un'area o una regione: dati OSM, ricerca, ombreggiatura, curve
[group('mappe')]
area name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles area {{name}}

# Genera osm.pmtiles (e l'elenco degli elementi con un nome) di un'area
[group('mappe')]
osm name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles osm {{name}}

# Genera gli indici di ricerca di un'area, uno per zona (dopo osm)
[group('mappe')]
search name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles search {{name}}

# Genera hillshade.pmtiles di un'area (ombreggiatura)
[group('mappe')]
hillshade name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles hillshade {{name}}

# Genera contours.pmtiles di un'area (curve di livello)
[group('mappe')]
contours name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles contours {{name}}

# Genera elevation.pmtiles di un'area (quote del terreno, Terrain-RGB)
[group('mappe')]
elevation name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles elevation {{name}}

# La quota del terreno in un punto, dai tasselli di un'area: per controllare (latitudine, longitudine)
[group('mappe')]
elevation-at lat lon name=test_area:
    uv run --project tiles python scripts/data/elevation_at.py {{name}} {{lat}} {{lon}}

# Aggiorna gli estratti OSM di un'area con le modifiche giornaliere di Geofabrik
[group('mappe')]
update-osm name=test_area:
    cd tiles && uv run stonemark-tiles update-osm {{name}}

# La rigenerazione periodica: estratti aggiornati, generazione, pubblicazione (l'Italia: circa 3 ore)
[group('mappe')]
refresh name="italia": (update-osm name) (area name) (publish name)

# Pesi dei file .pmtiles di un'area, o di tutte le aree generate se non indichi un nome
[group('mappe')]
sizes name="":
    #!/usr/bin/env bash
    set -euo pipefail
    cd tiles/build
    if [ -n "{{name}}" ]; then
        areas="{{name}}"
    else
        areas=$(ls -d */ | tr -d /)
    fi
    for area in $areas; do
        total=0
        echo "$area"
        for file in "$area"/*.pmtiles; do
            bytes=$(stat -c %s "$file")
            total=$((total + bytes))
            printf "    %-20s %8s\n" "$(basename "$file")" "$(numfmt --to=iec --suffix=B "$bytes")"
        done
        printf "    %-20s %8s\n" "totale" "$(numfmt --to=iec --suffix=B "$total")"
    done

# Statistiche dei tasselli di osm.pmtiles di un'area, per layer e zoom
[group('mappe')]
stats name=test_area:
    cd tiles && uv run stonemark-tiles stats {{name}}

# Immagini dei documenti fatte dai file della pipeline, in docs/map/img/ (senza nomi: tutte)
[group('mappe')]
doc-images *names:
    cd tiles && uv run --group docs python ../scripts/docs/doc_images.py {{names}}