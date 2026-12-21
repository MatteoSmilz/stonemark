set shell := ["bash", "-euo", "pipefail", "-c"]

app_id := "io.github.matteosmilz.stonemark.dev"
release_id := "io.github.matteosmilz.stonemark"
main_activity := "io.github.matteosmilz.stonemark.MainActivity"
avd := "Medium_Phone_API_37.0"
device_maps := "/sdcard/Android/data/" + app_id + "/files/maps"
test_area := "gran-paradiso"
memory_limit := "systemd-run --user --scope --quiet -p MemoryMax=24G"

import 'just/app.just'
import 'just/test-areas.just'
import 'just/maps.just'
import 'just/online.just'
import 'just/checks.just'
import 'just/measures.just'