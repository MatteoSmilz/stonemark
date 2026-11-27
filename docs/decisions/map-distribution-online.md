# Mappa online di tutta l'Italia, con zone offline a scelta

Data: novembre 2026. Stato: in uso.

## Contesto
Il primo piano prevedeva un file per regione, da scaricare prima di vedere la mappa, come Organic Maps.
Chi cammina a cavallo di due regioni deve scaricarle entrambe, e la pipeline deve tenere allineate venti
regioni.

## Decisione
La mappa di tutta l'Italia si pubblica online, in tre file PMTiles letti a pezzi (range request). L'app
la mostra subito, e scarica per l'uso offline solo le zone scelte: una regione già pronta o, più avanti,
una zona disegnata a mano. È il modello di Komoot, Gaia GPS e Kompass.

## Alternative
- Un file per regione da scaricare: scartato per i motivi sopra.
- Solo online: inaccettabile in montagna, dove la rete manca.

## Conseguenze
- Serve un hosting di file statici con le range request (Cloudflare R2), anche per vedere la mappa.
- Ogni tassello passa su internet: il peso dei dati conta il doppio.
- Le zone scaricate sono legate alla versione della mappa: servono gli aggiornamenti (passo 10 della
  roadmap della distribuzione).