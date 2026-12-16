# Roadmap di Stonemark

Obiettivo: una prima versione pubblica (0.1) per Android, gratuita e open source,
con mappe belle online e offline, tracciamento e pianificazione.

Regole di lavoro:
- un passo, un commit;
- ogni fase finisce con una verifica concreta;
- le decisioni importanti si scrivono in `docs/decisions/`;
- le idee per il futuro vanno nelle roadmap in `docs/`, nella sezione "Dopo" di ogni passo.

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
- [x] Mappa completa (`docs/map/completion-roadmap.md`)
- [x] Velocità della mappa (`docs/map/performance-roadmap.md`)

Aree di test (`tiles/areas.toml`):
- [x] Gran Paradiso: alta montagna, ghiacciai
- [x] Dolomiti di Sesto: pareti, ghiaioni, ferrate, nomi bilingui
- [x] Grigne: Prealpi, lago, paesi
- [x] Apuane: marmo, cave, mare vicino
- [x] Gran Sasso: Appennino, altopiani

Distribuzione (`docs/map/distribution-roadmap.md`):
- [x] Mappa di tutta l'Italia, con 10 km oltre il confine
- [x] Catalogo e pubblicazione
- [x] Mappa online e zone offline (copia parziale nel core Rust, intercettore nell'app)
- [x] Ricerca per nome, online e offline (motore nel core Rust)
- [x] Aggiornamenti delle zone scaricate
- [x] Hosting dei file

Verifica: chi va in montagna guarda la mappa e la preferisce a quella che usa.

## Fase 4 — App: la mappa per tutti
Obiettivo: chiunque installa l'app, sceglie una zona, la scarica e la usa in montagna senza rete,
senza bisogno di spiegazioni.

La schermata:
- [x] Schermata della mappa secondo le bozze, con l'attribuzione delle fonti sempre visibile
- [x] Posizione: permesso chiesto al primo tocco sul pulsante, con spiegazione; punto, precisione,
      mappa che segue e bussola
- [x] Scala, rotazione con ritorno al nord, selettore dei livelli (ombreggiatura, curve)

Zone offline ([`map/offline-zones-roadmap.md`](map/offline-zones-roadmap.md)):
- [x] Panoramica dell'Italia sempre disponibile, schermata delle mappe offline, download in background,
      cancellazione, aggiornamenti, area disegnata, gruppi montuosi

Ricerca e luoghi:
- [x] Ricerca: l'interfaccia vera, nomi delle classi tradotti, ordine per distanza quando i risultati
      sono dello stesso tipo, avviso mentre si scarica un indice, e l'indicazione di dove si cerca
      (le regioni visibili e quelle scaricate; su tutta l'Italia con l'indice nazionale, più avanti)
- [x] Pannello di dettaglio: tocco su un simbolo o pressione lunga sulla mappa; nome, tipo, quota,
      contatti dei rifugi, distanza, coordinate in più formati

Pronta per gli altri ([`app/release-roadmap.md`](app/release-roadmap.md)):
- [ ] Versione di rilascio, prima apertura senza rete, ordine per distanza, prova sul telefono,
      server per la prova, mappa da lontano, documentazione

Verifica: una persona che non conosce l'app la installa, scarica una regione e fa un'escursione in
modalità aereo usandola come unica mappa. È anche la verifica della fase 3.

## Fase 5 — Tracciamento
- [ ] Database delle attività nel core Rust (SQLite)
- [ ] Servizio in primo piano per il GPS
- [ ] Scrittura immediata dei punti e ripresa dopo una chiusura
- [ ] Filtro del rumore, quota da barometro corretta con il terreno, statistiche
- [ ] Schermata di registrazione
- [ ] Storico e riepilogo delle attività
- [ ] Esportazione GPX
- [ ] Prove sull'emulatore con percorsi simulati
- [ ] Prove sul telefono vero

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
- [ ] Stile scuro della mappa
- [ ] Segnalazione degli arresti anomali (ACRA, con consenso)
- [ ] Test automatici delle schermate principali
- [ ] Screenshot per gli store

Verifica: qualcuno che non conosce l'app la usa senza chiedere niente.

## Fase 8 — Pubblicazione 0.1
- [ ] Chiave di firma, conservata in più copie
- [ ] Build di rilascio funzionante (oggi R8 la rompe)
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
- Mappa per la neve: pendenza dei versanti a fasce (30°, 35°, 40°), dal terreno TINITALY, come categoria
  del pannello dei livelli; con avvertenze chiare: la pendenza non sostituisce il bollettino valanghe
- Tema scuro: stile della mappa notturno, pannelli e icone (oggi l'app forza il tema chiaro)
- Dati dei rifugi più completi dagli open data regionali e dal CAI (posti letto, apertura, contatti)
- Foto dei luoghi nel pannello di dettaglio, da Wikimedia Commons (via `wikidata` → P18 o
  `wikimedia_commons`), con autore e licenza; prima solo online. Prima di cominciare, misurare quanti
  rifugi, cime e laghi ne hanno una
- Tutte le Alpi (gli estratti composti sono pronti per questo)
- iOS