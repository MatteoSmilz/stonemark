# Lavorare su Stonemark

Come si fanno le cose di tutti i giorni. Tutte le ricette di `just` si lanciano dalla radice del
progetto; `just --list` le elenca, raggruppate per argomento, e [recipes.md](recipes.md) le spiega una
per una. Senza un nome di area, le ricette usano l'area di prova predefinita, `gran-paradiso`.

## Prima di ogni commit

    just fix

Corregge da solo formattazione e avvisi (Rust e Python), poi esegue i controlli e i test di tutte le
parti, come la CI. Poi `git diff` per vedere cosa ha cambiato. Per controllare senza correggere:
`just check`, oppure una parte sola con `just check-core`, `just check-tiles`, `just check-profile`.
Per formattare in fretta, senza test: `just fmt`.

## L'app

Sul telefono ci sono due app separate, con dati separati:

- **Stonemark dev** (`io.github.matteosmilz.stonemark.dev`): la build di debug e quella per le misure,
  firmate con la chiave di debug del PC; legge il catalogo da `just serve`;
- **Stonemark** (`io.github.matteosmilz.stonemark`): la versione di rilascio, firmata con la chiave vera
  e ridotta da R8; legge il catalogo dal server su R2. Dettagli in [app/release.md](app/release.md).

<!-- -->

    just emu            # accende l'emulatore, se non c'è già un telefono collegato
    just run            # compila, installa e apre l'app di sviluppo
    just run-profile    # la build per le misure di velocità
    just run-release    # la versione di rilascio
    just logs           # i messaggi dell'app di sviluppo aperta (logs-release per l'altra)

Tutte le ricette che usano il telefono accendono prima l'emulatore, se serve. Se l'app si chiude da
sola: `adb logcat -b crash -d | tail -40`. Per provare su un telefono vero:
[app/device-test.md](app/device-test.md).

Etichette utili nei log: `StonemarkOnline` (catalogo), `StonemarkOffline` (download e intercettore;
con `adb logcat -s StonemarkOffline:V` anche ogni richiesta, "locale" o "rete"), `StonemarkSearch`.

## Generare le mappe

    just areas              # le aree di prova e le regioni
    just area <area>        # tutto: dati OSM, ricerca, ombreggiatura, curve
    just osm <area>         # solo i dati OSM e l'elenco degli elementi con un nome
    just search <area>      # solo gli indici di ricerca (dopo osm)
    just hillshade <area>   # solo l'ombreggiatura
    just contours <area>    # solo le curve
    just sizes <area>       # il peso dei file
    just stats <area>       # il peso dei tasselli OSM per layer e zoom
    just update-osm <area>  # aggiorna gli estratti OSM con le modifiche giornaliere
    just refresh italia     # aggiornamento degli estratti, generazione e pubblicazione: circa 3 ore

Le aree sono quelle di `tiles/areas.toml` (aree di prova, un riquadro) e `tiles/regions.toml` (regioni
dal loro confine, e `italia`). Le cose da sapere:

- **le fasi lunghe si riprendono**: dopo un'interruzione, lo stesso comando riparte dalla fase che non
  aveva finito, riusando i file intermedi ancora validi;
- **tutte le generazioni girano con un limite di 24 GB di memoria**: se lo superano viene chiusa solo
  la generazione. Con 32 GB di RAM conviene lanciarne una alla volta;
- **per le generazioni lunghe** (l'Italia richiede due o tre ore) conviene `tmux`, che sopravvive alla
  chiusura del terminale, e `systemd-inhibit`, che impedisce la sospensione:

      tmux new -s italia
      systemd-inhibit --what=sleep:idle --why="Stonemark" just area italia

  Per staccarsi da `tmux` senza fermarlo: Ctrl+B, poi D; per tornarci: `tmux attach -t italia`.
- **il log completo** di `just area`, con i tempi di ogni fase, è in `tiles/build/<area>/generate.log`;
- **i file intermedi pesano decine di GB** (curve e ombreggiatura dell'Italia): cancellarli libera spazio,
  ma la generazione successiva li rifà da capo (le curve dell'Italia: circa 1 ora e 20);
- **cambiando i codici ISO di una regione**, il suo confine va cancellato a mano
  (`tiles/build/<regione>/boundary.*`), perché non si rigenera da solo;
- **gli estratti composti** (`tiles/extracts.toml`) scaricano più estratti di Geofabrik: vanno scaricati
  lo stesso giorno, quindi per aggiornarli si cancellano tutti da `tiles/data/geofabrik/`;
- **gli estratti si aggiornano** con `just update-osm`, che scarica solo le modifiche dei giorni passati
  e le applica a tutte le sorgenti di un estratto composto insieme: non serve riscaricarli.

## Pubblicare e provare la mappa online

    just publish <area>     # controlli, impronte, catalogo: build/<area>/publish/
    just serve <area>       # la cartella pubblicata su localhost:8080, per l'app di sviluppo
    just upload <area>      # la cartella pubblicata su R2, per la versione di rilascio

`just serve` usa Caddy e collega la porta del telefono con `adb reverse`; l'app di sviluppo legge il
catalogo da `http://localhost:8080/catalog.json`. Se il telefono o l'emulatore si riavvia, il
collegamento si perde: basta riavviare `just serve`. Per vedere le richieste che arrivano, il log di
Caddy è nel suo terminale.

Prima di `just upload`, la versione nuova si prova sempre con `just serve` e l'app di sviluppo.
Il server su R2 e i suoi limiti sono descritti in [app/release.md](app/release.md).

## Provare le zone offline

    just download-zone <zona>   # scarica una zona del catalogo servito, con il suo indice
    just update-zones           # aggiorna le zone scaricate alla versione nuova del catalogo
    just check-updates          # fa partire subito il controllo automatico degli aggiornamenti
    just reset-offline          # riporta l'app di sviluppo a zero: niente zone né cataloghi salvati

Per provarle senza rete bisogna **fermare `just serve`**: `adb reverse` non passa dalla rete del
telefono, quindi la sola modalità aereo non basta. Per provare la schermata della prima apertura senza
rete servono tutte e due: `serve` fermo e `just airplane on`.

Le copie sul telefono, e lo spazio che occupano:

    adb shell run-as io.github.matteosmilz.stonemark.dev ls -lR files/offline
    adb shell run-as io.github.matteosmilz.stonemark.dev du -h files/offline

Una zona è legata alla versione del catalogo in cui è stata scaricata; quando esce una versione nuova
l'app la aggiorna (dall'elenco o in automatico con il Wi-Fi) e cancella da sola le versioni che non
servono più.

## Le aree di prova sul telefono

    just push-area <area>   # copia i tre file di un'area sul telefono, e ne verifica il peso
    just open <area>        # apre l'app di sviluppo sull'area, senza catalogo

Funzionano solo nell'app di sviluppo e nella build per le misure: la versione di rilascio le ignora.
Le aree copiate occupano spazio sull'emulatore: se l'installazione dell'app fallisce con "not enough
space", vanno cancellate da `/sdcard/Android/data/io.github.matteosmilz.stonemark.dev/files/maps/`.

## Misure di velocità

    just benchmark "descrizione"         # tutte le aree, 3 misure ciascuna, riga in docs/map/performance.csv
    just benchmark-nogen "descrizione"   # come sopra, senza rigenerare i dati
    just benchmark-quick "descrizione"   # solo le Apuane, per una prova rapida
    just measure <area>                  # una misura, con la build profile già installata
    just performance                     # i risultati in tabella

Il protocollo è in [`map/performance-roadmap.md`](map/performance-roadmap.md).

## Convenzioni

- **SQL**: schemi e migrazioni in file `.sql` (nel core inclusi con `include_str!`, quindi dentro il
  programma); le query restano nel codice, vicino a chi le usa. Una migrazione pubblicata non si cambia
  mai: se ne aggiunge una nuova, numerata (`0002_…`).

## Attenzioni

- **zsh**: `path` è una variabile speciale, collegata a `PATH`: non usarla come nome di variabile nei
  cicli. Se succede, `exec zsh` ripristina la shell.
- **zsh e gli indirizzi incollati**: `url-quote-magic` aggiunge da solo `\` davanti ai caratteri
  speciali di un URL, compreso un `;` che segue: mettere l'indirizzo tra virgolette.
- **`curl`**: gli indirizzi `-latest` di Geofabrik reindirizzano: serve `-L`.
- **`adb shell` con `;`** (per esempio in `find -exec`): mettere tutto il comando tra virgolette.
- **`sqlite3`**: quello dell'SDK di Android, se viene prima nel `PATH`, non ha FTS5; per gli indici di
  ricerca usare `/usr/bin/sqlite3`.