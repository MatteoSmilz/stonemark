# Simboli della mappa

Confronti sulla tela di design: tavole "Mappa – simboli dei punti e delle cime" e "Mappa – simboli, seconda versione".

## Punti di interesse

| Simbolo | Classe | Note |
|---|---|---|
| casetta piena con porta | `alpine_hut` | rifugio; nessuna distinzione per stagione di apertura |
| semibotte piena con porta | `wilderness_hut` | bivacco |
| casetta vuota | `restaurant` | malga, baita, ristorante |
| tettoia (contorno) | `shelter` | ricovero |
| cerchio con punto | `spring` | sorgente |
| goccia | `drinking_water` | fontana |
| quadrato scuro con cerchio | `lift_station` | stazione di un impianto |
| tenda | `camp_site` | campeggio |
| P su quadrato blu | `parking` | parcheggio |

Cartelli (`guidepost`) e panorami (`viewpoint`) restano nei dati ma non sono disegnati.

Cime: triangolo pieno. Colli e passi: due parentesi contrapposte.

## Impianti a fune

Linea con segni ripetuti, appesi sotto: trattini trasversali (teleferica), cabine (funivia, cabinovia),
sedili (seggiovia), piattelli (skilift). I segni compaiono dallo zoom 13.
Stanno sopra o sotto la linea a seconda del verso in cui l'impianto è disegnato in OSM.

I simboli sono Vector Drawable in `android/app/src/main/res/drawable/` (`map_poi_*`, `map_peak`, `map_saddle`, `map_lift_*`).