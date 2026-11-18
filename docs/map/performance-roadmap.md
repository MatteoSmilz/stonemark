# Roadmap: velocità della mappa

Problema: la mappa scatta quando entrano zone nuove (sulle zone già caricate scatta meno).
Il costo principale è la preparazione dei tasselli sul telefono (decompressione e trasformazione
delle aree in triangoli), non il disegno. Causa: i dati del profilo sono pensati per il dettaglio,
non ancora per il peso. Prova principale: con la sola acqua la mappa è fluida; con la copertura del
suolo no. Non dipende dall'emulatore (KVM attivo, 6 core, 4 GB) né dal CheckJNI.

## Protocollo di misura

    just benchmark "descrizione del passo"

Per ogni area di prova (Grigne, Dolomiti di Sesto, Gran Paradiso): rigenera `osm.pmtiles`, lo copia
sull'emulatore, apre la build profile su quell'area allo zoom 14. Dopo 5 secondi l'app sposta la mappa
da sola (`MapBenchmark`): dodici spostamenti continui di due terzi di schermo, senza pause.
Misure: fotogrammi al secondo durante il movimento, fotogramma più lento (ms), scatti (fotogrammi oltre
50 ms). Tre misure per area, riavviando l'app, mediana. Risultati in `performance.csv`.

Prima versione scartata: trascinamenti simulati con `adb` e fotogrammi al secondo di MapLibre. Le pause
tra un trascinamento e l'altro facevano crollare il valore (minimo sempre 0, stessa media per tutte le
aree): misurava lo script, non la mappa.

## Passi
- [ ] 0. **Strumenti di misura**
  - fotogrammi al secondo nei log, solo nella build profile;
  - statistiche per layer e zoom dei tasselli (opzione `--output-layerstats` di Planetiler);
  - protocollo: stessi percorsi di prova sulle stesse aree (Grigne, Dolomiti di Sesto, Gran Paradiso),
    con lo stesso zoom di partenza.
- [ ] 1. **Misure di partenza** e obiettivi: peso massimo e medio dei tasselli per zoom,
  fotogrammi al secondo spostandosi su zone nuove.
- [ ] 2. **Copertura del suolo**: semplificazione dei contorni (1/4 di pixel anche allo zoom 14),
  unione più forte agli zoom bassi, niente macchie minuscole.
- [ ] 3. **Copertura del suolo, classi**: agli zoom bassi meno classi (es. arbusti e brughiere uniti
  a bosco e prati), così le aree si fondono di più; roccia e ghiaione in un layer a sé invece del
  `fill-sort-key`.
- [ ] 4. **Curve di livello**: semplificazione, lunghezza minima, unione dei tratti; valutare
  allo zoom 13 solo le curve ogni 40 m, quelle ogni 20 m dal 14.
- [ ] 5. **Sentieri e strade**: semplificazione; agli zoom bassi solo gli attributi necessari allo
  stile (meno attributi = più tratti uniti).
- [ ] 6. **Edifici e aree abitate**: isolati più semplici agli zoom 12–13.
- [ ] 7. **Punti ed etichette**: limite di densità agli zoom bassi per punti di interesse e località
  (griglia, come per le cime).
- [ ] 8. **Stile e MapLibre**: meno layer dove possibile, `minzoom`/`maxzoom` stretti,
  precaricamento degli zoom bassi (`prefetchZoomDelta`).
- [ ] 9. **Decisione sull'ibrido**: con le misure dei passi 1–8, decidere se lo sfondo
  (copertura del suolo, motivi, ombreggiatura) diventa un'immagine disegnata in anticipo.
  Pro, contro e confronto con Kompass e Google Maps: vedi "Ibrido" qui sotto.
- [ ] 10. **Prova sul telefono vero.**

## Ibrido (decisione aperta)
Tre strade valutate:
- tutto raster (come Kompass): fluido su ogni telefono, ma pesante (più GB per regione),
  senza rotazione con i nomi dritti, senza stile scuro né filtri, aggiornamenti costosi. Escluso.
- tutto vettoriale (come Google Maps, Organic Maps): leggero, interattivo, ma richiede dati
  ottimizzati con cura. Strada attuale.
- ibrido: sfondo in immagine (copertura del suolo, motivi, ombreggiatura), sopra vettoriali sentieri,
  strade, punti, nomi, curve. Toglie dal telefono la parte più pesante e permette uno sfondo
  disegnato come Kompass; peso in crescita moderato; lo stile scuro richiede un secondo sfondo.
  Da decidere al passo 9.

## Misure

In `performance.csv`, una riga per area per ogni misura.

## Obiettivi
- Nessun tassello oltre i 50 KB compressi agli zoom 9–12.
- Allo zoom 14, spostandosi su zone nuove: almeno 30 fotogrammi al secondo, fotogramma più lento
  sotto i 100 ms, pochi scatti. Da verificare anche sul telefono vero.