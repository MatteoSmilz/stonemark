# Come nasce un'attività

Questo documento segue un'escursione dall'inizio alla fine: dal pulsante Registra fino al riepilogo,
passando per i sensori, il database, le interruzioni e l'analisi. Per ogni passaggio: cosa entra, cosa
succede, cosa esce, e perché.

Il codice sta in `core/tracking` (database e analisi, in Rust), in `core/ffi` (l'interfaccia per
l'app) e in `android/.../tracking` (servizio, notifiche e schermate). Le soglie dell'analisi sono tutte
in `core/tracking/src/analysis/thresholds.rs`. I tasselli delle quote, da cui viene il terreno, sono
descritti in [`pipeline.md`](../map/pipeline.md); gli indici da cui vengono i nomi dei luoghi in
[`search.md`](../map/search.md). Come provare la registrazione sull'emulatore è in
[`recipes.md`](../recipes.md).

## Il quadro generale

```mermaid
flowchart TB
    subgraph sensori["1. I sensori"]
        gps[GPS]
        baro[Barometro]
        dem[Quote del terreno<br/>delle zone scaricate]
    end
    subgraph registrazione["2–3. La registrazione"]
        service[Servizio in primo piano<br/>pause, interruzioni, avvisi]
        db[(activities.sqlite<br/>dati grezzi)]
    end
    subgraph analisi["4–8. L'analisi nel core"]
        clean[Pulizia]
        alt[Quota]
        gain[Dislivello]
        insights[Profilo, pendenza,<br/>approfondimenti, luoghi]
    end
    subgraph schermo["Sul telefono"]
        panel[Pannello della<br/>registrazione]
        summary[Riepilogo]
        list[Lista delle attività]
        gpx[File GPX]
    end
    gps --> service
    baro --> service
    service --> db
    dem --> db
    db --> clean --> alt --> gain --> insights
    insights --> panel
    insights --> summary
    insights --> list
    db --> gpx
```

L'idea di fondo: **sul disco vanno i dati grezzi, le statistiche si ricalcolano**. Pulizia, quote e
soglie si possono migliorare in futuro, e le attività già registrate ne approfittano senza perdere
niente.

## 1. I sensori

| Sensore | Cosa dà | Durante la registrazione | In pausa |
|---|---|---|---|
| **GPS** | posizione, precisione, quota | a piena frequenza | leggero: un punto ogni ~10 s, consegnati a gruppi |
| **Barometro** | pressione | una media ogni 5 s, sensore wake-up | come in registrazione |
| **Terreno** | la quota del suolo sotto ogni punto | letta da `elevation.pmtiles` quando arriva il punto | — |

In pausa il GPS non si spegne: serve a capire se si sta camminando o guidando (vedi
[Gli avvisi](#gli-avvisi)), e la modalità leggera consuma poco. Il barometro usa il sensore
**wake-up**, che continua a consegnare i valori anche a schermo spento.

La **quota del terreno** si legge dai tasselli Terrain-RGB delle zone scaricate, con
un'interpolazione bilineare tra i quattro pixel attorno al punto. Senza zona scaricata il punto resta
senza: `finish` riempie quelli rimasti, per esempio se la zona viene scaricata a escursione iniziata.

## 2. Il database

Tutto va in un database SQLite, `activities.sqlite`:

| Tabella | Cosa contiene |
|---|---|
| `activity` | inizio, fine, nome, e i [totali salvati](#9-i-totali-salvati) |
| `point` | posizione, precisione, quota GPS e quota del terreno di ogni punto |
| `pressure` | la pressione, una media ogni 5 s |
| `pause` | inizio e fine di ogni pausa |

```mermaid
flowchart LR
    point[Un punto] --> wal[WAL<br/>synchronous = FULL]
    wal --> safe[Sul disco prima<br/>di andare avanti]
    finish[finish, rename,<br/>delete, trim] --> cp[wal_checkpoint TRUNCATE]
    cp --> main[File principale<br/>completo per il backup]
```

- **WAL con `synchronous = FULL`**: un punto scritto sopravvive anche a uno spegnimento brusco del
  telefono;
- dopo `finish`, `rename`, `delete` e `trim`, un **checkpoint** riversa il WAL nel file principale, che
  è quello che va nel backup. È un tentativo: se fallisce, i dati restano comunque nel WAL;
- lo schema cresce con **migrazioni** in file `.sql` (`core/tracking/migrations`), contate da
  `user_version`.

Il backup di Android salva solo `activities.sqlite` e le preferenze: le zone si riscaricano.

## 3. Pause, interruzioni e avvisi

### Le interruzioni

Android può fermare l'app, e il telefono si può spegnere o riavviare. Al ritorno, il buco tra l'ultimo
punto e il primo nuovo decide cosa succede:

```mermaid
flowchart TB
    stop[L'app o il telefono<br/>si fermano] --> gap{Quanto è<br/>durato il buco?}
    gap -- "meno di 2 min" --> nothing[Niente: la traccia continua]
    gap -- "2 min o più" --> pause[Diventa una pausa,<br/>con un avviso]
    stop --> how{Come riparte?}
    how -- "si riapre l'app<br/>entro 60 min" --> auto[Riprende da sola]
    how -- "si riapre l'app<br/>dopo 60 min" --> dialog[Un dialogo:<br/>riprendere o terminare]
    how -- "si accende il telefono<br/>entro 60 min" --> notify[Una notifica<br/>propone di riprendere]
```

All'accensione la registrazione non riparte da sola: servirebbe il permesso di posizione "Consenti
sempre", che Stonemark non chiede.

**Terminare durante una pausa** chiude l'attività all'inizio della pausa: il tempo e i punti successivi
non contano. Chi si dimentica di terminare non si ritrova con tre ore di sosta in fondo.

### Gli avvisi

Il servizio guarda i punti grezzi, divisi in minuti contati all'indietro dall'ultimo punto:

| Avviso | Quando | Cosa propone |
|---|---|---|
| **In auto** | 5 minuti di fila oltre i 25 km/h, misurati sulla strada percorsa | alla fine, di togliere il tragitto in auto |
| **Cammini in pausa** | in 5 degli ultimi 6 minuti, almeno 20 m di spostamento netto a non oltre 12 km/h, e almeno 150 m in tutto | riprendere dall'ora in cui si è partiti, da adesso, oppure restare in pausa |
| **In auto in pausa** | come in auto, durante una pausa | di terminare |

Perché quelle soglie:

- **25 km/h su 5 minuti**: in discesa di corsa o in bici da montagna si superano per poco; in auto si
  resta sopra a lungo;
- **lo spostamento netto**, non la strada percorsa, per la camminata: il GPS fermo traccia una
  stellina di punti che sommati fanno strada, ma non si allontanano;
- **un minuto fermo tollerato** su sei: un semaforo, una foto, un cancello.

Un avviso si riarma solo dopo **3 minuti di fila da fermi**, così "Resta in pausa" non lo fa ripartire
al minuto dopo.

![La notifica della camminata in pausa](img/walking-in-pause.webp)

## 4. La pulizia

L'analisi (`analysis::analyze`) parte dai punti, dalle pressioni e dalle pause di un'attività.

```mermaid
flowchart LR
    raw[Punti grezzi] --> split[Divisi in tratti:<br/>pause e salti impossibili]
    split --> start[Via la<br/>partenza sbagliata]
    start --> smooth[Media mobile<br/>simmetrica]
    smooth --> steps[Passi: distanza,<br/>in movimento sì o no]
```

1. la traccia si divide in **tratti** alle pause e ai **salti impossibili**, oltre 50 m/s. Un punto
   così si scarta; se se ne scartano 5 di fila, è il GPS che si è spostato davvero (per esempio dopo un
   riavvio), e lì comincia un tratto nuovo;
2. una **partenza sbagliata**, un primo tratto di meno di 2 minuti, si butta: di solito è il GPS che
   non ha ancora agganciato;
3. le posizioni passano per una **media mobile simmetrica**, che toglie il tremolio senza spostare la
   traccia avanti o indietro nel tempo;
4. ogni passo conta come **in movimento** sopra 0,3 m/s: sotto è il rumore di una persona ferma.

Distanza e dislivello si calcolano **tratto per tratto**: tra la fine di un tratto e l'inizio del
successivo non c'è strada percorsa. Prima di questa regola, un salto di posizione all'avvio del replay
aggiungeva 1.500 km e 1.400 m di dislivello.

## 5. La quota

Tre fonti, ognuna con un pregio e un difetto:

| Fonte | Pregio | Difetto |
|---|---|---|
| **Barometro** | molto preciso sulle differenze | la pressione cambia con il meteo: la quota assoluta deriva |
| **Terreno** | quota assoluta giusta, non deriva | segue il suolo, non la persona: sbaglia su ponti, creste strette, gallerie |
| **GPS** | c'è sempre | rumore di decine di metri; riferito all'ellissoide o al livello del mare a seconda del telefono |

Non si fa una media delle tre. Si usa la migliore per la **forma** e le altre per agganciarla alla
**quota giusta**:

```mermaid
flowchart TB
    t{Terreno?} -- sì --> ref1[Riferimento: terreno]
    t -- no --> g{GPS con<br/>un po' di terreno?}
    g -- sì --> ref2[Riferimento: GPS spostato<br/>della mediana delle differenze<br/>su 20 minuti]
    g -- no --> ref3[Riferimento: GPS]
    ref1 --> b{Barometro?}
    ref2 --> b
    ref3 --> b
    b -- sì --> pieces[Barometro in pezzi continui,<br/>ognuno agganciato al riferimento]
    b -- no --> out[Quota = riferimento]
    pieces --> out2[Quota = forma del barometro<br/>alla quota del riferimento]
```

### Il barometro in pezzi

La pressione può saltare quando il sensore si riavvia. Il barometro si divide quindi in **pezzi
continui**:

- un pezzo finisce a un **buco** di oltre 30 s;
- oppure a un **salto** oltre 15 m/s di quota apparente che dura più di 5 campioni. La velocità si
  misura sul passo di un campione, non dall'ultimo valore accettato: altrimenti, dopo qualche scarto, un
  salto vero sembrerebbe lento e verrebbe preso per buono.

Ogni pezzo si **aggancia per conto suo**: lo scarto tra barometro e riferimento si calcola su una
finestra mobile di 20 minuti, ogni minuto, e si interpola tra un minuto e l'altro. Così si corregge la
deriva del meteo senza portarsi dietro il rumore del riferimento.

```mermaid
flowchart LR
    a["Pezzo 1<br/>pressione di montagna"] --> j["Riavvio del sensore:<br/>salto a 1013 hPa"] --> b["Pezzo 2<br/>agganciato da solo"]
```

Agganciare tutto il barometro insieme, prima di questa regola, aveva dato dopo un riavvio una finta
discesa fino a 37 m di quota.

La quota del terreno si salva per ogni punto anche quando c'è il barometro: costa poco, e permette di
rifare l'aggancio se un giorno lo miglioriamo.

## 6. Il dislivello

Sommare tutti i piccoli su e giù della quota gonfierebbe il dislivello con il rumore. `elevation_stats`
(crate `geo`) usa l'**isteresi sugli estremi**: un cambio di direzione conta solo quando la quota si
allontana dall'ultimo massimo o minimo di almeno una soglia.

```mermaid
flowchart LR
    q1["1.000 m"] --> q2["1.004 m<br/>+4: non basta"] --> q3["998 m<br/>nuovo minimo"] --> q4["1.012 m<br/>+14: salita"] --> q5["1.030 m<br/>salita: +32"]
```

*(con la soglia del GPS, 10 m)*

La soglia dipende dalla fonte, perché ognuna ha un rumore diverso:

| Fonte | Soglia | Perché |
|---|---|---|
| Barometro | 3 m | dopo la lisciatura il rumore è sotto il metro: 3 m tolgono i saliscendi del sensore e lasciano i dossi veri |
| Terreno | 5 m | il modello ha pixel di ~13 m, e passando da uno all'altro la quota fa piccoli gradini |
| GPS | 10 m | il rumore verticale è alto: con meno si conterebbero metri mai fatti |

`elevation_runs` restituisce le salite e le discese trovate dall'isteresi, che servono alle velocità
verticali.

## 7. Profilo, pendenza e approfondimenti

### Il profilo

La quota lisciata in funzione della distanza, ridotta a circa 300 punti per lo schermo. Ogni punto ha
anche l'**orario**, ed è l'orario che collega il profilo alla traccia: toccando il profilo, la mappa
mostra lo stesso istante.

![Il profilo con un punto scelto e lo stesso punto sulla mappa](img/profile-selection.webp)

### La pendenza massima

Si misura sul **profilo completo** di ogni tratto, non su quello ridotto, che perderebbe i tratti
brevi e ripidi, e su **almeno 100 m** di distanza: su pochi metri l'errore della quota darebbe numeri
assurdi. Per ogni punto si cerca il primo almeno 100 m più avanti, con due indici che avanzano insieme.
Con il solo terreno o il solo GPS il valore va preso con qualche punto percentuale di margine.

### Gli approfondimenti

| Voce | Come si calcola |
|---|---|
| **Velocità di salita e di discesa** | metri all'ora sul tempo in movimento, solo dentro le salite e le discese dell'isteresi; servono almeno 5 minuti, altrimenti "—" |
| **Soste** | i fermi di almeno 2 minuti tra due momenti in movimento; lo stare fermi all'inizio e alla fine non conta |
| **Pause** | il tempo messo in pausa a mano o coperto da un'interruzione |
| **Punto più alto** | quota e orario; la posizione si ricava dall'orario sulla traccia |
| **Parziali** | per ogni chilometro, il tempo in movimento e la variazione di quota netta |
| **Tempo dei cartelli** | DIN 33466: 4 km/h in piano, 300 m/h in salita, 500 m/h in discesa; il maggiore tra il tempo orizzontale e quello verticale, più metà del minore |

Il tempo dei cartelli è il metodo con cui CAI e DAV scrivono i tempi sui cartelli: dice se si è andati
più veloci o più lenti di un escursionista medio.

## 8. I nomi dei luoghi

Partenza, arrivo e punto più alto prendono il nome del luogo più vicino, cercato negli indici di
ricerca delle zone scaricate (`stonemark_search::nearby`):

```mermaid
flowchart LR
    p[Un punto<br/>della traccia] --> box[Riquadro attorno<br/>in SQL]
    box --> filter[Solo le classi<br/>del ruolo]
    filter --> dist[Distanza vera,<br/>entro il raggio]
    dist --> best[Il più vicino]
```

| Ruolo | Raggio | Classi |
|---|---|---|
| **Partenza e arrivo** | 500 m | paesi, frazioni, località, rifugi e ripari, parcheggi, impianti, stazioni, campeggi, laghi, colli, cime |
| **Punto più alto** | 300 m | cime, colli, rifugi e ripari |

Paesi, frazioni e località contano **metà della distanza**: il loro punto è il centro, ma il nome
copre tutta l'area. Senza questa correzione, partendo dal parcheggio in mezzo a una frazione vincerebbe
quasi sempre "Parcheggio …".

Gli indici non hanno un indice spaziale: il riquadro scorre la tabella, ma con qualche migliaio di
luoghi per zona e tre domande per riepilogo sono pochi millisecondi. Fuori dalle zone scaricate i nomi
non compaiono, e il riepilogo resta senza.

![Il riepilogo con il percorso e il nome della cima](img/summary.webp)

## 9. I totali salvati

Ricalcolare l'analisi di ogni attività per riempire la lista sarebbe lento. Alla fine di
un'attività si salvano i totali insieme alla **versione dell'analisi** (`ANALYSIS_VERSION` in
`history.rs`):

```mermaid
flowchart LR
    list[La lista chiede<br/>i totali] --> v{Versione salvata<br/>= quella attuale?}
    v -- sì --> saved[Totali salvati]
    v -- no --> again[Analisi rifatta<br/>sui dati grezzi]
```

Quando si cambia qualcosa che modifica i numeri (pulizia, quote, soglie), si incrementa
`ANALYSIS_VERSION`: le attività vecchie si ricalcolano da sole.

## Le verifiche

**Il lettore del terreno** del core rilegge le cime della Valle d'Aosta come il lettore in Python della
pipeline: tutte entro 2,5 m, tranne Il Roc a 5 m. Il confronto delle quote con quelle ufficiali delle
cime è in [`pipeline.md`](../map/pipeline.md#le-quote).

**Il dislivello**, su quattro tracce delle Dolomiti confrontate con Kompass, varia tra −13% e +9%:

| Traccia | Punto più alto: Stonemark | Kompass |
|---|---|---|
| Popera | 3.041 m | 2.949 m |

Su Popera la vetta era stata raggiunta davvero: ha ragione il terreno.

**Il replay sull'emulatore** dà una quota GPS 47 m più bassa del GPX, per il geoide: il perché è in
[`recipes.md`](../recipes.md#provare-la-registrazione).

Restano da fare sul telefono: la frequenza dei punti, un'escursione intera a schermo spento, il consumo
della batteria, il ripristino del backup, il barometro su un dispositivo che ce l'ha.

## Le immagini

Le immagini di questo documento vanno in `docs/app/img/`: con l'app sulla schermata giusta,
`just capture <nome>` la cattura e la converte in WebP (serve `libwebp`, `sudo pacman -S libwebp`).

| File | Cosa mostrare |
|---|---|
| `walking-in-pause.webp` | la notifica "Stai camminando?" aperta, con i tre pulsanti |
| `profile-selection.webp` | il riepilogo con un punto scelto sul profilo e il pallino sulla mappa |
| `summary.webp` | la parte alta del riepilogo: mappa, percorso con i nomi, le quattro schede |