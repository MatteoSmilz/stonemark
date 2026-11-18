#!/usr/bin/env bash
set -euo pipefail

swipe() {
    adb shell input swipe "$1" "$2" "$3" "$4" 400
    sleep 0.6
}

adb logcat -c
for _ in 1 2 3; do swipe 900 1200 180 1200; done
for _ in 1 2 3; do swipe 540 1900 540 500; done
for _ in 1 2 3; do swipe 180 1200 900 1200; done
for _ in 1 2 3; do swipe 540 500 540 1900; done
sleep 1

adb logcat -d -s StonemarkFps:D | awk '/fps/ {
    v = $NF + 0; sum += v; n++
    if (n == 1 || v < min) min = v
} END {
    if (n == 0) { print "Nessun dato: la build profile è installata e aperta?" > "/dev/stderr"; exit 1 }
    printf "%.0f %.0f\n", sum / n, min
}'