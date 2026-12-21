# Prepara la cartella da pubblicare di un'area: controlli, catalogo, versione (build/<area>/publish)
[group('online')]
publish name=test_area:
    cd tiles && uv run stonemark-tiles publish {{name}}

# Offre sul PC, a localhost:8080, la cartella pubblicata di un'area, raggiungibile dal telefono
[group('online')]
serve name=test_area: emu
    adb reverse tcp:8080 tcp:8080
    caddy file-server --root tiles/build/{{name}}/publish --listen :8080 --browse --access-log --no-compress

# Carica su R2 la cartella pubblicata di un'area, e toglie le versioni che non ci sono più in locale
[group('online')]
upload name="italia":
    #!/usr/bin/env bash
    set -euo pipefail
    # Prima le versioni, poi il catalogo: nessuna app vede un catalogo che punta a file non ancora
    # caricati. Il catalogo non resta mai in cache, le versioni sì (non cambiano mai).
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

# Apre l'app e scarica una zona del catalogo per l'uso offline, con il suo indice (serve just serve)
[group('online')]
download-zone zone: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --es download_zone {{zone}}

# Apre l'app e aggiorna le zone scaricate alla versione nuova del catalogo (serve just serve)
[group('online')]
update-zones: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --ez update_zones true

# Fa partire subito il controllo degli aggiornamenti automatici, invece di aspettare quello giornaliero
[group('online')]
check-updates: emu
    adb shell am start -n {{app_id}}/{{main_activity}} --activity-clear-task --ez check_updates true

# Riporta l'app a zero per le prove: niente zone, niente cataloghi salvati, niente download in coda
[group('online')]
reset-offline: emu stop-app
    adb shell cmd jobscheduler cancel {{app_id}}
    adb shell run-as {{app_id}} rm -rf files/offline files/catalogs cache/search
    adb shell run-as {{app_id}} rm -f shared_prefs/updates.xml
    @echo "App senza zone: alla prossima apertura riscarica solo la panoramica"