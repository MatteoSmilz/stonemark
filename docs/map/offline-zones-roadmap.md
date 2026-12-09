# Roadmap: zone offline

Obiettivo: chi usa Stonemark sceglie dal telefono le zone da avere senza rete, le scarica in
background, le vede sulla mappa, le aggiorna e le elimina; e l'Italia intera, agli zoom bassi, c'è
sempre, anche senza rete.

Il download di una zona c'è già: copia parziale dei file online nel core, intercettore nell'app,
registro e aggiornamenti tra versioni ([`distribution-roadmap.md`](distribution-roadmap.md), passi 8 e
10). Qui si costruisce tutto quello che serve perché lo usi chiunque, senza `adb`.

Concept delle schermate: [tela "Stonemark – Mappe offline"](https://claude.ai/artifact/MYeVhdL6LrdUMcc7DHHXSb).

## Modi di scegliere una zona
Per il core una zona è sempre un **confine**, un poligono: ne calcola i tasselli e li scarica. I modi
differiscono solo per chi prepara il confine.

| Modo | Confine | Chi lo prepara | Quando |
|---|---|---|---|
| regione | confine amministrativo | la pipeline, nel catalogo | ora |
| area disegnata | rettangolo disegnato con le dita | l'app | ora |
| gruppo montuoso | contorno scelto da noi | la pipeline, nel catalogo | prima i gruppi in Italia; quelli di confine con i dati oltre l'Italia |
| attorno a un percorso | fascia di qualche km attorno alla linea | l'app | con il pianificatore (fase 6) |
| stato | confine amministrativo | la pipeline | con i dati oltre l'Italia |

## Decisioni
- **Zone di qualsiasi tipo**: il registro conserva di ogni zona il tipo e il confine, perché un'area
  disegnata non sta nel catalogo e va aggiornata e disegnata lo stesso.
- **Panoramica dell'Italia**: gli zoom 0–9 di tutta l'Italia (8,5 MB) si scaricano in silenzio al primo
  avvio, con qualsiasi rete, come una zona nascosta che non si può eliminare e si aggiorna con le altre.
  Non dentro il file dell'app: i suoi byte appartengono a una versione della mappa.
- **La schermata**: in cima la mappa delle zone scaricate, colorate per stato; sotto lo spazio, l'elenco
  delle zone e i modi di aggiungerne. Si apre dal pannello dei livelli (poi anche dal primo avvio e dalla
  scheda Altro).
- **La regione si sceglie toccandola sulla mappa**.
- **Download in background con WorkManager**: continua con l'app chiusa, con una notifica, riparte da solo
  dopo un riavvio. Una zona per volta, in coda.
- **Permesso per le notifiche** chiesto al primo download, con una spiegazione; senza, il download
  funziona lo stesso.
- **Rete mobile**: una domanda al momento ("Scarica ora" o "Aspetta il Wi-Fi"), non un'impostazione.
- **Spazio**: prima di mettere in coda, un controllo con un margine.
- **Versione**: le zone nuove si scaricano nella versione in uso; l'aggiornamento è un passo a parte.
- **Cancellazione**: si tolgono solo i pezzi che nessun'altra zona usa (le zone si sovrappongono:
  confini tra regioni, aree disegnate dentro regioni, gruppi a cavallo di due regioni).
- **Limite dell'area disegnata**: da decidere al passo 8 (segnaposto: 5.000 km²).

## Passi
- [x] 1. **Registro con tipo, confine e zoom massimo** (core): il tipo (regione, area, gruppo,
  panoramica), il confine in GeoJSON per le zone che non stanno nel catalogo, lo zoom massimo; il piano
  di una zona accetta uno zoom massimo. Nel catalogo, le zone hanno un tipo e uno zoom massimo facoltativi.
- [x] 2. **Panoramica dell'Italia**: la pipeline la mette nel catalogo (tipo panoramica, zoom 0–9, peso
  esatto); l'app la scarica in silenzio dopo il primo catalogo. Verifica: senza rete, oltre lo zoom 9 fuori
  dalle zone, MapLibre mostra i tasselli del 9 ingranditi.
- [x] 3. **La schermata "Mappe offline"**: la mappa delle zone per stato, lo spazio, l'elenco, la scelta
  della regione sulla mappa, il download (ancora in primo piano).
- [x] 4. **Download in background**: WorkManager, notifica con avanzamento, coda, annullamento, permesso
  per le notifiche.
- [x] 5. **Prima di scaricare**: spazio libero, rete mobile o Wi-Fi.
- [x] 6. **Cancellazione** (core e app).
- [x] 7. **Aggiornamenti** dall'elenco, e automatici con il Wi-Fi.
- [x] 8. **Area disegnata**: il rettangolo sulla mappa, il peso esatto calcolato dal core prima di
  scaricare, il nome proposto dal luogo più importante dentro, il limite di superficie.
- [ ] 9. **Gruppi montuosi in Italia**: un elenco nella pipeline (contorni e nomi), nel catalogo con il
  loro indice di ricerca, una sezione nella schermata.

Dopo il passo 5 l'app si può dare a qualcuno per la prova sul campo.

Più avanti: gruppi montuosi di confine e stati, con i dati oltre l'Italia (OpenStreetMap con un margine
più ampio, terreno da swissALTI3D e dai modelli di Austria e Francia, o da Copernicus); la fascia attorno
a un percorso, con il pianificatore.

## Misure
Peso cumulativo per zoom dei file dell'Italia (seconda generazione):

| Fino allo zoom | `osm` | `hillshade` | `contours` | Totale |
|---|---|---|---|---|
| 8 | 1,7 MB | 0,5 MB | | 2,2 MB |
| 9 | 6,0 MB | 2,5 MB | | 8,5 MB |
| 10 | 19,9 MB | 10,0 MB | | 29,9 MB |
| 11 | 64,3 MB | 35,9 MB | 14,9 MB | 115,1 MB |
| 12 | 205,0 MB | 120,9 MB | 40,3 MB | 366,2 MB |
| 13 | 504,8 MB | 372,1 MB | 236,4 MB | 1.113,3 MB |
| 14 | 1.239,4 MB | 993,1 MB | | 2.468,9 MB |