# Icona dell'app

Icona adattiva in tre strati, in `app/src/main/res/drawable/`:

- `ic_launcher_background.xml`: bosco con curve di livello, sentiero e rifugi;
- `ic_launcher_foreground.xml`: l'ometto;
- `ic_launcher_monochrome.xml`: la forma dell'ometto per le icone a tema.

Sono scritti a mano, tranne il pathData del sentiero nello sfondo: i Vector Drawable
non supportano il tratteggio, quindi i trattini sono calcolati da `trail_dashes.py`.
Per cambiare il sentiero o il tratteggio, modifica le costanti in cima allo script,
lancia `python3 trail_dashes.py` e copia l'output nel pathData.

Progetto grafico: tavole "Icona dell'app" sulla tela di design (link in `docs/design/README.md`).