# Roadmap: velocità della mappa

Problema iniziale: la mappa scattava spostandosi su zone nuove. Causa principale trovata: MapLibre 13
disegna con Vulkan, che nell'emulatore è emulato (gfxstream) ed è molto lento e instabile.
Con la variante OpenGL ES (`android-sdk-opengl`), sulle Grigne: da 8 a 54 fotogrammi al secondo,
fotogramma più lento da 372 a 52 ms, scatti da 82 a 1. Anche le chiusure dell'emulatore venivano
probabilmente da lì.

I dati restano pesanti (tasselli fino a 124 KB compressi): l'ottimizzazione serve ancora, ma per il
peso da scaricare e per i telefoni più lenti, non più per l'emulatore.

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

Tre livelli, per non aspettare il benchmark completo a ogni modifica:
1. ogni modifica ai dati: `just stats <area>` (pochi secondi), per vedere se il layer cala;
2. quando la modifica funziona: `just benchmark-quick "descrizione"`, sulle sole Apuane
   (l'area più lenta), con tre misure;
3. alla chiusura di un passo, o di due o tre passi piccoli: `just benchmark "descrizione"` su tutte
   le aree, per la riga ufficiale e per controllare che il miglioramento valga ovunque.

Condizioni di misura sempre uguali, per confronti onesti: emulatore, terminale, Chromium e IDE aperti
ma inattivi, niente musica né video, PC non usato durante la misura.

## Passi
- [x] 0. **Strumenti di misura**
  - fotogrammi al secondo nei log, solo nella build profile;
  - statistiche per layer e zoom dei tasselli (opzione `--output-layerstats` di Planetiler);
  - protocollo: stessi percorsi di prova sulle stesse aree (Grigne, Dolomiti di Sesto, Gran Paradiso),
    con lo stesso zoom di partenza.
- [x] 1. **Misure di partenza** e obiettivi: peso massimo e medio dei tasselli per zoom,
  fotogrammi al secondo spostandosi su zone nuove.
- [x] 2. **Copertura del suolo**: semplificazione dei contorni (1/4 di pixel anche allo zoom 14),
  unione più forte agli zoom bassi, niente macchie minuscole.
- [x] 3. **Copertura del suolo, classi**: provato e scartato. Classi simili unite fino allo zoom 11
  (arbusti → bosco, brughiere e zone umide → prati, ghiaioni → roccia): −5% al massimo agli zoom
  8–11, nessuna differenza nei fotogrammi. Roccia e ghiaione in un layer a sé invece di
  `fill-sort-key`: nessuna differenza. Le aree simili erano già fuse dall'unione del passo 2.
- [x] 4. **Curve di livello**: semplificazione, lunghezza minima, unione dei tratti; valutare
  allo zoom 13 solo le curve ogni 40 m, quelle ogni 20 m dal 14.
- [x] 5. **Sentieri e strade**: semplificazione; agli zoom bassi solo gli attributi necessari allo
  stile (meno attributi = più tratti uniti).
- [x] 6. **Edifici e aree abitate**: isolati più semplici agli zoom 12–13.
- [x] 7. **Punti ed etichette**: limite di densità agli zoom bassi per punti di interesse e località
  (griglia, come per le cime).
- [x] 8. **Stile e MapLibre**: meno layer dove possibile, `minzoom`/`maxzoom` stretti,
  precaricamento degli zoom bassi (`prefetchZoomDelta`).
- [x] 9. **Decisione sull'ibrido**: rinviata a dopo il passo 10. Dopo i passi 2–8 tutte le aree sono
  dentro gli obiettivi di velocità sull'emulatore (45–56 fotogrammi al secondo, fotogramma più lento
  sotto i 60 ms): l'ibrido serve solo se il telefono vero sarà lento, o per ragioni estetiche.
- [x] 10. **Prova sul telefono vero**, con Vulkan e OpenGL (`just measure` con le due varianti di
  MapLibre; valutare `android-sdk-vulkan-opengl`, che li contiene entrambi), e scelta del motore.
- [x] 11. **Ombreggiatura**: gli zoom sotto il 14, calcolati da `gdaladdo` con la media, perdevano
  l'arrotondamento a 32 livelli; ora vengono riarrotondati. Valle d'Aosta da 26 a 20 MB, aspetto
  identico. Provati e scartati: 16 livelli (fasce visibili), zoom massimo 13 (ombre più sfocate da
  vicino).
- [x] 12. **Tasselli delle curve con Planetiler** invece di GDAL: quota intera, pezzi sotto il pixel
  tolti sotto lo zoom 13, niente curve a 0 m. Valle d'Aosta da 27 a 11 MB, Nord-Ovest da 187 a 68 MB.
  Confronto della lunghezza delle curve dentro i tasselli: −0,1% allo zoom 13, −0,6% al 12, −3,6%
  all'11, solo pezzi più corti di un pixel.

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

## Risultato dei passi 2–8 (emulatore)
Dalla mappa completa alla fine dei passi 2–8: `osm.pmtiles` dal 20 al 27% in meno, curve di livello
dal 35 al 45% in meno, tassello più pesante da 81–126 a 47–70 KB. Fotogrammi al secondo quasi uguali
(+1/2): sull'emulatore il limite non è più la preparazione dei tasselli. Il guadagno di velocità
atteso è sui telefoni più lenti: da verificare al passo 10.

## Misure

In `performance.csv`, una riga per area per ogni misura.

## Obiettivi
- Nessun tassello oltre i 50 KB compressi agli zoom 9–12.
- Allo zoom 14, spostandosi su zone nuove: almeno 30 fotogrammi al secondo, fotogramma più lento
  sotto i 100 ms, pochi scatti. Da verificare anche sul telefono vero.