# Misura la velocità della mappa su un'area (build profile già installata)
[group('misure')]
measure area=test_area:
    #!/usr/bin/env bash
    set -euo pipefail
    read -r fps worst janky < <(scripts/perf/measure-map.sh "{{area}}")
    echo "$fps fps, fotogramma più lento $worst ms, scatti $janky"

# Misura tutte le aree di prova, 3 volte ciascuna, e aggiunge i risultati a docs/map/performance.csv
[group('misure')]
benchmark label:
    scripts/perf/benchmark.sh "{{label}}"

# Come benchmark, ma con i dati già generati: per confrontare build diverse dell'app sugli stessi dati
[group('misure')]
benchmark-nogen label:
    BENCHMARK_SKIP_GENERATE=1 scripts/perf/benchmark.sh "{{label}}"

# Misura rapida su un'area sola (di solito le Apuane, la più lenta); il risultato va nel CSV come "rapido"
[group('misure')]
benchmark-quick label area="apuane":
    BENCHMARK_AREAS="{{area}}" scripts/perf/benchmark.sh "{{label}} (rapido)"

# Risultati delle misure di velocità, in tabella
[group('misure')]
performance:
    column -s, -t < docs/map/performance.csv

# Quanti rifugi e bivacchi hanno telefono, sito, posti, gestore, orari e quota
[group('misure')]
hut-coverage pbf="tiles/data/extracts/italia.osm.pbf":
    uv run --project tiles python scripts/data/hut_coverage.py {{pbf}}

# Quanti impianti di risalita non hanno una stazione agli estremi (issue #10)
[group('misure')]
lift-stations pbf="tiles/data/extracts/italia.osm.pbf":
    uv run --project tiles python scripts/data/lift_stations.py {{pbf}}