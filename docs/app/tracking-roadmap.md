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
- [ ] 4. **Servizio in primo piano**: `LocationManager` con il batching, la notifica con il tempo e la
  distanza, la ripresa dopo che il processo è stato chiuso.
- [ ] 5. **Barometro e quota**: lettura a gruppi, taratura con le curve, quota combinata. Caso di prova:
  la traccia OSM 12546686, con la quota GPS bloccata a gradini, oggi dà 571 m di salita con 245 m tra
  la quota minima e la massima; con la quota dalle curve deve scendere a un valore plausibile.
- [ ] 6. **Schermata di registrazione**: la traccia sulla mappa, i dati principali, pausa e fine.
- [ ] 7. **Storico e riepilogo**: l'elenco delle attività, il riepilogo con la traccia, il profilo
  altimetrico e le statistiche; esportazione GPX.
- [ ] 8. **Prove sul telefono**: la frequenza dei punti (vedi Misure), un'escursione intera con lo
  schermo spento, il consumo di batteria.

Verifica: un'escursione intera registrata senza buchi e con consumo di batteria accettabile.

## Misure
Frequenza dei punti, sulla stessa uscita (da riempire al passo 8):

| Ogni | Punti all'ora | Batteria all'ora | Distanza rispetto alla traccia di riferimento |
|---|---|---|---|
| 1 s | | | |
| 2 s | | | |
| 5 s | | | |