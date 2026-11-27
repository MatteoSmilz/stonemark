# Indice di ricerca preparato dalla pipeline

Data: novembre 2026. Stato: in uso.

## Contesto
La ricerca per nome deve funzionare offline nelle zone scaricate, e possibilmente online. I tasselli
contengono già i nomi.

## Decisione
La pipeline prepara un indice SQLite con FTS5 per zona, dai dati OSM originali, con le stesse classi
della mappa (il profilo Planetiler scrive l'elenco degli elementi con un nome). Gli indici si pubblicano
accanto ai PMTiles; l'app scarica quelli delle zone scaricate, e online quelli delle zone guardate.

## Alternative
- Indice costruito sul telefono dai tasselli: niente nomi in altre lingue (fondamentali in Valle d'Aosta
  e Alto Adige), oggetti spezzati ai bordi dei tasselli, niente ricerca online, lavoro sul telefono.
- Ricerca con un servizio esterno (Photon, Nominatim): non funziona senza rete.

## Conseguenze
- Una zona disegnata a mano scarica gli indici delle regioni che tocca (pochi MB).
- La ricerca su tutta l'Italia senza scaricare tutti gli indici richiederà un indice nazionale letto a
  pezzi (da fare).