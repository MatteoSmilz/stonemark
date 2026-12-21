# Roadmap: tracciamento

Obiettivo: registrare un'escursione intera, con lo schermo spento e senza rete, senza buchi e con un
consumo di batteria accettabile; poi rivederla, con le statistiche, ed esportarla in GPX.
Passi della [fase 5](../roadmap.md#fase-5--tracciamento).

Bozze delle schermate: `docs/design/mockups/recording.webp` e `activity-summary.webp`.

## Decisioni
- **Posizione dal GPS di Android** (`LocationManager`, provider GPS), non da Fused Location: nessuna
  dipendenza dai servizi Google, l'app resta pubblicabile su F-Droid. Lo stesso usato dal punto blu.
- **Batching**: con lo schermo spento le posizioni arrivano a gruppi (`setMaxUpdateDelayMillis`),
  raccolte dal chip GNSS; ogni punto tiene il suo orario. Lo stesso per il barometro (latenza massima
  dei sensori). Con lo schermo acceso, consegna immediata per la mappa.
- **Ogni quanto registrare**: da decidere con le prove (passo 8), confrontando precisione, numero di
  punti e batteria a 1, 2 e 5 secondi.
- **Attività nel core**, in SQLite (`rusqlite`, modalità WAL): ogni gruppo di punti si scrive appena
  arriva, così un arresto dell'app perde al massimo gli ultimi secondi.
- **Servizio in primo piano** di tipo `location`, con la notifica. La registrazione parte con l'app
  aperta, quindi non serve il permesso di posizione in background. Se Android chiude il processo, il
  servizio riparte e riprende la stessa attività.
- **Quota**: barometro dove c'è, tarato con la quota del terreno ricavata dalle curve di livello
  (`ContourElevation`) alla partenza e ogni tanto lungo il percorso; senza barometro, quota dalle curve,
  e quella del GPS solo come ultima scelta.
- **Filtri e statistiche nel core**, provati con tracce vere senza telefono: punti con precisione
  scarsa scartati, salti impossibili tolti, dislivello con una soglia per non contare il rumore.
- **Pause** (da confermare): la registrazione non si ferma mai da sola; le statistiche distinguono il
  tempo totale da quello in movimento; un pulsante di pausa manuale.
- **GPX 1.1**, esportato con la condivisione di Android.

## Passi
- [x] 1. **Attività nel core**: schema (attività, punti con orario, posizione, precisione, quota GPS e
  barometrica, pause), scrittura a gruppi, lettura, cancellazione; esposto con UniFFI.
- [x] 2. **Filtri e statistiche nel core**: distanza, tempo totale e in movimento, dislivello positivo e
  negativo, quota massima; provati con tracce GPX vere registrate da altri strumenti. Fatto con tracce
  pubbliche di OSM (distanza e tempi plausibili); manca il confronto con i numeri di Kompass su tracce
  registrate in parallelo.
- [x] 3. **Prove sull'emulatore**: una ricetta che fa scorrere un file GPX sull'emulatore, un punto al
  secondo o più veloce, per provare tutto il resto senza uscire.
- [x] 4. **Servizio in primo piano**: `LocationManager` con il batching, la notifica con il tempo e la
  distanza, la ripresa dopo che il processo è stato chiuso.
- [x] 5. **Quota**: la quota di ogni punto dalla fonte migliore disponibile, e un dislivello che
  conta solo i movimenti veri.
  - [x] 5a. **Barometro**: la pressione letta una volta al secondo e salvata come media ogni 5 s,
    con il batching a schermo spento. Dà la forma del profilo, agganciata al terreno (o al GPS) con
    la mediana su una finestra mobile di 20 minuti, che insegue la deriva del tempo atmosferico. Si
    divide in pezzi continui ai buchi e ai salti impossibili (oltre 15 m/s): ogni pezzo si aggancia
    da solo, così un sensore azzerato o una registrazione interrotta non aggiungono dislivello.
    Soglia 3 m. Provato solo sull'emulatore (`just replay` con `--weather` e `--drift`): da
    verificare su un telefono con il barometro.
  - [x] 5b. **Quote nella pipeline**: `elevation.pmtiles` (Terrain-RGB, zoom 4–13) pubblicato con
    le zone.
  - [x] 5c. **Quota del terreno nei punti**: il core legge i tasselli delle zone scaricate
    (interpolazione tra quattro pixel) e salva la quota sotto ogni punto. Alla fine dell'attività
    riempie i punti registrati prima di scaricare la zona.
  - [x] 5d. **Quota combinata**: il terreno dove c'è; nei buchi, il GPS agganciato al terreno senza
    gradini; senza terreno, il GPS. Soglie 5 m (terreno) e 10 m (GPS), dislivello calcolato tratto
    per tratto.

  Nel frattempo: i salti di posizione che restano dividono la traccia invece di contare (e una
  partenza sbagliata sotto i 2 minuti si butta); il dislivello si conta con l'isteresi sugli
  estremi, non più a gradini.

  Confronto con Kompass su quattro tracce delle Dolomiti: salita tra −13% e +9%, senza una direzione
  fissa. Su Popera il terreno dà la cima giusta (3041 m, vetta 3046) dove Kompass, che media le
  quote su 7 punti, si ferma a 2949.

  Limite noto: su pareti e ferrate la quota del terreno può sbagliare di 10–20 m, perché l'errore
  orizzontale del GPS la fa leggere nel punto sbagliato del pendio. Lì aiuta il barometro.
- [x] 6. **Schermata di registrazione**: la registrazione vive sulla mappa. Un pulsante la fa
  partire (posizione precisa, poi notifiche); un pannello mostra tempo, distanza, salita e quota
  attuale con la sua fonte, discesa, tempo in movimento e velocità media, il profilo altimetrico,
  pausa/riprendi e termina con conferma. Il pannello si riduce a tempo, distanza e salita. La
  traccia, la stessa da cui si misura la distanza, è disegnata sopra i sentieri e sotto i nomi.
  - [x] 6a. **Core**: `summary` con statistiche, traccia e profilo da una sola analisi; quota
    attuale e sua fonte.
  - [x] 6b. **Mappa**: la traccia, il pulsante e i permessi.
  - [x] 6c. **Pannello**.
  - [x] 6d. **Prova completa**: replay, app nascosta, processo ucciso a metà.

  Proporzioni e spaziature rispetto al concept: nella rifinitura dell'interfaccia.
- [x] 7. **Storico e riepilogo**: una barra a schede (Mappa, Attività) sempre presente sulle
  schermate principali; l'elenco delle attività per mese, con la registrazione in corso in cima; il
  riepilogo con mappa della traccia (partenza e arrivo), statistiche, velocità di salita e discesa,
  soste, punto più alto, parziali per chilometro, tempo dei cartelli (DIN 33466) e profilo; rinomina,
  eliminazione ed esportazione GPX. Dopo "Termina" si apre il riepilogo.
  - [x] 7a. **Core**: statistiche salvate con la versione dell'analisi (si ricalcolano se
    cambia), GPX 1.1 con un tratto per pezzo pulito e la quota combinata.
  - [x] 7b. **Elenco e navigazione**.
  - [x] 7c. **Riepilogo**.
  - [x] 7d. **Condivisione del GPX**.

  Rimandati (issue): profilo interattivo, nomi dei luoghi, pendenza massima.
- [ ] 8. **Rifiniture della registrazione**: quello che serve prima di dare l'app a qualcuno.
  - [ ] 8a. **Backup delle attività**: nel backup automatico di Android le attività sì, mappe e
    cataloghi no (si riscaricano, e superano il limite di 25 MB che farebbe saltare tutto).
  - [ ] 8b. **Registrazione interrotta**: se il telefono si è spento a metà, all'apertura
    dell'app "Hai una registrazione interrotta: riprendi o termina?".
  - [ ] 8c. **`just check`**: gli stessi controlli della CI (formattazione, clippy con
    `-D warnings`, test), da lanciare prima del push.
  - [ ] 8d. **Registrazione dimenticata**:
    - in auto: sopra i 25 km/h per 5 minuti, una notifica "Sembri in auto: terminare?";
    - in pausa: dopo 30 minuti di pausa, una notifica "Registrazione in pausa da 30 minuti:
      riprendere o terminare?";
    - pausa automatica: da fermi il pannello mostra "Fermo" e il tempo in movimento si ferma,
      senza spegnere il GPS (serve ad accorgersi della ripartenza) e senza dividere la traccia;
    - nel riepilogo, "Taglia la fine" per togliere la parte in più.
  - [ ] 8e. **Attività troppo brevi**: sotto i 100 m e i 2 minuti, alla fine l'app chiede se
    scartarla.
  - [ ] 8f. **Stato del GPS**: nel badge la precisione ("GPS ±8 m") o "Cerco il GPS…"; il
    pallino diventa arancione se il segnale manca da più di un minuto.
  - [ ] 8g. **Riepilogo** (issue): profilo interattivo con il punto sulla mappa; partenza,
    arrivo e punto più alto con il nome del luogo più vicino; pendenza massima su tratti di
    almeno 100 m.
  - [ ] 8h. **Documentazione**: `docs/app/tracking.md` su come funziona l'analisi (pulizia,
    fonti della quota e aggancio, isteresi, soste, parziali, soglie e perché); in
    `docs/recipes.md` la nota sui 47 m del replay e la ricetta `activity-stats`.
- [ ] 9. **Prove sul telefono**: la frequenza dei punti (vedi Misure), un'escursione intera con lo
  schermo spento, il consumo di batteria.

Verifica: un'escursione intera registrata senza buchi e con consumo di batteria accettabile.

## Misure
Frequenza dei punti, sulla stessa uscita (da riempire al passo 8):

| Ogni | Punti all'ora | Batteria all'ora | Distanza rispetto alla traccia di riferimento |
|---|---|---|---|
| 1 s | | | |
| 2 s | | | |
| 5 s | | | |