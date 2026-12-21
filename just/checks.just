# Formatta core, pipeline e script, senza controlli
[group('controlli')]
fmt:
    cd core && cargo fmt
    cd tiles && uv run ruff format
    uv run --project tiles ruff format --config tiles/pyproject.toml scripts

# Lunghezza massima dei file di codice, per linguaggio (limiti in scripts/check/file_lengths.toml)
[group('controlli')]
check-lengths:
    python3 scripts/check/file_lengths.py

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
check: check-lengths check-core check-tiles check-profile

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