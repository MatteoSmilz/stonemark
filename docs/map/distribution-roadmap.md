# Roadmap: distribuzione delle mappe

Obiettivo: chi installa Stonemark sceglie una regione, la scarica, e ha la mappa offline completa,
con la ricerca per nome. Oggi le mappe esistono solo per cinque aree di prova, copiate a mano
sul dispositivo.

## Principi
- **Una regione si scarica una volta e funziona senza rete**: mappa, ombreggiatura, curve, ricerca.
- **Peso contenuto**: ogni MB conta per chi scarica in montagna o con poco spazio sul telefono.
- **Aggiornabile**: le mappe invecchiano; l'app deve sapere se c'è una versione nuova.
- **Riproducibile**: una regione si rigenera con un comando, sempre uguale.

## Decisioni da prendere
- **Unità di distribuzione**: regioni amministrative (familiari a tutti, confini da OSM), zone
  montuose (es. "Alpi Pennine", più vicine a come si cammina ma da definire a mano), o una griglia.
  Proposta: regioni amministrative, con tasselli di confine presenti in entrambe le regioni vicine.
- **Formato del catalogo** (manifest): cosa contiene e come si versiona.
- **Indice di ricerca**: cosa si cerca (cime, rifugi, località, sentieri per numero) e in che formato.
- **Hosting**: dove stanno i file. Cloudflare R2 (nessun costo di traffico, richiede un account di un
  genitore) o GitHub Releases come soluzione temporanea.
- **Aggiornamenti**: ogni quanto rigenerare le regioni, e su quale macchina.

## Passi
- [ ] 1. **Una regione intera** (Valle d'Aosta, piccola e tutta montagna): area definita dal confine
  OSM della regione invece che da un riquadro (opzione `--polygon` di Planetiler, ritaglio del
  terreno sul confine). Misure: tempo di generazione, memoria, peso dei tre file.
- [ ] 2. **Ombreggiatura** (passo 11 della roadmap della velocità): il file più grande. Qualità WebP,
  dimensione delle piastrelle, zoom massimo.
- [ ] 3. **Tutta l'Italia nella pipeline**: riquadri TINITALY a est dei 1000 km (Puglia, Calabria,
  Sicilia), isole, regioni che attraversano due estratti Geofabrik.
- [ ] 4. **Il catalogo**: file JSON con le regioni disponibili, per ognuna nome, confine, versione
  (data dei dati), file con indirizzo, peso e impronta (SHA-256) per verificare il download,
  attribuzioni delle sorgenti.
- [ ] 5. **L'indice di ricerca**: un file per regione (SQLite con ricerca testuale FTS5) con i nomi
  di cime, rifugi, località, laghi, valli e i numeri dei sentieri, ognuno con la sua posizione.
- [ ] 6. **L'hosting**: caricamento dei file e del catalogo, con un comando.
- [ ] 7. **Tutte le regioni**: generazione in serie, tempi totali, pesi.
- [ ] 8. **Aggiornamenti periodici**: rigenerare le regioni con i dati OSM nuovi, pubblicare il
  catalogo aggiornato.

Il download nell'app (scelta della regione, scaricamento, verifica, aggiornamento) è nella fase 4
della roadmap principale, e userà il catalogo del passo 4.

## Misure
| Regione | Superficie | Tempo | `osm` | `hillshade` | `contours` | Ricerca | Totale |
|---|---|---|---|---|---|---|---|