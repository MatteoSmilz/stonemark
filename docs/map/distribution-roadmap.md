# Roadmap: distribuzione delle mappe

Obiettivo: chi installa Stonemark vede subito la mappa di tutta l'Italia, online, e scarica per l'uso
offline solo le zone che gli servono: una zona disegnata a mano sulla mappa, oppure una zona già pronta
(una regione, un gruppo montuoso). Senza rete, le zone scaricate funzionano complete: mappa,
ombreggiatura, curve, ricerca per nome.

## Perché così
Vedi [`decisions/map-distribution-online.md`](../decisions/map-distribution-online.md).

## Come funziona
- **Una mappa per tutta l'Italia**: tre file PMTiles (`osm`, `hillshade`, `contours`) e un indice di
  ricerca per regione, pubblicati su un hosting che supporta le richieste a intervalli (range request).
- **Catalogo**: un piccolo file JSON con la versione, gli indirizzi dei file e le zone già pronte
  ([`catalog.md`](catalog.md)).
- **Online**: l'app legge i tre file direttamente da internet; MapLibre chiede solo i tasselli che
  servono.
- **Offline**: una zona scaricata è una copia parziale dei file online, letta da un intercettore
  ([`decisions/offline-zones-sparse-copy.md`](../decisions/offline-zones-sparse-copy.md)).
- **Ricerca**: indici preparati dalla pipeline, scaricati con le zone e online per le zone guardate
  ([`search.md`](search.md)).

## Principi
- **Le zone scaricate funzionano senza rete**, complete.
- **Peso contenuto**: ogni tassello passa su internet mentre si guarda la mappa, e ogni MB conta per
  chi scarica in montagna o ha poco spazio.
- **Aggiornabile**: l'app sa quando c'è una mappa nuova, e può aggiornare le zone scaricate.
- **Riproducibile**: la mappa di tutta l'Italia si rigenera con un comando.

## Decisioni
- **Online più zone offline a scelta**: deciso.
- **Zone già pronte**: le regioni, dal loro confine OSM (`tiles/regions.toml`); più avanti anche
  gruppi montuosi.
- **Formato delle zone scaricate**: copia parziale dei file online. Deciso.
- **Versioni**: la data più un'impronta del contenuto; ogni pubblicazione nella sua cartella. Deciso.
- **Hosting**: Cloudflare R2 (nessun costo di traffico, richiede l'account di un genitore e un
  dominio). Per le prove, il server locale (Caddy e `adb reverse`).
- **Dimensione massima di una zona disegnata a mano**: da decidere (limite di superficie o di peso).
- **Aggiornamenti**: vedi il passo 10.
- **Tasselli di quota invece delle ombre** (decisione aperta): spedire la quota del terreno
  (raster-dem) e far calcolare l'ombreggiatura a MapLibre sul telefono. Servirebbero comunque per il
  profilo altimetrico, il dislivello delle tracce e la vista 3D, e darebbero ombre più morbide da
  vicino; ma il peso potrebbe crescere e l'aspetto andrebbe rifatto. Da decidere con il profilo
  altimetrico nell'app (fase 4).

## Passi

### Generare l'Italia
- [x] 1. **Una regione intera** (Valle d'Aosta): area definita dal confine OSM (`--polygon` di
  Planetiler, terreno ritagliato sul confine).
- [x] 2. **Una macroarea intera** (Nord-Ovest): prova di scala. La prima volta ha esaurito la memoria
  tre volte: aree costruite, Planetiler, ombreggiatura. Ora tutto lavora a pezzi.
- [x] 3. **Ombreggiatura**: zoom bassi riarrotondati dopo `gdaladdo`, −23%.
- [x] 4. **Tutta l'Italia**: confine dalle venti regioni più San Marino e Vaticano, riquadri TINITALY
  a est dei 1000 km, BigTIFF per il terreno.
- [x] 4b. **La pipeline per l'Italia**, dopo la prima generazione (6 ore, 2,5 GB):
  - estratto composto con 10 km oltre il confine (la vetta del Cervino mancava);
  - aree costruite alleggerite (erano 3,6 GB) e calcolate in parallelo (da 35 a 7 minuti);
  - tasselli delle curve con Planetiler invece di GDAL (da 2 ore a pochi minuti, −60% di peso),
    senza le curve a 0 m delle lagune;
  - fattori espliciti per `gdaladdo` (l'Italia si era fermata al solo zoom 14);
  - ogni fase riprendibile dopo un'interruzione; controllo degli zoom prima di pubblicare;
  - i bar e i ristoranti dentro i rifugi non sono più rifugi.

### Pubblicare
- [ ] 5. **Hosting**: caricamento della cartella pubblicata con un comando; verifica delle range
  request e della velocità con una connessione vera. Richiede l'account.
- [x] 6. **Catalogo** e `publish` ([`catalog.md`](catalog.md)).

### Nell'app
- [x] 7. **Mappa online**, dal catalogo; catalogo salvato per l'uso senza rete.
- [x] 8. **Download di una zona** come copia parziale, con l'intercettore.
  - [x] 8.1 Leggere un PMTiles online e calcolare i pezzi di byte di una zona (core Rust).
  - [x] 8.2 Copia parziale: scrittura, elenco dei pezzi presenti, ripresa, avanzamento.
  - [x] 8.3 Collegamento con l'app (UniFFI), download avviato da un parametro all'avvio.
  - [x] 8.4 Intercettore OkHttp, catalogo salvato, stile in file: la zona funziona senza rete.
  - [x] 8.5 Misure: Valle d'Aosta dall'Italia, circa 40 richieste, 54 MB sul telefono.
  Dopo, con l'interfaccia: cancellare una zona, panoramica dell'Italia agli zoom bassi.
- [x] 9. **Ricerca per nome** ([`search.md`](search.md)).
  - [x] 9.1 Il profilo scrive l'elenco degli elementi con un nome.
  - [x] 9.2 La pipeline prepara un indice SQLite FTS5 per zona, lo pubblica e lo indica nel catalogo.
  - [x] 9.3 Il core Rust cerca in uno o più indici e ordina i risultati.
  - [x] 9.4 L'app scarica gli indici con le zone, e online quelli delle zone guardate; casella di
    ricerca provvisoria nelle build di sviluppo.
  Dopo, con l'interfaccia della fase 4: nomi delle classi tradotti, ordine per distanza quando i
  risultati sono tutti della stessa classe, importanza dei rifugi (posti letto, Wikipedia), avviso
  mentre si scarica l'indice di una zona online. Più avanti: ricerca su tutta l'Italia con un indice
  nazionale letto a pezzi, sentieri per numero e per nome.
- [x] 10. **Aggiornamenti**. Le zone scaricate funzionano solo con la versione con cui sono state
  scaricate: l'app resta sulla versione vecchia finché tutte le zone non sono aggiornate, e le
  aggiorna da sola con il Wi-Fi o su richiesta. L'hosting conserva le ultime due versioni.
  Rigenerazione dell'Italia una volta al mese.
  - [x] 10.1 Registro delle zone scaricate (`files/offline/zones.json`, scritto dal core a ogni download
    completato): zona, versione, data, peso.
  - [x] 10.2 Versione in uso: la più recente in cui ci sono tutte le zone scaricate, anche se non più
    pubblicata (fuori casa contano le zone offline più della mappa online). L'app tiene un catalogo
    per versione; il catalogo elenca le versioni pubblicate; ripubblicare gli stessi file mantiene il
    nome della versione.
  - [x] 10.3 Aggiornamento delle zone nella versione nuova, passaggio quando ci sono tutte, pulizia
    all'avvio di voci, cartelle, cataloghi e indici delle versioni che non servono più. Per ora su
    richiesta (`just update-zones`); automatico con il Wi-Fi nella fase 4, con WorkManager.
  - [x] 10.4 Versioni pubblicate congelate (collegamenti fisici), le ultime due conservate; estratti
    aggiornati con le modifiche giornaliere di Geofabrik (`just update-osm`), rigenerazione completa in
    un comando (`just refresh italia`). Da fare con l'hosting: caricamento, e la rigenerazione mensile
    con un timer.

## Misure
| Area | Superficie | Tempo | `osm` | `hillshade` | `contours` | Totale |
|---|---|---|---|---|---|---|
| Valle d'Aosta, prima | 3.263 km² | ~5 min | 17 MB | 26 MB | 27 MB | 68 MB |
| Valle d'Aosta, ora | 3.263 km² | | 17 MB | 20 MB | 11 MB | 47 MB |
| Nord-Ovest, prima | ~58.000 km² | 41 min | 295 MB | 248 MB | 187 MB | 729 MB |
| Italia, prima generazione | ~302.000 km² | ~6 ore, con interruzioni | 1,1 GB | ~1 GB (1) | 846 MB | ~2,9 GB |
| Italia, seconda generazione | ~302.000 km² più 10 km oltre il confine | 2 ore 56 | 1,2 GB | 948 MB | 226 MB | 2,3 GB |

(1) L'ombreggiatura pubblicata la prima volta pesava 593 MB perché aveva il solo zoom 14; il valore
completo è stimato dalle proporzioni degli zoom della Valle d'Aosta.

Zone dall'Italia, seconda generazione (peso del download e dell'indice di ricerca):

| Zona | Download | Indice | | Zona | Download | Indice |
|---|---|---|---|---|---|---|
| Valle d'Aosta | 43 MB | 1,0 MB | | Marche | 83 MB | 1,0 MB |
| Piemonte | 247 MB | 5,4 MB | | Lazio | 127 MB | 1,4 MB |
| Lombardia | 216 MB | 5,4 MB | | Abruzzo | 118 MB | 0,9 MB |
| Trentino-Alto Adige | 168 MB | 3,6 MB | | Molise | 34 MB | 0,3 MB |
| Veneto | 169 MB | 3,4 MB | | Campania | 101 MB | 1,0 MB |
| Friuli-Venezia Giulia | 87 MB | 2,3 MB | | Puglia | 76 MB | 0,7 MB |
| Liguria | 74 MB | 1,7 MB | | Basilicata | 73 MB | 0,6 MB |
| Emilia-Romagna | 161 MB | 4,6 MB | | Calabria | 107 MB | 0,7 MB |
| Toscana | 205 MB | 5,3 MB | | Sicilia | 137 MB | 1,8 MB |
| Umbria | 70 MB | 0,8 MB | | Sardegna | 137 MB | 2,2 MB |