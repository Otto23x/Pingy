# Pingy: assessment dicembre 2026

Data: 15 dicembre 2026. Versione valutata: ramo `main`, commit `344b9ce`.
Primo assessment: non esiste una valutazione precedente con cui confrontare i voti.
Report condiviso: https://claude.ai/artifact/FbDYHuzWn5VR3oG7YhxPUx

In questa fase non è stato corretto niente: l'app è stata misurata e sono state proposte le priorità.

## Voti

Scala: 1 assente o con problemi gravi, 2 problemi che si notano, 3 sufficiente, 4 buono, 5 professionale.

| Area | Voto | Prova principale |
| --- | --- | --- |
| 1. Prodotto | 4 | Funzioni principali complete; un trofeo "al massimo" viene assegnato a chi ha 0 partite |
| 2. Esperienza (UX) | 3 | Il tracker misura 881 px su uno schermo da 844: la barra Annulla / Fine resta tagliata |
| 3. Interfaccia (UI) | 4 | Un solo sistema di variabili; in orizzontale si vede solo il punteggio |
| 4. Accessibilità | 2 | Bianco su arancione a 2,84:1 (minimo 4,5); 7 campi senza etichetta collegata |
| 5. Prestazioni | 4 | 207 KB, 66 KB compressi; LCP 0,46 s e CLS 0 in locale |
| 6. Sicurezza e privacy | 2 | Un backup importato può eseguire codice; l'esportazione contiene la chiave Gemini |
| 7. Qualità del codice | 2 | 118 KB di JavaScript in un file, righe fino a 5.280 caratteri, 0 test nel repository |
| 8. Affidabilità | 2 | Senza rete l'app non si apre; due schede si sovrascrivono i dati |
| 9. Architettura | 3 | Nessun server; tutto dipende da localStorage e dalla Web Speech API |
| 10. Costi di esercizio | 4 | Nessun costo fisso; prezzi e limiti di Gemini non verificati |
| 11. Documentazione | 2 | README di 5 righe, nessun CLAUDE.md |
| 12. Crescita | non valutata | App trattata come personale |

Media sulle 11 aree valutate: 2,9.

## Metodo e limiti

L'app è stata aperta in Chromium senza interfaccia, servita in locale, a 390×844, 844×390, 1280×800 e 320 px di larghezza. Flussi provati: roster, partita, annulla, torneo, statistiche, eliminazione, importazione, 300 partite generate.

Non verificato:

- Sito pubblicato su GitHub Pages (non raggiungibile dall'ambiente di prova): tempi reali, cache, HTTPS.
- Telefono reale: microfono, fotocamera, moviola, vibrazione, installazione su Android e iPhone.
- Chiamate reali a Gemini e Google Drive: il comportamento è ricavato dal codice.
- Prezzi e limiti gratuiti di Gemini, limiti di GitHub Pages, stato attuale dei sei modelli Gemini elencati nel codice.
- Tipo di app: personale, per deduzione (ogni utente porta la propria chiave Gemini e il proprio CLIENT_ID).

## Prove per area

### 1. Prodotto: 4

- Creato il trofeo suggerito "errori non forzati ≤ 3", entrambi gli atleti lo ricevono con 0 partite.
- Eliminata dallo storico la partita di un tabellone, lo slot resta vinto e il vincitore resta nel turno successivo.
- I riquadri sinistra e destra sono fissi: dopo il cambio campo non corrispondono più al tavolo, né lo fanno i comandi vocali "sinistra" e "destra".
- Mancano rivincita con un tocco, doppio e riepilogo di fine partita.

### 2. Esperienza (UX): 3

- Tracker più alto dello schermo: 881 px di contenuto su 844 (telefono), 872 su 390 (orizzontale), 878 su 800 (computer).
- In orizzontale si vedono solo i due punteggi.
- Formato, punti, categoria e atleti tornano ai valori iniziali a ogni apertura.
- Dopo il salvataggio compare solo un avviso, senza riepilogo.
- Un punto senza colpo viene confermato come "punto · punto a Lorenzo".

### 3. Interfaccia (UI): 4

- Colori, caratteri, raggi e componenti da un solo insieme di variabili; tema chiaro, scuro e automatico.
- A 320 px nessun elemento esce dallo schermo; a 280 px ne escono 10 nella pagina Atleti.
- Tracker denso: otto colpi, due modificatori, riquadro voce e tre comandi nella stessa schermata.

### 4. Accessibilità: 2 (WCAG 2.2 AA)

| Controllo | Misura | Richiesto |
| --- | --- | --- |
| Bianco sul bottone arancione | 2,84:1 | 4,5:1 |
| Bianco sul bottone verde, tema scuro | 2,28:1 | 4,5:1 |
| Etichette grigie dei campi, tema chiaro | 2,94:1 | 4,5:1 |
| Colore d'accento su fondo chiaro | 2,84:1 | 4,5:1 |
| Etichette collegate al campo | 1 su 39 usa `for` | tutte |
| Riquadri punteggio da tastiera | non raggiungibili | raggiungibili |
| Focus con il tracker aperto | 23 Tab su 40 finiscono sulla pagina dietro | 0 |
| Regioni `aria-live` | 0 | almeno 1 |
| Aree da toccare | 36-40 px nei selettori | minimo 24, consigliato 44 |

A posto: lingua della pagina, zoom libero, riduzione del movimento, finestre native.

### 5. Prestazioni: 4

| Misura | Valore |
| --- | --- |
| Peso della pagina | 207 KB, 66 KB compressi, 1 richiesta |
| Caratteri | 1 foglio di stile e 2 file da Google Fonts, bloccanti |
| LCP in locale | 0,46 s |
| CLS | 0 |
| Riapertura con 300 partite | 100 ms fino allo storico visibile |
| Classifica, tabelle colpi, grafico con 13 metriche (300 partite) | 0, 8 e 6 ms |
| Salvataggio con 300 partite | 12 ms |

INP su telefono reale e tempi sul sito pubblicato: non misurati.

### 6. Sicurezza e privacy: 2

- Un backup preparato ad arte esegue JavaScript attraverso foto dell'atleta, identificativo dell'atleta e icona del trofeo (il nome è protetto). Vale anche per i dati in arrivo da Drive.
- L'esportazione .json contiene la chiave Gemini in chiaro; la copia su Drive la esclude.
- La chiave Gemini passa nell'URL di ogni chiamata.
- Nessuna Content Security Policy; 90 gestori di eventi scritti nell'HTML.
- Terze parti: Google Fonts a ogni apertura, audio inviato a Google per la trascrizione, frasi non capite inviate a Gemini. Nessuna nota unica nell'app che lo dica.

### 7. Qualità del codice: 2

- 118 KB di JavaScript in 1.102 righe, 29 moduli, circa 400 funzioni; riga più lunga 5.280 caratteri.
- 31 blocchi `catch` vuoti.
- 0 test nel repository, nessun controllo automatico. I 33 casi di prova dell'interprete vocale e la prova nel browser scritti durante il redesign non sono stati salvati.
- 0 librerie esterne a esecuzione.

### 8. Affidabilità: 2

- Ricaricando offline il browser risponde con errore di connessione: manca un service worker. La guida interna dice che l'app funziona offline.
- Una partita occupa 5,5 KB; localStorage si riempie intorno a 5 MB: circa 900 partite, meno con le foto (fino a 28 KB l'una).
- Nessuna richiesta di spazio persistente.
- Due schede aperte: l'ultimo salvataggio cancella quello dell'altra (rimasto 1 atleta su 2).
- Drive carica solo all'avvio, confronta l'intero archivio per data e non controlla la risposta al caricamento.
- Eliminare una partita vecchia toglie il suo ELO ma non ricalcola le successive.
- Funziona: la partita in corso sopravvive alla chiusura dell'app; esportazione e importazione del backup.

### 9. Architettura: 3

- Un solo file HTML su GitHub Pages, senza server né compilazione.
- Punto singolo di rottura: una sola voce di localStorage riscritta per intero a ogni salvataggio.
- Voce legata alla Web Speech API (Chrome).
- Elenco dei modelli Gemini fisso nel codice.
- Trascrizione, interpretazione, sincronizzazione e caratteri dipendono tutti da Google.

### 10. Costi di esercizio: 4

- Costo fisso zero: repository pubblico su GitHub Pages, chiave Gemini e spazio Drive dell'utente.
- Voce interpretata da Gemini: circa 250 token in ingresso e 80 in uscita, solo per le frasi non risolte in locale.
- Coach IA: fino a circa 1.500 token in ingresso e 600 in uscita per consulto.
- Prezzi e limiti gratuiti: non verificati.

### 11. Documentazione e manutenzione: 2

- README di 5 righe; nessun CLAUDE.md; questa è la prima pagina in `docs`.
- La rimozione del service worker (commit "Delete sw.js") non è motivata per iscritto.
- Formato del backup e regole di migrazione non descritti.
- 29 dei 33 commit si chiamano "Add files via upload".

## Priorità

| Problema | Gravità | Sforzo | Gruppo |
| --- | --- | --- | --- |
| Un backup importato può eseguire codice | alta | piccolo | Subito |
| La chiave Gemini esce con l'esportazione | alta | piccolo | Subito |
| L'app non si apre senza rete | alta | medio | Subito |
| Trofei "al massimo" assegnati a 0 partite | media | piccolo | Subito |
| Bottoni principali sotto il contrasto minimo | media | piccolo | Subito |
| Campi senza etichetta collegata | media | piccolo | Subito |
| Tracker più alto dello schermo, orizzontale inutilizzabile | media | medio | Da pianificare |
| Drive carica solo all'avvio e sovrascrive l'intero archivio | media | medio | Da pianificare |
| Tetto di circa 900 partite, nessuno spazio persistente | media | medio | Da pianificare |
| Nessun test né controllo automatico | media | medio | Da pianificare |
| Tracker non usabile da tastiera, punteggio non annunciato | media | medio | Da pianificare |
| Torneo incoerente dopo l'eliminazione di una sua partita | media | piccolo | Da pianificare |
| Due schede aperte si sovrascrivono | media | piccolo | Da pianificare |
| Documentazione assente | media | medio | Da pianificare |
| File unico come sorgente | media | grande | Da pianificare |
| Cambio campo, rivincita, riepilogo di fine partita | bassa | medio | Quando capita |
| Impostazioni della partita non ricordate | bassa | piccolo | Quando capita |
| Elenco dei modelli Gemini fisso nel codice | bassa | piccolo | Quando capita |
| Chiave Gemini nell'URL, nessuna Content Security Policy | bassa | medio | Quando capita |
| Caratteri caricati da Google Fonts | bassa | piccolo | Quando capita |
| ELO non ricalcolato dopo l'eliminazione di una partita vecchia | bassa | medio | Quando capita |

## Le 10 azioni consigliate

| N. | Azione | Sforzo | Skill |
| --- | --- | --- | --- |
| 1 | Controllare e ripulire i dati in ingresso da backup e Drive; proteggere foto, identificativi e icone; togliere la chiave Gemini dall'esportazione | piccolo | `sicurezza-app` |
| 2 | Service worker minimo per aprire l'app senza rete e richiesta di spazio persistente; prova di installazione su Android reale | medio | `app-architettura` |
| 3 | Correggere trofei "al massimo", torneo dopo eliminazione, avviso con due schede aperte | piccolo | `app-regia` |
| 4 | Contrasto dei bottoni e delle etichette, collegamento etichetta-campo | piccolo | `app-ux-ui` |
| 5 | Tracker in una schermata, in verticale e in orizzontale, con colpi richiudibili | medio | `app-ux-ui` |
| 6 | Drive: caricare dopo ogni partita, controllare la risposta, unire gli archivi per identificativo | medio | `app-architettura` |
| 7 | Test dell'interprete vocale e prova nel browser nel repository, eseguiti con GitHub Actions | medio | `app-organizzazione` |
| 8 | Registro punti più compatto o IndexedDB, con avviso sopra l'80% dello spazio | medio | `app-prestazioni` |
| 9 | Tracker usabile da tastiera e dai lettori di schermo | medio | `app-ux-ui` |
| 10 | CLAUDE.md, README, decisioni scritte; sorgente in più file riuniti da un comando nel file unico | grande | `app-organizzazione` |

Le funzioni nuove (cambio campo, rivincita, riepilogo, doppio) vengono dopo queste dieci.

## Avanzamento

### 16 dicembre 2026: azioni 1-3 (versione 3.1.0)

| Problema | Stato | Come |
| --- | --- | --- |
| Un backup importato può eseguire codice | risolto | Tutti i dati in ingresso (file, Drive, archivio locale) passano da un filtro che riconduce ogni campo al formato atteso |
| La chiave Gemini esce con l'esportazione | risolto | Esclusa dal file; un backup importato non sostituisce più la chiave del dispositivo |
| L'app non si apre senza rete | risolto, da provare su telefono | `sw.js` con la regola "prima la rete" per la pagina e copia dei caratteri; richiesta di spazio persistente |
| Pulizia di cache e service worker di altre app sullo stesso dominio | risolto | Emerso durante il lavoro: l'app cancellava a ogni apertura cache e registrazioni di tutte le app su otto23x.github.io |
| Trofei "al massimo" assegnati a 0 partite | risolto | Numero minimo di partite per ogni trofeo (almeno 1); i trofei assegnati per errore vengono tolti all'apertura |
| Torneo incoerente dopo l'eliminazione di una sua partita | risolto | La sfida torna da giocare; l'eliminazione è bloccata se il vincitore ha già giocato il turno successivo |
| Due schede aperte si sovrascrivono | risolto | Ogni scheda ricarica i dati e segue la partita in corso quando l'altra li cambia |
| Storico in errore se una partita ha l'effetto di un solo giocatore | risolto | Emerso durante le prove: capitava con un atleta eliminato dal roster |

Verifica: 41 prove automatiche in Chromium superate (offline, file manomessi, Drive, esportazione, trofei, tornei, due schede, regressione di partita, voce, ELO e migrazione). Non verificato su telefono reale: installazione su Android e iPhone con il nuovo service worker.
