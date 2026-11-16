# Comandi di sviluppo di Stonemark.
# Elenco delle ricette: just --list

set shell := ["bash", "-euo", "pipefail", "-c"]

app_id := "io.github.matteosmilz.stonemark"
avd := "Medium_Phone_API_37.0"
device_maps := "/sdcard/Android/data/" + app_id + "/files/maps"
test_area := "gran-paradiso"
test_bounds := "7.10,45.40,7.50,45.65"

# Accende l'emulatore se è spento e aspetta che Android sia pronto
emu:
    #!/usr/bin/env bash
    set -euo pipefail
    if ! adb get-state > /dev/null 2>&1; then
        nohup ~/Android/Sdk/emulator/emulator -avd {{avd}} -gpu host > /tmp/stonemark-emulator.log 2>&1 &
    fi
    adb wait-for-device
    adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'

# Installa l'app sull'emulatore e la riavvia
run: emu
    cd android && ./gradlew installDebug
    adb shell am force-stop {{app_id}}
    adb shell am start -n {{app_id}}/.MainActivity

# Genera tutti i file di un'area (riquadro: ovest,sud,est,nord)
area name=test_area bounds=test_bounds:
    cd tiles && uv run stonemark-tiles area {{name}} {{bounds}}

# Copia sull'emulatore i file .pmtiles di un'area
push-area area=test_area: emu
    adb shell mkdir -p {{device_maps}}/{{area}}
    cd tiles/build/{{area}} && adb push base.pmtiles trails.pmtiles hillshade.pmtiles contours.pmtiles {{device_maps}}/{{area}}/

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

# Tutti i controlli
check: check-core check-tiles check-profile

# Messaggi della mappa dall'emulatore, utili quando qualcosa non compare
logs:
    adb logcat | grep -i maplibre

# Genera osm.pmtiles di un'area con il profilo di Stonemark
osm name=test_area bounds=test_bounds:
    cd tiles && uv run stonemark-tiles osm {{name}} {{bounds}}

# Test del profilo Planetiler
check-profile:
    cd tiles/profile && ./gradlew test