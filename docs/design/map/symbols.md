# Simboli della mappa

Tavole di confronto in `boards/`: `symbols-options.webp` e `symbols-options-2.webp` (la seconda
contiene anche hotel e rifugi per stagione, poi scartati).
I simboli sono Vector Drawable in `android/app/src/main/res/drawable/` (`map_poi_*`, `map_peak`,
`map_saddle`, `map_lift_*`), registrati in `MapImages.kt` con il nome `layer-classe` (es. `poi-farm_hut`):
il nome deve coincidere esattamente con quello costruito dallo stile.

## Punti di interesse

| Simbolo | Classe | Note |
|---|---|---|
| casetta piena con porta | `alpine_hut` | rifugio, nessuna distinzione per stagione |
| semibotte piena con porta | `wilderness_hut` | bivacco |
| casetta vuota | `farm_hut` | malga, baita, casera; ristoranti, bar e caffè fuori dai paesi |
| tettoia (contorno) | `shelter` | ricovero |
| cerchio con punto | `spring` | sorgente |
| goccia | `drinking_water` | fontana |
| quadrato scuro con cerchio | `lift_station` | stazione di un impianto |
| tenda | `camp_site` | campeggio |
| P su quadrato blu | `parking` | parcheggio |
| treno su quadrato antracite | `train_station` | stazione o fermata dei treni, dallo zoom 11 |
| autobus su quadrato antracite | `bus_stop` | fermata degli autobus, dallo zoom 14 |
| casetta con croce | `chapel` | cappella o chiesetta, fuori dai paesi |
| nicchia su pilastro | `shrine` | capitello o croce votiva |
| muro spezzato | `ruins` | rudere, forte, bunker, fuori dai paesi |
| arco con apertura scura | `cave` | grotta |
| tre fili d'acqua azzurri | `waterfall` | cascata |
| onde attraversate da un tratteggio | `ford` | guado |

Cartelli e panorami restano nei dati ma non sono disegnati.
Quando un punto di interesse e una cima si sovrappongono, vince il punto di interesse (es. un bivacco
su una forcella). Eccezione: le cime famose (con Wikipedia/Wikidata) si vedono sempre, anche sotto
un rifugio in vetta, con il nome sopra il triangolo.
(es. un bivacco su una forcella).
Dallo zoom 15 (nei dati dal 14, lo stile li mostra più tardi per non affollare la mappa): guadi,
capitelli, grotte non notevoli.

## Cime

Cima: triangolo pieno. Colle, passo: due parentesi contrapposte.

## Impianti a fune

Linea con segni ripetuti appesi sotto, dallo zoom 13: trattini (teleferica), cabine (funivia,
cabinovia), sedili (seggiovia), piattelli (skilift). Stanno sopra o sotto la linea a seconda
del verso in cui l'impianto è disegnato in OSM.

## Vie ferrate

Croci staccate, sempre rosse, più fitte da lontano.

## Pareti e creste

Pareti: linea grigio-marrone scura `#5c5348` dallo zoom 13, con trattini verso valle dallo zoom 14
(a destra del verso OSM). Creste affilate: linea sottile dello stesso colore dallo zoom 13.
Dorsali: nessuna linea, solo il nome.