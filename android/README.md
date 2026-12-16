# Racquet

App per smartwatch Wear OS e telefono Android, per ping pong, tennis, padel e squash.
Sull'orologio segni solo chi vince il punto, e se vuoi come è finito.
Colpi, servizio, doppi falli, scambi, battito e movimento arrivano da regole e sensori.

## Installare

Servono due file, sempre aggiornati all'ultima versione:

- Telefono: https://github.com/Otto23x/Pingy/releases/latest/download/Racquet-telefono.apk
- Orologio: https://github.com/Otto23x/Pingy/releases/latest/download/Racquet-orologio.apk

Le due app sono firmate con la stessa chiave, così si possono parlare. Quando aggiorni, scarica sempre entrambi i file insieme.

Dalla versione 0.1.3 le app sono firmate con una chiave stabile: gli aggiornamenti si installano sopra la versione precedente e le partite salvate restano. Se hai una versione più vecchia (0.1.2 o precedenti), disinstallala una sola volta, dal telefono e dall'orologio, prima di installare quella nuova.

### Sul telefono

1. Apri il link "Telefono" dal telefono e scarica il file.
2. Aprilo dalle notifiche o dai download. La prima volta Android chiede di consentire l'installazione di app dal browser: consentila.
3. Tocca Installa. Play Protect può avvisare che l'app non viene dal Play Store: scegli di installarla comunque.

### Sull'orologio

L'orologio non scarica file da un link: il file arriva dal telefono, via Wi-Fi. Il Wi-Fi serve solo per installare, a casa: in campo l'app non usa nessuna rete e passa le partite al telefono via Bluetooth. Se a casa non hai il Wi-Fi, va bene anche l'hotspot del telefono. La preparazione si fa una volta sola. I nomi dei menu cambiano un po' tra Galaxy Watch e OnePlus Watch 3.

1. **Attiva le opzioni sviluppatore.** Sull'orologio: Impostazioni → Informazioni sull'orologio → Informazioni sul software. Tocca 7 volte "Versione software" (Galaxy Watch) o "Numero build" (OnePlus Watch 3), finché compare il messaggio che le opzioni sviluppatore sono attive.
2. **Attiva il debug via Wi-Fi.** Impostazioni → Opzioni sviluppatore: attiva "Debug ADB" e "Debug wireless". Orologio e telefono devono essere sulla stessa rete Wi-Fi.
3. **Installa sul telefono un'app che invia file all'orologio**, per esempio "Wear Installer 2" o "Bugjaeger" dal Play Store.
4. **Accoppia.** Sull'orologio, in "Debug wireless", tocca "Accoppia nuovo dispositivo": compaiono un indirizzo con porta e un codice. Inseriscili nell'app del telefono.
5. **Installa.** Nell'app del telefono scegli il file Racquet-orologio.apk scaricato e avvia l'installazione.
6. Finito: puoi spegnere "Debug wireless", che consuma batteria. Per gli aggiornamenti ripeti i passi 4 e 5: la nuova versione si installa sopra quella vecchia.

Al primo avvio l'orologio chiede i permessi per battito, attività fisica e notifiche: concedili tutti.

## Usare l'orologio

**La prima volta**: Impostazioni → scegli il polso dell'orologio e la mano della racchetta, poi "Calibra i colpi" (5 dritti e 5 rovesci a vuoto).
I colpi si leggono solo se l'orologio sta sul braccio che impugna la racchetta.

**Una partita**

1. Partita → sport → formato → chi batte.
2. Quando fai punto tu, tocca la metà **sinistra** dello schermo (giallo-verde). Quando lo fa l'avversario, la metà **destra** (azzurra). La metà toccata si illumina per conferma.
3. Se è attivo, compare "come è finito": vincente, errore forzato, errore gratuito, già scritti dal punto di vista giusto. L'anello sul bordo mostra il tempo che resta: se non tocchi niente sparisce da solo. Da lì puoi anche annullare il punto.
4. Hai sbagliato a segnare? Tocca il pulsante **↶ in basso**, oppure tieni premuto su una metà: l'ultimo punto viene annullato.
5. **Pausa**: pulsante in alto. Il cronometro si ferma, i sensori si spengono e i tocchi non segnano punti finché non tocchi Riprendi. Da lì puoi anche terminare la partita.
6. **Doppio tocco**: l'orologio vibra il punteggio, senza guardarlo.
7. Al cambio campo compare un riepilogo di tre righe.
8. A fine partita compare il riepilogo: tocca Salva. Il tasto indietro dell'orologio porta al riepilogo anche a partita in corso.

**Riscaldamento**: l'anello si riempie con battito, regolarità dei colpi e tempo; quando è pieno sei pronto e tocchi "Gioca".
**Allenamento**: scegli un esercizio, per esempio 50 rovesci; l'orologio conta i colpi e misura la regolarità.

**Sincronizzazione**: è automatica, via Bluetooth, attraverso il collegamento che orologio e telefono hanno già (app OHealth sul OnePlus Watch, Galaxy Wearable sul Galaxy Watch). Il Wi-Fi non serve.

- Le partite salvate partono subito verso il telefono; se il telefono non è raggiungibile restano in coda e partono appena si ricollega. Ogni volta che apri l'app sul telefono controlla anche se ce ne sono di nuove.
- Profilo e opzioni si possono cambiare sia sul telefono (scheda **Impostazioni**) sia sull'orologio: vale la modifica più recente e arriva all'altro da sola.
- In cima alla scheda Partite e in Impostazioni vedi se l'orologio è collegato e quando è stato aggiornato l'ultima volta; toccando la riga sincronizzi subito.

## Cosa è stimato e cosa no

- L'orologio legge il movimento del polso, non la palla. Vincente o errore lo dici tu con il secondo tocco.
- Servizio e risposta si deducono dalle regole: chi batte è noto, quindi il suo primo colpo è il servizio.
- Doppio fallo: più servizi, nessun altro tuo colpo e punto all'avversario. Se segni "suo vincente" diventa risposta vincente avversaria.
- La velocità è quella della racchetta, stimata come intervallo. Se il giroscopio arriva a fondo scala si mostra "oltre N km/h".
- Smorzata, volée, controbalzo, pallonetto, bandeja: riconosciuti con una certezza mostrata, che migliora con le risposte a "contribuisci".
- Focus e attacco/difesa sono indicatori, non misure.
- Le soglie del rilevamento sono di partenza: vanno tarate con le registrazioni dei due orologi di prova.

## Per chi sviluppa

| Modulo | Contenuto |
| --- | --- |
| `core` | Kotlin puro, senza Android: regole dei quattro sport, deduzioni, colpi, statistiche, obiettivi, premi, suggerimenti. Ha i test. |
| `wear` | App Wear OS (Compose for Wear OS). |
| `mobile` | App telefono (Compose Material 3). |

```bash
cd android
./gradlew :core:test                 # con PINGY_CORE_ONLY=1 gira anche senza Android SDK
./gradlew :wear:assembleRelease :mobile:assembleRelease
```

Le due app hanno lo stesso `applicationId` (`it.pingy.sport`) e devono avere la stessa firma: lo richiede il Wearable Data Layer.
Nessuna chiave sta nel repository. Senza configurazione si usa la chiave di debug, nuova a ogni compilazione su GitHub.
Per una firma stabile (aggiornamenti senza disinstallare) crea una chiave e aggiungi in GitHub → Settings → Secrets and variables → Actions i segreti `RACQUET_KEYSTORE_BASE64` (il file .jks in base64), `RACQUET_STORE_PASSWORD`, `RACQUET_KEY_ALIAS`, `RACQUET_KEY_PASSWORD`. In locale bastano le variabili d'ambiente `RACQUET_KEYSTORE` (percorso del file) e le tre password.
Ogni push su `android/` avvia la compilazione su GitHub (`.github/workflows/android.yml`) e pubblica una nuova versione.
