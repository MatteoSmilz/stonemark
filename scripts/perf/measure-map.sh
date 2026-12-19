#!/usr/bin/env bash
set -euo pipefail

AREA="${1:?Uso: scripts/perf/measure-map.sh <area>}"
APP=io.github.matteosmilz.stonemark.dev
ACTIVITY=io.github.matteosmilz.stonemark.MainActivity
TIMEOUT_S=40

adb logcat -c

started=$(adb shell am start -n "$APP/$ACTIVITY" --activity-clear-task --es area "$AREA" --ez benchmark true)
if echo "$started" | grep -q "Error"; then
    echo "Impossibile aprire l'app: $started" >&2
    exit 1
fi

for _ in $(seq "$TIMEOUT_S"); do
    sleep 1
    line=$(adb logcat -d -s StonemarkBenchmark:D | grep "result" || true)
    if [ -n "$line" ]; then
        opened=$(adb logcat -d -s StonemarkBenchmark:D | sed -nE 's/.*area=([a-z-]+).*/\1/p' | tail -1)
        if [ "$opened" != "$AREA" ]; then
            echo "L'app si è aperta su \"$opened\" invece che su \"$AREA\"" >&2
            exit 1
        fi
        echo "$line" | sed -E 's/.*fps=([0-9]+) worst_ms=([0-9]+) janky=([0-9]+).*/\1 \2 \3/'
        exit 0
    fi
done

echo "Nessun risultato dopo $TIMEOUT_S secondi: la build profile è installata?" >&2
exit 1