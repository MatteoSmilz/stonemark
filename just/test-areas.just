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