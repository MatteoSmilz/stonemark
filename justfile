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