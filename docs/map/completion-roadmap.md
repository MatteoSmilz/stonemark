# Roadmap: mappa completa

Cosa manca alla mappa per chi cammina, da fare prima dell'ottimizzazione del peso
(`performance-roadmap.md`): l'ottimizzazione va misurata sulla mappa definitiva.
Ordine: dalla più utile per chi cammina, a parità di utilità prima le più piccole.

## Prima dell'ottimizzazione
- [x] 1. **Sentieri vietati o abbandonati, visibilità del tracciato.** I sentieri con `access=no` o
  `private`, e quelli `disused` o `abandoned`, oggi compaiono come gli altri: escluderli, o disegnarli
  in modo che sia chiaro che non si passa. Tracce con `trail_visibility` bad, horrible o no più tenui.
- [x] 2. **Quote sulle curve di livello.** Etichette della quota lungo le direttrici (ogni 100 m),
  ripetute ogni tanto. L'attributo `ele` è già nei dati.
- [x] 3. **Pareti rocciose e creste.** `natural=cliff` come linee con trattini verso il basso;
  `natural=arete` e `natural=ridge` come linee, con il nome se c'è.
- [x] 4. **Nomi del terreno.** Valli, creste, gruppi montuosi, conche e ghiacciai (`natural=valley`,
  `natural=ridge`, nomi dei `natural=glacier`); laghi e mari, con un punto unico per lago
  (un poligono tagliato in più tasselli darebbe un nome per tassello).
- [x] 5. **Fermate di autobus e treni** (`highway=bus_stop`, `public_transport=platform`,
  `railway=station|halt`): giri che partono o finiscono a una fermata, traversate.
- [x] 6. **Confini e parchi.** Confini di stato e di regione; parchi nazionali e regionali con il nome.
  Province e comuni esclusi per ora.
- [x] 7. **Riferimenti lungo il cammino.** Croci di vetta (`summit:cross=yes`), cappelle e capitelli
  (`amenity=place_of_worship`, `historic=wayside_shrine|wayside_cross`), ruderi e resti della Grande
  Guerra (`historic=ruins|fort|trench`, `military=bunker`), grotte (`natural=cave_entrance`),
  cascate (`waterway=waterfall`).
- [x] 8. **Guadi e passerelle** (`ford=yes`, ponti pedonali): attraversamenti dei torrenti.
- [x] 9. **Parcheggi.** In zone turistiche sono troppi (es. otto attorno al lago di Misurina): allo zoom 13
  solo quelli con un nome, gli altri dallo zoom 14 o 15.
- [x] 10. **Punti duplicati.** Due punti OSM con lo stesso nome a pochi metri (es. Monte Borla nelle
  Apuane): tenere solo il più importante se sono a meno di ~200 m.

Alla fine: nuova misura di partenza con `just benchmark`, poi l'ottimizzazione.

## Dopo
- **Ordine delle località senza popolazione in OSM.** In Valle d'Aosta molti villaggi (es. Cogne) non
  hanno `population` e finiscono dopo villaggi piccoli. Possibili soluzioni: popolazione da Wikidata,
  priorità ai capoluoghi di comune.
- **Aree pic-nic e servizi igienici** (`tourism=picnic_site`, `amenity=toilets`).
- **Cancelli e recinzioni** sui sentieri dei pascoli (`barrier=gate|stile|fence`).
- **Piste da sci** (`piste:type`), per ciaspole e scialpinismo.
- **Nomi degli stati ai due lati del confine**, agli zoom alti (es. "ITALIA" e "ÖSTERREICH").
  I nomi vengono dalle relazioni OSM del tratto; il lato no, e negli estratti regionali le forme
  degli stati sono incomplete. Idea: decidere il lato con le forme di Natural Earth (piccole, poco
  precise ma sufficienti), controllando punti a qualche km dalla linea su entrambi i lati, a maggioranza.

## Nell'app, non nella mappa (fase 4)
- Griglia delle coordinate UTM, per comunicare la posizione al soccorso.
- Barra della scala e bussola.
- Stile scuro (già nella roadmap principale).