# server

Il Worker di Cloudflare che serve le mappe all'app. Legge i file dal bucket R2 privato
`stonemark-maps` e li restituisce con le richieste per intervalli di byte (PMTiles, indice nazionale)
e le richieste condizionali (304). Non decide niente sulla cache: le intestazioni `Cache-Control`
sono scritte sui file da `just upload`.

Il piano gratuito dei Worker si ferma a 100.000 richieste al giorno: è il tetto che tiene R2 dentro
il suo piano gratuito. Dettagli e costi in [docs/app/release.md](../docs/app/release.md).

    just deploy-server     pubblica il Worker (serve npx, e `npx wrangler login` la prima volta)
    just upload italia     carica le mappe nel bucket

File:
- `wrangler.jsonc`: nome del Worker e collegamento al bucket;
- `src/index.js`: il Worker.