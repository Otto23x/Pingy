# Pingy Sport per Wear OS e telefono

App per smartwatch Wear OS (ping pong, tennis, padel, squash) e app compagna per telefono Android.
Sull'orologio si segna solo chi vince il punto, e facoltativamente come è finito.
Colpi, servizio, doppi falli, lunghezza degli scambi, battito e movimento arrivano da regole e sensori.

## Struttura

| Modulo | Contenuto |
| --- | --- |
| `core` | Kotlin puro, senza Android: regole dei quattro sport, deduzioni, rilevamento e classificazione dei colpi, statistiche, obiettivi, premi, suggerimenti. Ha i test. |
| `wear` | App Wear OS (Compose for Wear OS): impostazione partita, due tocchi, annulla, sensori, vibrazioni, riscaldamento, esercizi, calibrazione. |
| `mobile` | App telefono (Compose Material 3): partite, progressi, obiettivi e premi, suggerimenti, profilo. |

Le due app hanno lo stesso `applicationId` (`it.pingy.sport`): è obbligatorio perché si parlino con il Wearable Data Layer.
Devono anche essere firmate con la stessa chiave: compilandole dallo stesso computer la chiave di debug è la stessa.

## Compilare

Serve Android Studio (o JDK 17+ e Android SDK con la piattaforma 35).

```bash
cd android
./gradlew :core:test                 # test della logica, anche senza Android SDK: PINGY_CORE_ONLY=1
./gradlew :wear:assembleDebug        # wear/build/outputs/apk/debug/wear-debug.apk
./gradlew :mobile:assembleDebug      # mobile/build/outputs/apk/debug/mobile-debug.apk
```

## Installare sull'orologio

Vale per Galaxy Watch e OnePlus Watch 3. I nomi esatti dei menu possono cambiare con la versione del sistema.

1. Sull'orologio: Impostazioni → Info sull'orologio → informazioni sul software, tocca 7 volte il numero di versione o di build. Compaiono le Opzioni sviluppatore.
2. In Opzioni sviluppatore attiva Debug ADB e Debug wireless. L'orologio e il computer devono essere sulla stessa rete Wi-Fi.
3. In Android Studio: Device Manager → Pair devices using Wi-Fi, oppure dal terminale `adb pair` e `adb connect` con indirizzo e codice mostrati dall'orologio.
4. Avvia il modulo `wear` con l'orologio selezionato, oppure `adb -s <orologio> install wear-debug.apk`.
5. Installa `mobile` sul telefono associato all'orologio, collegato via USB con il debug attivo.

Al primo avvio l'orologio chiede i permessi per battito, attività fisica e notifiche.

## Come si usa

- **Partita**: sport → formato (preimpostati, compresi set corti, tie-break unico a 7 o 10, punto d'oro, super tie-break) → chi batte.
- **Punto**: tocca la metà sinistra (tu) o destra (avversario). Se attivo, compare il "come": tuo vincente / errore forzato / errore gratuito, con le scritte già dal punto di vista giusto. Scompare da solo dopo qualche secondo.
- **Annulla**: pressione lunga su una delle due metà. **Punteggio a vibrazione**: doppio tocco.
- **Riscaldamento**: anello che si riempie con battito, regolarità dei colpi e tempo; poi "Gioca".
- **Allenamento**: per esempio 50 rovesci, con conteggio, regolarità e velocità stimata.
- **Calibrazione** (Impostazioni): 5 dritti e 5 rovesci a vuoto. Insegna all'orologio il verso dei tuoi colpi.
- **Contribuisci al miglioramento**: ogni tanto, a fine punto, una sola domanda su un solo colpo incerto. Ogni risposta migliora il modello personale.

## Cosa è stimato e cosa no

- L'orologio legge il movimento del polso, non la palla. Vincente o errore lo dici tu con il secondo tocco.
- Servizio e risposta si deducono dalle regole: chi batte è noto, quindi il suo primo colpo è il servizio.
- Doppio fallo: più servizi, nessun altro tuo colpo e punto all'avversario. Se segni "suo vincente" diventa risposta vincente avversaria.
- La velocità è quella della racchetta, stimata come intervallo. Se il giroscopio arriva a fondo scala si mostra "oltre N km/h".
- Smorzata, volée, controbalzo, pallonetto, bandeja: riconosciuti con una certezza mostrata, da migliorare con le risposte.
- Focus e attacco/difesa sono indicatori, non misure.
- Le soglie del rilevamento sono di partenza: vanno tarate con le registrazioni dei due orologi di prova.
