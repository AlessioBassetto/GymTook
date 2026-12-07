# Struttura schermate e flussi di navigazione

## Principi "zero friction"

1. **Un pollice, un tocco.** Ogni azione frequente in palestra (spuntare una serie, correggere il peso, avviare il recupero) è raggiungibile con un tocco su un'area di almeno 56dp; le azioni principali sono alte 64dp.
2. **Pre-compilato, non vuoto.** Peso, ripetizioni e regolazione macchinario arrivano dall'ultima volta: nel caso tipico l'utente conferma, non digita.
3. **Mai la tastiera di sistema** per i numeri: tastierino dell'app con tasti da 64dp, ±2,5 kg / ±1 rip., la prima cifra sostituisce il valore pre-compilato.
4. **Leggibile a un braccio di distanza:** tema scuro, cifre tabulari grandi, un solo colore d'accento (lime) riservato alle azioni e ai completamenti.
5. **Offline sempre:** ogni schermata legge dal database locale; la rete serve solo per le immagini non ancora in cache.
6. **Conferma tattile** su ogni azione importante, così si può loggare senza guardare lo schermo a lungo.

Obiettivo misurabile: **un principiante logga la prima serie in meno di 5 secondi** dal tocco su "Inizia allenamento" (pre-compilazione + un tocco sulla spunta).

## Mappa delle schermate

```mermaid
flowchart TD
    subgraph Bar[Barra inferiore]
        T[Oggi]
        S[Schede]
        E[Esercizi]
        P[Progressi]
        C[Calendario]
    end

    T -->|Inizia allenamento| L[Workout Logger<br/>a tutto schermo]
    T -->|tocco esercizio| ED[Scheda esercizio]
    T -->|nessuna scheda| S
    L -->|tastierino| K[Tastierino numerico]
    L -->|Sostituisci| AP[Selettore esercizi<br/>alternative]
    L -->|Regolazione| MS[Regolazione macchinario]
    L -->|Termina| WS[Riepilogo allenamento]
    WS --> P

    S -->|Usa modello| T
    S -->|tocco scheda / Nuova scheda| RB[Builder scheda]
    RB -->|aggiungi / sostituisci esercizio| EP[Selettore esercizi]
    RB --> CAL[Calendario settimanale]
    RB -->|Duplica o crea variante| RB
    ED -->|Aggiungi a una scheda| RB

    E --> ED
    E -->|Nuovo esercizio| EE[Editor esercizio<br/>personalizzato]
    EE --> ED
    ED -->|Modifica| EE
    ED -->|Alternative| ED
    AP -->|Crea «testo cercato»| EE
    ED -->|Aggiungi a scheda| RB

    P --> CH[Grafico esercizio<br/>1RM, carico max, volume, ripetizioni]
    P --> BW[Peso corporeo<br/>media mobile 7 gg]
    P --> SH[Dettaglio allenamento]
    P -->|Registra peso| WE[Foglio pesata<br/>tastierino]
    BW --> WE
    CH --> SH
    SH --> ED
    ED -->|Progressi| CH

    C -->|tocco su un giorno blu o giallo| CD[Riepilogo del giorno<br/>durata, calorie, record]
    CD -->|Apri allenamento| SH
    T -->|ingranaggio| ST[Impostazioni<br/>kg/lb, RPE/RIR, backup]
```

| Sezione | Schermata | Contenuto | Fase |
|---|---|---|---|
| Oggi | Oggi | Allenamento previsto oggi dalla scheda attiva, riposo con prossimo allenamento, oppure invito a scegliere una scheda; "Inizia" / "Riprendi allenamento", "Allenamento libero" nei giorni senza allenamento | 3 ✅ 4 ✅ |
| Oggi | Workout Logger | Card esercizio: regolazione macchinario, righe serie (peso, reps, RPE, spunta), tastierino, timer di recupero, sostituzione al volo | 4 ✅ |
| Oggi | Selettore esercizi | Alternative ordinate per somiglianza (sostituzione) o usati di recente (aggiunta), ricerca | 4 ✅ |
| Oggi | Riepilogo | Durata, serie, volume, calorie bruciate (stima), record di carico, miglior serie per esercizio | 4 ✅ calorie ✅ |
| Schede | Elenco | Schede con calendario settimanale, scheda attiva, varianti, modelli PPL / Upper-Lower / Full body, "Nuova scheda" | 3 ✅ 6 ✅ |
| Schede | Builder | Calendario della settimana, giorni (aggiungi, rinomina, duplica, sposta, elimina), esercizi riordinabili trascinando, obiettivi serie/ripetizioni/recupero, superserie, spostamento tra giorni, duplicazione e settimana di scarico | 6 ✅ |
| Esercizi | Libreria | Ricerca italiano/inglese senza accenti, chip Preferiti e gruppo muscolare, pannello filtri (attrezzatura, tipo di esercizio, muscolo specifico, muscoli secondari, solo i miei), "Nuovo esercizio" | 3 ✅ 5 ✅ |
| Esercizi | Scheda esercizio | Video loop (personale o di catalogo, rallentatore 0,5×) o fotogrammi animati, mappa muscolare, le tue regolazioni salvate, esecuzione, punti chiave, errori comuni, alternative, preferiti | 3 ✅ 5 ✅ |
| Esercizi | Editor esercizio | Nome, attrezzatura, cosa registrare, muscoli principali (il primo è il target) e secondari, movimento, un lato alla volta, recupero, regolazioni da annotare, note | 5 ✅ |
| Progressi | Panoramica | Peso corporeo (ultima pesata, media 7 giorni, variazione settimanale, mini-grafico 90 giorni, "Registra peso"), andamento del 1RM stimato per esercizio, record personali, calorie della settimana e degli ultimi 30 giorni, storico allenamenti con le kcal di ciascuno | 3 ✅ 7 ✅ calorie ✅ |
| Progressi | Peso corporeo | Profilo corporeo (altezza, anno di nascita, sesso biologico), periodo 1 mese–Tutto, grafico pesate + media mobile 7 giorni, statistiche, elenco pesate (modifica, elimina con Annulla) | 7 ✅ calorie ✅ |
| Progressi | Esercizio | 1RM stimato / carico massimo / volume / ripetizioni per periodo, ultima e migliore, variazione, record di sempre, sessioni | 7 ✅ |
| Progressi | Dettaglio allenamento | Data e orari, durata, serie, volume, calorie con il peso usato per la stima, serie per esercizio (R, D, C, RPE/RIR), "Elimina allenamento" | 7 ✅ |
| Calendario | Heatmap | Serie di settimane consecutive con la fiamma, legenda riposo / allenamento / record, anni dal più recente con i mesi allineati alle settimane e una colonna di 7 pallini (lun → dom) per settimana; Vista anno / Vista dettaglio e pizzico con due dita | calendario ✅ |
| Calendario | Riepilogo del giorno | Per ogni allenamento: scheda, orari, durata, calorie e, nei giorni gialli, l'elenco dei record battuti con il valore precedente; "Apri allenamento" | calendario ✅ |
| Oggi | Impostazioni | Unità di peso kg/lb, scala dello sforzo RPE/RIR, esporta e ripristina backup, versione | 8 ✅ |

## Regole di navigazione

- **Cinque sezioni nella barra inferiore**, visibili solo al primo livello. Cambiare sezione conserva lo stato (scroll, testo cercato, filtro) e non duplica le schermate.
- **Dettagli sopra la sezione** (scheda esercizio, builder): barra inferiore nascosta, freccia indietro in alto a sinistra, gesto indietro di sistema.
- **Workout Logger a tutto schermo:** nessuna barra. Freccia o gesto indietro **riducono** il logger senza chiedere nulla: la sessione resta "in corso" (anche chiudendo l'app) e si riprende con un tocco dal banner sopra la barra inferiore, da "Riprendi allenamento" in Oggi o dalla notifica del recupero. Solo **Termina** e **Scarta** chiedono conferma. Con il tastierino aperto, indietro chiude il tastierino.
- **Route tipizzate:** gli argomenti (es. `ExerciseDetailRoute(exerciseId)`) sono verificati in compilazione.

## Flussi principali

### 1. Primo avvio → primo allenamento (≤ 4 tocchi)
1. Oggi: "Nessuna scheda attiva" → **Vai alle schede**.
2. Schede: modello "Push Pull Legs" → **Usa questo modello** (scheda creata, attivata, calendario lun/mer/ven).
3. Oggi: allenamento del giorno → **Inizia allenamento** (la prima volta Android chiede il permesso per le notifiche del recupero; l'allenamento parte comunque).
4. Logger: prima serie pre-compilata → **spunta**. Parte il timer di recupero.

### 2. Loggare una serie (1 tocco nel caso tipico)
- Valori uguali alla volta scorsa → tocco sulla spunta.
- Peso diverso → tocco sul campo peso → tastierino (prima cifra sostituisce) oppure ±2,5 → **Avanti** sposta il fuoco sulle ripetizioni, poi sul peso della serie successiva → spunta.
- Spunta su una riga lasciata vuota = "come prima": i valori mancanti vengono copiati dalla serie precedente di oggi (60 kg sulla 1ª → 60 kg sulla 2ª) o, per la prima serie, dallo storico.
- Ogni cifra è salvata subito nel database: chiudere l'app a metà serie non perde nulla.

### 3. Regolazione macchinario
- Card espansa di default sui macchinari, valori dell'ultima volta già compilati (es. *Schienale 3 · Rullo tibie 5*).
- Modifica di un valore → salvata sul profilo e sullo storico della sessione.
- Altra palestra → "Salva come nuovo profilo"; in seguito si sceglie il profilo dal menu.
- **Fuori allenamento ("a freddo")**: scheda esercizio → sezione **I miei settaggi / Note macchinario**, sempre presente. Matita = modifica di voci, note e nome del profilo; **Aggiungi settaggi** / **Aggiungi profilo** per crearne uno; **Elimina profilo** nell'editor (lo storico conserva i valori usati in ogni sessione). Non serve avviare un allenamento.
- Il profilo salvato per ultimo è quello marcato "usato dal logger": al prossimo allenamento voci e note compaiono già nella card. Se un allenamento è in corso, la card si aggiorna subito.

### 4. Macchina occupata → sostituzione al volo
- Menu esercizio → **Sostituisci esercizio** → alternative ordinate per somiglianza: muscoli coinvolti, meccanica, metriche registrabili, nome, esercizi base e preferiti. Per lo stacco rumeno: stacco rumeno in deficit, stacco a gambe tese con bilanciere / manubri / al multipower; girate e salti finiscono in fondo.
- Le serie già fatte restano sull'esercizio originale; quelle mancanti passano al nuovo ("Sostituito al volo"), con la sua regolazione.

### 5. Timer di recupero
- La spunta avvia il recupero dell'esercizio (es. 3:00 per lo squat) con il nome del prossimo esercizio da fare; ±15 s e **Salta** nel pannello. Nessun recupero dopo l'ultima serie.
- Fuori dall'app o a schermo spento: notifica con conto alla rovescia disegnato dal sistema (nessun servizio in primo piano) e, alla fine, notifica "Recupero finito" con vibrazione, lanciata da un allarme. Con il logger aperto l'avviso è solo una vibrazione.
- L'avviso a schermo spento è puntuale solo con il permesso **Sveglie e promemoria** (negato di default da Android 14): senza, il sistema può ritardarlo di minuti. Il pannello del recupero lo propone (**Consenti** apre la schermata di sistema, **Non ora** lo nasconde per sempre); concesso il permesso, l'allarme in corso diventa subito esatto.
- Il recupero sopravvive alla chiusura dell'app; uno già scaduto non viene ripristinato.

### 6. Libreria: trovare l'esercizio giusto
- Chip sempre a portata di pollice: **Filtri**, **Preferiti**, **Tutti** e i gruppi muscolari.
- **Filtri** apre un pannello con attrezzatura (più scelte = "oppure"), tipo di esercizio (forza, olimpici, pliometria, cardio), muscolo specifico (petto alto, deltoide posteriore…), "Includi i muscoli secondari" e "Solo i miei esercizi". Categorie diverse si combinano ("Bilanciere" e "Femorali"). Il pulsante in fondo dice già quanti esercizi mostrerà; "Azzera" toglie solo i filtri del pannello.
- Un muscolo specifico prende il posto del gruppo (più preciso); scegliere un altro gruppo toglie i muscoli degli altri gruppi. I filtri sopravvivono alla rotazione e alla chiusura dell'app.

### 7. Esercizio personalizzato
- Libreria → **Nuovo esercizio**, oppure nel logger: ricerca senza risultato → **Crea «testo cercato»** (nome già compilato).
- Obbligatori solo il nome e un muscolo principale; il resto ha valori sensati (scegliendo "Corpo libero" o "Cardio" l'app propone cosa registrare). Se nella libreria c'è già un esercizio con lo stesso nome compare un avviso, senza bloccare.
- Dal logger l'esercizio salvato entra subito nella sessione; dalla libreria si apre la sua scheda. Uscire con modifiche non salvate chiede conferma.
- Scheda → menu **⋮** → Modifica / Elimina. Mai usato: eliminato con il suo video. Già in schede o storico: solo nascosto dalla libreria, lo storico resta.

### 8. Video personale e alternative
- Scheda esercizio (anche di catalogo) → **Aggiungi il tuo video** → *Registra un video* (app fotocamera, nessun permesso) o *Scegli dalla galleria* (selettore di sistema, nessun permesso). Il file è copiato nella memoria privata dell'app (massimo 200 MB), escluso dal backup cloud e portato nel trasferimento a un nuovo telefono.
- Il video gira in loop senza audio, si ferma a schermo spento; tocco = pausa, **0,5×** = rallentatore. Se il decoder hardware del telefono non lo legge si riprova con quello software; se resta illeggibile un avviso sostituisce il video e restano i fotogrammi.
- Con un video personale e media di catalogo, due chip scelgono tra "Il mio video" e "Catalogo".
- In fondo alla scheda, **Alternative**: le 5 più simili (stessi muscoli, stesso tipo di movimento, metriche compatibili); un tocco apre la loro scheda.

### 9. Costruire o modificare una scheda
- Schede → **Nuova scheda** (nome, poi si apre il builder con "Giorno A"), oppure tocco su una scheda esistente. La prima scheda creata diventa attiva da sola; le altre si attivano con "Imposta come attiva".
- **Settimana:** tocco su un giorno (L…D) → scelta del giorno di scheda o "Riposo". Lo stesso giorno di scheda può ripetersi (Giorno A lunedì e giovedì).
- **Giorni:** chip per passare da un giorno all'altro, "+ Giorno" per aggiungerne uno; menu ⋮ del giorno per rinominare, duplicare, spostare prima/dopo, eliminare (i giorni della settimana che lo usavano diventano riposo).
- **Esercizi:** "Aggiungi esercizio" apre il selettore (con "Crea «…»" se non c'è). La maniglia a sinistra si trascina per riordinare; per TalkBack ci sono le azioni "Sposta su / giù". Tocco sulla riga = obiettivi (serie, ripetizioni da–a, recupero con "Usa il predefinito"). Menu ⋮: scheda esercizio, sostituisci, superserie con il successivo / separa, sposta in un altro giorno, rimuovi.
- **Superserie:** una barra ambra collega gli esercizi consecutivi del gruppo. Trascinare un esercizio fuori dal gruppo lo separa; spostarlo in un altro giorno pure. Nel logger tra un esercizio e l'altro della superserie non parte il recupero: si recupera solo a fine giro, poi si riparte dal primo.
- **Duplica o crea variante:** copia completa collegata all'originale ("Variante di «…»"); con "Settimana di scarico" le serie scendono del 40% circa (4 → 2, 3 → 2, 5 → 3) e il nome diventa «… · Scarico».
- Dalla scheda di un esercizio, **Aggiungi a una scheda** lo mette in coda al giorno scelto con obiettivi predefiniti (3 × 8–12).

### 10. Pesarsi (2 tocchi nel caso tipico)
- Progressi → **Registra peso**: il foglio si apre su "Oggi" già compilato con l'ultima pesata (di solito cambia solo il decimale) → cifre o ±0,1 → **Salva peso**.
- I chip degli ultimi 7 giorni recuperano una pesata dimenticata; un pallino segna i giorni già registrati (salvando si sostituisce, con avviso). Un solo valore al giorno.
- L'errore "tra 20 e 400 kg" compare solo premendo Salva: mentre si scrive "8" per arrivare a "80" non c'è nessun allarme.
- La **media mobile a 7 giorni** usa i giorni di calendario (non le ultime 7 pesate) e parte già "calda" con la settimana precedente al periodo mostrato: è il dato da seguire, le oscillazioni di acqua e sale restano nei punti grigi.

### 11. Leggere i progressi di un esercizio
- Panoramica → riga dell'esercizio o del record, oppure scheda esercizio → icona **Progressi** (esercizi a ripetizioni e tapis roulant in salita, vedi flusso 19).
- Chip della grandezza (1RM stimato con Epley fino a 12 ripetizioni, carico massimo, volume, ripetizioni) e del periodo. A corpo libero contano ripetizioni e zavorra; negli assistiti solo le ripetizioni (il peso è un aiuto, quindi non entra in record né volume).
- Record di sempre: la data è la **prima volta** che il valore è stato raggiunto; tocco = l'allenamento in cui è successo.

### 12. Correggere lo storico
Record, volumi e grafici non sono salvati a parte: si calcolano dalle serie nel database, quindi ogni correzione li aggiorna da sola. Calorie e record del calendario sono salvati sull'allenamento, ma ogni correzione li ricalcola subito.
- **Allenamento sbagliato**: Storico → cestino sulla riga, oppure allenamento → menu ⋮ → **Elimina allenamento** → conferma.
- **Serie sbagliata** (es. 1000 kg al posto di 100): allenamento → tocco sulla serie → **Correggi serie** (stessi campi del logger, nell'unità scelta) oppure **Elimina serie** con conferma. Eliminata l'ultima serie di un esercizio, l'esercizio esce dall'allenamento; rimasto vuoto, l'allenamento esce dallo storico.
- **Record anomalo**: Progressi dell'esercizio → cestino sul record → conferma. Per carico massimo e 1RM si elimina la serie che lo ha stabilito, per il volume tutte le serie dell'esercizio in quell'allenamento; compare subito il record successivo.
- **Azzerare un solo esercizio**: Progressi dell'esercizio → menu ⋮ → **Azzera storico esercizio**, oppure scheda esercizio → **Gestione dati**. Spariscono le sue serie da tutti gli allenamenti conclusi; schede, settaggi, altri esercizi e allenamento in corso restano.
- Pesata sbagliata: tocco sulla riga per correggerla, cestino per eliminarla (**Annulla** nella barra in basso).

### 13. Calendario: la costanza a colpo d'occhio
- **Calendario** (quinta voce della barra) mostra in alto la **serie di costanza**: la fiamma con le settimane consecutive (lunedì → domenica) con almeno un allenamento e i giorni di allenamento che contiene. In palestra il riposo fa parte del programma, quindi la serie si conta a settimane: se questa settimana non ci si è ancora allenati la serie resta viva, con l'invito "Allenati entro domenica per non interromperla".
- **Legenda**: grigio scuro `#2C2C2E` riposo, blu `#0A84FF` allenamento, giallo `#FFD60A` record. I giorni ancora da vivere sono appena accennati.
- **Griglia stile heatmap**: un anno sotto l'altro dal più recente (l'anno corrente c'è sempre), con giorni di allenamento e giorni da record dell'anno; ogni colonna è una settimana di 7 pallini dal lunedì (in alto) alla domenica, i mesi **Gen … Dic** stanno sopra la colonna che contiene il giorno 1. Un allenamento cade nel giorno in cui è iniziato (le 23:30 restano di quel giorno).
- **Zoom**: **Vista anno** fa entrare tutte le settimane nella larghezza dello schermo, così si vedono più anni con uno scorrimento; **Vista dettaglio** ingrandisce le celle con il numero del giorno, il cerchio bianco su oggi e la colonna di oggi al centro; il nome del mese resta agganciato a sinistra finché le sue settimane sono visibili. In mezzo il **pizzico con due dita**, che ingrandisce attorno al punto tra le dita; con un dito si scorrono gli anni in verticale e le settimane in orizzontale (lo scorrimento orizzontale è comune a tutti gli anni, così le colonne restano allineate).
- **Tocco su un giorno blu o giallo** → foglio dal basso con data e, per ogni allenamento del giorno, nome della scheda, orari, durata, calorie bruciate (o "Non stimate" senza pesate) e **Apri allenamento** per il dettaglio (anche per correggerlo o eliminarlo). Nei giorni gialli c'è l'elenco esatto dei record battuti con il valore precedente, nell'unità scelta: "Carico massimo 102,5 kg × 5 (prima 100 kg × 5)", "1RM stimato 119,6 kg (prima 116,7 kg)", "Calorie bruciate 320 kcal (prima 300 kcal)".

### 14. Record personali (giorni gialli)
- Alla fine di ogni allenamento l'app confronta ogni esercizio con **tutto lo storico precedente**: la prima volta su un esercizio è il punto di partenza, non un record; eguagliare non è battere.
- **Pesi** (esercizi a ripetizioni con carico, serie completate, senza riscaldamento): record se la serie più pesante supera il **carico massimo** di sempre, oppure lo eguaglia con **più ripetizioni** (più volume a parità di carico), oppure se il **1RM stimato** (Epley, fino a 12 ripetizioni) supera il migliore di sempre: 90 kg × 10 batte 100 kg × 3 anche con meno peso.
- **Tapis roulant**: record se le calorie stimate della sessione superano il massimo di sempre. Servono le pesate: senza peso corporeo non c'è stima, quindi nemmeno record; la prima pesata li fa comparire.
- I record sono salvati sull'allenamento (`has_personal_record` e l'elenco in `personal_records`) ma si **ricalcolano su tutto lo storico** a ogni cambiamento: eliminando l'allenamento del record, quello successivo che batteva il precedente diventa giallo; correggendo un 1000 kg in 100 kg sparisce il record falso e torna quello vero. Anche pesate e profilo corporeo ricalcolano i record del tapis roulant.

| Vista anno | Vista dettaglio | Riepilogo di un giorno da record |
|---|---|---|
| ![Serie, legenda e anni](screenshots/51-calendario-anno.png) | ![Celle con il numero del giorno](screenshots/52-calendario-dettaglio.png) | ![Record battuti con il valore precedente](screenshots/53-calendario-giorno.png) |

### 15. Impostazioni e backup
- Oggi → **ingranaggio** in alto a destra.
- **Unità di peso**: chilogrammi o libbre. Il database resta in kg: logger, grafici, record, riepilogo e peso corporeo convertono solo la presentazione (in libbre il tastierino sale di 5 lb, il peso corporeo di 0,2 lb).
- **Sforzo percepito**: RPE o RIR; la colonna si attiva dal menu ⋮ dell'esercizio nel logger.
- **Esporta backup**: il selettore di sistema propone `sport-backup-AAAA-MM-GG.json` (schede, allenamenti, regolazioni, peso, profilo corporeo, esercizi personalizzati, preferiti, impostazioni; non i video). Nessun permesso di archiviazione. I backup delle versioni con la dieta si ripristinano ancora: la parte della dieta viene ignorata.
- **Ripristina da backup**: si sceglie il file, l'app mostra data e contenuto e chiede conferma prima di sostituire i dati. Il ripristino è una transazione unica: un file incoerente non modifica nulla.

### 16. Aggiornamento in-app (solo build distribuite da GitHub)
- All'avvio, con la rete disponibile, l'app controlla in silenzio l'ultima release su GitHub. Offline o in caso di errore non compare nulla e l'app funziona come sempre.
- Versione nuova → dialogo **Aggiornamento disponibile** con versione, dimensione e note di rilascio. **Più tardi** chiude senza scaricare (non viene riproposto prima di 12 ore); **Aggiorna ora** scarica l'APK con barra di avanzamento e **Annulla**.
- A download finito si apre l'installer di Android, che chiede conferma (la prima volta anche l'autorizzazione "Installa app sconosciute"). Chiudendolo resta **Installa / Più tardi**.
- Impostazioni → **Controlla aggiornamenti** ripete il controllo a mano e dice sempre l'esito ("Hai già la versione più recente", "Nessuna connessione"…).
- Dettagli, pubblicazione delle release e limiti: `docs/aggiornamenti.md`.

| Proposta | Download | Conferma di Android |
|---|---|---|
| ![Aggiornamento disponibile](screenshots/27-aggiornamento-disponibile.png) | ![Download in corso](screenshots/28-aggiornamento-download.png) | ![Installer di sistema](screenshots/29-aggiornamento-installer.png) |

### 17. Allenamento avviato per errore
- **Termina** senza nessuna serie completata con dati validi → "Nessuna serie da salvare": la sessione viene scartata e non entra nello storico né nelle statistiche (vale anche dopo mezz'ora: conta il contenuto, non il tempo).
- **Termina** entro un minuto con almeno una serie valida → "Vuoi davvero salvare questa sessione o annullarla?": **Salva**, **Scarta** o **Continua**.
- Alla chiusura vengono eliminate anche le serie spuntate senza dati (né ripetizioni, né durata, né distanza) e gli esercizi rimasti vuoti.
- La regola è applicata dal database (`WorkoutSessionDao.finishSession`), non solo dall'interfaccia; le sessioni annullate vengono rimosse del tutto all'avvio dell'allenamento successivo.

| Settaggi nella scheda esercizio | Editor "a freddo" | Sessione di meno di un minuto | Correzione di una serie |
|---|---|---|---|
| ![Settaggi salvati](screenshots/30-settaggi-a-freddo.png) | ![Editor dei settaggi](screenshots/31-settaggi-editor.png) | ![Salvare o scartare](screenshots/32-sessione-breve.png) | ![Correggi serie](screenshots/33-correggi-serie.png) |

### 18. Calorie bruciate
- **Profilo corporeo**: Progressi → card del peso → **Storico del peso** (prima di ogni pesata il pulsante si chiama **Profilo corporeo**) → card **Profilo corporeo** → **Aggiungi**/**Modifica** → altezza in cm, anno di nascita, sesso biologico. Tutti facoltativi: se un dato manca si usa un valore medio (30 anni, media fra uomo e donna; senza altezza la convenzione standard del MET).
- **Fine allenamento**: il riepilogo mostra le **kcal** accanto a durata, serie e volume. Senza nessuna pesata compare "Registra il tuo peso per stimare le calorie bruciate"; senza altezza un invito a completare il profilo.
- **Storico**: kcal su ogni riga, totale della settimana in corso e degli ultimi 30 giorni sopra l'elenco; nel dettaglio dell'allenamento anche il peso corporeo usato.
- **Coerenza**: le calorie sono salvate in ogni allenamento ma si ricalcolano da sole quando si corregge o si elimina una serie, si azzera un esercizio, si registra/modifica/elimina una pesata o si cambia il profilo; un allenamento eliminato esce dai totali. Il peso usato è quello del giorno dell'allenamento (l'ultima pesata fino a quel giorno, altrimenti la prima disponibile).
- **Come si stima** (`core/data/calories/WorkoutCalorieCalculator.kt`): metabolismo a riposo con Mifflin-St Jeor (peso, altezza, età, sesso); MET diversi per serie e recupero secondo il tipo di esercizio (multiarticolari delle gambe > multiarticolari del busto > isolamento > piccoli distretti; esplosivi, isometrie e cardio a parte); lavoro meccanico = massa × g × corsa del movimento (scalata sull'altezza) × ripetizioni, con rendimento muscolare del 20% e +30% per la fase eccentrica; a corpo libero con 0 kg la massa è una quota del peso corporeo (trazioni e dip 100%, piegamenti 65%, squat 50%); RPE/RIR ±5% per punto; cardio dalla velocità (ACSM per camminata e corsa, Compendium per la bici, potenza al vogatore). Un allenamento dimenticato aperto conta solo per una durata plausibile. L'EPOC (consumo nelle ore successive) non è incluso.
- **Aggiornamento dalla 1.0.2**: la migrazione Room v3 → v4 aggiunge la colonna delle calorie e la tabella del profilo senza toccare i dati; al primo avvio gli allenamenti già salvati ricevono la stima con le pesate esistenti.

| Profilo corporeo | Riepilogo con le kcal | Storico e totali | Dettaglio dopo una correzione |
|---|---|---|---|
| ![Profilo corporeo](screenshots/34-profilo-corporeo.png) | ![Riepilogo](screenshots/35-riepilogo-kcal.png) | ![Storico](screenshots/36-storico-kcal.png) | ![Dettaglio](screenshots/37-dettaglio-kcal.png) |

### 19. Tapis roulant: pendenza, velocità, tempo e calorie
- Esercizi con registrazione **Tapis roulant: pendenza, velocità e tempo**: "Camminata in salita sul tapis roulant" del catalogo e gli esercizi personalizzati che scelgono questo tipo. La corsa sul tapis del catalogo resta a distanza e tempo.
- **Regolazione dedicata** (scheda esercizio → **I miei settaggi**, oppure **Regolazione macchinario** nel logger): due voci fisse, **Pendenza (%)** con −0,5/+0,5 e **Velocità (km/h)** con −0,5, −0,1, +0,1, +0,5; si può anche scrivere il valore (virgola o punto, 0–40% e 0–30 km/h). Le altre voci e le note restano libere.
- **Ultima combinazione**: spuntata una serie, la sua pendenza e la sua velocità diventano la regolazione salvata e valgono anche per le serie ancora da fare. Il prossimo allenamento parte da lì (la regolazione scritta "a freddo" nella scheda esercizio conta allo stesso modo); il tempo parte da quello della volta scorsa.
- **Logger**: colonne **Pend. %**, **km/h** e **Tempo** (senza la colonna "Prec.", per lasciare spazio al tempo). Pendenza ±0,5, velocità ±0,5 dal tastierino (i decimi si scrivono); tempo come sul display di un microonde (2-5-3-0 = 25:30), ±1:00. **Avvia cronometro** sul campo Tempo conta dal tempo già scritto, resta acceso chiudendo il tastierino e si ferma con **Ferma cronometro**, spuntando la serie o terminando l'allenamento.
- **Statistiche solo calorie** (scheda esercizio → icona Progressi): calorie bruciate nel periodo, ultima sessione, media a sessione, numero di sessioni; grafico con le calorie di ogni sessione (barre, asse sinistro) e il totale cumulativo (linea, asse destro); elenco delle sessioni con il cumulativo e l'icona della sessione più intensa. Contano solo il tempo sul tapis e il peso corporeo del giorno; senza pesate la pagina chiede di registrarne una.
- **Calorie** (`WorkoutCalorieCalculator`): equazioni ACSM con la velocità registrata (km/h × 1000 / 60 = m/min), la pendenza G = %/100 e la durata esatta: camminata (fino a 100 m/min) VO₂ = 3,5 + 0,1·v + 1,8·v·G, corsa (da 134 m/min) 3,5 + 0,2·v + 0,9·v·G, in mezzo un raccordo lineare; kcal nette = (VO₂/3,5 − 1) × 0,0175 × kg × minuti, più il metabolismo a riposo. Le serie senza velocità usano la distanza se c'era, altrimenti 5 km/h.
- **Correzione dallo storico**: campi Inclinazione (%), Velocità (km/h) e Tempo (mm:ss; valgono anche "25,30", "25.30" o i soli minuti).
- **Aggiornamento dalla 1.0.4**: la migrazione Room v5 → v6 aggiunge la colonna della velocità; le serie già registrate restano intatte.

| Regolazione dedicata | Logger | Statistiche solo calorie |
|---|---|---|
| ![Pendenza e velocità](screenshots/44-tapis-regolazione.png) | ![Pendenza, km/h e tempo](screenshots/45-tapis-logger.png) | ![Calorie per sessione e cumulativo](screenshots/46-tapis-calorie.png) |

### 20. Catalogo in italiano, anteprime e video
- Tutti i 733 esercizi hanno nome, alias, esecuzione passo passo, punti chiave ed errori comuni in italiano (70 curati a mano, 663 tradotti dal dataset); la ricerca trova sia il nome italiano sia quello inglese.
- **Anteprime** nelle liste e nel selettore: immagini con cache su disco (Coil); senza rete e senza copia in cache compare la mappa anatomica con il muscolo principale evidenziato.
- **Scheda esercizio**: video loop silenzioso (Media3/ExoPlayer) da file locale o cache, GIF/WebP animate con Coil, altrimenti i fotogrammi in dissolvenza. Offline senza copia del video: fotogrammi o mappa anatomica con il badge discreto **Video disponibile online**; fotogrammi mai scaricati: mappa anatomica. Mai schermate d'errore o riquadri vuoti.
- Le build release senza `-Psport.mediaBaseUrl.release` non scaricano media remoti: mostrano sempre il ripiego anatomico.

| Anteprime online | Offline, mai scaricate | Scheda offline |
|---|---|---|
| ![Anteprime](screenshots/41-anteprime-online.png) | ![Mappe anatomiche](screenshots/42-anteprime-offline.png) | ![Mappa al posto dei fotogrammi](screenshots/43-scheda-offline.png) |

## Stati di ogni schermata

Ogni schermata gestisce esplicitamente **caricamento**, **vuoto** (con spiegazione e, quando possibile, l'azione che lo risolve) e **contenuto**. Non esistono schermate bianche né errori di rete bloccanti: senza connessione mancano al massimo le immagini non ancora scaricate, sostituite da un'icona neutra o dalla mappa muscolare.

## Schermate (emulatore Android 17, Fase 3)

| Primo avvio | Allenamento di oggi | Libreria | Scheda esercizio |
|---|---|---|---|
| ![Oggi, primo avvio](screenshots/01-oggi-primo-avvio.png) | ![Oggi, Push](screenshots/02-oggi-allenamento.png) | ![Ricerca esercizi](screenshots/03-esercizi-ricerca.png) | ![Dettaglio esercizio](screenshots/04-scheda-esercizio.png) |

## Schermate del logger (emulatore Android 17, Fase 4)

| Tastierino | Recupero e permesso sveglie | Sostituzione al volo | Riepilogo |
|---|---|---|---|
| ![Tastierino sulle ripetizioni](screenshots/05-logger-tastierino.png) | ![Pannello del recupero](screenshots/06-logger-recupero.png) | ![Alternative allo stacco rumeno](screenshots/07-sostituzione.png) | ![Riepilogo allenamento](screenshots/08-riepilogo.png) |

## Schermate della libreria (emulatore Android 17, Fase 5)

| Pannello filtri | Editor esercizio | Video personale | Alternative |
|---|---|---|---|
| ![Filtri: forza, femorali](screenshots/09-filtri.png) | ![Muscoli: target con la stella](screenshots/10-editor-esercizio.png) | ![Video verticale in loop a 0,5×](screenshots/11-video-personale.png) | ![Alternative allo stacco rumeno](screenshots/12-alternative.png) |

## Schermate del builder (emulatore Android 17, Fase 6)

| Builder e settimana | Obiettivi | Variante di scarico | Superserie nel logger |
|---|---|---|---|
| ![Builder con superserie e calendario](screenshots/13-builder.png) | ![Pannello obiettivi](screenshots/14-obiettivi.png) | ![Duplica come settimana di scarico](screenshots/15-variante-scarico.png) | ![Recupero a fine giro della superserie](screenshots/16-logger-superserie.png) |

## Schermate dei progressi (emulatore Android 17, Fase 7)

| Registra peso | Peso corporeo | Panoramica | Esercizio | Dettaglio allenamento |
|---|---|---|---|---|
| ![Foglio pesata pre-compilato](screenshots/17-registra-peso.png) | ![Pesate e media a 7 giorni](screenshots/18-peso-corporeo.png) | ![Esercizi e record](screenshots/19-progressi-panoramica.png) | ![1RM stimato dello squat](screenshots/20-progressi-esercizio.png) | ![Serie di un allenamento](screenshots/21-dettaglio-allenamento.png) |

## Schermate di impostazioni e backup (emulatore Android 17, build release con R8, Fase 8)

| Impostazioni | Logger in libbre con RIR | Ripristino |
|---|---|---|
| ![Unità, sforzo, backup](screenshots/22-impostazioni.png) | ![Tastierino a passi di 5 lb](screenshots/25-logger-libbre-rir.png) | ![Conferma con il contenuto del backup](screenshots/26-ripristino-backup.png) |

Nota per i test JVM: in Robolectric un campo di testo dentro una finestra di dialogo impedisce a Compose di arrivare a riposo. I dialoghi con campi (`FormDialog`) si possono mostrare in linea con `LocalInlineDialogs`, solo nei test.
