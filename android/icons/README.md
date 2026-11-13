# Icone dell'interfaccia

Set: [Lucide](https://lucide.dev), licenza ISC (copia in `app/src/main/assets/licenses/`).

L'icona dell'app e lo script che ne genera il sentiero sono in `app-icon/`.

Per aggiungere un'icona:

1. aggiungi il suo nome Lucide a `icons.txt`;
2. lancia `./fetch-icons.sh`;
3. in Android Studio: Resource Manager → + → Import Drawables → scegli il nuovo file in `svg/`;
4. dalle un nome d'uso in `ui/icons/StonemarkIcons.kt`.