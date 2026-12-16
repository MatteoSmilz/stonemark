# Schema dei dati della mappa

Contratto tra chi produce i dati e lo stile dell'app che li disegna
(`android/app/src/main/assets/styles/stonemark/`). Ogni modifica a un layer va riportata qui.

Tre file per area, prodotti da `tiles/`:

| File | Prodotto da | Contenuto |
|---|---|---|
| `osm.pmtiles` | profilo Planetiler (`tiles/profile/`) | dati OpenStreetMap: tutti i layer qui sotto |
| `hillshade.pmtiles` | pipeline Python (`terrain/hillshade.py`) | ombreggiatura: sole ombre, WebP con trasparenza, zoom 8–14 |
| `contours.pmtiles` | pipeline Python (`terrain/contours.py`) per le curve, profilo Planetiler (`--profile=contours`) per i tasselli | curve di livello |

Il profilo scrive anche, accanto ai tasselli, l'elenco degli elementi con un nome per l'indice di
ricerca (`search-names.tsv`): vedi [`search.md`](search.md).

## landcover

Copertura del suolo. Agli zoom inferiori al 14 le aree vicine della stessa classe sono unite.
Poligoni; a ogni zoom solo le aree grandi almeno 2 pixel. Unico attributo: `class`.

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `glacier` | `natural=glacier` | 6 |
| `wood` | `natural=wood`, `landuse=forest` | 7 |
| `rock` | `natural=bare_rock` | 8 |
| `scree` | `natural=scree`, `natural=shingle` | 9 |
| `scrub` | `natural=scrub` | 9 |
| `heath` | `natural=heath` | 9 |
| `grassland` | `natural=grassland`, `landuse=meadow` | 9 |
| `grassland` | `landuse=grass` | 11 |
| `wetland` | `natural=wetland` | 10 |
| `farmland` | `landuse=farmland` | 10 |
| `farmland` | `landuse=orchard`, `landuse=vineyard` | 11 |
| `residential` | `landuse=residential` | 11 |
| `quarry` | `landuse=quarry` | 11 |

## water

Laghi, bacini e fiumi larghi da OSM, e il mare dai poligoni dell'acqua di osmdata.openstreetmap.de
(ricavati dalle linee di costa OSM). Solo forme: i nomi di laghi e mari sono in `natural_label`.

| Attributo | Valori | Significato |
|---|---|---|
| `class` | `lake`, `river`, `sea` | `sea` dai poligoni del mare, dallo zoom 0; `river` per `water=river` o `waterway=riverbank`; altrimenti `lake` |

## waterway

Corsi d'acqua come linee. I tratti contigui con gli stessi attributi sono uniti.

| `class` | Zoom minimo |
|---|---|
| `river` | 8 |
| `canal` | 11 |
| `stream` | 12 |
| `ditch`, `drain` | 14 |

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di corso d'acqua |
| `name` | testo, può mancare | nome |
| `intermittent` | `true`, `false` | `true` se `intermittent=yes` |

## relief

Linee del terreno. I tratti non sono uniti, per non invertirne il verso.

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `cliff` | `natural=cliff` (verso OSM: lato basso a destra) | 13 |
| `arete` | `natural=arete` | 12 |
| `ridge` | `natural=ridge` | 12 |
| `valley` | `natural=valley` mappata come linea (non disegnata, solo il nome) | 12 |

Attributi: `class`, `name` (può mancare).

## natural_label

Un punto per ogni nome del terreno e dell'acqua, solo con un nome. Per le aree il punto è unico
e cade dentro l'area (`pointOnSurface`).

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `sea` | `place=sea|ocean` | 5 |
| `mountain_range` | `natural=mountain_range` | 9 |
| `lake` | `natural=water` (escluso `water=river`), `landuse=reservoir` | dall'8, secondo la dimensione |
| `glacier` | `natural=glacier` | dall'11, secondo la dimensione |
| `bay` | `natural=bay` | 10 |
| `valley` | `natural=valley` mappata come punto o area | 12 |

Laghi e ghiacciai: il nome compare dallo zoom in cui l'area occupa sullo schermo almeno 3000 pixel
quadrati (circa 55 × 55). Ordine nelle collisioni: mari, gruppi montuosi, laghi, ghiacciai, golfi, valli.

Attributi: `class`, `name`.

## building

Edifici, solo come forme, senza attributi. Da OSM: `building=*`, escluso `building=no`.
- Zoom 12 e 13: edifici più vicini di 1 pixel fusi in isolati; quelli piccoli e isolati spariscono.
- Dallo zoom 14: ogni edificio con la sua forma (da circa 3 m), riuniti in un poligono multiplo per tassello.
- Semplificati a 1/4 di pixel a tutti gli zoom.
- Allo zoom 14, dentro i paesi (aree costruite e cerchi dei centri abitati), sono tolti gli edifici più
  piccoli di 1 pixel (circa 7 m di lato); fuori dai paesi restano tutti, per le baite.

## road

Strade per importanza, come linee. I sentieri sono nel layer `trail`.
I tratti contigui con gli stessi attributi sono uniti.

| `class` | Da OSM (`highway=`) | Zoom minimo |
|---|---|---|
| `motorway` | `motorway`, `motorway_link` | 6 |
| `trunk` | `trunk`, `trunk_link` | 7 |
| `primary` | `primary`, `primary_link` | 8 |
| `secondary` | `secondary`, `secondary_link` | 9 |
| `tertiary` | `tertiary`, `tertiary_link` | 10 |
| `minor` | `unclassified` | 11 |
| `minor` | `residential`, `living_street` | 13 |
| `service` | `service` | 13 |

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | importanza |
| `name` | testo, può mancare | nome |
| `ref` | testo, può mancare | numero della strada, es. `SS26` |
| `structure` | `bridge`, `tunnel`, oppure assente | ponte o galleria |

## railway

Ferrovie, come linee. I tratti contigui con gli stessi attributi sono uniti.

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `rail` | `railway=rail` | 8 |
| `narrow_gauge` | `railway=narrow_gauge` | 10 |
| `funicular` | `railway=funicular` | 12 |

I binari di servizio (`service=siding|yard|spur|crossover`) compaiono dallo zoom 13. Esclusi tram,
metropolitane e ferrovie dismesse.

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di ferrovia |
| `service` | `true`, oppure assente | binario di servizio |
| `structure` | `bridge`, `tunnel`, oppure assente | ponte o galleria |
| `name` | testo, può mancare | nome della linea |

## aerialway

Impianti a fune, come linee. I tratti contigui con gli stessi attributi sono uniti.

| `class` | Da OSM (`aerialway=`) | Zoom minimo |
|---|---|---|
| `cable_car` | `cable_car` | 11 |
| `gondola` | `gondola`, `mixed_lift` | 11 |
| `chair_lift` | `chair_lift` | 12 |
| `drag_lift` | `drag_lift`, `t-bar`, `j-bar`, `platter`, `rope_tow` | 13 |
| `goods` | `goods` (teleferica per merci) | 13 |

Attributi: `class`, `name`.

## trail

Sentieri, vie ferrate, e tratti stradali dei percorsi escursionistici, come linee, dallo zoom 11.
Zoom minimo: 11 per sentieri numerati, vie ferrate e tratti stradali dei percorsi; 12 per sentieri
senza numero e sterrate. Sotto lo zoom 14 i tratti sono semplificati a 1/4 di pixel.
I percorsi sono le relazioni OSM `type=route` con `route=hiking|foot`.
Esclusi i sentieri abbandonati (`disused=yes`, `abandoned=yes`).

| `class` | Da OSM |
|---|---|
| `path` | `highway=path`, `highway=bridleway`, `highway=footway` (escluso `footway=sidewalk|crossing|access_aisle|traffic_island`) |
| `via_ferrata` | `highway=via_ferrata` |
| `track` | `highway=track`, dallo zoom 12 (le altre classi dall'11) |
| `road` | qualsiasi altro `highway` che fa parte di un percorso escursionistico |

| Attributo | Valori | Significato |
|---|---|---|
| `name` | testo, può mancare | nome del tratto |
| `ref` | testo, può mancare | numero scritto sul singolo tratto |
| `grade` | `easy`, `medium`, `hard`, solo per `path` | categoria per chi cammina (vedi sotto) |
| `grade_estimated` | `true`, `false`, solo per `path` | `true` se nessuno tra difficoltà, visibilità e terreno è presente |
| `restricted` | `true`, oppure assente | vietato a piedi (vedi sotto) |
| `difficulty` | `T`, `E`, `EE`, `EEA`, può mancare | difficoltà nella scala CAI |
| `difficulty_source` | `cai`, `sac`, `via_ferrata`, può mancare | da `cai_scale`; stimata da `sac_scale`; EEA per definizione |
| `sac_scale` | valori OSM, può mancare | difficoltà SAC originale |
| `trail_visibility` | valori OSM, può mancare | visibilità del tracciato |
| `surface` | valori OSM, può mancare | terreno |
| `via_ferrata_scale` | testo, può mancare | grado della via ferrata |
| `routes` | testo, può mancare | numeri dei percorsi del tratto, in ordine naturale, separati da `;` |
| `route_ref` | testo, può mancare | numero da mostrare: il primo in ordine naturale |
| `network` | `iwn`, `nwn`, `rwn`, `lwn`, può mancare | rete più importante tra quelle dei percorsi |
| `route_name` | testo, può mancare | nome del percorso, solo se il tratto ne ha uno solo |
| `tracktype` | `grade1`–`grade5`, solo per `track` | percorribilità della sterrata |
| `bridge` | `true`, oppure assente | ponte o passerella (`bridge=yes|boardwalk`) |
| `numbered` | `true`, oppure assente | il tratto ha un numero: fa parte di un percorso numerato o ha `ref` |

Attributi a seconda dello zoom: `class`, `grade`, `numbered`, `restricted`, `bridge` a tutti gli zoom;
`route_ref` dallo zoom 13; tutti gli altri solo allo zoom 14 (pannello di dettaglio).

### Categoria (`grade`)

La peggiore tra le categorie date da difficoltà, visibilità e terreno, tra quelle presenti:

| | `easy` | `medium` | `hard` |
|---|---|---|---|
| difficoltà (CAI) | T | E | EE, EEA |
| `trail_visibility` | excellent, good | intermediate | bad, horrible, no |
| `surface` | asphalt, concrete, paved, paving_stones, sett, compacted, fine_gravel | gravel, ground, dirt, earth, grass, unpaved, mud, sand, wood, woodchips | rock, rocks, stone, scree |

Se nessuno dei tre è presente (`grade_estimated=true`): `hard` se almeno metà della lunghezza passa su
roccia, ghiaione o ghiacciaio OSM (aree preparate dalla pipeline, `osm/hard_terrain.py`); altrimenti
`easy` per `highway=footway|bridleway`, `medium` per `highway=path`.

La difficoltà CAI è stimata da `sac_scale` se manca `cai_scale`: `hiking` → T; `mountain_hiking` → E;
`demanding_mountain_hiking`, `alpine_hiking` → EE; `demanding_alpine_hiking`, `difficult_alpine_hiking` → EEA.

### Vietati (`restricted`)

Vietato a piedi se `foot=no|private`, oppure se `access=no|private` e `foot` non è `yes`, `designated`
o `permissive`.

## peak

Cime e colli, solo punti.

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `peak` | `natural=peak|volcano`, con nome | 9 |
| `peak` | come sopra, senza nome | 14 |
| `saddle` | `natural=saddle`, `mountain_pass=yes`, con nome | 12 |

Fino allo zoom 12, in ogni cella di 64 × 64 pixel restano al massimo 2 elementi.
Ordine per importanza (i più importanti prima): cime prima dei colli; poi collegamento a
Wikipedia/Wikidata; poi prominenza (`prominence`); poi quota.

Attributi: `class`, `name` (può mancare per le cime), `ele` (metri, può mancare),
`famous` (`true` se ha un collegamento a Wikipedia o Wikidata), `summit_cross` (`true` con
`summit:cross=yes`, altrimenti assente).

## poi

Punti di interesse. Le aree (es. rifugi disegnati come edifici) diventano un punto al loro interno.
Ordine: nell'ordine della tabella (rifugi prima, cartelli per ultimi).

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `alpine_hut` | `tourism=alpine_hut`; ristoranti con "rifugio" nel nome (non i locali dei rifugi, vedi sotto) | 11 |
| `wilderness_hut` | `tourism=wilderness_hut`; ricoveri con "bivacco" nel nome | 12 |
| `farm_hut` | malghe, baite, casere; ristoranti, bar e caffè fuori dai paesi | 12 |
| `shelter` | `amenity=shelter`, esclusi i ripari non escursionistici | 13 |
| `spring` | `natural=spring` | 13 |
| `drinking_water` | `amenity=drinking_water` | 14 |
| `train_station` | `railway=station|halt` (escluso `station=subway`) | 11 |
| `viewpoint` | `tourism=viewpoint` (nei dati, ma lo stile non lo disegna) | 13 |
| `lift_station` | `aerialway=station` | 13 |
| `camp_site` | `tourism=camp_site` | 13 |
| `parking` | `amenity=parking`, esclusi `access=private|customers|no` (vedi sotto) | 13 o 14 |
| `bus_stop` | `highway=bus_stop` (non `public_transport=stop_position`, per non contare due volte la stessa fermata) | 14 |
| `guidepost` | `tourism=information` + `information=guidepost` (nei dati, ma lo stile non lo disegna) | 14 |
| `chapel` | `amenity=place_of_worship`, fuori dai paesi | 13 |
| `waterfall` | `waterway=waterfall` | 13 |
| `cave` | `natural=cave_entrance` | 14 |
| `ruins` | `historic=ruins|fort`, `military=bunker`, fuori dai paesi | 14 |
| `shrine` | `historic=wayside_shrine|wayside_cross` | 14 |
| `ford` | `ford=yes`, su un punto o su un tratto (il punto centrale del tratto) | 14 |

`shelter` esclude `shelter_type=public_transport|picnic_shelter|field_shelter|sun_shelter|gazebo|changing_rooms`.
`tourism=chalet` (case vacanze) non è incluso.

Correzioni dal nome (`HutNames.kt`):
- `amenity=restaurant|cafe|bar` il cui nome inizia con una parola da locale (bar, ristorante,
  trattoria, pizzeria, osteria, caffè, self-service, snack, restaurant, gasthaus) e poi nomina un
  rifugio ("Bar del Rifugio Vittorio Sella"): è il locale di un rifugio mappato a parte, non incluso.
- altrimenti, `amenity=restaurant|cafe|bar` (se non è anche `tourism=alpine_hut`): "rifugio"/"schutzhütte"
  → `alpine_hut`; malga, alm, baita, casera, cason, kaser, stavolo, o parola in "-hütte" → `farm_hut`;
  altrimenti `farm_hut` solo se fuori dai paesi.
- `wilderness_hut` e `shelter`: "bivacco"/"biv"/"biwak"/"bivouac" → `wilderness_hut`; parole delle malghe → `farm_hut`.

Ristoranti, bar e caffè senza nome non sono inclusi.

Parcheggi: fuori dai paesi, con nome dallo zoom 13, senza nome dal 14; nei paesi solo quelli con nome,
dal 14. "Paesi" come per i ristoranti (aree costruite e cerchi attorno ai centri abitati).

"Fuori dai paesi": fuori dalle aree costruite preparate dalla pipeline (`osm/built_areas.py`): aree
`landuse=residential` allargate di 50 m, e gruppi di edifici (ogni edificio allargato di 40 m, i vicini
fusi, almeno 15 edifici), senza buchi e semplificate a 10 m; e oltre 1,5 km da `place=city|town`, 600 m
da `place=village`, 250 m da `place=hamlet` (luoghi mappati come punto).

Fino allo zoom 13 compreso, in ogni cella di 64 × 64 pixel restano al massimo 4 punti, i più importanti
secondo l'ordine della tabella. Dallo zoom 14 ci sono tutti.

| Attributo | Valori | Significato |
|---|---|---|
| `class` | vedi sopra | tipo di punto |
| `name` | testo, può mancare | nome |
| `ele` | numero intero, può mancare | quota in metri |
| `operator` | testo, può mancare | gestore |
| `phone` | testo, può mancare | da `phone`, `contact:phone` o `contact:mobile` |
| `website` | testo, può mancare | da `website`, `contact:website` o `url` |
| `capacity` | numero intero, può mancare | posti letto |
| `opening_hours` | testo OSM, può mancare | orari, così come sono in OSM |
| `drinkable` | `true`, `false`, può mancare | da `drinking_water=yes/no`; `true` per le fontane se non indicato |
| `notable` | `true`, oppure assente | solo per `cave`: con Wikipedia/Wikidata o `tourism=attraction` |

## place

Nomi dei luoghi, solo con un nome. Le località disegnate come aree diventano un punto al loro interno.
Ordine per importanza del tipo, poi per popolazione.

| `class` | Da OSM (`place=`) | Zoom minimo |
|---|---|---|
| `city` | `city` | 6 |
| `town` | `town` | 8 |
| `village` | `village` | 10 |
| `hamlet` | `hamlet` | 12 |
| `locality` | `locality` | 13 |
| `isolated_dwelling` | `isolated_dwelling` | 14 |

Attributi: `class`, `name` (come in OSM; può essere bilingue), `population` (può mancare).
Fino allo zoom 12 compreso, in ogni cella di 64 × 64 pixel restano al massimo 4 località, le più importanti.

## park

Parchi nazionali e regionali con un nome. Per ogni parco: l'area (dallo zoom 8, solo se grande almeno
4 pixel) e un punto dentro l'area con il nome (dallo zoom 9).

| `class` | Da OSM |
|---|---|
| `national_park` | `boundary=national_park`, oppure `boundary=protected_area` con `protect_class=2` |
| `regional_park` | `boundary=protected_area` con `protect_class=5` |

Attributi: `class`; sul punto anche `name`.

## boundary

Confini di stato e di regione, come linee, ricavati dalle relazioni `boundary=administrative`. Ogni tratto
prende il livello più importante tra le relazioni a cui appartiene. Esclusi i tratti `maritime=yes`.
I tratti contigui sono uniti.

| `class` | Da OSM | Zoom minimo |
|---|---|---|
| `country` | `admin_level=2` | 0 |
| `region` | `admin_level=4` | 7 |

## Doppioni

Nei layer di punti si tiene solo il più importante tra i punti che sono quasi certamente lo stesso
oggetto mappato due volte in OSM (es. un rifugio come punto e come edificio). Senza nome, mai.

| Layer | Stesso oggetto se | Distanza |
|---|---|---|
| `peak` | stesso nome | 500 m |
| `poi` | stessa classe e stesso nome | 150 m |
| `natural_label` | stessa classe e stesso nome | 500 m |
| `place` | stesso nome | 500 m |

## contours.pmtiles

Curve di livello dal modello del terreno TINITALY, preparate dalla pipeline Python (`terrain/contours.py`):
estratte ogni 20 m da una versione del terreno mediata a 20 m, ammorbidite, tagliate sui bordi dei
ghiacciai OSM. Le curve chiuse più corte di 200 m (500 m per le direttrici), cioè piccole gobbe e conche,
sono tolte. I tasselli li scrive il profilo Planetiler (`ContoursProfile`, `--profile=contours`).

Nei tasselli:
- le curve a 0 m e sotto sono tolte (nelle lagune la curva dei 0 m è un groviglio di migliaia di linee);
- le curve sono semplificate a 1/4 di pixel a ogni zoom;
- sotto lo zoom 13 sono tolti i pezzi più corti di un pixel (soprattutto ai bordi dei ghiacciai).

| Layer | Zoom | Contenuto |
|---|---|---|
| `contour_index` | 11–12 | solo le direttrici (ogni 100 m) |
| `contour` | 13 | tutte le curve (ogni 20 m) |

| Attributo | Valori | Significato |
|---|---|---|
| `ele` | numero intero | quota in metri |
| `glacier` | `true`, `false` | `true` per i tratti su un ghiacciaio OSM (`natural=glacier`) |

## hillshade.pmtiles

Ombreggiatura multidirezionale (`gdaldem`) dal modello del terreno, trasformata in sole ombre: colore
fisso, trasparenza che cresce con l'ombra, arrotondata a 32 livelli (anche agli zoom bassi, dopo la
media di `gdaladdo`). Tasselli WebP da 256 pixel, trasparenza senza perdita. Lo zoom 14 viene dalla
risoluzione del terreno (10 m), gli zoom dal 13 all'8 dalla media dello zoom superiore.

### Id degli elementi
Planetiler assegna a ogni elemento un id ricavato da quello di OpenStreetMap: id OSM × 10, più 1 per un
nodo, 2 per una via, 3 per una relazione. Per esempio il Rifugio Arbolle, via 137043082, ha id
1370430822. L'app lo usa per ritrovare nel tassello un risultato della ricerca e aprirne il pannello;
non serve impostarlo nel profilo.
