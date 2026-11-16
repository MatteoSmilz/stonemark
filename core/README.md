# core

Logica condivisa in Rust, usata dall'app Android (e in futuro iOS) tramite UniFFI.

## Crate

| Crate | Cartella | Contenuto |
|---|---|---|
| `stonemark-geo` | `geo/` | geometria e statistiche delle tracce: distanza, dislivello con isteresi |
| `stonemark-ffi` | `ffi/` | il ponte verso Kotlin: tipi e funzioni esposti con UniFFI |

`geo` è Rust puro e non sa niente di UniFFI: i tipi visibili da Kotlin
e la conversione verso `geo` stanno solo in `ffi`.

## Comandi

    cargo test --all-features
    cargo clippy --all-targets --all-features -- -D warnings
    cargo fmt

Oppure, dalla radice del progetto, `just check-core`.

## Come arriva nell'app

La build Android (`android/app/build.gradle.kts`) compila `stonemark-ffi`
per le architetture Android con cargo-ndk, e genera il codice Kotlin con il
programma `uniffi-bindgen` di questo workspace (feature `cli`).
Non serve lanciare niente a mano: lo fa Gradle a ogni build.

La toolchain e i target Android sono fissati in `rust-toolchain.toml`.