# Struttura dell'app

## Navigazione principale
Barra in basso con quattro schede:

    [ Mappa ]  [ Itinerari ]  [ Attività ]  [ Altro ]

L'app si apre sulla Mappa. Le altre schede sono elenchi; quando si apre
un elemento, si torna sulla mappa con quell'elemento in evidenza.

## Schermate

### 1. Mappa (scheda)
Mappa a tutto schermo.
- In alto: barra di ricerca.
- A destra, in colonna: pulsante livelli, pulsante "centra su di me"
  (con bussola), pulsante "Pianifica".
- In basso: pulsante grande "Registra".
- Tocco su un luogo o un sentiero: pannello di dettaglio (2, 3).
- Pressione lunga su un punto qualsiasi: "Pianifica da qui", "Copia coordinate".

### 2. Dettaglio luogo (pannello dal basso)
- Chiuso a metà: nome, categoria, quota, distanza da me.
- Aperto: foto (se disponibile), coordinate nei vari formati,
  contatti e periodo di apertura (rifugi), sentieri che partono da qui.
- Azioni: Pianifica fino a qui, Condividi.

### 3. Dettaglio sentiero (pannello dal basso)
- Chiuso a metà: numero CAI, nome, difficoltà.
- Aperto: lunghezza, dislivello, profilo altimetrico, punti di partenza e arrivo.
- Azioni: Pianifica su questo sentiero.

### 4. Ricerca (a tutto schermo, dalla barra in alto)
- Risultati offline mentre si scrive: cime, rifugi, località, sentieri.
- Scorciatoie per categoria: rifugi, bivacchi, acqua, parcheggi.

### 5. Livelli (pannello dal basso)
- Livelli sovrapposti: rilievo, curve di livello, pendenza, 3D.
- Collegamento a "Mappe offline".

### 6. Registrazione in corso (sopra la mappa)
- Pannello in basso con numeri grandi: quota, dislivello positivo,
  distanza, tempo in movimento.
- Pannello espandibile: profilo altimetrico in tempo reale.
- Pulsanti grandi: Pausa, Termina.
- Notifica di sistema sempre visibile mentre registra.
- Se si sta seguendo un itinerario: linea dell'itinerario, distanza e
  dislivello mancanti, avviso se si esce dal percorso.

### 7. Riepilogo attività (a tutto schermo)
- Mappa con la traccia, statistiche, profilo altimetrico.
- Nome modificabile, esporta GPX, elimina.
- Si apre alla fine di una registrazione e dalla scheda Attività.

### 8. Pianificatore (sopra la mappa)
- Si tocca la mappa per aggiungere tappe; si trascinano per modificarle.
- Se aperto dal pulsante "Pianifica": parte dalla posizione attuale se nota,
  altrimenti il primo tocco sulla mappa diventa la partenza.
- Pannello in basso: distanza, dislivello positivo e negativo, tempo stimato,
  difficoltà massima, profilo altimetrico.
- Se esistono percorsi alternativi, l'utente può sceglierne uno diverso.
- Salva come itinerario.

### 9. Itinerari (scheda)
Due sezioni, scelte con un selettore in alto:

**I miei**
- Itinerari salvati, con distanza, dislivello e difficoltà.
- Importa GPX.

**Esplora**
- Percorsi con nome presenti nei dati della regione: sentieri numerati,
  alte vie, anelli, trekking a tappe.
- Filtri: difficoltà, lunghezza, dislivello, distanza da me.
- In futuro: percorsi condivisi da altri utenti (richiede server e moderazione).

Tocco su un itinerario: torna sulla mappa con l'itinerario disegnato
e le azioni Segui, Modifica (solo i miei), Salva (solo Esplora), Esporta.

### 10. Attività (scheda)
- Elenco delle uscite registrate, dalla più recente.
- Tocco su un'attività: Riepilogo (7).

### 11. Mappe offline (a tutto schermo, da Altro e da Livelli)
- Regioni scaricate e disponibili, con dimensione e aggiornamenti.
- Scarica, aggiorna, elimina.

### 12. Altro (scheda)
- Mappe offline.
- Impostazioni: tema, formato coordinate, unità.
- Informazioni: versione, licenza, attribuzioni (OpenStreetMap e altri dati).

### 13. Primo avvio
- Tre schermate di benvenuto.
- Scelta e download della prima regione.
- Permesso di posizione chiesto quando serve, con una spiegazione.

## Percorsi tipici
- Preparare un giro: Mappa → Pianifica (o pressione lunga su un punto) → Pianificatore → Salva.
- Fare il giro: Itinerari → itinerario → Segui → Registrazione.
- Fermarsi a un rifugio: tocco sul rifugio → Dettaglio luogo.
- Rientrare: Termina → Riepilogo.

## Prima versione (0.1)
Nella 0.1 ci sono le schermate 1, 2, 4, 5, 6, 7, 8, 9 (solo "I miei"),
10, 11, 12, 13.
La 3 (dettaglio sentiero) e la sezione "Esplora" della 9 arrivano quando la
pipeline estrarrà le relazioni dei sentieri da OpenStreetMap.
I percorsi condivisi dagli utenti arrivano dopo la 0.1, con il server.