# Versione di rilascio

## Due app sul telefono
- **Stonemark dev** (`io.github.matteosmilz.stonemark.dev`): debug e profile, firmate con la chiave di
  debug del PC. `just run`, `just run-profile`, `just logs`.
- **Stonemark** (`io.github.matteosmilz.stonemark`): la versione di rilascio, firmata con la chiave vera e
  ridotta da R8. `just run-release`, `just logs-release`.

Hanno dati separati: le zone scaricate in una non si vedono nell'altra.

## La chiave di firma
Android aggiorna un'app solo se la versione nuova è firmata con la stessa chiave. Se la chiave si perde,
chi ha installato l'app non può più aggiornarla: va disinstallata, perdendo le zone scaricate.

- Keystore PKCS12, alias `stonemark`, RSA 4096, valido fino al 2054; una sola password.
- Il file sta in `~/.config/stonemark/release.jks`; copie su Google Drive e su una chiavetta.
- La password e l'impronta SHA-256 stanno in Bitwarden, nella voce "Stonemark – chiave di firma Android".
- Gradle li legge da `~/.gradle/gradle.properties` (permessi 600):

      stonemark.release.storeFile=/percorso/assoluto/release.jks
      stonemark.release.password=...

Senza queste voci `assembleRelease` si ferma con un messaggio. Mai nel repo, mai rigenerare la chiave.

Per ripristinarla su un PC nuovo: copiare il file, scrivere le due voci, e controllare che l'impronta
coincida con quella in Bitwarden:

    keytool -list -v -keystore ~/.config/stonemark/release.jks -alias stonemark | grep SHA256

## R8
Le regole stanno in `android/app/src/main/keepRules/stonemark.keep`: JNA e il codice generato da UniFFI
vanno tenuti interi, perché la parte nativa li cerca per nome. Se la release si chiude con
`ClassNotFoundException`, `NoSuchMethodError` o `UnsatisfiedLinkError` e la debug no, manca una regola.

## Catalogo
La release scarica da `http://localhost:8080` (con `just serve`) finché non c'è un server: si cambia con
`-Pstonemark.catalogUrl=…`. L'HTTP in chiaro verso localhost è permesso da
`android/app/src/release/res/xml/network_security_config.xml`, da togliere con il server in HTTPS.