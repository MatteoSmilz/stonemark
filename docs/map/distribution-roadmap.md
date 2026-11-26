# Roadmap: distribuzione delle mappe

Obiettivo: chi installa Stonemark vede subito la mappa di tutta l'Italia, online, e scarica per l'uso
offline solo le zone che gli servono: una zona disegnata a mano sulla mappa, oppure una zona già pronta
(una regione, un gruppo montuoso). Senza rete, le zone scaricate funzionano complete: mappa,
ombreggiatura, curve, ricerca per nome.

## Perché così
La prima versione di questa roadmap prevedeva un file per regione, da scaricare prima di vedere
la mappa (come Organic Maps). Questa versione segue invece le app escursionistiche più usate
(Komoot, Gaia GPS, Kompass): la mappa si vede subito, e si scarica solo quello che serve. È più
semplice per chi cammina a cavallo di due regioni, e semplifica la pipeline: un'Italia sola invece
di venti regioni da tenere allineate.

## Come funziona
- **Una mappa per tutta l'Italia**: tre file PMTiles (`osm`, `hillshade`, `contours`) pubblicati su un
  servizio di hosting che supporta le richieste HTTP a intervalli (range request).
- **Online**: l'app legge i tre file direttamente da internet. MapLibre chiede solo i tasselli che
  servono, e tiene in una cache quelli visti di recente.
- **Offline**: per la zona scelta, l'app calcola i tasselli necessari a tutti gli zoom, li scarica dai
  tre file online e li salva sul telefono. Il download sta nel core Rust (condiviso con iOS).
- **Ricerca**: l'indice per nome si costruisce sul telefono dai tasselli scaricati, che contengono già
  i nomi di cime, rifugi, località, laghi e valli.
- **Catalogo**: un piccolo file JSON con la versione della mappa, gli indirizzi dei tre file e le zone
  già pronte.

## Principi
- **Le zone scaricate funzionano senza rete**, complete.
- **Peso contenuto**: ogni tassello passa su internet mentre si guarda la mappa, e ogni MB conta per
  chi scarica in montagna o ha poco spazio.
- **Aggiornabile**: l'app sa quando c'è una mappa nuova, e può aggiornare le zone scaricate.
- **Riproducibile**: la mappa di tutta l'Italia si rigenera con un comando.

## Decisioni
- **Online più zone offline a scelta**: deciso (vedi "Perché così").
- **Zone già pronte**: le regioni, dal loro confine OSM (`tiles/regions.toml`); più avanti anche
  gruppi montuosi. Da decidere se e come mostrarle nell'app accanto alla zona libera.
- **Hosting**: Cloudflare R2 (nessun costo di traffico, richiede l'account di un genitore). Da
  decidere: una soluzione temporanea per le prove (es. GitHub Releases, se supporta le range request
  in modo affidabile).
- **Versioni**: ogni pubblicazione in un percorso con la sua data (es. `2026-12/osm.pmtiles`), così la
  cache dell'app e le zone scaricate non mescolano tasselli di versioni diverse.
- **Dimensione massima di una zona offline**: da decidere (limite di superficie o di peso stimato).
- **Formato delle zone scaricate**: un file PMTiles per zona, o un unico file locale in cui si
  aggiungono le zone. Da decidere al passo del download.
- **Aggiornamenti**: ogni quanto rigenerare l'Italia, e su quale macchina. Da decidere.
- **Tasselli di quota invece delle ombre** (decisione aperta): spedire la quota del terreno
  (raster-dem) e far calcolare l'ombreggiatura a MapLibre sul telefono. Servirebbero comunque per il
  profilo altimetrico, il dislivello delle tracce e la vista 3D, e darebbero ombre più morbide da
  vicino; ma il peso potrebbe crescere e l'aspetto andrebbe rifatto. Da decidere con il profilo
  altimetrico nell'app (fase 4).

## Passi

### Generare l'Italia
- [x] 1. **Una regione intera** (Valle d'Aosta): area definita dal confine OSM (`--polygon` di
  Planetiler, terreno ritagliato sul confine). 68 MB, circa 5 minuti dopo l'ottimizzazione della
  marcatura dei ghiacciai sulle curve (prima più di 25). Nelle regioni alpine le curve sono il file
  più pesante.
- [x] 2. **Una macroarea intera** (Nord-Ovest): prova di scala per tempo, memoria e disco. Dice se
  ombreggiatura e curve vanno generate a pezzi e poi unite.
- [x] 3. **Ombreggiatura** (passo 11 della roadmap della velocità): il file più pesante in pianura e
  collina. Qualità WebP, dimensione delle piastrelle, zoom massimo.
- [x] 4. **Tutta l'Italia**: confine dalle venti regioni più San Marino e Vaticano, riquadri TINITALY
  a est dei 1000 km, BigTIFF per il terreno. 2,5 GB (OSM 1,1 GB, curve 846 MB, ombreggiatura
  593 MB). Problemi incontrati: aree costruite di 3,6 GB che esaurivano la memoria di Planetiler
  (ora alleggerite), terreno oltre i 4 GB del GeoTIFF classico, curve a 0 m nelle lagune con
  tasselli troncati da GDAL (filtro aggiunto, da applicare alla prossima generazione). Da fare:
  aree costruite in parallelo (35 minuti su un core), tasselli delle curve con Planetiler invece
  di GDAL (2 ore).

### Pubblicare
- [ ] 5. **Hosting**: caricamento dei tre file con un comando, in un percorso con la versione;
  verifica delle range request.
- [x] 6. **Catalogo**: versione della mappa, indirizzi dei tre file, zone già pronte con il loro
  confine semplificato e il peso stimato, attribuzioni delle sorgenti.

### Nell'app
- [x] 7. **Mappa online**: l'app legge i tre file da internet; dimensione e comportamento della
  cache; cosa mostrare senza rete fuori dalle zone scaricate.
- [x] 8. **Download di una zona**. Provate e scartate le regioni offline di MapLibre: con le sorgenti
  PMTiles si fermano dopo lo stile, senza errori (MapLibre 13.6.1). Scelta: una **copia parziale**
  dei file online sul telefono, con gli stessi byte nella stessa posizione (file a buchi), e un
  intercettore OkHttp che risponde a MapLibre dalla copia quando i byte ci sono.
  - [x] 8.1 Leggere un PMTiles online e calcolare i pezzi di byte di una zona (core Rust).
  - [x] 8.2 Copia parziale: scrittura, elenco dei pezzi presenti, ripresa, avanzamento (core Rust).
  - [x] 8.3 Collegamento con l'app (UniFFI), download avviato da un parametro all'avvio.
  - [x] 8.4 Intercettore OkHttp, catalogo salvato, stile in file: la zona funziona senza rete.
  - [x] 8.5 Misure: tempo, peso, richieste, spazio sul telefono.
  Dopo, con l'interfaccia: cancellare una zona, aggiornarla a una nuova versione, panoramica
  dell'Italia agli zoom bassi.
- [x] 9. **Ricerca per nome**. Indice preparato dalla pipeline (non costruito sul telefono dai
  tasselli): dati OSM originali con i nomi in più lingue, oggetti interi, doppioni tolti alla fonte;
  funziona per le zone disegnate a mano (si scaricano gli indici delle regioni toccate) e online
  (indici pubblicati accanto ai PMTiles).
  - [x] 9.1 Il profilo Planetiler scrive, oltre ai tasselli, l'elenco degli elementi con un nome,
    con le stesse classi dei tasselli: località, cime e colli, punti di interesse, nomi della
    natura, parchi.
  - [x] 9.2 La pipeline prepara un indice SQLite FTS5 per regione (ricerca per parole parziali,
    senza accenti, in più lingue), lo pubblica e lo indica nel catalogo.
  - [x] 9.3 Il core Rust cerca in uno o più indici e ordina i risultati (corrispondenza, importanza,
    distanza).
  - [x] 9.4 L'app scarica gli indici con le zone, e online quelli delle regioni guardate; ricerca
    provvisoria, l'interfaccia vera nella fase 4.
  Dopo: ricerca online su tutta l'Italia con un indice nazionale letto a pezzi (range request),
  sentieri per numero e per nome.
- [ ] 10. **Aggiornamenti**: l'app confronta la versione delle zone scaricate con il catalogo e
  propone di aggiornarle; rigenerazione periodica dell'Italia.

## Misure
| Area | Superficie | Tempo | `osm` | `hillshade` | `contours` | Totale |
|---|---|---|---|---|---|---|
| Valle d'Aosta | 3.263 km² | ~5 min | 17 MB | 26 MB | 27 MB | 68 MB |
| Nord-Ovest | ~58.000 km² | 41 min (~33 senza ricompilare il profilo) | 295 MB | 248 MB | 187 MB | 729 MB |