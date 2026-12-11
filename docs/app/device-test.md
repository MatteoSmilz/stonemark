# Prova su un telefono vero

Come installare la versione di rilascio su un telefono via cavo e cosa provare prima di darla a
qualcun altro. Passo 4 della [roadmap del rilascio](release-roadmap.md).

## Preparare il telefono
Una volta sola:

1. Opzioni sviluppatore: in Impostazioni → Info sul telefono tocca sette volte il numero di build
   (su Nothing OS sta in Informazioni software).
2. In Impostazioni → Sistema → Opzioni sviluppatore attiva il debug USB.
3. Collega il cavo e accetta la richiesta "Consenti debug USB" sul telefono.

Controllo:

    adb devices

Deve comparire il telefono come `device`. Se compare anche l'emulatore, spegnilo: le ricette di
`just` parlano con un dispositivo solo. In alternativa, scegli il telefono con
`export ANDROID_SERIAL=<numero di serie>`, che si legge da `adb devices`.

## Installare e scaricare le mappe
La versione di rilascio scarica da `localhost:8080`, cioè dal PC attraverso il cavo, finché non c'è
un server vero.

    cd ~/Documents/programmazione/stonemark
    just serve italia        # in un terminale a parte, resta acceso
    just run-release
    just logs-release        # i messaggi dell'app, se serve

Le zone si scaricano solo con il cavo collegato. Una volta scaricate, il telefono non ha più bisogno
del PC.

## Cosa provare

Download:
- [x] Una regione intera con l'app chiusa (tolta dalle app recenti) e lo schermo spento: la notifica
      avanza e alla fine dice che è pronta.
- [x] Annullare un download dalla notifica: si ferma e lo spazio torna libero.
- [ ] Riavviare il telefono a metà di un download: riparte da solo.
- [ ] Il risparmio energetico di Nothing OS non lo ferma. Se lo ferma, segnare dopo quanto e con quali
      impostazioni.

Mappa e posizione, all'aperto:
- [x] La posizione arriva in pochi secondi; la precisione è sensata.
- [x] La bussola segue il telefono; il ritorno al nord funziona.
- [x] Spostare e ingrandire su tutta la regione scaricata senza scatti evidenti.

Ricerca e pannello:
- [x] Cercare un rifugio, un lago, una cima, un paese: i primi risultati sono quelli attorno.
- [x] Il pannello si apre dal tocco, dalla pressione lunga e dalla ricerca, con quota e coordinate.

Batteria:
- [ ] Un'ora con lo schermo acceso, la posizione attiva e la mappa aperta: annotare la batteria
      all'inizio e alla fine, e quanto consuma Stonemark in Impostazioni → Batteria.

Uscita vera:
- [ ] Un'escursione in modalità aereo con la regione scaricata, usando Stonemark come unica mappa.

## Se qualcosa non va
Ogni problema diventa una issue con: cosa è successo, dove (zona, zoom), i passi per rifarlo, e se l'app
si è chiusa le ultime righe del registro degli arresti:

    adb logcat -b crash -d | tail -40

Se non si sa cosa allegare, un rapporto completo (pesante, ma contiene tutto):

    adb bugreport stonemark-bugreport.zip