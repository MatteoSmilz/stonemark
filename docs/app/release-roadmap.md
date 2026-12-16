# Roadmap: la mappa per tutti

Obiettivo: una persona che non conosce il progetto installa l'app, scarica una regione e la usa in
montagna senza rete, senza chiedere niente a nessuno.

Le funzioni della [fase 4](../roadmap.md#fase-4--app-la-mappa-per-tutti) ci sono: schermata, zone
offline, ricerca e pannello di dettaglio. Qui si costruisce quello che manca perché l'app esca dal
computer di chi la sviluppa: versione di rilascio, server, prima apertura, prova sul campo.

## Decisioni
- **Un solo APK per arm64** per la prova; la divisione per architettura e il Play Store più avanti.
- **Chiave di firma fuori dal repo**, caricata da `~/.gradle/gradle.properties`.
- **Indirizzo del server scelto nella build**: localhost in sviluppo, il server vero nel rilascio.
- **Hosting temporaneo**: da decidere al passo 5 (servono HTTPS e richieste per intervalli di byte).
- **Ogni passo aggiorna i propri documenti**; il passo 7 recupera l'arretrato.

## Passi
- [x] 1. **Versione di rilascio**: R8 con le regole per JNA e UniFFI, firma, versione 0.1.0, ricetta
  `just`. Verifica: l'APK di rilascio cerca, scarica, cancella e apre il pannello senza errori.
- [x] 2. **Prima apertura senza rete**: una schermata che lo spiega e riprova da sola quando torna la
  rete; l'area di prova solo nelle build di sviluppo.
- [x] 3. **Ordine per distanza nella ricerca**: a parità di nome e tipo vince il più vicino. Casi di
  prova veri nei test del core.
- [x] 4. **Prova sul telefono vero** ([`device-test.md`](device-test.md)): download a schermo spento,
  notifiche, posizione, fluidità, batteria. Verifica: un'uscita in modalità aereo.
- [x] 5. **Server per la prova**: hosting, pubblicazione con `just`. Verifica: l'APK di rilascio con i
  dati mobili scarica una regione e cerca su tutta Italia.
- [ ] 6. **Mappa da lontano**: ombreggiatura e copertura del suolo agli zoom bassi, rigenerando solo
  l'ombreggiatura.
- [ ] 7. **Documentazione**: roadmap generale, formato dell'indice nazionale in `search.md`, id OSM in
  `schema.md`, README con l'installazione, guida breve per chi prova l'app.
- [ ] 8. **Prova con una persona esterna**: APK, README e guida, nient'altro; quello che trova diventa
  issue. È la verifica delle fasi 3 e 4.