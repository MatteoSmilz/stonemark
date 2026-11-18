# Comandi di sviluppo di Stonemark.
# Elenco delle ricette: just --list

set shell := ["bash", "-euo", "pipefail", "-c"]

app_id := "io.github.matteosmilz.stonemark"
avd := "Medium_Phone_API_37.0"
device_maps := "/sdcard/Android/data/" + app_id + "/files/maps"
test_area := "gran-paradiso"

# Accende l'emulatore se è spento e aspetta che Android sia pronto
emu:
    #!/usr/bin/env bash
    set -euo pipefail
    if ! adb get-state > /dev/null 2>&1; then
        nohup ~/Android/Sdk/emulator/emulator -avd {{avd}} -gpu host > /tmp/stonemark-emulator.log 2>&1 &
        echo "Emulatore in avvio, messaggi in /tmp/stonemark-emulator.log"
    fi
    adb wait-for-device
    adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'

# Installa l'app sull'emulatore e la riavvia
run: emu
    cd android && ./gradlew installDebug
    adb shell am force-stop {{app_id}}
    adb shell am start -n {{app_id}}/.MainActivity

# Messaggi dell'app sull'emulatore (compresi quelli di MapLibre). L'app deve essere aperta.
logs:
    #!/usr/bin/env bash
    set -euo pipefail
    pid=$(adb shell pidof -s {{app_id}} || true)
    if [ -z "$pid" ]; then
        echo "L'app non è in esecuzione: avviala con 'just run'."
        echo "Se si chiude da sola, guarda gli arresti anomali: adb logcat -b crash -d | tail -40"
        exit 1
    fi
    adb logcat --pid="$pid"

# Elenca le aree di test (tiles/areas.toml)
areas:
    cd tiles && uv run stonemark-tiles areas

# Genera tutti i file di un'area
area name=test_area:
    cd tiles && uv run stonemark-tiles area {{name}}

# Genera osm.pmtiles di un'area con il profilo di Stonemark
osm name=test_area:
    cd tiles && uv run stonemark-tiles osm {{name}}

# Copia sull'emulatore i file .pmtiles di un'area
push-area name=test_area: emu
    adb shell mkdir -p {{device_maps}}/{{name}}
    cd tiles/build/{{name}} && adb push osm.pmtiles hillshade.pmtiles contours.pmtiles {{device_maps}}/{{name}}/

# Pesi dei file .pmtiles di un'area, o di tutte le aree generate se non indichi un nome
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

# Formatta il codice di core e tiles
fmt:
    cd core && cargo fmt
    cd tiles && uv run ruff format

# Controlli del core Rust, come in CI
check-core:
    cd core && cargo fmt --check
    cd core && cargo clippy --all-targets --all-features -- -D warnings
    cd core && cargo test --all-features

# Controlli della pipeline cartografica
check-tiles:
    cd tiles && uv run ruff format --check
    cd tiles && uv run ruff check
    cd tiles && uv run pytest

# Test del profilo Planetiler
check-profile:
    cd tiles/profile && ./gradlew test

# Tutti i controlli
check: check-core check-tiles check-profile

# Installa la versione per le prove di velocità (non di debug) e la riavvia
run-profile: emu
    cd android && ./gradlew installProfile
    adb shell am force-stop {{app_id}}
    adb shell am start -n {{app_id}}/.MainActivity

    # Misura i fotogrammi al secondo spostando la mappa sempre allo stesso modo (prima: just run-profile)
measure:
    #!/usr/bin/env bash
    set -euo pipefail
    swipe() { adb shell input swipe "$1" "$2" "$3" "$4" 400; sleep 0.6; }
    adb logcat -c
    for i in 1 2 3; do swipe 900 1200 180 1200; done
    for i in 1 2 3; do swipe 540 1900 540 500; done
    for i in 1 2 3; do swipe 180 1200 900 1200; done
    for i in 1 2 3; do swipe 540 500 540 1900; done
    sleep 1
    adb logcat -d -s StonemarkFps:D | awk '/fps/ {
        v = $NF + 0; sum += v; n++
        if (n == 1 || v < min) min = v
    } END {
        if (n == 0) { print "Nessun dato: la build profile è installata e aperta?"; exit 1 }
        printf "campioni %d, media %.0f fps, minimo %.0f fps\n", n, sum / n, min
    }'

# Statistiche dei tasselli di osm.pmtiles di un'area, per layer e zoom
stats name=test_area:
    cd tiles && uv run stonemark-tiles stats {{name}}