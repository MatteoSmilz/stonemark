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

# Schermata della mappa in un punto, in docs/map/img/: con un'area di prova dai suoi file, se no online (serve just serve)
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

# Cattura lo schermo così com'è, in WebP: per i documenti (cartella: docs/app/img, se non la indichi)
[group('app')]
capture name dir="docs/app/img":
    mkdir -p {{ dir }}
    adb exec-out screencap -p > /tmp/capture.png
    cwebp -quiet -q 85 /tmp/capture.png -o {{ dir }}/{{ name }}.webp
    rm /tmp/capture.png
    @echo "{{ dir }}/{{ name }}.webp"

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