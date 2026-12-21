set shell := ["bash", "-euo", "pipefail", "-c"]

app_id := "io.github.matteosmilz.stonemark.dev"
release_id := "io.github.matteosmilz.stonemark"
main_activity := "io.github.matteosmilz.stonemark.MainActivity"
avd := "Medium_Phone_API_37.0"
device_maps := "/sdcard/Android/data/" + app_id + "/files/maps"
test_area := "gran-paradiso"
memory_limit := "systemd-run --user --scope --quiet -p MemoryMax=24G"

# Accende l'emulatore se è spento e aspetta che Android sia pronto
[group('app')]
emu:
    #!/usr/bin/env bash
    set -euo pipefail
    if ! adb get-state > /dev/null 2>&1; then
        nohup ~/Android/Sdk/emulator/emulator -avd {{avd}} -gpu host -no-snapshot > /tmp/stonemark-emulator.log 2>&1 &
        echo "Emulatore in avvio, messaggi in /tmp/stonemark-emulator.log"
    fi
    adb wait-for-device
    adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'

# Installa la build di debug e la riavvia
[group('app')]
run: emu
    cd android && ./gradlew installDebug
    adb shell am force-stop {{app_id}}
    adb shell am start -n {{app_id}}/{{main_activity}}

# Installa la build per le prove di velocità (non di debug) e la riavvia
[group('app')]
run-profile: emu
    cd android && ./gradlew installProfile
    adb shell am force-stop {{app_id}}
    adb shell am start -n {{app_id}}/{{main_activity}}

# Installa la versione di rilascio, firmata con la chiave vera, e la riavvia
[group('app')]
run-release: emu
    cd android && ./gradlew installRelease
    adb shell am force-stop {{release_id}}
    adb shell am start -n {{release_id}}/{{main_activity}}

# Messaggi dell'app di sviluppo (compresi quelli di MapLibre). L'app deve essere aperta.
[group('app')]
logs: (_logs app_id "just run")

# Messaggi della versione di rilascio. L'app deve essere aperta.
[group('app')]
logs-release: (_logs release_id "just run-release")

_logs id run:
    #!/usr/bin/env bash
    set -euo pipefail
    pid=$(adb shell pidof -s {{id}} || true)
    if [ -z "$pid" ]; then
        echo "L'app non è in esecuzione: avviala con '{{run}}'."
        echo "Se si chiude da sola, guarda gli arresti anomali: adb logcat -b crash -d | tail -40"
        exit 1
    fi
    adb logcat --pid="$pid"

# Apre l'app in un punto preciso e salva una schermata in docs/map/img/<nome>.webp.
# Con un'area di prova legge i suoi file, altrimenti la mappa online (serve just serve).
[group('app')]
screenshot name lat lon zoom area="": emu
    #!/usr/bin/env bash
    set -euo pipefail
    extras="--ef lat {{lat}} --ef lon {{lon}} --ef zoom {{zoom}}"
    if [ -n "{{area}}" ]; then extras="$extras --es area {{area}}"; fi
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task $extras > /dev/null
    sleep 10
    mkdir -p docs/map/img
    adb exec-out screencap -p > /tmp/stonemark-screenshot.png
    cwebp -quiet -q 85 /tmp/stonemark-screenshot.png -o docs/map/img/{{name}}.webp
    echo "Salvata docs/map/img/{{name}}.webp"

# Chiude l'app senza far cadere l'emulatore: prima in secondo piano, così smette di disegnare
[group('app')]
stop-app:
    adb shell input keyevent KEYCODE_HOME
    sleep 2
    adb shell am force-stop {{app_id}}

# Mette l'emulatore in un punto, come se il GPS lo trovasse lì (latitudine, longitudine)
[group('app')]
geo lat lon:
    adb emu geo fix {{lon}} {{lat}}

# Fa scorrere una traccia GPX sull'emulatore (velocità: 1 = tempo reale, 10 = dieci volte più veloce)
[group('app')]
replay file speed="1" *args: emu
    python3 scripts/device/replay_gpx.py "{{file}}" --speed {{speed}} {{args}}

# Accende o spegne la modalità aereo dell'emulatore (on oppure off)
[group('app')]
airplane state:
    adb shell cmd connectivity airplane-mode {{ if state == "on" { "enable" } else { "disable" } }}

# Cancella i dati della versione di rilascio, come se fosse appena installata
[group('app')]
reset-release: emu
    adb shell pm clear {{release_id}}

# Prepara l'APK da dare a chi prova l'app: dist/stonemark-<versione>.apk e la sua impronta
[group('app')]
apk:
    #!/usr/bin/env bash
    set -euo pipefail
    (cd android && ./gradlew assembleRelease)
    version=$(grep -m1 'versionName = ' android/app/build.gradle.kts | sed -E 's/.*"(.*)".*/\1/')
    mkdir -p dist
    cp android/app/build/outputs/apk/release/app-release.apk "dist/stonemark-$version.apk"
    sha256sum "dist/stonemark-$version.apk"

# Comanda la registrazione senza la schermata, nelle build di sviluppo (start, pause, resume, finish)
[group('app')]
record command: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-single-top --es record {{command}} > /dev/null

# Statistiche dell'ultima attività sull'emulatore o sul telefono, con il barometro e senza
[group('app')]
activity-stats:
    rm -f /tmp/activities.sqlite-shm
    adb exec-out run-as {{app_id}} cat files/activities.sqlite > /tmp/activities.sqlite
    adb exec-out run-as {{app_id}} cat files/activities.sqlite-wal > /tmp/activities.sqlite-wal
    cd core && cargo run -q -p stonemark-tracking --bin activity-stats -- /tmp/activities.sqlite

# Cattura lo schermo così com'è, in WebP: per i documenti (cartella: docs/app/img, se non la indichi)
[group('app')]
capture name dir="docs/app/img":
    mkdir -p {{ dir }}
    adb exec-out screencap -p > /tmp/capture.png
    cwebp -quiet -q 85 /tmp/capture.png -o {{ dir }}/{{ name }}.webp
    rm /tmp/capture.png
    @echo "{{ dir }}/{{ name }}.webp"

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

# Aggiorna gli estratti OSM di un'area con le modifiche giornaliere di Geofabrik
[group('mappe')]
update-osm name=test_area:
    cd tiles && uv run stonemark-tiles update-osm {{name}}

# La rigenerazione periodica: estratti aggiornati, generazione, pubblicazione (l'Italia: circa 3 ore)
[group('mappe')]
refresh name="italia": (update-osm name) (area name) (publish name)

# Genera elevation.pmtiles di un'area (quote del terreno, Terrain-RGB)
[group('mappe')]
elevation name=test_area:
    cd tiles && {{memory_limit}} uv run stonemark-tiles elevation {{name}}

# La quota del terreno in un punto, dai tasselli di un'area: per controllare (latitudine, longitudine)
[group('mappe')]
elevation-at lat lon name=test_area:
    uv run --project tiles python scripts/data/elevation_at.py {{name}} {{lat}} {{lon}}

# Copia sul telefono i file .pmtiles di un'area di prova, e verifica che siano arrivati interi
[group('aree di prova')]
push-area name=test_area: emu stop-app
    #!/usr/bin/env bash
    set -euo pipefail
    target="{{device_maps}}/{{name}}"
    adb shell mkdir -p "$target"
    for file in osm hillshade contours; do
        source="tiles/build/{{name}}/$file.pmtiles"
        adb push "$source" "$target/" > /dev/null
        local_size=$(stat -c %s "$source")
        device_size=$(adb shell stat -c %s "$target/$file.pmtiles")
        if [ "$local_size" != "$device_size" ]; then
            echo "Copia incompleta di $file.pmtiles: $device_size byte invece di $local_size" >&2
            exit 1
        fi
    done
    echo "Copiati osm, hillshade e contours di {{name}}"

# Apre l'app su un'area di prova, senza catalogo (deve essere già installata e con i dati copiati)
[group('aree di prova')]
open name=test_area: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --es area {{name}} > /dev/null

# Prepara la cartella da pubblicare di un'area: controlli, catalogo, versione (build/<area>/publish)
[group('online')]
publish name=test_area:
    cd tiles && uv run stonemark-tiles publish {{name}}

# Offre sul PC, a localhost:8080, la cartella pubblicata di un'area, raggiungibile dal telefono
[group('online')]
serve name=test_area: emu
    adb reverse tcp:8080 tcp:8080
    caddy file-server --root tiles/build/{{name}}/publish --listen :8080 --browse --access-log --no-compress

# Apre l'app e scarica una zona del catalogo per l'uso offline, con il suo indice (serve just serve)
[group('online')]
download-zone zone: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --es download_zone {{zone}}

# Apre l'app e aggiorna le zone scaricate alla versione nuova del catalogo (serve just serve)
[group('online')]
update-zones: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --ez update_zones true

# Riporta l'app a zero per le prove: niente zone, niente cataloghi salvati, niente download in coda
[group('online')]
reset-offline: emu stop-app
    adb shell cmd jobscheduler cancel {{app_id}}
    adb shell run-as {{app_id}} rm -rf files/offline files/catalogs cache/search
    adb shell run-as {{app_id}} rm -f shared_prefs/updates.xml
    @echo "App senza zone: alla prossima apertura riscarica solo la panoramica"

# Fa partire subito il controllo degli aggiornamenti automatici, invece di aspettare quello giornaliero
[group('online')]
check-updates: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --ez check_updates true

# Carica su R2 la cartella pubblicata di un'area: prima le versioni, poi il catalogo,
# così nessuna app vede un catalogo che punta a file non ancora caricati; infine toglie le versioni
# che non ci sono più in locale. Il catalogo non resta mai in cache, le versioni sì (non cambiano mai).
[group('online')]
upload name="italia":
    #!/usr/bin/env bash
    set -euo pipefail
    source="tiles/build/{{name}}/publish"
    rclone copy "$source" r2:stonemark-maps --exclude catalog.json --s3-chunk-size 64M --progress \
        --header-upload "Cache-Control: public, max-age=31536000, immutable"
    rclone copyto "$source/catalog.json" r2:stonemark-maps/catalog.json \
        --header-upload "Cache-Control: no-cache"
    rclone sync "$source" r2:stonemark-maps --exclude catalog.json
    echo "Caricato. Spazio usato:"
    rclone size r2:stonemark-maps

# Pubblica il Worker che serve le mappe dal bucket R2
[group('online')]
deploy-server:
    cd server && npx wrangler deploy

# Formatta il codice di core e tiles, senza controlli
# Formatta core, pipeline e script, senza controlli
[group('controlli')]
fmt:
    cd core && cargo fmt
    cd tiles && uv run ruff format
    uv run --project tiles ruff format --config tiles/pyproject.toml scripts

# Controlli del core Rust, come la CI
[group('controlli')]
check-core:
    cd core && cargo fmt --check
    cd core && cargo clippy --all-targets --all-features -- -D warnings
    cd core && cargo test --workspace --all-features

# Controlli della pipeline e degli script, come la CI
[group('controlli')]
check-tiles:
    uv run --project tiles ruff format --check --config tiles/pyproject.toml scripts
    uv run --project tiles ruff check --config tiles/pyproject.toml scripts
    cd tiles && uv run ruff format --check
    cd tiles && uv run ruff check
    cd tiles && uv run pytest

# Test e formato del profilo Planetiler
[group('controlli')]
check-profile:
    cd tiles/profile && ./gradlew spotlessCheck test

# Formato del Kotlin e APK di debug, come la CI (veloce se just run è appena passato)
[group('controlli')]
check-android:
    cd android && ./gradlew spotlessCheck assembleDebug

# Tutti i controlli veloci, senza correggere niente (l'APK lo verifica già just run)
[group('controlli')]
check: check-core check-tiles check-profile check-android check-lengths

# Corregge il core quanto può, poi lo controlla come la CI
[group('controlli')]
fix-core:
    cd core && cargo fmt
    cd core && cargo clippy --all-targets --all-features --fix --allow-dirty --allow-staged
    cd core && cargo clippy --all-targets --all-features -- -D warnings
    cd core && cargo test --workspace --all-features

# Corregge pipeline e script quanto può, poi li controlla come la CI
[group('controlli')]
fix-tiles:
    uv run --project tiles ruff format --config tiles/pyproject.toml scripts
    uv run --project tiles ruff check --fix --config tiles/pyproject.toml scripts
    cd tiles && uv run ruff format
    cd tiles && uv run ruff check --fix
    cd tiles && uv run pytest

# Corregge il formato del profilo, poi lo controlla
[group('controlli')]
fix-profile:
    cd tiles/profile && ./gradlew spotlessApply test

# Corregge il formato del Kotlin dell'app, poi compila l'APK
[group('controlli')]
fix-android:
    cd android && ./gradlew spotlessApply assembleDebug

# Corregge e controlla tutto: da lanciare prima di ogni commit
[group('controlli')]
fix: fix-core fix-tiles fix-profile fix-android check-lengths

# Lunghezza massima dei file di codice, per linguaggio (limiti in scripts/check/file_lengths.toml)
[group('controlli')]
check-lengths:
    python3 scripts/check/file_lengths.py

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
