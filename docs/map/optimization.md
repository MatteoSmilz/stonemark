# Come abbiamo ottimizzato la mappa

Questo documento racconta il lavoro fatto per rendere la mappa di Stonemark veloce sul telefono,
leggera da scaricare e generabile per tutta l'Italia su un PC normale. È diviso in tre parti, nello
stesso ordine in cui sono venuti i problemi:

1. **la velocità sul telefono**: la mappa scattava;
2. **il peso dei dati**: tasselli troppo grandi, file troppo pesanti;
3. **la generazione**: passare da un'area di prova a tutta l'Italia, senza esaurire la memoria e senza
   aspettare una giornata.

Il diario passo per passo, con tutte le misure, è nella [roadmap della velocità](performance-roadmap.md)
e in [`performance.csv`](performance.csv). Qui c'è la storia, e quello che abbiamo imparato.

## 1. La velocità sul telefono

### Il problema: la mappa scattava

All'inizio, spostandosi su zone nuove, la mappa scattava vistosamente sull'emulatore, e l'emulatore a
volte si chiudeva. Il sospetto naturale erano i dati, troppo pesanti. La causa vera era un'altra:
**MapLibre 13 disegna con Vulkan**, e Vulkan nell'emulatore è emulato in software, lento e instabile.
Passando alla variante **OpenGL ES** della libreria, `android-sdk-opengl`:

```mermaid
xychart-beta
    title "Grigne sull'emulatore: fotogrammi al secondo"
    x-axis ["Vulkan", "OpenGL ES"]
    y-axis "fotogrammi al secondo" 0 --> 60
    bar [8, 54]
```

| | Vulkan | OpenGL ES |
|---|---|---|
| fotogrammi al secondo | 8 | 54 |
| fotogramma più lento | 372 ms | 52 ms |
| scatti (fotogrammi oltre 50 ms) | 82 | 1 |

**Lezione**: prima di ottimizzare i dati, misurare dove va davvero il tempo. Il problema più grande non
era nei dati.

### Misurare in modo onesto

Per confrontare le modifiche servivano misure ripetibili. Il primo tentativo, trascinamenti simulati
con `adb`, misurava lo script e non la mappa: le pause tra un trascinamento e l'altro facevano crollare
la media. Il metodo definitivo:

```mermaid
flowchart LR
    gen[Rigenera osm.pmtiles<br/>dell'area] --> push[Copia<br/>sul telefono]
    push --> open[Apre la build profile<br/>allo zoom 14]
    open --> move[L'app sposta la mappa da sola:<br/>12 spostamenti continui]
    move --> log[Fotogrammi al secondo,<br/>fotogramma più lento, scatti]
    log --> csv[Mediana di 3 misure<br/>in performance.csv]
```

- la **build `profile`**: come quella di debug, ma senza i controlli che rallentano MapLibre;
- **l'app muove la mappa da sola** (`MapBenchmark`), sempre nello stesso modo;
- **cinque aree di prova** diverse: Grigne, Dolomiti di Sesto, Gran Paradiso, Apuane, Gran Sasso;
- **condizioni sempre uguali** sul PC: nessun video o musica, PC non usato durante la misura.

### Il telefono vero

Sull'emulatore, dopo OpenGL, la mappa andava bene. Sul telefono vero, un Nothing Phone (4a), abbiamo
confrontato di nuovo i due motori: entrambi a 90 fotogrammi al secondo, il massimo dello schermo, ma
con Vulkan il fotogramma più lento era molto peggio in due aree, con qualche scatto.

```mermaid
xychart-beta
    title "Telefono vero: fotogramma più lento (ms)"
    x-axis ["Grigne", "Dolomiti", "Gran Paradiso", "Apuane", "Gran Sasso"]
    y-axis "millisecondi" 0 --> 110
    bar [48, 105, 59, 33, 28]
    bar [29, 37, 35, 28, 28]
```

*Barre alte: Vulkan. Barre basse, davanti: OpenGL ES.*

| | Grigne | Dolomiti | Gran Paradiso | Apuane | Gran Sasso |
|---|---|---|---|---|---|
| OpenGL ES | 29 ms | 37 ms | 35 ms | 28 ms | 28 ms |
| Vulkan | 48 ms | 105 ms | 59 ms | 33 ms | 28 ms |

Scelta: **OpenGL ES**, anche sul telefono.

### Il precaricamento

MapLibre carica in anticipo i tasselli degli zoom più bassi, per avere qualcosa da mostrare mentre
arrivano quelli giusti (`prefetchZoomDelta`). Misurato sulle Apuane:

| Precaricamento | Fotogrammi al secondo | Fotogramma più lento | Scatti |
|---|---|---|---|
| 4 zoom (predefinito) | 46 | 48 ms | 0 |
| **2 zoom** | **46** | **41 ms** | **0** |
| nessuno | 44 | 54 ms | 1 |

Scelta: 2 zoom.

## 2. Il peso dei dati

Con la velocità a posto, i dati restavano pesanti: tasselli fino a 126 KB compressi, e file di diversi
MB per area. Il peso conta due volte: è quello che il telefono deve preparare per ogni tassello, ed è
quello che si scarica, online e per le zone offline.

### I passi sui dati OSM

| Passo | Cosa | Effetto |
|---|---|---|
| 2 | **Copertura del suolo**: contorni semplificati a 1/4 di pixel anche allo zoom 14, aree vicine unite, niente macchie minuscole | il layer più pesante agli zoom medi |
| 4 | **Curve di livello**: semplificazione, via le piccole curve chiuse (gobbe e conche) | curve dal 35 al 45% in meno |
| 5 | **Sentieri e strade**: agli zoom bassi solo gli attributi che servono allo stile, così più tratti si uniscono | |
| 6 | **Edifici**: isolati più semplici agli zoom 12–13, via gli edifici minuscoli dentro i paesi allo zoom 14 | |
| 7 | **Punti ed etichette**: al massimo 4 punti in ogni cella di 64 pixel fino allo zoom 13 | |
| 8 | **Stile**: `minzoom` e `maxzoom` stretti, meno layer, precaricamento | |

```mermaid
xychart-beta
    title "osm.pmtiles per area (KB): mappa completa e dopo i passi 2–8"
    x-axis ["Grigne", "Dolomiti", "Gran Paradiso", "Apuane", "Gran Sasso"]
    y-axis "KB" 0 --> 6000
    bar [3897, 3032, 4521, 5875, 4791]
    bar [2876, 2415, 3486, 4501, 3502]
```

*Barre alte: mappa completa. Barre basse, davanti: dopo i passi 2–8.*

```mermaid
xychart-beta
    title "Tassello più pesante (KB compressi)"
    x-axis ["Grigne", "Dolomiti", "Gran Paradiso", "Apuane", "Gran Sasso"]
    y-axis "KB" 0 --> 130
    bar [126, 97, 81, 81, 106]
    bar [70, 60, 47, 53, 60]
```

| Area | `osm.pmtiles` prima | dopo | | Tassello più pesante prima | dopo |
|---|---|---|---|---|---|
| Grigne | 3.897 KB | 2.876 KB | −26% | 126 KB | 70 KB |
| Dolomiti di Sesto | 3.032 KB | 2.415 KB | −20% | 97 KB | 60 KB |
| Gran Paradiso | 4.521 KB | 3.486 KB | −23% | 81 KB | 47 KB |
| Apuane | 5.875 KB | 4.501 KB | −23% | 81 KB | 53 KB |
| Gran Sasso | 4.791 KB | 3.502 KB | −27% | 106 KB | 60 KB |

Sull'emulatore i fotogrammi al secondo sono rimasti quasi uguali: lì il limite non era più nei dati. Il
guadagno è nel peso, e nei telefoni più lenti.

### Le curve di livello, primo giro

```mermaid
xychart-beta
    title "contours.pmtiles (MB): prima e dopo il passo 4"
    x-axis ["Apuane", "Gran Paradiso", "Gran Sasso", "Grigne", "Dolomiti"]
    y-axis "MB" 0 --> 5.5
    bar [2.6, 5.1, 1.6, 1.2, 2.6]
    bar [1.7, 3.4, 0.9, 0.7, 1.7]
```

### L'ombreggiatura

L'ombreggiatura è fatta solo di ombre: un colore fisso, con una trasparenza arrotondata a 32 livelli,
che si comprime bene. Misurando il peso zoom per zoom, è venuta fuori una stranezza: i tasselli dello
zoom 13 pesavano **il triplo** di quelli del 14.

Il motivo: lo zoom 14 lo scriviamo noi, già arrotondato; gli zoom più bassi li calcola GDAL facendo la
**media** dei pixel, e la media di valori arrotondati non è più arrotondata. Riarrotondandoli dopo:

| Zoom | prima | dopo |
|---|---|---|
| 13 | 9,1 MB | 5,0 MB |
| 12 | 2,9 MB | 1,7 MB |
| totale, Valle d'Aosta | 26 MB | **20 MB** |

Con un aspetto identico.

### Le curve con Planetiler

Ultimo passo sul peso, nato per un altro motivo, la velocità di generazione: i tasselli delle curve
scritti da **Planetiler** invece che da GDAL. Con la quota come numero intero, i pezzi più corti di un
pixel tolti e una codifica più compatta:

```mermaid
xychart-beta
    title "contours.pmtiles (MB): GDAL e Planetiler"
    x-axis ["Valle d'Aosta", "Nord-Ovest"]
    y-axis "MB" 0 --> 200
    bar [27, 187]
    bar [11, 68]
```

Per essere sicuri che non mancasse niente, abbiamo misurato la lunghezza totale delle curve dentro i
tasselli, nei due file:

| Zoom | differenza di lunghezza | |
|---|---|---|
| 13, tutte le curve | −0,10% | in pratica identiche |
| 12, direttrici | −0,56% | solo pezzi sotto il pixel |
| 11, direttrici | −3,62% | solo pezzi sotto il pixel |

### Una regione intera

```mermaid
pie showData
    title "Valle d'Aosta oggi: 47 MB"
    "osm" : 17
    "hillshade" : 20
    "contours" : 11
```

| Valle d'Aosta | `osm` | `hillshade` | `contours` | totale |
|---|---|---|---|---|
| prima | 17 MB | 26 MB | 27 MB | 68 MB |
| oggi | 17 MB | 20 MB | 11 MB | **47 MB** |

### Cosa non ha funzionato

Le prove scartate sono importanti quanto quelle riuscite: dicono dove non conviene guardare.

| Prova | Perché scartata |
|---|---|
| **Ammorbidire la copertura del suolo** (Chaikin) | generazione tre volte più lenta, differenza a occhio minima: l'aspetto spigoloso viene dalle forme di OSM |
| **Unire le classi simili** agli zoom bassi (arbusti con bosco, ghiaioni con roccia) | −5% al massimo, nessuna differenza nei fotogrammi: l'unione del passo 2 aveva già fatto il lavoro |
| **Ombreggiatura a 16 livelli** invece di 32 | −8%, ma fasce visibili sui pendii dolci |
| **Ombreggiatura fino allo zoom 13**, ingrandita al 14 | oltre metà del peso in meno, ma ombre a quadretti da vicino |
| **Sfondo raster** (mappa ibrida, come Kompass) | sul telefono vero i vettoriali bastano: 90 fotogrammi al secondo |

![Ombreggiatura a 32 e a 16 livelli: le fasce](img/hillshade-levels.webp)

## 3. La generazione

Generare un'area di prova richiedeva pochi minuti. Generare una regione, poi il Nord-Ovest, poi
l'Italia, ha fatto emergere problemi di un altro tipo: memoria che finisce, ore di attesa, e generazioni
interrotte da riprendere a mano.

### La memoria

La prima generazione del Nord-Ovest ha esaurito la memoria **tre volte**, in tre punti diversi. Ogni
volta la causa era la stessa: un passaggio che teneva in memoria **tutta l'area insieme**.

```mermaid
flowchart TB
    subgraph prima["Prima: tutta l'area insieme"]
        a1[Tutti gli edifici<br/>fusi in una forma] --> x1[20 GB: memoria esaurita]
        a2[Tutta l'ombreggiatura<br/>in un'immagine] --> x2[oltre 24 GB]
        a3[Planetiler con 4 GB,<br/>aree costruite da 3,6 GB] --> x3[memoria di Java esaurita]
    end
    subgraph dopo["Dopo: a pezzi"]
        b1[Edifici per celle<br/>di 0,1 gradi]
        b2[Ombre per blocchi<br/>di 256 pixel]
        b3[Curve a gruppi<br/>di centomila]
        b4[Aree costruite alleggerite,<br/>Planetiler con 16 GB]
    end
```

La regola che ne è uscita: **ogni passaggio lavora a pezzi**, così la memoria dipende dalla grandezza di
un pezzo, non da quella dell'area. Il Nord-Ovest, dopo, ha usato al massimo 12,5 GB; l'Italia 13,4.
E ogni generazione gira in una scatola di `systemd` con un limite di 24 GB: se lo supera, viene chiusa
solo lei, e il resto del PC non se ne accorge.

### Il tempo

Tre passaggi sono stati riscritti perché lenti, sempre per la stessa ragione: facevano molto più lavoro
del necessario.

| Passaggio | Prima | Dopo | Cosa è cambiato |
|---|---|---|---|
| curve sui ghiacciai, Valle d'Aosta | più di 20 min | meno di 1 min | ogni curva confrontata solo con i ghiacciai che tocca, non con l'unione di tutti |
| aree costruite, Italia | 35 min | 7 min | celle calcolate in parallelo, su tutti i core |
| tasselli delle curve, Italia | 2 ore | pochi minuti | Planetiler invece di GDAL |

```mermaid
xychart-beta
    title "Tempi prima e dopo (minuti)"
    x-axis ["Curve sui ghiacciai (VdA)", "Aree costruite (Italia)", "Tasselli delle curve (Italia)"]
    y-axis "minuti" 0 --> 125
    bar [25, 35, 120]
    bar [1, 7, 5]
```

*Barre alte: prima. Barre basse, davanti: dopo. Il "dopo" delle curve è una stima, da confermare con la
seconda generazione dell'Italia.*

### Riprendere dopo un'interruzione

La prima Italia ha richiesto sei ore, e si è interrotta più volte: per la memoria, per un terminale
chiuso, per il PC spento. Ogni volta andava ripresa a mano, ricordandosi i passaggi, e una volta ne
abbiamo dimenticato uno: l'ombreggiatura è stata pubblicata con il solo zoom 14.

Oggi ogni fase lunga produce un file intermedio, **riusato** se è più recente dei file da cui nasce e del
codice che lo produce, e scritto con un nome temporaneo, rinominato solo alla fine. Dopo
un'interruzione, lo stesso comando riparte dalla fase che non aveva finito. E prima di pubblicare, un
controllo verifica gli zoom di ogni file.

### L'Italia, prima e dopo

| | Prima generazione | Seconda generazione |
|---|---|---|
| tempo | circa 6 ore, a pezzi, con interruzioni | 2 ore 56, senza interventi |
| memoria massima | 13,4 GB | 14,7 GB |
| `osm` | 1,1 GB | 1,2 GB (con 10 km oltre il confine) |
| `hillshade` | circa 1 GB (1) | 948 MB |
| `contours` | 846 MB | 226 MB |
| totale | circa 2,9 GB | 2,3 GB |

(1) Pubblicata con il solo zoom 14, 593 MB: il valore completo è stimato dalle proporzioni degli zoom.

L'ombreggiatura ora è il file più pesante, il 41% del totale: è lì che conviene guardare per alleggerire
ancora.

## Cosa abbiamo imparato

- **Misurare prima di ottimizzare.** Il problema più grande, Vulkan nell'emulatore, non era dove lo si
  cercava.
- **Misurare bene.** Un metodo di misura sbagliato misura sé stesso: le pause dello script.
- **Guardare dentro i numeri.** Il peso dell'ombreggiatura per zoom ha rivelato l'arrotondamento perso;
  la lunghezza delle curve ha dimostrato che Planetiler non toglieva niente di visibile.
- **Tenere traccia anche di quello che non funziona.** Le prove scartate evitano di ripeterle.
- **Lavorare a pezzi.** Quello che funziona su un'area di prova può esaurire la memoria su una regione:
  ogni passaggio deve dipendere dalla grandezza di un pezzo, non da quella dell'area.
- **Rendere tutto riprendibile.** Una generazione di ore si interromperà: deve poter ripartire da sola.

## Le immagini

Le immagini di questo documento vanno in `docs/map/img/`. Per catturare una schermata dall'emulatore e
convertirla in WebP (con `libwebp`, `sudo pacman -S libwebp`):

    cd ~/Documents/programmazione/stonemark/docs/map/img
    adb exec-out screencap -p > schermata.png
    cwebp -q 85 schermata.png -o <nome>.webp && rm schermata.png

| File | Cosa mostrare |
|---|---|
| `hillshade-levels.webp` | due schermate affiancate di un pendio dolce (per esempio gli alpeggi sopra Cogne, zoom 13): a sinistra con 32 livelli, a destra con 16, dove si vedono le fasce |