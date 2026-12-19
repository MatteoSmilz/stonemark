#!/usr/bin/env bash
cd "$(dirname "$0")/.."

LABEL="${1:?Uso: scripts/perf/benchmark.sh \"descrizione del passo\"}"
LABEL="${LABEL//,/;}"
read -r -a AREAS <<< "${BENCHMARK_AREAS:-grigne dolomiti-sesto gran-paradiso apuane gran-sasso}"
RUNS="${BENCHMARK_RUNS:-3}"
APP=io.github.matteosmilz.stonemark.dev
CSV=docs/map/performance.csv
LOG=/tmp/stonemark-benchmark.log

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

[ -f "$CSV" ] || echo "date,commit,label,area,osm_kb,max_tile_kb,fps,worst_ms,janky" > "$CSV"
: > "$LOG"

if [ "${BENCHMARK_SKIP_GENERATE:-}" = "1" ]; then
    echo "Dati già generati: salto la generazione"
else
    for area in "${AREAS[@]}"; do
        echo "$area: genero i dati"
        just osm "$area" >> "$LOG" 2>&1
    done
fi

echo "Installo la build profile (dettagli in $LOG)"
just emu >> "$LOG" 2>&1
(cd android && ./gradlew --quiet installProfile) >> "$LOG" 2>&1
if ! adb shell pm path "$APP" > /dev/null 2>&1; then
    echo "La build profile non risulta installata sull'emulatore: vedi $LOG" >&2
    exit 1
fi

for area in "${AREAS[@]}"; do
    echo "$area: copio i dati e misuro"
    just push-area "$area" >> "$LOG" 2>&1

    osm_kb=$(( $(stat -c %s "tiles/build/$area/osm.pmtiles") / 1024 ))
    tile_kb=$(max_tile_kb "tiles/build/$area/osm.pmtiles.layerstats.tsv.gz")

    fpss=()
    worsts=()
    jankies=()
    for run in $(seq "$RUNS"); do
        result=$(scripts/perf/measure-map.sh "$area")
        read -r fps worst janky <<< "$result"
        fpss+=("$fps")
        worsts+=("$worst")
        jankies+=("$janky")
        echo "  misura $run: $fps fps, fotogramma più lento $worst ms, scatti $janky"
    done

    fps=$(median "${fpss[@]}")
    worst=$(median "${worsts[@]}")
    janky=$(median "${jankies[@]}")
    echo "$DATE,$COMMIT,\"$LABEL\",$area,$osm_kb,$tile_kb,$fps,$worst,$janky" >> "$CSV"
    echo "  $area: osm $osm_kb KB, tassello max $tile_kb KB, mediana: $fps fps, $worst ms, $janky scatti"
done

echo "Risultati aggiunti a $CSV"