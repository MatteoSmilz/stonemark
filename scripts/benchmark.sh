#!/usr/bin/env bash
cd "$(dirname "$0")/.."

LABEL="${1:?Uso: scripts/benchmark.sh \"descrizione del passo\"}"
AREAS=(grigne dolomiti-sesto gran-paradiso)
RUNS=3
APP=io.github.matteosmilz.stonemark
CSV=docs/map/performance.csv
LOG=/tmp/stonemark-benchmark.log

# Il commit misurato; "+" se ci sono modifiche non ancora committate.
COMMIT="$(git rev-parse --short HEAD)$(git diff --quiet HEAD || echo +)"
DATE="$(date +%Y-%m-%d)"

median() {
    printf '%s\n' "$@" | sort -n | awk '{ v[NR] = $1 } END { print v[int((NR + 1) / 2)] }'
}

max_tile_kb() {
    zcat "$1" | awk -F'\t' '
        NR == 1 { for (i = 1; i <= NF; i++) if ($i == "archived_tile_bytes") c = i; next }
        $c > max { max = $c }
        END { printf "%d", max / 1024 }'
}

[ -f "$CSV" ] || echo "date,commit,label,area,osm_kb,max_tile_kb,fps_avg,fps_min" > "$CSV"
: > "$LOG"

echo "Installo la build profile (dettagli in $LOG)"
just emu >> "$LOG" 2>&1
(cd android && ./gradlew --quiet installProfile) >> "$LOG" 2>&1

for area in "${AREAS[@]}"; do
    echo "$area: genero e copio i dati"
    just osm "$area" >> "$LOG" 2>&1
    just push-area "$area" >> "$LOG" 2>&1

    osm_kb=$(( $(stat -c %s "tiles/build/$area/osm.pmtiles") / 1024 ))
    tile_kb=$(max_tile_kb "tiles/build/$area/osm.pmtiles.layerstats.tsv.gz")

    avgs=()
    mins=()
    for run in $(seq "$RUNS"); do
        adb shell am force-stop "$APP"
        adb shell am start -n "$APP/.MainActivity" --es area "$area" > /dev/null
        sleep 8
        read -r avg min < <(scripts/measure-fps.sh)
        avgs+=("$avg")
        mins+=("$min")
        echo "  misura $run: media $avg fps, minimo $min fps"
    done

    avg=$(median "${avgs[@]}")
    min=$(median "${mins[@]}")
    echo "$DATE,$COMMIT,\"$LABEL\",$area,$osm_kb,$tile_kb,$avg,$min" >> "$CSV"
    echo "  $area: osm $osm_kb KB, tassello max $tile_kb KB, mediana: media $avg fps, minimo $min fps"
done

echo "Risultati aggiunti a $CSV"