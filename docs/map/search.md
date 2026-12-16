# Indice di ricerca

Contratto tra la pipeline, che prepara gli indici (`tiles/src/stonemark_tiles/search/`), e il core,
che ci cerca (`core/search/`). Ogni modifica al formato va riportata qui e nelle due parti.

## Dalla mappa all'indice

1. **Il profilo** annota ogni elemento con un nome che la mappa mostra, con la stessa classe che ha nei
   tasselli, in `build/<area>/search-names.tsv` (opzione `--search-names`). Layer: `peak`, `poi`,
   `place`, `natural_label`, `park`, `waterway`, `relief`. Colonne:

   | Colonna | Contenuto |
   |---|---|
   | `osm_type`, `osm_id` | tipo (`n`, `w`, `r`) e identificativo OSM |
   | `layer`, `class` | come nei tasselli |
   | `name` | il nome (`name`) |
   | `other_names` | `name:it`, `name:de`, `name:fr`, `name:en`, `alt_name`, `official_name`, separati da `|` |
   | `lon`, `lat` | un punto dell'elemento (per le aree, un punto al loro interno) |
   | `ele`, `population` | quota e abitanti, se ci sono |
   | `importance` | importanza nel suo layer: confrontabile solo con elementi dello stesso layer |

2. **La pipeline** (`search/build.py`):
   - tiene solo le classi utili alla ricerca, con un **peso** per classe (`search/classes.py`);
   - toglie i doppioni: lo stesso elemento OSM in più layer (resta il più pesante), e gli elementi con
     lo stesso nome e la stessa classe vicini (300 m; 1,5 km per le linee del terreno; 3 km per i corsi
     d'acqua, fatti di molti tratti);
   - assegna ogni elemento alle zone che lo contengono, **allargate di 1 km**: cime e colli stanno
     spesso sul confine, che segue le creste; un elemento vicino al confine tra due zone entra in
     entrambe;
   - scrive un database per zona, `build/<area>/search/<zona>.sqlite`.

## Cosa entra, e quanto pesa

Il peso, da 0 a 100, dice quanto conta una classe rispetto alle altre. Regola: **l'indice contiene solo
nomi che la mappa mostra** (cercare un elemento non disegnato porterebbe su una mappa vuota).

| Peso | Classi |
|---|---|
| 100–80 | città, paesi, villaggi; gruppi montuosi, parchi nazionali |
| 79–60 | rifugi, cime, bivacchi, colli, parchi regionali, mari, ghiacciai, laghi, valli, frazioni, stazioni |
| 59–40 | malghe, stazioni degli impianti, località, corsi d'acqua, creste, ripari, cascate, sorgenti, campeggi |
| sotto 40 | grotte, cappelle, rovine, fontane, parcheggi, edicole votive, guadi, canali, pareti |

Esclusi: fermate degli autobus, fossi e scoli, belvedere e cartelli (nei dati, ma non disegnati).
Il valore esatto di ogni classe è in `tiles/src/stonemark_tiles/search/classes.py`.

## Il database, versione 1

```sql
CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL);  -- schema = 1, zone = <id>
CREATE TABLE feature (
    id INTEGER PRIMARY KEY,
    osm TEXT NOT NULL,          -- "n281399025"
    layer TEXT NOT NULL,
    class TEXT NOT NULL,
    name TEXT NOT NULL,
    other_names TEXT NOT NULL,  -- separati da "|"
    lon REAL NOT NULL,
    lat REAL NOT NULL,
    ele INTEGER,
    population INTEGER,
    weight INTEGER NOT NULL,     -- peso della classe, 0–100
    importance INTEGER NOT NULL  -- importanza nel layer
);
CREATE VIRTUAL TABLE feature_search USING fts5(
    name, other_names,
    content = 'feature', content_rowid = 'id',
    tokenize = 'unicode61 remove_diacritics 2',
    prefix = '2 3 4'
);
```

- **Contenuto esterno**: l'indice FTS5 non ricopia i nomi, rimanda alle righe di `feature`.
- **`unicode61 remove_diacritics 2`**: le parole si separano su trattini, apostrofi e barre
  ("Gressoney-Saint-Jean" → gressoney, saint, jean), e gli accenti non contano.
- **`prefix`**: indici in più per le ricerche per inizio di parola, quelle mentre si scrive.
- Il file è compattato (`optimize`, `VACUUM`): non viene più modificato. Valle d'Aosta: circa 8.700
  elementi, 1,1 MB.

## La ricerca nel core

1. **La domanda** viene ripulita come i nomi: minuscole, senza accenti, divisa in parole. Diventa una
   ricerca FTS5 in cui servono tutte le parole, l'ultima anche come inizio di parola
   ("monte bia" → `"monte" "bia"*`).
2. **Ogni indice** restituisce fino a mille candidati, i più pesanti per classe.
3. **Il punteggio** di ogni candidato, da 0 a 1, è la somma pesata di quattro parti:

   | Parte | Peso | Come si calcola |
   |---|---|---|
   | nome | 0,45 | il migliore tra i nomi dell'elemento (parti di un nome bilingue, nomi alternativi): 0,9 se il nome è esattamente le parole cercate, 0,7–0,8 se inizia con esse, 0,45–0,55 se le contiene; più fino a 0,1 per quanto è completa l'ultima parola ("griv": Grivola prima di Grivoletta) |
   | classe | 0,25 | il peso della classe, diviso 100 |
   | importanza | 0,15 | l'importanza dell'elemento rispetto agli altri del suo layer in quell'indice, da 0 a 1 |
   | distanza | 0,15 | dal centro della mappa: 1 a 0 km, 0,5 a 50 km, 0,25 a 150 km; 0 se non c'è un punto di riferimento |

4. **Lo stesso elemento in più indici** (sul confine tra due zone) compare una volta.
5. **I risultati con lo stesso nome e la stessa classe** si raggruppano: resta il migliore, con il
   numero degli altri.

I pesi sono in `core/search/src/ranking/score.rs` e `name_match.rs`; il programma di prova
`cargo run -p stonemark-search --features cli --bin search -- "<testo>" <indici…>` mostra ogni parte del
punteggio, per regolarli.

## Indice nazionale
Un file solo per tutta Italia, `search-national.idx` (circa 20 MB), che l'app non scarica mai intero:
legge una directory piccola e poi solo i pezzi che servono alla ricerca, con richieste per intervalli
di byte. Nel catalogo è la voce `search_national`.

Struttura del file:
- intestazione: `SMSI` (4 byte), versione del formato (u32), lunghezza della directory (u64);
- directory: JSON compresso con gzip, con le etichette delle classi (`classes`), le fasce di
  importanza (`importance`) e l'elenco dei pezzi (`shards`), ciascuno con il prefisso, la posizione e la
  lunghezza nel file;
- pezzi: JSON compresso con gzip, uno per prefisso. Ogni riga è
  `[osm, layer, class, name, [other_names], lon, lat, ele, population, weight, importance]`.

I pezzi si dividono per prefisso delle parole di tutti i nomi (principale e alternativi), normalizzate
in minuscolo e senza accenti: almeno 3 lettere, e un prefisso si allunga finché il suo pezzo supera i
200 KB. Il gzip è scritto con `mtime=0`, così lo stesso dato dà sempre lo stesso file.

Nel core (`search/src/index/national.rs`) ogni richiesta legge al massimo 600 KB; i pezzi letti restano
in memoria e su disco. Con meno di 3 lettere la ricerca nazionale non parte (`NeedsMoreLetters`).
