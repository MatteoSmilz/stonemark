# Zone offline come copia parziale dei file online

Data: novembre 2026. Stato: in uso.

## Contesto
Una zona scaricata deve funzionare senza rete, insieme alla mappa online, e più zone devono convivere.
MapLibre ha un suo sistema di regioni offline.

## Decisione
Una zona scaricata è una copia parziale dei file online: un file della stessa dimensione, con i byte
della zona nella loro posizione e il resto vuoto (file a buchi), più l'elenco dei pezzi presenti. Il
core Rust calcola i pezzi (intestazione, indici, tasselli della zona a tutti gli zoom), li scarica
raggruppati e li scrive. Un intercettore OkHttp, nel client di MapLibre, risponde dalla copia quando ha
tutti i byte richiesti.

## Alternative
- Regioni offline di MapLibre: provate, con sorgenti PMTiles si fermano dopo lo stile, senza errori
  (MapLibre 13.6.1).
- Un file PMTiles nuovo per zona: richiede una sorgente e dei layer per ogni zona nello stile, oppure
  di riscrivere un unico file a ogni zona aggiunta.

## Conseguenze
- Lo stile non cambia tra online e offline, e le zone vicine condividono i pezzi comuni.
- Le zone sono legate alla versione dei file: una versione nuova richiede di riscaricarle.
- Cancellare una zona richiede di togliere solo i pezzi che nessun'altra zona usa (da fare).
- Valle d'Aosta dai file dell'Italia: circa 40 richieste, 54 MB sul telefono su file dichiarati di 2,5 GB.