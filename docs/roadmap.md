# Roadmap di Stonemark

Obiettivo: una prima versione pubblica (0.1) per Android, gratuita e open source,
con mappe offline belle, tracciamento e pianificazione.

Regole di lavoro:
- un passo, un commit;
- ogni fase finisce con una verifica concreta;
- le decisioni importanti si scrivono in `docs/decisions/`;
- le idee per il futuro vanno nelle Issues di GitHub.

## Fase 0 — Fondamenta
- [x] Prerequisiti: Rust, cargo-ndk, Java 21, Android Studio, SDK, NDK, emulatore
- [x] Repository su GitHub
- [x] Workspace Rust (`core/`): crate `geo` e `ffi`
- [x] Distanza e dislivello con isteresi, con test
- [x] Ponte verso Kotlin con UniFFI
- [x] Progetto Android con Compose
- [x] Gradle compila Rust e genera i binding
- [x] CI su GitHub Actions per core e app

## Fase 1 — Prima mappa
- [x] MapLibre nell'app
- [x] Pipeline Python (`tiles/`) che genera PMTiles con Planetiler
- [x] Mappa offline con uno stile scritto da noi

## Fase 2 — Identità e design
- [x] Nome (Stonemark) e identificativo `io.github.matteosmilz.stonemark`
- [x] Ricerca sulle app esistenti (`docs/design/research/`)
- [x] Principi di design (`docs/design/principles.md`)
- [x] Struttura delle schermate (`docs/design/structure.md`)
- [x] Bozze delle schermate (`docs/design/mockups/`)
- [x] Tema Compose: colori, tipografia, forme, misure
- [x] Icone dell'interfaccia (Lucide)
- [x] Icona dell'app (ometto)

## Fase 3 — La mappa bella
Rilievo:
- [x] Modello del terreno TINITALY a 10 m, scaricato in automatico per area
- [x] Ombreggiatura "solo ombre" fino allo zoom 14
- [x] Curve di livello ammorbidite, direttrici ogni 100 m, azzurre sui ghiacciai
- [x] Rilievo e curve nello stile dell'app

Dati OpenStreetMap:
- [x] Decisione sullo schema (`docs/decisions/map-data-schema.md`)
- [x] Profilo Planetiler in Kotlin, al posto di OpenMapTiles (`docs/map/profile-roadmap.md`)

Aspetto (`docs/design/map/`):
- [x] Tavolozza della copertura del suolo, motivi di roccia e ghiaione
- [x] Sentieri per difficoltà e numero, vie ferrate
- [x] Simboli di punti di interesse, cime, impianti
- [x] Etichette con font della mappa e alone
- [x] Aree abitate ed edifici
- [ ] Mappa completa (`docs/map/completion-roadmap.md`)
- [ ] Velocità della mappa (`docs/map/performance-roadmap.md`)
- [ ] Stile scuro

Aree di test (`tiles/areas.toml`):
- [x] Gran Paradiso: alta montagna, ghiacciai
- [x] Dolomiti di Sesto: pareti, ghiaioni, ferrate, nomi bilingui
- [x] Grigne: Prealpi, lago, paesi
- [x] Apuane: marmo, cave, mare vicino
- [x] Gran Sasso: Appennino, altopiani

Distribuzione:
- [ ] Estratti per regione e manifest
- [ ] Indice di ricerca per regione
- [ ] Hosting dei file (richiede un genitore per l'account)

Verifica: chi va in montagna guarda la mappa e la preferisce a quella che usa.

## Fase 4 — App: mappa offline completa
- [ ] Schermata mappa secondo le bozze
- [ ] Permesso di posizione chiesto al momento giusto, con spiegazione
- [ ] Catalogo delle regioni scaricabili
- [ ] Download in background, ripresa e verifica di integrità
- [ ] Selettore dei livelli
- [ ] Ricerca offline
- [ ] Pannello di dettaglio dei luoghi
- [ ] Coordinate in più formati

Verifica: si scarica una regione e la si usa tutta in modalità aereo.

## Fase 5 — Tracciamento
- [ ] Database delle attività nel core Rust (SQLite)
- [ ] Servizio in primo piano per il GPS
- [ ] Scrittura immediata dei punti e ripresa dopo una chiusura
- [ ] Filtro del rumore, quota da barometro corretta con il terreno, statistiche
- [ ] Schermata di registrazione
- [ ] Storico e riepilogo delle attività
- [ ] Esportazione GPX
- [ ] Prove sull'emulatore con percorsi simulati
- [ ] Prove sul telefono vero (serve lo sblocco del debug)

Verifica: un'escursione intera registrata senza buchi e con consumo di batteria accettabile.

## Fase 6 — Pianificazione
- [ ] Motore di calcolo dei percorsi offline (BRouter)
- [ ] Profilo escursionistico: sentieri segnati, difficoltà massima scelta
- [ ] Pianificatore: tappe da aggiungere e trascinare
- [ ] Profilo altimetrico e stima dei tempi
- [ ] Riepilogo: difficoltà, rifugi e sorgenti lungo il percorso
- [ ] Percorsi alternativi
- [ ] Itinerari salvati e importazione GPX
- [ ] Navigazione con avviso di fuori percorso

Verifica: si pianifica un giro vero e lo si fa seguendo l'app.

## Fase 7 — Rifinitura
- [ ] Primo avvio
- [ ] Stati vuoti curati
- [ ] Animazioni e transizioni
- [ ] Accessibilità: testo ingrandito, contrasto, TalkBack
- [ ] Traduzioni italiano e inglese
- [ ] Prestazioni su telefoni economici
- [ ] Segnalazione degli arresti anomali (ACRA, con consenso)
- [ ] Test automatici delle schermate principali
- [ ] Screenshot per gli store

Verifica: qualcuno che non conosce l'app la usa senza chiedere niente.

## Fase 8 — Pubblicazione 0.1
- [ ] Chiave di firma, conservata in più copie
- [ ] F-Droid
- [ ] Google Play (account aperto da un genitore, test chiuso, privacy policy)
- [ ] Sito
- [ ] Documentazione in inglese (README, schema dei dati, e valutare design e decisioni)
- [ ] Licenza definitiva e repository pubblico

Verifica: l'app si installa da uno store.

## Dopo la 0.1
- Account e condivisione degli itinerari
- Sicurezza: SOS, posizione condivisa, avviso di mancato rientro, bollettini valanghe, meteo
- Community: segnalazioni sullo stato dei sentieri, foto
- Integrazioni: Strava, Health Connect, Garmin
- Vista 3D del terreno (rivalutando l'ombreggiatura calcolata sul telefono)
- Altri paesi delle Alpi
- iOS