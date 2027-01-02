# MG4 Launcher SWI69 — versioni / changelog

[Italiano](#italiano) · [English](#english)

## Italiano

#### 1.0.4
Correzioni
- I fari accesi si vedono di nuovo sulla figura dell'auto, con la voce «Luci e gomme sulla figura dell'auto» attiva: l'auto segnala solo la luce di posizione, ora basta quella per disegnare i fari
- La temperatura delle gomme, se attivata, si aggiorna anche in marcia (ogni 10 secondi con la home davanti)
- Il grafico dei consumi non si interrompe più a bassa velocità: un punto si disegna da circa 2 km/h (prima solo sopra i 18 km/h). Corretto da rocchellid
- Musica USB: copertine dei brani, quando l'auto le fornisce, e titoli in turco corretti («Çakıl Taşları» invece di «Çakýl Taþlarý», con il launcher in turco)
- Levetta del volante: i codici della rotella del volume non si possono più imparare come avanti o indietro; se erano stati imparati si tolgono da soli

#### 1.0.3
Novità
- Levetta destra del volante di nuovo funzionante: se l'auto non esegue il tasto entro mezzo secondo, avanti, indietro e play/pausa li esegue il launcher sulla sorgente in onda (radio, USB anche «USB 2», Bluetooth, app); mai durante una chiamata, in retromarcia o con Android Auto / CarPlay. La pressione lunga fa un solo salto
- Collegamento con MG4 Radio: se è installata, home e app mostrano la stessa stazione, lo stesso nome, gli stessi loghi e le stesse preferite, e i comandi della home vanno a MG4 Radio; senza MG4 Radio il launcher fa da solo come prima
- Grafico dei consumi (idea e codice di rocchellid), in Impostazioni → Home: scheda «Consumi», nel riquadro dell'auto o nel pannello Media, a scelta (spento di serie). Scala fissa da −10 a 30 kWh/100 km, il recupero in frenata sotto lo zero in verde, riparte da zero a ogni accensione; la potenza si legge solo col grafico acceso e con la home davanti
- Con la chiavetta USB, a destra l'elenco dei brani (titolo e artista o nome del file), con il brano in onda evidenziato: un tocco lo fa suonare
- Barra in basso: nuova voce «Musica nella barra in basso: Sempre / Solo se non è già nella home» (di serie Sempre). Con la seconda, i tasti del clima si distribuiscono su tutta la barra
- Modalità officina comune a tutte le app MG4, in Impostazioni → Sistema: si accende e si spegne da qualsiasi app MG4 o dallo Store e vale per tutte. L'officina del launcher di prima, se era attiva, passa in quella comune
- Il tema giorno/notte deciso dal launcher vale anche per le altre app MG4 (chiave comune «mg4_tema»)

Correzioni
- Loghi: «Aggiorna» svuota anche i loghi trasmessi in DAB salvati nella cartella comune; un logo DAB si salva solo se arriva uguale due volte per la stessa stazione; parole come «radio», «fm», «die» non bastano più per prendere un logo («Radio TEDDY» non prende il logo «radio»); il «#» davanti ai nomi DAB non impedisce più l'abbinamento
- Controllo funzioni: nome della stazione e misure dei tasti non segnano più ✗ appena accesa l'auto (si controllano quando la radio suona e l'orologio è giusto, altrimenti «non controllato»)
- Menu Clima e barra: un tocco su volante o sedili riscaldati arrivato subito dopo un tocco su un altro di questi tasti non viene più eseguito per sbaglio
- Corretto un arresto del launcher con la prova del tema di Halloween.

#### 1.0.2
Novità
- Menu Guida e profili: due tasti nuovi, Abbaglianti automatici e Riconoscimento cartelli, che si possono usare anche in marcia come nell'app originale
- Radio FM: tocco breve su ‹/› = stazione precedente/successiva come prima; pressione lunga = ricerca con il servizio radio dell'auto (il tasto Cerca separato non c'è più)
- Figura dell'auto: luce di stop quando si recupera oltre 2 kW (solo con le luci della figura accese)
- Media e navigazione: nuova voce «Un solo player quando il grande è occupato» (spenta di serie). Con Android Auto nel riquadro mappe, se il player è già nella barra in basso, la striscia della musica sotto la mappa sparisce e la mappa usa tutto il riquadro
- Media e navigazione: nuova voce «Levetta: solo stazioni preferite» (spenta di serie), solo dove i tasti del volante li esegue il launcher: con la radio avanti e indietro passano solo tra le preferite
- Menu Clima: «Solo parabrezza» nel giro del tasto Direzione dell'aria; nuove icone del ricircolo disegnate da rocchellid
- Modalità officina comune con MG4 Store: se lo Store la attiva per tutte le app, anche il launcher entra ed esce da solo
- Media e navigazione: con MG4 Link, nuova voce per mostrare la mappa nel pannello di destra al collegamento di Android Auto (spenta di serie, idea di rocchellid)

Correzioni
- Loghi delle radio: abbinamenti sbagliati tolti in molti paesi; in Portogallo aggiunte le sigle RDS più trasmesse (Observador, Comercial, RUM, Renascença, TSF e altre). Con la sola frequenza, senza nome RDS, la stazione non si può riconoscere e resta senza logo
- Luci sulla figura dell'auto: si vedono solo con l'opzione accesa (prima sembrava invertita)
- Festa del Paese: il paese è lo stesso dei loghi radio, non più la regione di sistema (sulle auto «it-CH» usciva la Svizzera)
- Frecce della temperatura sempre colorate: arancione per alzare, blu per abbassare
- Home: il riquadro delle stazioni non resta più tagliato all'avvio
- Riquadro radio grande: il nome della stazione si vede anche lì, come nella barra in basso, con tutte le dimensioni dei comandi
- Levetta destra: la pressione torna play/pausa (il tasto Home continua a non cambiare mai sorgente né stazione)
- Barra del consumo con «Entrambe»: compare subito all'accensione, anche prima del primo valore
- Retrocamera all'accensione: una R letta per un attimo all'avvio non conta più se non è confermata; il tasto Home riporta sempre il launcher, tranne in R con la telecamera davanti
- Temperature delle gomme: in marcia restano gli ultimi valori validi (al massimo 10 minuti) invece di sparire
- Loghi: l'inizio del nome vale solo su un confine di parola e con un solo candidato; tolti altri abbinamenti tra canali diversi della stessa rete; «Aggiorna» svuota anche la cache dei loghi
- Ripresa dell'audio all'accensione: se la sorgente era in pausa allo spegnimento resta in pausa
- App nel riquadro mappe (ABRP, Waze, Maps): se l'immagine resta ferma in marcia l'app viene rianimata senza riaprirla
- Home: se Android tiene attiva la schermata della prima configurazione a configurazione finita, il launcher torna home predefinita
- Voce Licenza: la riga del copyright riporta il nome dell'app

#### 1.0.1
Novità
- Icone col tema: le app MG4 mostrano di giorno la loro icona chiara e di notte quella scura, e cambiano subito al cambio di tema. Le icone delle app di altri autori restano come sono
- Margini ridotti: nuova opzione in Impostazioni › Aspetto e lingua, spenta di serie. La home riempie meglio lo schermo, senza riquadri tagliati o sovrapposti
- Menu Guida: scegli quali tasti mostrare e in che ordine in Impostazioni › Guida (di serie come prima)
- Radio: un tocco sul riquadro della musica, fuori dai pulsanti, apre MG4 Radio se è installata; stazione e sorgente non cambiano
- MG4 Energia: se sostituisce l'app originale, il launcher la apre direttamente dal riquadro dell'auto, dai tasti e dal menu
- Licenza: nuova voce in Impostazioni › Sistema, con il testo completo della GPL-3.0 leggibile anche senza rete

Correzioni
- Barra: le scorciatoie delle app hanno la stessa misura delle altre icone; con la barra grande la scorciatoia della Radio resta
- Preferiti della radio: scorrono col dito senza far partire una stazione per errore
- Barra laterale SAIC: nascosta solo nelle app esterne, resta nelle app originali
- Rotelle delle impostazioni nella tendina e nell'elenco app più grandi, come nelle altre app MG4
- Telecamera delle frecce: lettura della leva riscritta da capo (idea di lukeet332)
- Controllo funzioni più preciso: retromarcia contata per versione, cambio di nome della stazione non più segnato come cambio di stazione, verifica dell'avvio ripetuta dopo la prima configurazione di Android

#### 1.0.0
Correzioni
- Avvio: tolta la schermata di attesa dei primi secondi. Derivava da MG4Dash e, con entrambe le app installate, può essere la causa del blocco sul logo MG segnalato da due auto. Nei primi secondi ora si vede la schermata di attesa di Android
- Altri launcher: se scegli un altro launcher come home, MG4 Launcher non si rimette al suo posto. Quando ne installi uno nuovo, la domanda di Android su quale usare resta a te. Per tornare a MG4 Launcher: Impostazioni › Sistema › *Usa come home predefinita*
- Accensione con la retromarcia inserita: se il launcher si apre prima che la marcia sia letta, si toglie da davanti alla telecamera
- Avvio sicuro: la schermata della home MG si disattiva solo se Android ha la sua schermata di attesa; altrimenti resta attiva
- Salvavita riscritto: se il launcher si chiude più volte di fila appena aperto, la home MG si riattiva da sola

#### 0.7.5
Novità
- Auto della home rifatta dal modello 3D, con i quattro cerchi (16" nero, Aero 17", Luxury 18", XPower 18") già nell'immagine. Il cerchio scelto cambia subito l'immagine e viene comunicato alle altre app MG4
- Animazione di ricarica per ogni cerchio: si scarica il pacchetto del colore e del cerchio scelti (in Wi-Fi da solo, con i dati dell'auto dopo una conferma). Finché non c'è, si usa quello con il cerchio Aero 17" se è già presente
- Android Auto nel riquadro mappe tramite MG4 Link: con MG4 Link installata e un telefono Android Auto collegato la mappa compare nel riquadro. Voce in Impostazioni › Media e navigazione, accesa di serie. Con CarPlay, senza MG4 Link o se MG4 Link non risponde, il riquadro mostra la musica
- Nuova sezione Suoni: click dei comandi e suono di blocco e sblocco, entrambi spenti di serie. Il blocco delle porte viene solo letto; la voce «Blocco e sblocco» compare solo se l'auto ne comunica lo stato. Nessun suono in chiamata, il blocco e lo sblocco suonano solo ad auto ferma (contributo di lukeet332, PR #73: grazie!)
- Gesti più fluidi: le pagine e la tendina dall'alto seguono il dito (contributo di lukeet332, PR #72: grazie!)
- MG4 Store dentro il launcher sempre aggiornato all'ultima versione disponibile

Correzioni
- Profili di guida: un profilo automatico (accensione o telefono) non cambia ACC e TJA in marcia; il cambio arriva alla prima sosta in P, se il profilo è ancora quello attivo. Dai profili scelti a mano e dal pulsante del gruppo Guida resta immediato, mai in retromarcia
- Tasto 360: apre solo la telecamera scelta in Impostazioni › Auto › Telecamera. Se l'app scelta non si apre compare un avviso, senza aprire la telecamera originale al suo posto
- Retromarcia: i codici di marcia fuori da P, R, N e D non vengono più presi per una marcia; una retromarcia inserita subito dopo un'altra viene gestita come nuova; la telecamera chiusa dall'auto dopo la retromarcia non viene più contata alla retromarcia successiva; ricontrollo più affidabile quando l'auto chiude e riapre la telecamera
- Sicurezza della telecamera: la riparazione «una volta per accensione» segue la vera accensione dell'auto e non si ripete se il launcher si riavvia
- Stabilità: ricostruzione della home più sicura con la telecamera delle frecce attiva

#### 0.7.4
Novità
- Android Auto e CarPlay: con il telefono collegato il riquadro di destra passa da solo alla musica (copertina, brano, barra di avanzamento e comandi), salvo che sia già stata scelta una scheda. Il tutto schermo si apre dall'icona nella barra o dalla scheda in alto. Android Auto e CarPlay dentro il riquadro mappe sono nascosti in questa versione
- Assistenza alla guida: ACC e TJA si possono cambiare anche in marcia, dal pulsante e dai profili. In retromarcia il cambio non è permesso; dopo il comando si rilegge il valore e il pulsante mostra quello vero
- Icona del launcher in versione scura e chiara, come le altre app MG4

Sicurezza
- Telecamera: una retromarcia vale «con risposta» se compare una telecamera qualsiasi, anche come finestra sopra le altre app (MG4 Camera Mod, MG4 Vista) o con l'avviso «telecamere aperte» del sistema. Si passa a Originale solo se per due retromarce lunghe di fila non compare nessuna telecamera
- Telecamera: se un'app 360 rispegne la telecamera originale dopo una riattivazione, il launcher non la riattiva più e mostra un avviso una volta; si riprova cambiando la scelta in Impostazioni › Auto o togliendo l'app. «Originale» scelta in automatico dalla versione precedente torna Automatica
- Retromarcia: quando l'auto chiude la telecamera il launcher torna davanti senza essere tolto di nuovo, anche se la marcia letta è ancora R per un attimo

Correzioni
- Il launcher non si chiude più quando l'auto aggiorna l'ora
- Musica: con Android Auto la barra del brano avanza anche quando il telefono manda sempre la posizione zero
- Tema giorno/notte: controllo ogni 10 s, al massimo un cambio al minuto; galleria sotto 10 lux per 20 s, uscita sopra 100 lux per 5 s

#### 0.7.3
Sicurezza
- Retromarcia: il launcher non apre e non forza mai una telecamera. In R la gestisce l'auto con la telecamera originale (EVS) oppure l'app esterna scelta (MG4 Vista, MG4 Camera Mod, DriveHub). In R, nei 3 s dopo e finché è davanti una telecamera (anche annunciata dal sistema) il launcher non si mette davanti e non apre app; fuori dalla R il tasto Home porta sempre al launcher. Tolta la rete di sicurezza delle versioni 0.6.9–0.7.2
- La retromarcia finisce solo con una marcia letta davvero: una lettura non valida del servizio dell'auto non la fa finire
- Telecamera: una sola scelta per la retromarcia e il tasto 360 in Impostazioni › Auto (Automatica di serie, Originale, app esterne installate; «Altra app…» e «Nascosto» solo per il tasto 360). Con Originale la telecamera originale viene riattivata anche se è installata un'app esterna
- Sicurezza della telecamera: all'accensione e in P, a veicolo fermo e senza telecamere aperte, controlla che la telecamera sia pronta. Riattiva le parti spente dell'originale o ne fa ripartire il servizio senza aprire né chiudere le telecamere, una volta per accensione; se l'app esterna non compare per due retromarce di fila passa a Originale con un avviso. Interruttore «Ripara la telecamera da sola», stato e ultime riparazioni in Impostazioni › Auto, voce nel Controllo funzioni

Novità
- Temi stagionali, ognuno nel suo periodo e con il suo interruttore: Natale, Capodanno (fuochi d'artificio e anno nuovo), San Valentino, Carnevale, Pasqua (data calcolata), Halloween e festa nazionale del paese del sistema. Impostazioni › Aspetto e lingua › Temi delle feste, con «Prova» per 10 s e «Animazione che scende»
- Finestra delle novità con testi più brevi e un tono professionale

Correzioni
- Impostazioni › Aspetto e lingua non chiude più il launcher
- CarPlay e Android Auto nel riquadro: nessuna banda vuota lilla o nera sopra la mappa. Le bande si cercano anche dentro il rettangolo del video; una misura nuova vale solo se due letture di fila coincidono; al cambio CarPlay ↔ Android Auto o di telefono la misura riparte

#### 0.7.2
Sicurezza
- Retromarcia: la rete di sicurezza non si arrende più dopo 3 tentativi. Finché la leva è in R e davanti non c'è una telecamera, il launcher si toglie da davanti ogni mezzo secondo e la telecamera si richiede (al massimo ogni 2 s, perché la retrocamera originale ci mette qualche secondo), anche se Android rimette davanti il launcher (all'accensione) o un'altra app (CarPlay, Android Auto, home MG). Il launcher che torna davanti in R si toglie subito. La telecamera delle frecce si chiude appena arriva la R e non si apre in R
- Aggiornamenti: l'APK scaricato deve avere lo sha256 scritto in latest.json, altrimenti non si installa

Novità
- CarPlay e Android Auto nel riquadro mappe prendono la forma dell'immagine: la mappa sta in alto, intera, senza bande, tagli né deformazioni; sotto c'è una striscia con la musica (copertina o logo, titolo, indietro / play / avanti) e l'interruttore Mappa/Media. Se l'immagine è meno larga, la mappa usa tutta l'altezza con bande ai lati. Le app di navigazione restano a riquadro intero
- La parte utile si misura meglio: dal video di sistema e, se non torna, dai pixel (la fascia vuota in alto non si vede più). Finché non è misurata compare «Collegamento…», mai la fascia vuota. MG4Link riconosciuto e misura passata a MG4Link
- La voce si chiama «Android Auto / CarPlay nel riquadro mappe»; tolta la scelta Riempi / Intera / Allarga (non serve più)
- Tema delle feste (Impostazioni → Aspetto e lingua): Automatico di serie, dall'8 dicembre al 6 gennaio. Lucine sui pannelli, neve che scende (si ferma in marcia sopra i 5 km/h, in chiamata e in retromarcia), neve sul tetto dell'auto, alberello, barra della batteria a righe, bordo dorato, «Buone feste»
- Gesti: «Scorrimento dall'alto al centro» può aprire il clima (MG4 Clima o l'app Clima originale); ai lati resta la tendina. Vale anche sopra CarPlay e Android Auto a tutto schermo

Correzioni
- Tendina dall'alto: il riquadro Wi-Fi non sparisce più se il comando non riesce (si aprono le impostazioni Wi-Fi). Nessun riquadro sparisce per un errore
- Tendina dall'alto che a volte non scendeva: zona di partenza più alta sulla home, scorrimento breve accettato, gesto rimesso dopo un pannello di sistema; l'angolo della spia resta libero solo lì
- Barra laterale SAIC: con «Nascondi sempre il dock di sistema» resta nel launcher originale; il valore scritto da altre app si conserva
- Tema giorno/notte: segue i fari in circa 5 s (prima più di un minuto), un solo passaggio all'alba e al tramonto, all'avvio parte dal tema dell'ultimo viaggio senza lampeggi, e se l'auto cambia il tema da sola il launcher non lo ribalta
- Diagnostica: navigatore «auto» e «telefono» non più segnati come app mancanti, permessi spiegati quando il launcher è installato come app normale, telecamera spenta da MG4 Camera Mod non più segnata come errore, errori 502 del ponte dei log non più segnati come errore
- Studio in sola lettura del quadro strumenti (schermi, zona libera, pagina, servizi dell'auto e di AllGo): solo log, niente disegnato sul quadro
- Log più puliti (permesso dei sensori delle gomme negato scritto una volta sola); compilazione: il CLAUDE.md dice da dove prendere MG4 Store; tolto un test che non valeva per questa variante

#### 0.7.1
Sicurezza
- Il launcher non si mette più sopra la telecamera della retromarcia, neanche all'accensione con la R già inserita. Non viene davanti e non apre nessuna app mentre la leva è in R, nei 3 s dopo, quando il sistema ha annunciato la retrocamera (EVS a volte ci mette quasi 5 s) o con una telecamera davanti (MG4 Vista, telecamera originale, app 360 di altri). Solo i comandi toccati dall'utente funzionano fuori dalla R. Un solo elenco delle telecamere per tutto il launcher
- Rete di sicurezza: se la telecamera originale aperta resta sotto il launcher, il launcher si toglie da davanti e la riapre (al massimo 3 volte). Con un'app 360 installata aspetta 1,5 s in più, così non si aprono due telecamere una sopra l'altra
- Nuovo controllo «Telecamera mai coperta dal launcher» nella diagnostica

Novità
- Riquadro mappe: CarPlay e Android Auto lo riempiono senza bande (modo «Riempi», di serie; si taglia a destra, la colonna di sinistra resta intera). In Media e navigazione → «Adattamento nel riquadro» si può scegliere anche «Intera» (si vede tutto, con bande) o «Allarga». Regolazioni da remoto con releases/riquadro.json
- Il profilo all'accensione (o del telefono) si applica anche in marcia, per le voci che l'app originale permette in marcia. Le altre (Custom, ACC/TJA) partono da sole alla prima sosta in P. Piccolo avviso in alto
- Home: «Temperatura delle gomme» sotto la pressione, nuova voce spenta di serie

Correzioni
- CarPlay: la barra del brano non torna più a zero (Spotify)
- Menu SAIC a sinistra rimasto aperto con la tendina: si chiude con il comando del sistema
- Diagnostica: aggiornamento letto all'ultimo tentativo riuscito, dock nascosto anche con il valore di un'altra app, ritorni nella home senza contare la ripresa all'accensione (che non cambia più la stazione se la radio è già in onda), DELETE_PACKAGES facoltativo con la spiegazione, app rapide non apribili segnalate nelle impostazioni
- Riavvii: una sola riga per il motivo dell'avvio e il riassunto dei programmi chiusi negli ultimi 10 minuti

#### 0.7.0
Correzioni
- CarPlay e Android Auto nel riquadro mappe: niente più fascia vuota in alto né zona nera; il video riempie il riquadro partendo dall'angolo in alto a sinistra e i tocchi arrivano nel punto giusto
- Pulsante «a tutto schermo» del riquadro spostato in basso a destra (prima lo copriva la fila Bluetooth/Wi-Fi)
- Riquadro al collegamento del telefono: niente più ritorni a tutto schermo per sbaglio dopo 6 secondi; se non parte, il log dice il motivo
- Retromarcia: la telecamera di riserva arriva dopo 1,5 secondi (se il sistema ha già annunciato la sua, si aspetta quella: niente doppie aperture). A fine retromarcia torna l'app di prima, anche CarPlay
- Log del riquadro più puliti: una riga solo quando la misura è ferma
- Diagnostica: il permesso per i dati di energia dell'auto non risulta più mancante
- Scatola nera: motivo dell'avvio, nome del programma che si chiude e registro del kernel più lungo

Novità
- Icona della ricarica wireless accanto a Bluetooth e Wi-Fi (home e tendina dall'alto): compare da sola quando il telefono si carica o c'è un avviso, mai sulle auto senza il piatto
- Nuova opzione, spenta di serie: nel riquadro mostra solo la mappa, senza la barra di CarPlay
- Navigatore predefinito: in «Altra app…» anche le app CarPlay / Android Auto (come MG4CPlay) e «Mostra tutte le app»
- Nuova voce «Debug ADB» in Impostazioni → Sistema, con l'app MG4 ADB
- Icone, X e ingranaggio con lo stesso stile in tutto il launcher

#### 0.6.9
Correzioni
- CarPlay e Android Auto al collegamento del telefono: se la proiezione è già partita nel riquadro mappe non viene più chiusa e riaperta a tutto schermo
- Android Auto nel riquadro mappe: il launcher misura dove arriva davvero il video e lo rimette al suo posto
- Retromarcia: se dopo 3 secondi non compare nessuna telecamera, il launcher apre quella originale
- Menu rapido della barra di sistema: il launcher non lo fa più richiudere con le sue azioni automatiche
- Scatola nera: le voci di Android di un avvio precedente sono segnate e si rileggono 2 minuti dopo l'avvio

Novità
- Gesti accesi per tutti: scorrimento dal bordo basso (anche sopra Android Auto e CarPlay), tendina dall'alto e menu rapido dal bordo sinistro. Si spengono da Impostazioni → Gesti
- Nuova opzione, spenta di serie (Impostazioni → Auto): icona della ricarica wireless del telefono, solo sulle auto con il caricatore
- Studio della SystemUI in sola lettura più preciso (finestre lette con dumpsys, stato del bootloader)

#### 0.6.8
Correzioni
- CarPlay e Android Auto nel riquadro mappe interi, senza tagli; «Apri a tutto schermo» non lascia più lo schermo nero
- Le app aperte restano davanti: Indietro e gesti non spariscono più sopra le app
- Scatola nera: dopo un riavvio inatteso riporta anche la causa salvata da Android; riavvii in marcia classificati meglio
- Telecamera delle frecce più stabile (grazie a lukeet332)

Novità
- Nuova opzione: CarPlay o Android Auto nel riquadro mappe quando colleghi il telefono (spenta di serie)
- Tasto 360: scegli quale app apre (Automatica, 360 originale, MG4 Vista e le altre app 360)
- Studi in sola lettura (finestrini, schermata clima, SystemUI) per preparare le prossime versioni

#### 0.6.7
Correzioni
- Elenco delle stazioni e ricerca FM sistemati

#### 0.6.6
Correzioni
- Il tasto Home non cambia più la stazione: corretto l'apprendimento dei tasti al volante

#### 0.6.5
Correzioni
- Il tasto Home non cambia più la stazione radio

Novità
- Icona nuova
- Luci e gomme sulla figura dell'auto (da accendere in Impostazioni)

#### 0.6.4
Correzioni
- Il dock di sistema non compare più quando apri la tendina
- Riavvii segnalati solo quando succedono davvero
- Telecamera delle frecce anche con MG4 Vista
- Meno chiamate alla radio, più stabilità
- Android Auto e CarPlay nel riquadro mappe senza deformazioni né tagli

#### 0.6.3
- Loghi, preferiti ed elenco DAB in una cartella comune con MG4 Radio
- Il tasto Radio apre MG4 Radio quando è attiva

#### 0.6.2
Correzioni
- La tendina non apre più il menu laterale di sistema
- Aggiornamenti e pacchetti: subito in Wi-Fi, con i dati dell'auto chiede prima

#### 0.6.1
Correzioni
- Meteo più affidabile: chiede la posizione approssimata quando serve
- Scatola nera senza falsi allarmi a auto ferma

#### 0.6.0
Correzioni
- **Scatola nera**: niente più falsi "riavvii inattesi". Uno spegnimento normale resta normale anche se Android scrive
  ancora qualche riga dopo; il rapporto automatico parte solo con un indizio vero (crash del sistema, o auto accesa
  nell'ultima riga). Le chiamate alla radio si scrivono solo quando cambia qualcosa, più un riassunto al minuto; nei
  file e nei log non ci sono più caratteri vuoti.
- Controllo funzioni: niente ✗ per errori di altri (crash della versione di prima, app 360 senza anteprima, internet
  assente, app rapide disinstallate, tasti del volante non premuti).

Novità
- **Tendina dall'alto nuova**: ora, data, meteo, icone di stato, luminosità grande e 8 riquadri (Wi-Fi, Bluetooth, dati
  mobili, hotspot, tema notte, gesto dal bordo, voce del navigatore, spegni schermo). Tocco = accende/spegne, pressione
  lunga = impostazioni. Quali e in che ordine si sceglie in Gesti; segue il dito quando la apri.
- **Meteo** accanto alla temperatura esterna, con una parola ("poco nuvoloso", "rischio ghiaccio"…). Dall'app meteo di
  serie, se c'è, o da Open-Meteo con una posizione approssimata che non si salva; gelo e caldo anche senza internet. Si
  spegne in Home.
- **Menu Clima a 8 tasti**: AUTO, A/C, ricircolo, direzione dell'aria, sbrinamento, lunotto, sbrinamento rapido e il
  tasto per aprire il clima.
- **Pulsanti sotto l'auto e voci del gruppo Guida**: scegli quali mostrare e in che ordine (trascinando). Nascosti tutti
  i pulsanti, l'auto prende lo spazio.

#### 0.5.4
Correzioni
- Il launcher non va più in crash all'accensione, prima dello sblocco (succedeva tre volte a ogni avvio dalla 0.5.0).
- **Scatola nera**: il launcher tiene gli ultimi eventi in una piccola memoria (al massimo 128 kB). Dopo un riavvio
  inatteso dell'infotainment manda da solo cosa è successo prima (solo con "Invio automatico dei log" acceso). Nella
  diagnostica c'è la nuova sezione "Avvio precedente".
- I crash di prima di un riavvio restano nel log (il buffer dei crash si legge per tempo, non più per numero di righe).
- La voce **Navigatore predefinito** è di nuovo proporzionata (pulsanti sotto il testo). Lo stesso per "Il tasto 360
  apre", "Riquadro accanto al clima" e "Modalità officina".
- Diagnostica senza falsi errori nei permessi: quelli di app non installate, quelli che il firmware non ha e quelli
  facoltativi non contano.

#### 0.5.3
- **Riscaldamento intelligente della batteria anche in marcia**, come nell'app originale (issue SWI68 #37, grazie a
  **confor1max**). Stato riletto prima del comando e dopo 2 s; se l'auto non lo accetta, il messaggio lo dice. Quando è
  acceso il pulsante è tutto **rosso** (barra di ricarica, gruppo Guida, menu rapido) e sul pulsante Guida c'è un
  puntino rosso. Nuovo tasto nel **menu rapido**.
- **Telecamera degli indicatori nel riquadro auto** (PR SWI68 #56 di **lukeet332**, grazie!): con la freccia il riquadro
  dell'auto sfuma nella telecamera laterale dell'app 360 e poi torna. Spenta di serie (Impostazioni → Home); la voce
  compare solo se c'è l'app 360 con l'anteprima (MG4 360 di **jamakr4**, solo per interoperabilità: nessun codice
  copiato). La telecamera originale non viene mai toccata. Nuova riga nel Controllo funzioni.
- Allineata alle altre versioni (Controllo funzioni, testi).

#### 0.5.2
- Allineata alle altre versioni: il gesto dal bordo basso resta spento per chi l'aveva spento a mano (si accende di
  serie solo per chi non l'aveva mai scelto); in Media e navigazione torna la voce "Cartella loghi personali".

#### 0.5.1
- **Gesto dal bordo basso acceso per tutti**, anche per chi aggiorna, con un avviso nelle novità che dice come
  spegnerlo (Impostazioni → Gesti). Con MG4 Swipe attiva resta spento da solo.
- Il popup delle novità mostra quelle di questa versione.

#### 0.5.0
Correzioni
- **Radio sopra CarPlay e stazione che cambia** (issue #7 e #8): la sorgente salvata riparte solo con l'auto accesa
  davvero, **una volta per viaggio**, mai sopra CarPlay o Android Auto; il tasto Home non tocca più la sorgente né la
  stazione. Se l'infotainment si sveglia da solo con l'auto spenta non parte niente. Nuova opzione "Riprendi l'audio
  all'accensione".
- Il chip **CarPlay/Android Auto** tra le sorgenti passa solo l'audio, senza aprire la schermata.
- **App nel riquadro mappe**: i tocchi comandano l'app, un pulsante la apre a tutto schermo, l'app resta viva e se salta
  a tutto schermo il riquadro si chiude.
- Retromarcia: la telecamera ha 6 s per aprirsi; DriveHub Kamera conta come app 360.
- Controllo funzioni: la riga "Log" guarda l'ultimo invio vero.

Novità
- **Sezione Guida** e gruppo Guida: modalità di guida e recupero (anche in marcia), voci Custom, risposta del pedale
  del freno (prima "Pedale freno").
- **Profili di guida** (fino a 5): all'accensione, col telefono o a mano; esporta/importa su file.
- **App rapide** accanto a Mappa/Media: da 0 a 3.
- **Riscaldamento della batteria** anche nel gruppo Guida (facoltativo, nel colore caldo quando è acceso).
- **Gesto dal bordo basso** come MG4 Swipe, sopra qualunque app, anche senza il servizio di accessibilità; acceso di
  serie sulle nuove installazioni.
- Idee prese da **MG4 Control** di **SliDeeN** e da **MG4 Swipe** di **Tommasov**.
- Grazie a chi ha segnalato: **danieldiogo70** e **hojnikb**.

#### 0.4.9
- **Riscaldamento intelligente della batteria**: prima il launcher lo mostrava al contrario (risultava attivo quando era
  spento). Ora lo stato è giusto e l'interruttore funziona. Il launcher non lo accende mai da solo: solo quando lo chiedi tu.
- **Tema automatico deciso dal sole**: di giorno resta chiaro anche con i fari accesi; col sole basso i fari accesi
  anticipano la notte; dopo il tramonto è scuro. In galleria diventa scuro e torna chiaro all'uscita.
- **Android Auto nel riquadro mappe** (Media e navigazione): Spento, dal launcher, oppure con **MG4Link** (grazie a
  **lukeet332**). Un tocco lo apre a tutto schermo; mai durante una chiamata o in retromarcia.
- **Navigatore in finestra**: se il navigatore esce dal riquadro e va a tutto schermo da solo, il launcher chiude il
  riquadro, spegne l'opzione per quell'app e lo dice con un messaggio.
- **Menu Clima** nei colori del launcher (chiari di giorno, scuri di notte, non più blu) e tutto dentro il riquadro.
- **Tendina dall'alto**: Wi-Fi, Bluetooth, hotspot e dati mobili, se l'auto li lascia comandare.
- **Telecamera 360**: se c'è un'altra app 360 (MG4 360, MG4 Camera Mod) il launcher non tocca più la telecamera originale.
- **Controllo funzioni**: temperatura interna e fari che l'auto non fornisce, e l'assenza di internet, non contano più come errori.
- **Pulsante "Riscald. batteria"** tra i pulsanti di ricarica della home: ora accende e spegne (solo ad auto ferma).
- Barra del tempo che avanza anche con **Spotify**; **MG4Link** nell'elenco delle app quando è installato.
- Invio dei log più paziente con la connessione lenta; radio all'accensione che aspetta davvero il sintonizzatore pronto.
- Grazie a chi ha segnalato: **hojnikb** e **lukeet332**.

#### 0.4.8
- **Impostazioni riordinate in 8 sezioni**: Auto, Home, Barra in basso, Ricarica, Media e navigazione, Gesti, Aspetto e
  lingua, Sistema. Prove, simulazioni, diagnostica e log stanno in **Sistema → Prove e diagnostica**.
- **Gesti dal bordo**: dal bordo basso, a sinistra torni indietro, a destra torni al launcher (o all'app scelta);
  pulsante **Indietro galleggiante**; **menu rapido** dal bordo sinistro (launcher come home, tema, LKA, One Pedal,
  Spegni la vettura). Tutto facoltativo.
- **Tendina dall'alto** del launcher, con la luminosità dello schermo e il volume della voce del navigatore.
- **LKA e One Pedal** si cambiano anche in marcia, come nell'app originale.
- **Riscaldamento intelligente della batteria** in Impostazioni → Ricarica (solo ad auto ferma).
- **Niente più domanda "Sempre / Solo questa volta"** dopo l'installazione o l'aggiornamento di un'app.
- **Tema**: lo decide il launcher e il sistema lo segue (anche Store, MG4 Clima e le app originali); non torna più in
  notte da solo.
- **Radio all'accensione**: con Android Auto o CarPlay come ultima sorgente si aspetta il telefono, senza far partire la
  radio sotto.
- **Animazione di ricarica**: il flusso verde solo quando passa corrente; con la ricarica programmata compare l'ora di
  inizio.
- **Riquadro media**: niente sorgente ripetuta, artista e album più grandi, nuova sorgente **App in riproduzione**
  (Spotify, YouTube Music…).
- **Frecce della temperatura colorate** (a scelta, accese di serie).
- **Nomi radio illeggibili** sistemati.
- La telecamera 360 originale torna sempre disponibile se un'altra app l'aveva spenta.
- Il tasto 360 apre davvero MG4 360 o l'app scelta (prima apriva sempre la 360 originale).
- **Coda dei log** che non si blocca più.
- Prova dei fari nel Controllo funzioni: senza fari accesi risulta "non provato", non un errore.
- Grazie a chi ha segnalato: **Bootino**, **confor1max**, **Nickous** e **HeliosXenon**.

#### 0.4.7
- Invio dei log più sicuro (tramite server ponte).
- Diagnostica completa nelle impostazioni, e automatica una volta dopo ogni aggiornamento (a scelta, solo letture).
- Controllo funzioni più preciso dopo l'accensione: "in attesa" invece di un errore finché i servizi non sono pronti.
- Barre di sistema a posto durante le chiamate (grazie a lukeet332).
- Copertina con CarPlay più affidabile.
- Consumo istantaneo accanto alla batteria (a scelta: Batteria, Consumo istantaneo o Entrambi).
- Riavvio del dongle più prudente durante la riproduzione e le chiamate.

#### 0.4.6
- Android Auto, chiavetta USB e radio regolari all'accensione (il riavvio del dongle interviene solo con un dongle vero).
- Spegni la vettura dalle impostazioni (solo in P, ricontrollata prima del comando).
- Riquadro auto nascondibile.
- Navigatore in finestra nel pannello mappe (sperimentale, se il navigatore lo permette).
- Animazione di ricarica: pulsante Simula ricarica, preparazione molto più veloce e log inviato da solo alla prima ricarica.
- Android Auto e CarPlay tra le sorgenti quando il telefono è collegato, con titolo e artista (e copertina, se trovata).
- Testi del brano e della stazione più grandi.
- Scorri in su per tornare (facoltativo).
- Tendina dall'alto a schermo intero (facoltativa).
- Scegli i 5 pulsanti della barra di ricarica.
- Tema scuro quando i fari sono accesi (a scelta); tema scelto a mano che non torna più indietro.
- Tasti avanti/indietro al volante.
- Direzione dell'aria, sbrinamento e lunotto nel menu Clima (grazie a sommistica).
- Niente più falso errore delle stazioni.

#### 0.4.5
- **Animazione di ricarica**: ora parte anche con lo schermo acceso e l'auto ferma in P. Prima la 0.4.4 scambiava il
  quadro acceso per READY e la teneva sempre ferma. READY ora si legge dal suo segnale vero (SENSOR_EPTRDY):
  l'animazione si ferma solo in READY, in movimento o con una marcia diversa da P.
- **Cavo inserito**: se la presa dice "staccato" ma lo stato di ricarica dice "cavo attaccato", vale il cavo
  attaccato (il disaccordo finisce nel log).
- Controllo funzioni: nuova prova "READY letto". Testi controllati in tutte le 8 lingue.

#### 0.4.4
- **Disinstallazione sicura**: "Disinstalla" riaccende la home originale MG, controlla che sia davvero attiva e solo
  dopo toglie il launcher; mentre la conferma è a schermo il launcher non la rispegne più. Anche aprendo le impostazioni
  di Android la home MG si riaccende in anticipo. Per chi è già rimasto su "Smartphone starting" c'è la piccola app
  **MG4 Ripristino Home** (link in cima a questa pagina), valida per tutte le versioni.
- **Tema giorno/notte di tutto il sistema**: lo decide il launcher (scelta manuale, fari, alba/tramonto) e lo scrive
  nel sistema come fanno le app MG (SKIN_THEME_CONFIG): Clima, app MG e tendina seguono da sole.
- **Nuova home**, uguale alla versione SWI68: Mappa/Media in basso prima dei preferiti, FM/DAB sotto Radio, pulsanti
  delle sorgenti più grandi; CarPlay e Android Auto solo nella barra in basso con la loro icona originale.
- **Elenco delle stazioni** più leggibile e più in alto; la radio non manda l'elenco completo, quindi il launcher lo
  costruisce con le stazioni FM e DAB ascoltate e con le ricerche; se è vuoto si vedono i preferiti.
- **Auto disegnata dal modello 3D** e **animazione di ricarica** quando colleghi il cavo (aggancio, in carica, carica
  finita, sgancio). Il pacchetto del colore scelto si scarica da solo; si può disattivare nelle impostazioni.
- **MG4 Store incluso**: alla prima accensione si installa da solo se manca, poi si aggiorna per conto suo.
- **Sorgenti audio a scelta** e **app di navigazione a scelta** (anche Google Maps, Waze, ABRP...).
- **Radio all'accensione** più affidabile: aspetta che il sintonizzatore sia pronto (fino a circa un minuto).
- **Ritorno dopo la retromarcia**: riporta davanti la finestra già aperta, senza riaprire altri launcher né riavviare
  le app (issue #2).
- **Impostazioni**: cambiando un'opzione la pagina resta dov'era, anche dopo una pausa lunga.
- **Disinstallare le app**: pressione lunga sull'icona di un'app installata da te → "Disinstalla", con conferma.
- **Animazione di ricarica**: se il pacchetto cambia su GitHub, si riscarica da solo (controllo ogni 12 ore).
- Controllo funzioni con le prove "tema di sistema", "fari" e "animazione di ricarica".
- L'opzione "Ordine in alto" della 0.4.3 non serve più ed è stata tolta.

#### 0.4.3
- **Tema giorno/notte**: se l'auto dice sempre «giorno» o sempre «notte» per 12 ore contro la posizione del sole, il
  launcher non la segue più e usa i fari, poi alba e tramonto. La scelta manuale resta prioritaria.
- **Seconda porta USB**: USB 1 e USB 2 sono sorgenti separate. Con la USB 2 in riproduzione avanti e indietro al
  volante cambiano il brano anche quando la musica è partita dall'app Media originale.
- **Bluetooth all'accensione**: il launcher aspetta che il telefono si ricolleghi (al massimo 30 secondi) prima di
  far partire la musica.
- **Elenco stazioni**: si aggiorna tornando alla home e quando l'app Radio finisce una ricerca; se è vuoto mostra i
  preferiti.
- **Riquadro sotto la stazione**: a scelta musica (come prima), preferiti del telefono (fino a 6, chiamata con un
  tocco) o scorciatoie alle app.
- **Ordine in alto**: nuova opzione in Home, «Sorgenti, poi Mappa/Media» oppure «Mappa/Media, poi Sorgenti».
- **FM/DAB**: il selettore torna accanto ai comandi, più grande.
- **Temperatura interna**: Automatico/Mostra/Nascondi; se l'auto non la fornisce l'opzione si nasconde da sola.
- **Controllo funzioni** in Impostazioni › Sistema: prova in sola lettura cosa funziona su questa auto, con il
  pulsante «Invia log». Dopo ogni aggiornamento gira da solo, senza mostrare niente.
- **Stabilità**: corretto un blocco quando un'app scelta non c'è più (pulsante in alto a destra e tasto 360).

#### 0.4.2
- **Tema giorno/notte**: ora cambia da solo anche sulla SWI69. Segue l'auto quando il sistema cambia davvero tema,
  altrimenti i fari accesi in automatico oppure alba e tramonto. Aspetta 60 secondi prima di cambiare, così non
  lampeggia in galleria. La scelta manuale Giorno/Notte resta.
- **Spia fendinebbia di sistema**: l'angolo in alto a sinistra dove la SystemUI disegna la spia resta libero, con la
  misura presa dalla finestra vera.
- **Retromarcia**: finita la retromarcia si torna da soli a CarPlay, Android Auto (anche da box) o all'app di prima.
  Si può spegnere in Avvio e app.
- **Audio**: all'accensione riparte l'ultima sorgente usata. Radio e Bluetooth partono in modo affidabile, con nuovi
  tentativi automatici; nel Bluetooth funzionano play, pausa, avanti e indietro, con titolo, artista e copertina se il
  telefono li manda.
- **Card media**: la scelta FM/DAB è sotto il pulsante Radio e compare solo con la radio.
- **Home**: temperatura esterna più compatta a sinistra, temperatura interna di nuovo come opzione ("--" se l'auto non
  la fornisce), fari accesi sull'auto disegnata, pressione gomme più grande, animazione più fluida verso la schermata App.
- **Telecamera 360**: tutte le icone diventano la scritta "360°"; Video USB ha l'icona della pellicola.
- **Nuove impostazioni**: riscaldamento sedili e volante (Automatico/Mostra/Nascondi, con i comandi dell'app clima
  originale), limite di ricarica (Automatico/Mostra/Nascondi), pulsante in alto a destra (CarPlay/Android Auto, un'app,
  nessuno).
- **Ricarica programmata**: nuovo pulsante nella barra di ricarica, con gli stessi comandi della Gestione ricarica
  dell'app Energia (spenta, dalle–alle, fino al limite, cambio degli orari). Compare solo se l'auto la supporta.
- **Aggiornamenti e avvisi**: controllo automatico, pulsante Aggiorna anche fuori dalle impostazioni, avvisi importanti
  da remoto.

#### 0.4.1
- **Sblocca presa di ricarica**: come l'app originale, lo sblocco parte solo se la presa è bloccata; se è già sbloccata
  il pulsante lo dice e non invia niente.
- **Diagnostica**: corretta la riga del pulsante di sistema del fendinebbia.

#### 0.4.0
- **Sblocca presa di ricarica**: nuovo pulsante sempre visibile nella barra di ricarica (con conferma; mostra lo stato
  Bloccata/Sbloccata e, se l'auto non l'ha ancora comunicato, spiega il motivo).
- **Tasto Home dell'auto (da verificare in auto)**: il tasto Home toccato dalle impostazioni dell'auto riporta alla home.
- **Unità di distanza**: nuova opzione "Unità distanza" (Automatica/km/miglia); con l'auto in miglia, autonomia e
  distanze si convertono automaticamente.
- **Tasto Home**: con il launcher in primo piano chiude ora tutti i popup aperti (Clima, Comfort, app, impostazioni...).
- **Tema giorno/notte**: il cambio automatico segue il segnale dell'auto; se avviene mentre il launcher non è in
  primo piano, viene recuperato al ritorno.
- **Loghi radio (RDS/DAB)**: nuovo ordine di scelta: RDS/DAB → lingua e regione d'accordo → fuso orario → regione
  da sola (poi lingua, poi IT); la scelta manuale resta sempre prioritaria.
- **Android Auto/CarPlay**: pulsante "Apri" molto più grande, e tutto il riquadro è ora toccabile per avviare la
  proiezione.
- **Tasto 360**: nuova opzione nelle impostazioni per scegliere cosa apre il tasto della telecamera 360 (originale,
  MG4 360 se installata, un'altra app a scelta, oppure nascosto se l'auto non ha il 360).
- **Senza internet**: pausa crescente tra i tentativi (loghi, aggiornamenti, invio log) con un'unica riga di
  diagnostica "offline"; meno scritture ripetute nel log quando la home risulta la prima configurazione di Android.
- **Icone del clima**: nuove icone in stile ISO nella barra e nei popup Clima/Comfort (icona del ricircolo con lo
  stato reale: interno/automatico/esterno), stato riconoscibile a colpo d'occhio, misure aggiornate per barra
  normale e grande, giorno e notte.
- **Impostazioni**: riorganizzate in più sezioni (come nella versione SWI68): Auto, Casa, Barra e pulsanti, Loghi,
  Aspetto, Avvio e app, Sistema. Le impostazioni già salvate non vengono perse; le voci non disponibili su questa
  auto si nascondono da sole.

#### 0.3.11
- **Riavvio del dongle CarPlay/AA**: non resetta più i telefoni collegati col cavo (iPhone, Android Auto). Interviene
  solo sui dongle wireless riconosciuti dal nome (es. smartlinkBox, OKBox, AAWireless, SmartBox, AutoKit) o già visti
  in una sessione con il nome del dongle; i dongle CarPlay che si presentano come iPhone vengono riconosciuti dopo la
  prima sessione. Con un telefono collegato la porta USB non si tocca. Nel log c'è il motivo di ogni esclusione.
- **Velocità**: il launcher si concede il permesso della velocità; se l'auto non lo concede non la rilegge più e lo
  scrive una sola volta nel log.
- **Certificati**: aggiunte le radici USERTrust ECC e Sectigo R46/E46 (oltre a USERTrust RSA) per loghi, aggiornamenti
  e invio dei log; nel log c'è la causa precisa degli errori di connessione.
- **Prima configurazione di Android**: se la home risulta la procedura di prima configurazione, il launcher la
  riconosce, scrive nel log lo stato della configurazione e non la tratta come la home MG.
- **Log**: nessun invio da telefoni, emulatori o firmware non riconosciuti.

#### 0.3.10
- **Schermata App**: dimensione separata per icone e testo (più grandi), da scegliere nelle impostazioni.
- **Dongle**: il log registra se il dongle ricompare dopo il reset.
- **Certificati**: aggiunta la radice di sicurezza USERTrust RSA (Sectigo) per le connessioni a GitHub.

#### 0.3.9
- **Avvio sicuro**: il launcher diventa la home del sistema e parte sempre all'accensione e col tasto Home. Si disattiva
  solo la schermata principale della home MG (il resto dell'app MG resta attivo), che torna da sola con l'officina,
  l'interruttore spento, "Disinstalla", l'apertura apposta della home MG o se il launcher si chiude 3 volte in 3
  minuti. Si spegne in Impostazioni › Sistema.
- **Avvio più affidabile**: la home MG aperta apposta non blocca più l'accensione successiva; se la home MG non
  compare il launcher si apre lo stesso; se un'altra app gli toglie l'accessibilità se la rimette; avviso se è
  installato un altro launcher.
- **Loghi radio**: Australia e Sud America (pacchetti scaricabili), e il paese si può scrivere a mano (pulsante Codice).
- **CarPlay / Android Auto**: si apre con un solo tocco e ha la sua icona nella barra finché il telefono è collegato.
- **Impostazioni**: tolto lo spazio vuoto tra Riquadro auto e Barra in basso.

<details>
<summary><b>Versioni precedenti</b></summary>

#### 0.3.8
- **Gruppo Guida** nella barra (icona dell'auto tra le linee della corsia): LKA, One Pedal, **assistente di guida**
  (Spento / ACC / TJA) e **sensibilità del pedale del freno** (Comfort / Medium / Sport) in un unico riquadro, solo i
  comandi che l'auto ha. Assistente e pedale si cambiano solo ad auto ferma.
- **Ricircolo a 3 stati** come l'app clima originale: Interno → Esterno → Auto, con l'icona che cambia.
- **Temperatura interna tolta**: l'auto non la manda allo schermo (il valore "ambient" era la temperatura esterna).
  Nelle impostazioni c'è la spiegazione.
- **Pagina App**: con **Modifica** si possono nascondere anche le app dell'auto, non solo quelle installate.
- **Tasto Home**: ora riporta sempre al launcher. Nel firmware la home MG ha la precedenza e Android la sceglieva
  sempre, anche con il launcher come home predefinita (succedeva su quasi tutte le auto).
- **Temperatura esterna**: niente più 0° falso quando l'auto non ha ancora il dato.

#### 0.3.7
- **Ventola su OFF**: l'auto non accetta la ventola a 0 e dopo un attimo la rimetteva a 1. Come nell'app originale,
  la ventola va da 1 in su e OFF ora spegne davvero il clima.

#### 0.3.6
- **Cerchi a scelta** nelle impostazioni (Auto, sotto il colore): 16″ copricerchi neri, 17″ Aero bicolore (di serie),
  18″ Luxury / Trophy e 18″ XPOWER. Si vedono sull'auto della home e nell'anteprima.
- **Temperatura esterna più affidabile**: il launcher controlla il flag di validità del firmware, come il pannello
  originale, e non mostra più valori non validi come -40°.
- **Temperatura interna nascosta**: l'auto non la fornisce con le proprietà standard. Quella chiamata "ambient" è la
  temperatura esterna, che prima con l'opzione accesa si vedeva come interna. Il launcher ora la cerca tra tutte le
  proprietà dell'auto e scrive nei log i valori trovati, per poterla aggiungere in una prossima versione.
- **Dongle CarPlay / Android Auto**: riconosciuti anche quelli che si presentano come un iPhone o un telefono Android
  (es. SmartBox). Se dopo il ritardo non parte nessuna sessione, il dispositivo viene riavviato.
- **Popup delle novità a ogni versione**, con le novità di quella versione.

#### 0.3.5
- **Tasto del clima**: se è installato [MG4 Clima](https://github.com/ernestomicco2026-cell/HVAC-Clima-MG4) apre
  direttamente quello (la nuova schermata del clima in stile Tesla), senza far vedere per un istante il clima originale.
  Senza MG4 Clima tutto resta come prima.

#### 0.3.4
- **La home si apre da sola all'accensione**: dai log di questa versione la home MG arriva spesso *dopo* il launcher
  (da 29 a 81 secondi dopo), quando il controllo dell'avvio era già finito. Ora, finché la home MG non è comparsa, il launcher la
  aspetta (al massimo 3 minuti) e poi torna davanti; anche *Premi Home da solo* riprova invece di fare un solo
  tentativo. Retrocamera, CarPlay/Android Auto, chiamate e la home MG aperta apposta restano come prima.
- **Niente più crash all'accensione**: prima dello sblocco del sistema le impostazioni del launcher non sono leggibili;
  ora il launcher aspetta lo sblocco invece di chiudersi a ogni avvio.
- **Percentuale batteria in grande** (Impostazioni → Home): inverte km e percentuale.

#### 0.3.3
Correzioni dalle prove sulla SWI69 (firmware EH32 LL R45), fatte sui servizi originali di questa versione.
- **Pulsante 360°/telecamere**: il launcher legge la configurazione telecamere dell'auto, come la home MG originale.
  Se l'auto non ha telecamere il pulsante non compare; se le ha, apre la stessa app della home originale
  (telecamera posteriore, AVM o vista 360°).
- **Passaggio dalla radio al Bluetooth** corretto: il launcher chiede il cambio di sorgente all'app Media dell'auto con
  lo stesso comando della home originale, invece di prendere l'audio da solo. Niente più play/pausa che si alternano.
- **Disinstallazione dall'auto**: impostazioni → *Disinstalla MG4 Launcher*. Rimette la home MG originale come
  predefinita e toglie il launcher, senza computer.
- **Temperatura interna/esterna e percentuale della batteria più grandi** e più chiare, leggibili durante la guida.

#### 0.3.2
Stesse novità della versione SWI68 0.8.2 e 0.8.3, con i servizi della SWI69.
- **Pulsanti raggruppati** nella barra: **Clima** (A/C, AUTO, ricircolo). Un tocco apre sopra la barra un riquadro con le
  caselle grandi (si chiude toccando fuori o da solo dopo pochi secondi); pressione lunga: A/C. Funzionano anche con la
  barra grande, che ora ha di nuovo il mini player. Si possono spegnere nelle impostazioni (*Pulsanti raggruppati*).
  Il gruppo **Comfort** (sedili e volante riscaldati) non compare: sulla SWI69 questi comandi non sono usati dalle app
  originali dell'auto.
- **LKA** (mantenimento corsia) e **OPD** (One Pedal Drive) nella barra, con lo stato reale dell'auto e gli stessi
  comandi dell'app Impostazioni veicolo: solo comando manuale, nessun automatismo all'avvio. Compaiono solo se l'auto li
  ha; si possono nascondere.
- **Pacchetti dei loghi radio per paese**, per FM e DAB: si scaricano una volta (con controllo dell'integrità) e poi
  funzionano senza internet; paese automatico (dal **fuso orario** dell'auto, poi dalla lingua del launcher, confermato
  dalle stazioni DAB) o scelta di uno o più paesi, *Aggiorna* ed *Elimina* nelle impostazioni, installazione da chiavetta.
  I nomi DAB con `#` davanti e le varianti di una stazione (es. RTL 102.5) trovano il logo.
- **Nome delle stazioni sempre visibile**: nella lista delle stazioni e nei preferiti ci sono sempre logo, nome e
  frequenza (o DAB+). Solo nella copertina grande il logo resta da solo, con il nome accanto.
- **Riavvio del dongle CarPlay/Android Auto** che non si collega: solo con un dongle wireless riconosciuto (mai con un
  telefono via cavo o una chiavetta), al massimo 2 tentativi per accensione, mai durante una chiamata. Attesa
  regolabile e pulsante *Riavvia CarPlay/AA* nelle impostazioni.
- Launcher più leggero: log senza le righe di sistema ripetitive, tolti testi e icone non più usati, immagini dell'auto
  più leggere (identiche), i loghi non sono più dentro l'app.

#### 0.3.1
**Correzioni**
- **CarPlay / Android Auto**: indietro, play/pausa e avanti (pannello Media e mini-player) ora funzionano anche con gli
  adattatori CarPlay wireless (es. AutoKit). Come la home originale, il launcher manda sempre i tasti del servizio
  CarPlay/Android Auto (premuto e rilasciato); i comandi di Android si usano solo se quel servizio non è collegato.
- Play/pausa di CarPlay è un tasto unico che commuta: si preme solo se lo stato è diverso da quello voluto, quindi
  scegliendo la sorgente CarPlay la musica non va più in pausa.
- Quando CarPlay o Android Auto iniziano a suonare diventano la sorgente attiva, e i tasti comandano il telefono.
- Diagnostica: ogni tasto mandato con la risposta del servizio e lo stato di riproduzione di CarPlay.

#### 0.3.0
Nuova generazione: stessa grafica e stesse funzioni della versione SWI68 0.8.0, con i servizi della SWI69.

**Novità**
- **Pulsanti di ricarica** (opzione, al posto dei riquadri sotto l'auto): limite di ricarica (40…100 %), corrente AC
  (6 A, 8 A, 16 A, Max) e avvia/ferma, che riconosce da solo se l'auto è collegata per caricare o per il V2L. Usano gli
  stessi comandi della Gestione ricarica dell'app Energia, solo con i valori ammessi dall'auto, e chiedono conferma
  prima di avviare o fermare. Spenti, lo spazio va all'auto.
- **Ricircolo** nella barra del clima, con lo stesso comando della home originale (si nasconde se l'auto non lo supporta).
- **Barra grande** come opzione: pulsanti del clima più grandi, il mini-player lascia il posto.
- **Data** accanto all'ora (opzione, spenta di default), nella lingua scelta.
- Lo stato compare solo durante la ricarica o il V2L (tipo, potenza, tempo rimanente): tolti la scritta "Pronta" e
  il consumo medio (l'auto restituiva sempre un valore non valido).
- **Unità della pressione** degli pneumatici: Automatica (come il quadro), bar, kPa o psi.
- **Loghi radio**: cartella **MG4Launcher/loghi** per i tuoi (ha la priorità), loghi scaricati salvati per sempre e
  riusati senza internet, il logo al posto del nome nella copertina; spazio per un pacchetto di loghi integrato.
- **Retronebbia**: Automatico (si nasconde se la barra di sistema mostra già la sua spia), Mostra o Nascondi.
- Pulsante **360°** nella barra, che apre le telecamere come la home originale.
- **Premi Home da solo dopo l'accensione** (spento, 5, 10, 15, 20 o 30 secondi): una volta sola, solo se c'è la home MG.
- Popup **Novità** al primo avvio dopo un aggiornamento.
- **Lingua polacca**.
- Impostazioni come la SWI68: interruttore **Usa come home predefinita** e **modalità officina** (1, 3 o 7 giorni con
  la home MG), avviso aggiornamenti in alto attivabile.

**Correzioni**
- **Cambio Radio ↔ Bluetooth**: prima di avviare la musica il launcher chiede all'auto la sorgente audio Bluetooth,
  come l'app Media originale (prima l'auto restava sulla radio). Dopo 3 secondi l'esito va nei log; se non è partito
  si apre la pagina Bluetooth dell'app Media. Con CarPlay collegato un avviso spiega che l'audio dell'iPhone passa da
  CarPlay.
- **CarPlay / Android Auto** come sorgente attiva: avanti e play/pausa comandano il telefono.
- Se è installata su un'auto **SWI68** (o su un dispositivo che non è una MG4 SWI69) mostra un avviso con il link alla
  versione giusta e non tenta collegamenti.
- Se un'app originale manca, si apre la sua schermata principale; se manca del tutto il pulsante si disattiva
  (scritto una sola volta nei log, non a ogni tocco).
- Temperatura interna: se l'auto non la fornisce non si rilegge più e l'opzione si nasconde.
- Valori vuoti del gestore batteria: non generano più un errore ogni 2 secondi.
- Loghi radio senza rete: tentativi in pausa invece di migliaia di errori.
- Invio log: un file già presente non resta più in coda.
- Home con dimensioni fisse dal primo disegno: l'auto non si rimpicciolisce più quando arriva la pressione gomme.
- Le schede Mappa e CarPlay dicono chiaramente che sono scorciatoie; durante la guida con CarPlay / Android Auto il
  riquadro mostra la prossima manovra.
- Le impostazioni della 0.2.x (lingua, decimali, TPMS, temperatura interna) restano come le avevi.

#### 0.2.7
- **Il launcher parte all'accensione**: se all'avvio il sistema apre la home MG originale al posto del launcher, il
  launcher torna in primo piano da solo (al massimo 3 volte e solo nel primo minuto dopo l'accensione). Non interviene
  se in primo piano c'è un'altra app (retrocamera, CarPlay, Android Auto, chiamata, avvisi di sistema) né se hai aperto
  apposta la home MG dalle impostazioni. Se sulla tua auto il problema non c'è, il controllo non fa nulla.
- **Avvio più rapido**: il launcher attiva da solo un piccolo servizio di accessibilità ("MG4 Launcher · avvio
  rapido") che Android collega subito all'avvio del sistema, prima del segnale di avvio completato (che arriva circa
  30 secondi dopo l'accensione). Così il launcher torna davanti appena compare la home MG, invece di aspettare.
  Il servizio vede solo quale app è in primo piano, nessun contenuto, e lavora solo nel primo minuto dopo
  l'accensione o il risveglio dello schermo; gli altri servizi di accessibilità già attivi restano com'erano.
  Il controllo della prima versione resta come riserva se il servizio non è attivo.
- **Home MG aperta dal tasto Home**: su alcune SWI69 il tasto Home (o un'app che rimappa i tasti, come MG4 Control)
  apre la home MG per nome, ignorando la home predefinita. Ora, con il launcher impostato come home, il servizio
  sostituisce la home MG ogni volta che compare, non solo all'accensione. Non interviene se l'hai aperta apposta
  dalle impostazioni del launcher né se davanti c'è un'altra app; se la home MG ricompare più di 3 volte in
  10 secondi si ferma per 2 minuti. Senza il servizio attivo resta solo il controllo all'accensione.
- All'avvio il launcher riconferma di essere la home predefinita, nel caso un aggiornamento di sistema l'abbia azzerata.
- **Impostazioni Android** e **File Android** in fondo alle app dell'auto (pagina App), con nomi e icone diversi da
  quelli MG; ciascuna compare solo se l'auto ha davvero quell'app. Le Impostazioni e i File MG restano come prima.
- Pagina App: il titolo della sezione è tornato "AUTO" (nella 0.2.6 compariva "Auto").
- Diagnostica: nuove voci per l'avvio (accensione, app in primo piano, ripresa della home, home predefinita, tempi
  dell'avvio, servizio di accessibilità, home MG sostituita dal tasto Home, home predefinita, app che rimappano i
  tasti) e per le app di sistema.

#### 0.2.6
- **Nuove impostazioni**: menu delle sezioni a sinistra (Auto, Home, Aspetto, Guida, Sistema) e contenuto a destra,
  senza scorrere. Righe grandi con una breve spiegazione, interruttori e pulsanti che seguono "Dimensione comandi",
  colori del tema giorno/notte. Con la guida a destra il menu passa a destra.
- **Versione sempre visibile** in fondo al menu, con **Installa** quando è disponibile una nuova versione.
- **Musica Bluetooth che passava alla radio dopo una notifica**: se la radio parte da sola subito dopo la pausa
  della musica (Bluetooth, USB o online), dopo circa 2,5 secondi il launcher rimette in play la sorgente che stavi
  ascoltando. Non interviene se la radio l'hai scelta tu (sorgente, banda, stazione) e al massimo 2 volte al minuto.
- **Temperatura interna** attivabile dalle impostazioni (sezione Home), spenta di serie. Quando è accesa e l'auto non
  fornisce il dato compare "— °", mai 0°.
- Diagnostica: nuove voci per la ripresa automatica della musica.

#### 0.2.5
- **Dimensione comandi** nelle impostazioni: Normale, Grande (×1,15) e Molto grande (×1,3), solo per i comandi toccabili.
- **Posizione di guida** (come l'auto, sinistra o destra): con la guida a destra la home si specchia.
- Angolo in alto a sinistra libero sulle auto che mostrano sempre la spia luci del sistema.
- Musica online: il pulsante compare solo sulle auto dove la funzione è attiva (prima toccandolo spariva).

#### 0.2.4
- Temperatura interna nascosta quando l'auto non la fornisce (prima poteva comparire "0° interni").
- Pressione pneumatici: se il servizio dell'auto restituisce 0, il launcher prova a leggerla dal sistema auto di Android
  (con un nuovo permesso di sola lettura).

#### 0.2.3
- **Percentuale della batteria con un decimale** (es. 88,1%), attivabile nelle impostazioni.
- **Pressione degli pneumatici (TPMS)** sotto le ruote dell'auto disegnata (anteriori sotto la ruota davanti, posteriori
  sotto quella dietro, nell'unità scelta sul quadro; in ambra se l'auto segnala un problema), attivabile nelle impostazioni.
- **Temperatura interna** sotto quella esterna, quando l'auto la fornisce.

#### 0.2.2
- Nome corretto del software (**SWI69**) e del repository (**Mg4-Launcher-SWI69**). Se nelle impostazioni era salvato
  il vecchio repository Mg4-Launcher-SW169, il launcher passa da solo al nuovo per gli aggiornamenti.

#### 0.2.1
- Nome corretto del software: **SWI69** (non SW169) nel repository, nei file APK e nella cartella dei log.

#### 0.2.0
- **Orologio** nel riquadro batteria, grande quanto l'autonomia; percentuale accanto alla barra della batteria.
- **Clima più grande** e più facile da usare guidando: temperatura e ventola con pulsanti da 68 dp su fondo chip,
  nuovi pulsanti **A/C** e **AUTO**; barra in basso alta 100 dp e mini-player più compatto.
- **Fendinebbia**: retronebbia (e anteriori, se presenti) direttamente dalla barra in basso.
- **Indicatori Bluetooth e Wi-Fi** (4 tacche) in alto a destra.
- Con più di 4 sorgenti media, solo l'icona per quelle non selezionate.

#### 0.1.4
- **Invio automatico dei log** nel repository privato dello sviluppatore: all'avvio, ogni 30 minuti e con **Salva log**;
  senza rete restano in coda. Interruttore e stato nelle impostazioni (**Invio log**).
- **Avviso discreto di nuova versione**: piccola scheda in basso a destra con **Aggiorna** / **Più tardi**,
  controllo ogni 6 ore; sparisce da sola e "Più tardi" la rimanda di 24 ore.

#### 0.1.3
- Aggiornamenti più affidabili: niente più errore 403 durante il controllo.

#### 0.1.2
- Riquadro navigazione ridisegnato: scheda centrale con lo stato del telefono e pulsante per aprire CarPlay /
  Android Auto (o l'invito a collegare il telefono).
- Radio: elenco delle stazioni accanto ai comandi (DAB dal servizio radio, FM dalla ricerca e da quelle ascoltate),
  con FM / DAB in testa all'elenco, ★ per i preferiti, **Cerca** / **Aggiorna**; layout adattato allo schermo.
- **Multilingua**: italiano, inglese, spagnolo, tedesco, portoghese, francese e turco; scelta nelle impostazioni,
  con **Come l'auto** che segue la lingua di sistema.

#### 0.1.1
- Tolto il pulsante Telecamere: le MG4 con SWI69 non hanno la telecamera a 360°.
- Navigatore solo da CarPlay / Android Auto: tolti i pulsanti Casa / Lavoro, il pulsante "MG" e la scelta del
  navigatore predefinito nelle impostazioni; il launcher non si collega più al servizio di navigazione MG.

#### 0.1.0
- Prima versione per **SWI69 Color Radio**, con la grafica e le correzioni della versione SWI68 0.4.1.
- Servizi dell'auto riscritti per la SWI69: batteria, ricarica, V2L e clima dal servizio `caradapter`;
  limite di ricarica, potenza e consumo dal CarService (come l'app Energia).
- Clima **16–30 °C** (LO / HI agli estremi), come sulla MG4 EU con SWI69.
- Media con le sessioni standard di Android (USB, Bluetooth, online, radio); bande DAB / FM.
- Preferiti radio gestiti dal launcher (l'app Radio SWI69 non li rende leggibili alle altre app).
- V2L e auto aprono l'app Energia; pulsante Telecamere come la home originale SWI69.
- Pulsante "MG" del navigatore solo se l'auto ha un navigatore MG.
- Aggiornamenti solo da questo repository.

</details>

<details>
<summary><b>Per sviluppatori: compilare, come comunica con l'auto, note</b></summary>

#### Compilare

Il launcher si compila con lo script `build.sh` incluso, senza Gradle; alcuni strumenti Android necessari non sono
nel repository e vanno aggiunti in `tools/`. La versione è in `version.properties`, i testi delle 7 lingue in
`tools/strings.py`. Gli APK pubblicati sono nella cartella `releases/`.

#### Come comunica con l'auto

Il launcher usa gli stessi servizi di sistema della home originale **SWI69 Color Radio**: veicolo e batteria, clima,
luci, media, radio e CarPlay / Android Auto. Legge i dati e invia all'auto solo i comandi che tocchi tu (clima,
fendinebbia, sorgenti e brani); non modifica nulla del sistema.

La mappa di CarPlay / Android Auto non può essere mostrata dentro il launcher:
il pannello Mappa mostra le indicazioni del telefono e apre CarPlay / Android Auto a schermo intero.

#### Note

- L'immagine dell'auto deriva da una foto ufficiale MG; marchi e immagini appartengono ai rispettivi proprietari.
- I loghi delle stazioni FM vengono da [radio-browser.info](https://www.radio-browser.info), database pubblico e gratuito.

</details>

## English

#### 1.0.4
Fixes
- Headlights that are on show again on the car picture, with the «Lights and tyres on the car picture» option on: the car only reports the position light, now that is enough to draw the headlights
- Tyre temperature, if turned on, now updates while driving too (every 10 seconds with the home in front)
- The consumption chart no longer breaks off at low speed: a point is drawn from about 2 km/h (before only above 18 km/h). Fixed by rocchellid
- USB music: track covers, when the car provides them, and Turkish titles fixed («Çakıl Taşları» instead of «Çakýl Taþlarý», with the launcher in Turkish)
- Steering-wheel stalk: the volume wheel codes can no longer be learned as next or previous; if they had been learned they are removed automatically

#### 1.0.3
New
- Right steering-wheel stalk working again: if the car does not run the key within half a second, the launcher runs next, previous and play/pause on the playing source (radio, USB including «USB 2», Bluetooth, apps); never during a call, in reverse or with Android Auto / CarPlay. A long press makes a single jump
- Link with MG4 Radio: when it is installed, home and app show the same station, name, logos and favourites, and the home controls go to MG4 Radio; without MG4 Radio the launcher works on its own as before
- Consumption chart (idea and code by rocchellid), in Settings → Home: «Consumption» tab, in the car panel or in the Media panel, your choice (off by default). Fixed scale from −10 to 30 kWh/100 km, regeneration while braking below zero in green, it restarts from zero at every switch-on; power is read only with the chart on and the home in front
- With a USB stick, the list of tracks on the right (title and artist or file name), with the playing track highlighted: a tap plays it
- Bottom bar: new option «Music in the bottom bar: Always / Only if not already on the home» (Always by default). With the second one the climate buttons spread over the whole bar
- Workshop mode shared by all MG4 apps, in Settings → System: any MG4 app or the Store turns it on and off for all of them. The launcher's old workshop mode, if active, moves into the shared one
- The day/night theme chosen by the launcher also applies to the other MG4 apps (shared key «mg4_tema»)

Fixes
- Logos: «Update» also clears the DAB logos saved in the shared folder; a DAB logo is saved only if it arrives the same twice for the same station; words like «radio», «fm», «die» are no longer enough to take a logo («Radio TEDDY» no longer gets the «radio» logo); a «#» in front of DAB names no longer blocks the match
- Function check: station name and button sizes no longer show ✗ right after switch-on (checked once the radio plays and the clock is right, otherwise «not checked»)
- Climate menu and bar: a tap on the heated steering wheel or seats right after a tap on another of these buttons is no longer run by mistake
- Fixed a launcher crash when previewing the Halloween theme.

#### 1.0.2
New
- Driving menu and profiles: two new buttons, Automatic high beam and Traffic sign recognition, usable while driving as in the original app
- FM radio: a short tap on ‹/› is previous/next station as before; a long press searches with the car's radio service (no separate Search button any more)
- Car figure: brake light while regenerating more than 2 kW (only with the figure lights on)
- Media and navigation: new option «Single player when the large panel is busy» (off by default). With Android Auto in the map panel, if the player is already in the bottom bar, the music strip under the map is hidden and the map uses the whole panel
- Media and navigation: new option «Stalk: favourite stations only» (off by default), only where the launcher itself runs the steering-wheel keys: with the radio, next and previous move only between favourites
- Climate menu: «Windscreen only» in the Airflow direction button; new recirculation icons designed by rocchellid
- Workshop mode shared with MG4 Store: when the Store turns it on for all apps, the launcher enters and leaves it by itself
- Media and navigation: with MG4 Link, new option to show the map in the right panel when Android Auto connects (off by default, idea by rocchellid)

Fixes
- Radio logos: wrong matches removed in many countries; in Portugal the most broadcast RDS names were added (Observador, Comercial, RUM, Renascença, TSF and others). With only the frequency and no RDS name a station cannot be recognised and stays without a logo
- Lights on the car picture: shown only with the option on (before it looked inverted)
- National Day theme: the country is the same as the radio logos, no longer the system region (cars set to «it-CH» showed Switzerland)
- Temperature arrows always coloured: orange to raise, blue to lower
- Home: the station panel is no longer cut at start-up
- Large radio tile: the station name now shows there too, as in the bottom bar, with every control size
- Right stalk: pressing it is play/pause again (the Home key still never changes source or station)
- Consumption bar with «Both»: shown right at start-up, even before the first value
- Rear camera at start-up: an R read for a moment at boot no longer counts unless confirmed; the Home key always brings the launcher back, except in R with the camera on screen
- Tyre temperatures: while driving the last valid values stay (up to 10 minutes) instead of disappearing
- Logos: a name start counts only at a word boundary and with a single candidate; more matches between different channels of the same network removed; «Update» also clears the logo cache
- Audio resume at start-up: a source that was paused at switch-off stays paused
- App in the map panel (ABRP, Waze, Maps): if the picture freezes while driving the app is revived without reopening it
- Home: if Android keeps the first-setup screen active after setup is finished, the launcher becomes the default home again
- License entry: the copyright line shows the app name

#### 1.0.1
New
- Themed icons: MG4 apps show their light icon by day and their dark icon at night, and switch straight away when the theme changes. Icons of apps by other authors stay as they are
- Reduced margins: new option in Settings › Look and language, off by default. The home screen fills the display better, with no cut or overlapping panels
- Driving menu: choose which buttons to show and in which order in Settings › Driving (same as before by default)
- Radio: tapping the music panel, outside the buttons, opens MG4 Radio if installed; station and source do not change
- MG4 Energia: if it replaces the original app, the launcher opens it directly from the car panel, the buttons and the menu
- License: new entry in Settings › System, with the full GPL-3.0 text readable without a connection

Fixes
- Bar: app shortcuts are the same size as the other icons; with the large bar the Radio shortcut stays
- Radio favourites: they scroll with your finger without starting a station by mistake
- SAIC side bar: hidden only in external apps, it stays in the original apps
- Settings gears in the top panel and in the app list are larger, as in the other MG4 apps
- Indicator camera: lever reading rewritten from scratch (idea by lukeet332)
- More precise function check: reverse counted per version, a station name change no longer counted as a station change, start-up check repeated after Android's first setup

#### 1.0.0
Fixes
- Start-up: the waiting screen of the first seconds has been removed. It was derived from MG4Dash and, with both apps installed, it may be the cause of the freeze on the MG logo reported on two cars. Android's own waiting screen is now shown during the first seconds
- Other launchers: if you choose another launcher as home, MG4 Launcher does not take its place back. When you install a new one, Android's question about which one to use is left to you. To go back to MG4 Launcher: Settings › System › *Use as default home*
- Starting with reverse engaged: if the launcher opens before the gear is read, it moves away from in front of the camera
- Reliable start: the MG home screen is turned off only if Android has its own waiting screen; otherwise it stays on
- Crash safeguard rewritten: if the launcher closes several times in a row right after opening, the MG home turns back on by itself

#### 0.7.5
New
- Home screen car redrawn from the 3D model, with the four wheel designs (black 16", Aero 17", Luxury 18", XPower 18") built into the image. The chosen wheel changes the image at once and is shared with the other MG4 apps
- Charging animation for each wheel design: the package for the chosen colour and wheel is downloaded (automatically on Wi-Fi, after confirmation on the car's mobile data). Until it is available, the Aero 17" package is used if already present
- Android Auto in the map panel via MG4 Link: with MG4 Link installed and an Android Auto phone connected the map appears in the panel. Option in Settings › Media and navigation, on by default. With CarPlay, without MG4 Link or if MG4 Link does not respond, the panel shows the music
- New Sounds section: control clicks and lock/unlock sound, both off by default. The door lock is only read; the «Lock and unlock» option appears only if the car reports its state. No sounds during calls, lock and unlock play only with the car stationary (contribution by lukeet332, PR #73: thank you!)
- Smoother gestures: pages and the top panel follow your finger (contribution by lukeet332, PR #72: thank you!)
- MG4 Store built into the launcher always at the latest available version

Fixes
- Driving profiles: an automatic profile (ignition or phone) does not change ACC and TJA while driving; the change is applied at the first stop in P, if that profile is still active. From manually selected profiles and the Drive group button it stays immediate, never in reverse
- 360 button: opens only the camera chosen in Settings › Car › Camera. If the chosen app does not open a notice appears, without opening the original camera instead
- Reverse: gear codes other than P, R, N and D are no longer taken as a gear; a reverse engaged right after another is handled as a new one; a camera closed by the car after reversing is no longer counted for the next reverse; more reliable re-check when the car closes and reopens the camera
- Camera safety: the "once per ignition" repair follows the car's real ignition and is not repeated if the launcher restarts
- Stability: safer home screen rebuild with the indicator camera active

#### 0.7.4
New
- Android Auto and CarPlay: with the phone connected the right panel switches to the music on its own (cover, track, progress bar and controls), unless a tab has already been chosen. Full screen opens from the icon in the bar or the tab at the top. Android Auto and CarPlay inside the map panel are hidden in this version
- Driver assistance: ACC and TJA can also be changed while driving, from the button and from profiles. The change is not allowed in reverse; after the command the value is read again and the button shows the real one
- Launcher icon in a dark and a light version, like the other MG4 apps

Safety
- Camera: a reverse counts as «answered» if any camera appears, also as a window above the other apps (MG4 Camera Mod, MG4 Vista) or with the system «cameras open» notice. It switches to Original only if no camera appears for two long reverses in a row
- Camera: if a 360 app turns the original camera off again after a re-enable, the launcher no longer re-enables it and shows a notice once; it tries again when the choice in Settings › Car changes or the app is removed. «Original» set automatically by the previous version goes back to Automatic
- Reverse: when the car closes the camera the launcher comes back to the front without being moved away again, even if the gear read is still R for a moment

Fixes
- The launcher no longer closes when the car updates the time
- Music: with Android Auto the track bar moves on even when the phone always sends position zero
- Day/night theme: check every 10 s, at most one change per minute; tunnel below 10 lux for 20 s, exit above 100 lux for 5 s

#### 0.7.3
Safety
- Reverse: the launcher never opens or forces a camera. In R the camera is handled by the car with the original camera (EVS) or by the chosen external app (MG4 Vista, MG4 Camera Mod, DriveHub). In R, in the 3 s after it and while a camera is in front (also when announced by the system), the launcher does not come to the front and does not open apps; outside R the Home key always goes to the launcher. The safety net of versions 0.6.9–0.7.2 has been removed
- Reverse ends only with a gear that was really read: an invalid reading from the car service does not end it
- Camera: a single choice for reverse and the 360 key in Settings › Car (Automatic by default, Original, installed external apps; «Other app…» and «Hidden» only for the 360 key). With Original the original camera is re-enabled even when an external app is installed
- Camera safety: at start-up and in P, with the car stopped and no camera open, it checks that the camera is ready. It re-enables disabled parts of the original camera or restarts its service without opening or closing the cameras, once per start-up; if the external app does not appear for two reverses in a row it switches to Original with a notice. «Repair the camera automatically» switch, status and latest repairs in Settings › Car, item in the function check

New
- Seasonal themes, each in its own period and with its own switch: Christmas, New Year (fireworks and the new year), Valentine's Day, Carnival, Easter (calculated date), Halloween and the national day of the system country. Settings › Look and language › Holiday themes, with a 10 s «Try» and «Falling animation»
- What's new window with shorter texts and a professional tone

Fixes
- Settings › Look and language no longer closes the launcher
- CarPlay and Android Auto in the panel: no empty lilac or black band above the map. Bands are also searched inside the video rectangle; a new measure only counts if two readings in a row agree; switching CarPlay ↔ Android Auto or phone starts the measure again

#### 0.7.2
Safety
- Reverse: the safety net no longer gives up after 3 attempts. While the lever is in R and no camera is in front, the launcher steps back every half second and the camera is requested again (at most every 2 s, because the original reversing camera takes a few seconds), even if Android brings back the launcher (at start-up) or another app (CarPlay, Android Auto, MG home). A launcher that comes back in front in R leaves right away. The turn-signal camera closes as soon as R arrives and never opens in R
- Updates: the downloaded APK must match the sha256 written in latest.json, otherwise it is not installed

New
- CarPlay and Android Auto in the map panel take the shape of the picture: the map sits on top, whole, with no bands, cuts or stretching; below there is a strip with the music (cover or logo, title, previous / play / next) and the Map/Media switch. If the picture is narrower, the map uses the full height with side bands. Navigation apps keep the whole panel
- The useful area is measured better: from the system video and, if that does not add up, from the pixels (the empty band on top is gone). Until it is measured «Connecting…» is shown, never the empty band. MG4Link recognised and given the panel size
- The option is now called «Android Auto / CarPlay in the map panel»; the Fill / Whole / Stretch choice is gone (no longer needed)
- Holiday theme (Settings → Look and language): Automatic by default, from 8 December to 6 January. Lights on the panels, falling snow (stops when driving above 5 km/h, during calls and in reverse), snow on the car roof, a small tree, striped battery bar, golden border, «Happy holidays»
- Gestures: «Swipe down from the top centre» can open the climate (MG4 Clima or the original Climate app); the sides keep the quick panel. Works over full-screen CarPlay and Android Auto too

Fixes
- Quick panel: the Wi-Fi tile no longer disappears when the command fails (the Wi-Fi settings open). No tile disappears because of an error
- Quick panel that sometimes did not come down: taller start area on the home, short swipes accepted, gesture restored after a system panel; the warning-light corner stays free only there
- SAIC side bar: with «Always hide the system dock» it stays in the original launcher; values written by other apps are kept
- Day/night theme: follows the headlights in about 5 s (before, over a minute), a single switch at dawn and dusk, starts with the theme of the last trip without flashing, and no longer reverses a change made by the car
- Diagnostics: «car» and «phone» navigator no longer reported as missing apps, permissions explained when the launcher is installed as a normal app, camera turned off by MG4 Camera Mod no longer marked as an error, log relay 502 errors no longer marked as errors
- Read-only study of the instrument cluster (screens, free area, page, car and AllGo services): log only, nothing drawn on the cluster
- Cleaner logs (denied tyre sensor permission written only once); build: CLAUDE.md says where to get MG4 Store; removed a test that did not apply to this variant

#### 0.7.1
Safety
- The launcher no longer covers the reversing camera, not even at start-up with R already engaged. It does not come to the front or open any app while the lever is in R, in the 3 s after, when the system has announced the reversing camera (EVS sometimes takes almost 5 s) or with a camera in front (MG4 Vista, original camera, other 360 apps). Only commands tapped by the user work outside R. One single camera list for the whole launcher
- Safety net: if the original camera it opened stays under the launcher, the launcher steps back and reopens it (at most 3 times). With a 360 app installed it waits 1.5 s more, so two cameras never open on top of each other
- New check «Camera never covered by the launcher» in the diagnostics

New
- Map panel: CarPlay and Android Auto fill it with no bands («Fill» mode, default; the cut is on the right, the left column stays whole). In Media and navigation → «Fit in the panel» you can also choose «Whole» (everything visible, with bands) or «Stretch». Remote tuning with releases/riquadro.json
- The start-up (or phone) profile is applied while driving too, for the settings the original app allows while driving. The others (Custom, ACC/TJA) are applied by themselves at the first stop in P. Small notice at the top
- Home: «Tyre temperature» below the pressure, new option, off by default

Fixes
- CarPlay: the track bar no longer jumps back to zero (Spotify)
- SAIC menu on the left staying open with the pull-down: closed with the system command
- Diagnostics: update read at the last successful try, dock hidden also with another app's value, home returns without counting the start-up resume (which no longer changes the station if the radio is already playing), DELETE_PACKAGES optional with an explanation, quick apps that cannot be opened flagged in the settings
- Reboots: one line for the boot reason and a summary of the programs closed in the last 10 minutes

#### 0.7.0
Fixes
- CarPlay and Android Auto in the map panel: no more empty band at the top or black area; the video fills the panel from the top-left corner and touches land in the right place
- The panel's «full screen» button moved to the bottom right (the Bluetooth/Wi-Fi row used to cover it)
- Panel when the phone connects: no more accidental return to full screen after 6 seconds; if it does not start, the log says why
- Reverse gear: the backup camera comes after 1.5 seconds (if the system has already announced its own, the launcher waits for it: no double opening). At the end of reverse the previous app comes back, CarPlay included
- Cleaner panel logs: one line only when the size has settled
- Diagnostics: the permission for the car's energy data no longer shows as missing
- Black box: boot reason, name of the program that stops and a longer kernel log

New
- Wireless charging icon next to Bluetooth and Wi-Fi (home and top panel): it appears by itself when the phone is charging or there is a warning, never on cars without the pad
- New option, off by default: show only the map in the panel, without the CarPlay bar
- Default navigator: «Other app…» also lists CarPlay / Android Auto apps (like MG4CPlay) and «Show all apps»
- New «ADB debugging» item in Settings → System, with the MG4 ADB app
- Icons, X and gear with the same style across the launcher

#### 0.6.9
Fixes
- CarPlay and Android Auto when the phone connects: if the projection has already started in the map tile it is no longer closed and reopened full screen
- Android Auto in the map tile: the launcher measures where the video really lands and puts it back in place
- Reverse gear: if no camera shows up after 3 seconds, the launcher opens the original one
- System bar quick menu: the launcher no longer makes it close with its automatic actions
- Black box: Android entries from a previous boot are marked and read again 2 minutes after boot

New
- Gestures on for everyone: swipe from the bottom edge (also over Android Auto and CarPlay), top panel and quick menu from the left edge. Turn them off in Settings → Gestures
- New option, off by default (Settings → Car): phone wireless charging icon, only on cars with the charger
- More precise read-only SystemUI study (windows read with dumpsys, bootloader state)

#### 0.6.8
Fixes
- CarPlay and Android Auto fit fully in the map panel, nothing cut off; «Open full screen» no longer leaves a black screen
- Opened apps stay in front: Back and gestures no longer disappear over apps
- Black box: after an unexpected restart it also reports the cause saved by Android; restarts while driving classified better
- More stable turn-signal camera (thanks to lukeet332)

New
- New option: CarPlay or Android Auto in the map panel when you connect the phone (off by default)
- 360 button: choose which app it opens (Automatic, original 360, MG4 Vista and the other 360 apps)
- Read-only studies (windows, climate screen, SystemUI) to prepare the next versions

#### 0.6.7
Fixes
- Station list and FM search fixed

#### 0.6.6
Fixes
- The Home key no longer changes the station: steering wheel button learning fixed

#### 0.6.5
Fixes
- The Home key no longer changes the radio station

New
- New icon
- Lights and tyres on the car picture (turn it on in Settings)

#### 0.6.4
Fixes
- The system dock no longer shows when you open the panel
- Restarts reported only when they really happen
- Turn signal camera also with MG4 Vista
- Fewer calls to the radio, more stability
- Android Auto and CarPlay in the map tile without distortion or cropping

#### 0.6.3
- Logos, favourites and DAB list in a folder shared with MG4 Radio
- The Radio button opens MG4 Radio when it is active

#### 0.6.2
Fixes
- The top panel no longer opens the system side menu
- Updates and packs: right away on Wi-Fi, on the car's data it asks first

#### 0.6.1
Fixes
- More reliable weather: asks for the approximate location when needed
- Black box without false alarms when the car is stopped

#### 0.6.0
Fixes
- **Black box**: no more false "unexpected restarts". A normal shutdown stays normal even if Android writes a few more
  lines afterwards; the automatic report is sent only with real evidence (a system crash, or the car on in the last
  line). Radio calls are written only when something changes, plus a summary every minute; no more empty characters in
  the files and logs.
- Function check: no ✗ for other people's errors (crashes of the previous version, 360 app without preview, no
  internet, uninstalled quick apps, steering wheel keys not pressed).

New
- **New top panel**: clock, date, weather, status icons, large brightness bar and 8 tiles (Wi-Fi, Bluetooth, mobile
  data, hotspot, night theme, edge gesture, navigation voice, screen off). Tap = on/off, long press = settings. Which and
  in what order is chosen in Gestures; it follows your finger when you open it.
- **Weather** next to the outside temperature, with a word ("partly cloudy", "ice risk"…). From the built-in weather
  app, if present, or from Open-Meteo with an approximate position that is never saved; frost and heat even without
  internet. It can be turned off in Home.
- **8-key climate menu**: AUTO, A/C, recirculation, air direction, defrost, rear window, quick defrost and the key to
  open the climate app.
- **Buttons below the car and Driving group items**: choose which to show and in what order (by dragging). With all
  buttons hidden, the car takes the space.

#### 0.5.4
Fixes
- The launcher no longer crashes at start-up before unlock (it happened three times at every boot since 0.5.0).
- **Black box**: the launcher keeps the latest events in a small memory (at most 128 kB). After an unexpected restart of
  the infotainment it sends by itself what happened before (only with "Send logs automatically" on). The diagnostics
  have a new "Previous start" section.
- Crashes from before a restart stay in the log (the crash buffer is read by time, no longer by number of lines).
- The **Default navigator** setting is back in proportion (buttons below the text). The same for "The 360 key opens",
  "Panel next to the climate" and "Service mode".
- Diagnostics without false permission errors: those of apps that are not installed, those the firmware does not have
  and optional ones do not count.

#### 0.5.3
- **Intelligent battery heating while driving too**, as in the original app (SWI68 issue #37, thanks to
  **confor1max**). State re-read before the command and after 2 s; if the car does not accept it, the message says so.
  When on, the button is all **red** (charging bar, Driving group, quick menu) and the Driving button shows a red dot.
  New key in the **quick menu**.
- **Indicator camera in the car card** (SWI68 PR #56 by **lukeet332**, thank you!): with the turn signal on, the car
  card fades into the 360 app side camera and then back. Off by default (Settings → Home); the setting appears only if
  the 360 app with the preview is installed (MG4 360 by **jamakr4**, for interoperability only: no code copied). The
  original camera is never touched. New line in the Function check.
- Aligned with the other versions (Function check, texts).

#### 0.5.2
- Aligned with the other versions: the bottom-edge gesture stays off for those who had turned it off by hand (it is on
  by default only for those who had never chosen); "Personal logos folder" is back in Media and navigation.

#### 0.5.1
- **Bottom-edge gesture on for everyone**, also when updating, with a notice in the news popup that says how to turn it
  off (Settings → Gestures). With MG4 Swipe active it stays off by itself.
- The news popup shows this version's news.

#### 0.5.0
Fixes
- **Radio over CarPlay and station that changes** (issues #7 and #8): the saved source resumes only when the car is
  really on, **once per trip**, never over CarPlay or Android Auto; the Home button no longer touches the source or the
  station. If the infotainment wakes up by itself with the car off, nothing starts. New option "Resume audio at start-up".
- The **CarPlay/Android Auto** chip among the sources only switches the audio, without opening the screen.
- **Apps in the map panel**: touches control the app, a button opens it full screen, the app stays alive and if it
  jumps to full screen the panel closes.
- Reverse: the camera has 6 s to open; DriveHub Kamera counts as a 360 app.
- Function check: the "Log" line looks at the last real upload.

New
- **Driving section** and Driving group: drive mode and regeneration (also while driving), Custom settings, brake pedal
  response (before "Brake pedal").
- **Driving profiles** (up to 5): at start-up, with the phone or by hand; export/import to a file.
- **Quick apps** next to Map/Media: from 0 to 3.
- **Battery heating** also in the Driving group (optional, in the warm colour when on).
- **Bottom-edge gesture** like MG4 Swipe, over any app, even without the accessibility service; on by default for new
  installs.
- Ideas taken from **MG4 Control** by **SliDeeN** and from **MG4 Swipe** by **Tommasov**.
- Thanks to those who reported: **danieldiogo70** and **hojnikb**.

#### 0.4.9
- **Intelligent battery heating**: before, the launcher showed it the wrong way round (it looked on when it was off).
  Now the state is right and the switch works. The launcher never turns it on by itself: only when you ask.
- **Automatic theme decided by the sun**: in daytime it stays light even with the headlights on; with the sun low the
  headlights bring the night forward; after sunset it is dark. In a tunnel it turns dark and goes back to light at the exit.
- **Android Auto in the map panel** (Media and navigation): Off, from the launcher, or with **MG4Link** (thanks to
  **lukeet332**). One tap opens it full screen; never during a call or in reverse.
- **Navigator in a window**: if the navigator leaves the panel and goes full screen by itself, the launcher closes the
  panel, turns the option off for that app and tells you with a message.
- **Climate menu** in the launcher colours (light by day, dark at night, no longer blue) and fully inside the panel.
- **Panel from the top**: Wi-Fi, Bluetooth, hotspot and mobile data, if the car lets them be controlled.
- **360 camera**: if another 360 app is installed (MG4 360, MG4 Camera Mod) the launcher no longer touches the original camera.
- **Function check**: inside temperature and headlights that the car does not provide, and no internet, no longer count as errors.
- **"Battery heating" button** among the home charging buttons: it now turns heating on and off (only when stopped).
- Progress bar that moves with **Spotify** too; **MG4Link** in the app list when it is installed.
- More patient log upload on a slow connection; radio at start-up that really waits for the tuner to be ready.
- Thanks to those who reported: **hojnikb** and **lukeet332**.

#### 0.4.8
- **Settings reorganised into 8 sections**: Car, Home, Bottom bar, Charging, Media and navigation, Gestures, Look and
  language, System. Tests, simulations, diagnostics and logs are in **System → Tests and diagnostics**.
- **Edge gestures**: from the bottom edge, on the left you go back, on the right you return to the launcher (or the
  chosen app); **floating Back** button; **quick menu** from the left edge (launcher as home, theme, LKA, One Pedal,
  Power off). All optional.
- Launcher **panel from the top**, with the screen brightness and the navigation voice volume.
- **LKA and One Pedal** can be changed while driving too, as in the original app.
- **Intelligent battery heating** in Settings → Charging (only when stopped).
- **No more "Always / Just once" question** after installing or updating an app.
- **Theme**: the launcher decides it and the system follows (Store, MG4 Clima and the original apps too); it no
  longer goes back to night by itself.
- **Radio at start-up**: with Android Auto or CarPlay as the last source it waits for the phone, without starting the
  radio underneath.
- **Charging animation**: the green flow only when power is really flowing; with scheduled charging the start time is
  shown.
- **Media panel**: no repeated source, bigger artist and album, new **Playing app** source (Spotify, YouTube Music…).
- **Coloured temperature arrows** (optional, on by default).
- **Unreadable radio names** fixed.
- The original 360 camera is always restored if another app had disabled it.
- The 360 key really opens MG4 360 or the chosen app (before, it always opened the original 360).
- The **log queue** no longer gets stuck.
- Lights test in the Function check: with the lights off it shows "not tested", not an error.
- Thanks to those who reported: **Bootino**, **confor1max**, **Nickous** and **HeliosXenon**.

#### 0.4.7
- Safer log upload (through a relay server).
- Full diagnostics in the settings, and automatically once after each update (optional, reads only).
- More accurate function check after start-up: "waiting" instead of an error until the services are ready.
- System bars fixed during calls (thanks to lukeet332).
- More reliable cover art with CarPlay.
- Instant consumption next to the battery (optional: Battery, Instant consumption or Both).
- More careful dongle restart during playback and calls.

#### 0.4.6
- Android Auto, USB stick and radio work normally at start-up (the dongle restart only acts with a real dongle).
- Turn off the car from the settings (only in P, checked again before the command).
- The car panel can be hidden.
- Navigation in a window inside the map panel (experimental, if the navigation app allows it).
- Charging animation: Simulate charging button, much faster preparation and a log sent automatically on the first charge.
- Android Auto and CarPlay among the sources while the phone is connected, with title and artist (and cover, if found).
- Bigger song and station text.
- Swipe up to go back (optional).
- Swipe down from the top in full screen (optional).
- Choose the 5 buttons of the charging bar.
- Dark theme when the headlights are on (optional); a manually chosen theme no longer switches back.
- Steering-wheel next/previous buttons.
- Air direction, front demist and rear-window heating in the Climate menu (thanks to sommistica).
- No more false station error.

#### 0.4.5
- **Charging animation**: it now also starts with the screen on and the car parked in P. Version 0.4.4 mistook
  ignition-on for READY and kept it always stopped. READY is now read from its real signal (SENSOR_EPTRDY): the
  animation stops only in READY, while moving or in a gear other than P.
- **Cable plugged in**: if the socket says "unplugged" but the charging state says "cable attached", the cable counts
  as attached (the disagreement goes to the log).
- Feature check: new "READY read" test. Texts checked in all 8 languages.

#### 0.4.4
- **Safe uninstall**: "Uninstall" turns the original MG home back on, checks that it is really active and only then
  removes the launcher; while the confirmation is on screen the launcher no longer switches it off again. Opening the
  Android settings also turns the MG home back on in advance. If you are already stuck on "Smartphone starting", the
  small **MG4 Ripristino Home** app (link at the top of this page) works on every version.
- **System-wide day/night theme**: the launcher decides it (manual choice, headlights, sunrise/sunset) and writes it to
  the system the way the MG apps do (SKIN_THEME_CONFIG), so Climate, MG apps and the pull-down panel follow by themselves.
- **New home**, the same as the SWI68 version: Map/Media at the bottom before the favourites, FM/DAB under Radio, bigger
  source buttons; CarPlay and Android Auto only in the bottom bar with their original icon.
- **Station list** easier to read and higher up; the radio does not share its full list, so the launcher builds it
  from the FM and DAB stations you listen to and from searches; if it is empty the favourites are shown.
- **Car drawn from the 3D model** and **charging animation** when you plug in the cable (plugging in, charging, charge
  complete, unplugging). The package for the chosen colour downloads by itself; it can be turned off in the settings.
- **MG4 Store included**: on first start it installs itself if missing, then it updates on its own.
- **Choice of audio sources** and **choice of navigation app** (also Google Maps, Waze, ABRP...).
- **Radio at start-up** more reliable: it waits until the tuner is ready (up to about a minute).
- **Return after reversing**: brings back the window that was already open, without opening other launchers or
  restarting apps (issue #2).
- **Settings**: changing an option keeps the page where it was, even after a long pause.
- **Uninstalling apps**: long-press the icon of an app you installed → "Uninstall", with confirmation.
- **Charging animation**: if the package changes on GitHub it is downloaded again by itself (checked every 12 hours).
- Feature check with the new "system theme", "headlights" and "charging animation" tests.
- The 0.4.3 "Top order" option is no longer needed and has been removed.

#### 0.4.3
- **Day/night theme**: if the car keeps saying "day" or "night" for 12 hours against the sun's position, the launcher
  stops following it and uses the headlights, then sunrise and sunset. The manual choice still comes first.
- **Second USB port**: USB 1 and USB 2 are separate sources. With USB 2 playing, the steering wheel next/previous
  buttons change track even when the music was started from the original Media app.
- **Bluetooth at start-up**: the launcher waits for the phone to reconnect (up to 30 seconds) before starting the music.
- **Station list**: refreshes when you come back to the home and when the Radio app finishes a search; if it is empty
  the favourites are shown.
- **Panel under the station**: choose music (as before), phone favourites (up to 6, one-tap call) or app shortcuts.
- **Top order**: new Home option, "Sources, then Map/Media" or "Map/Media, then Sources".
- **FM/DAB**: the selector is back next to the controls, larger.
- **Inside temperature**: Automatic/Show/Hide; if the car doesn't provide it the option hides itself.
- **Feature check** in Settings › System: checks, read-only, what works on this car, with a "Send log" button. After
  every update it runs by itself without showing anything.
- **Stability**: fixed a crash when a chosen app is no longer installed (top-right button and 360 button).

#### 0.4.2
- **Day/night theme**: now switches by itself on the SWI69 too. It follows the car when the system really changes theme,
  otherwise the automatic headlights or sunrise and sunset. It waits 60 seconds before switching, so it doesn't flicker
  in tunnels. The manual Day/Night choice stays.
- **System fog-light button**: the top-left corner where the SystemUI draws the light stays free, measured from the
  real window.
- **Reverse**: after reversing you go back automatically to CarPlay, Android Auto (also via box) or the previous app.
  It can be turned off in Startup and apps.
- **Audio**: at start-up the last used source resumes. Radio and Bluetooth start reliably, with automatic retries; in
  Bluetooth play, pause, next and previous work, with title, artist and cover art if the phone sends them.
- **Media card**: the FM/DAB choice sits under the Radio button and only appears with the radio.
- **Home**: more compact outside temperature on the left, inside temperature back as an option ("--" if the car doesn't
  provide it), headlights on the drawn car, bigger tyre pressure, smoother animation to the Apps screen.
- **360 camera**: every icon becomes the "360°" label; USB Video has a film icon.
- **New settings**: heated seats and steering wheel (Automatic/Show/Hide, with the commands of the original climate app),
  charge limit (Automatic/Show/Hide), top-right button (CarPlay/Android Auto, an app, none).
- **Scheduled charging**: new button in the charging bar, with the same commands as the Energy app's charge management
  (off, from–to, up to the limit, change of times). It only appears if the car supports it.
- **Updates and notices**: automatic check, Update button outside the settings too, important remote notices.

#### 0.4.1
- **Unlock charging socket**: like the original app, the unlock is only sent when the socket is locked; if it is already
  unlocked the button says so and sends nothing.
- **Diagnostics**: fixed the line about the system fog-light button.

#### 0.4.0
- **Unlock charging socket**: new always-visible button in the charging bar (with confirmation; shows
  Locked/Unlocked and explains why if the car hasn't reported the state yet).
- **Car Home button (to verify in the car)**: the Home button touched from the car's settings returns to the home.
- **Distance unit**: new "Distance unit" option (Automatic/km/miles); with the car set to miles, range and
  distances are converted automatically.
- **Home button**: with the launcher in the foreground it now closes every open popup (Climate, Comfort, apps,
  settings...).
- **Day/night theme**: the automatic switch follows the car's own signal; if it happens while the launcher isn't in
  the foreground, it's picked up again on return.
- **Radio logos (RDS/DAB)**: new choice order: RDS/DAB → language and region in agreement → timezone → region
  alone (then language, then IT); a manual choice always stays on top.
- **Android Auto/CarPlay**: much bigger "Open" button, and the whole card is now touchable to start the
  projection.
- **360 button**: new setting to choose what the 360-camera button opens (original, MG4 360 if installed, another
  chosen app, or hidden if the car has no 360 camera).
- **Offline**: a growing pause between retries (logos, updates, log upload) with a single "offline" diagnostic
  line; fewer repeated log entries when the home resolves to Android's first-time setup.
- **Climate icons**: new ISO-style icons in the bar and in the Climate/Comfort popups (recirculation icon with the
  real state: internal/automatic/external), status recognizable at a glance, measurements updated for the normal
  and big bar, day and night.
- **Settings**: reorganized into more sections (as in the SWI68 version): Car, Home, Bar and buttons, Logos, Look,
  Launch and apps, System. Saved settings are not lost; items unavailable on this car hide themselves.

#### 0.3.11
- **CarPlay/AA dongle restart**: phones connected with a cable (iPhone, Android Auto) are no longer reset. It only acts
  on wireless dongles recognized by name (e.g. smartlinkBox, OKBox, AAWireless, SmartBox, AutoKit) or already seen in a
  session with the dongle's name; CarPlay dongles that show up as an iPhone are recognized after the first session.
  With a phone connected the USB port is left alone. The log shows why each device was excluded.
- **Speed**: the launcher grants itself the speed permission; if the car doesn't allow it, speed is no longer read
  and this is written to the log only once.
- **Certificates**: added the USERTrust ECC and Sectigo R46/E46 roots (besides USERTrust RSA) for logos, updates and
  log upload; the log shows the exact cause of connection errors.
- **Android first-time setup**: if the home turns out to be Android's first-time setup, the launcher recognizes it,
  writes the setup state to the log and doesn't treat it as the MG home.
- **Logs**: nothing is sent from phones, emulators or unrecognized firmware.

#### 0.3.10
- **App screen**: separate size for icons and text (larger), chosen in settings.
- **Dongle**: the log records whether the dongle reappears after the reset.
- **Certificates**: added the USERTrust RSA (Sectigo) security root for connections to GitHub.

#### 0.3.9
- **Reliable start**: the launcher becomes the system home and always starts when the car turns on and with the Home
  button. Only the main screen of the MG home is turned off (the rest of the MG app keeps working); it comes back by
  itself with workshop mode, the switch turned off, "Uninstall", opening the MG home on purpose, or if the launcher
  closes 3 times in 3 minutes. It can be turned off in Settings › System.
- **More reliable start**: opening the MG home on purpose no longer blocks the next start; if the MG home doesn't
  show up the launcher opens anyway; if another app removes its accessibility service it puts it back; warning if
  another launcher is installed.
- **Radio logos**: Australia and South America (downloadable packs), and the country can be typed by hand (Code button).
- **CarPlay / Android Auto**: opens with a single tap and has its own icon in the bar while the phone is connected.
- **Settings**: removed the blank space between Car panel and Bottom bar.

<details>
<summary><b>Older versions</b></summary>

#### 0.3.8
- **Driving group** in the bar (car icon between the lane lines): LKA, One Pedal, **driving assistant** (Off / ACC / TJA)
  and **brake pedal feel** (Comfort / Medium / Sport) in a single panel, only the controls the car has. Assistant and
  pedal can only be changed with the car stopped.
- **3-state recirculation** like the original climate app: Inside → Outside → Auto, with a changing icon.
- **Inside temperature removed**: the car does not send it to the screen (the "ambient" value was the outside
  temperature). The settings explain why.
- **Apps page**: with **Modifica** (Edit) you can now hide the car apps too, not only the installed ones.
- **Home button**: now always brings back the launcher. In the firmware the MG home takes precedence and Android always
  picked it, even with the launcher set as default home (it happened on almost every car).
- **Outside temperature**: no more false 0° when the car does not have the reading yet.

#### 0.3.7
- **Fan set to OFF**: the car doesn't accept the fan at 0 and put it back to 1 after a moment. Like the original app,
  the fan goes from 1 up and OFF now really turns the climate off.

#### 0.3.6
- **Choose your wheels** in the settings (Car, under the colour): 16″ black covers, 17″ Aero two-tone (standard),
  18″ Luxury / Trophy and 18″ XPOWER. They show on the car in the home and in the preview.
- **More reliable outside temperature**: the launcher checks the firmware validity flag, like the original panel, and
  no longer shows invalid values such as -40°.
- **Inside temperature hidden**: the car doesn't provide it through the standard properties. The one called "ambient"
  is the outside temperature, which used to show as inside with the option on. The launcher now looks for it among all
  the car properties and writes what it finds in the logs, so it can be added in a future version.
- **CarPlay / Android Auto dongles**: those that show up as an iPhone or an Android phone (e.g. SmartBox) are now
  recognised too. If no session starts after the delay, the device is restarted.
- **What's new popup for every version**, with that version's news.

#### 0.3.5
- **Climate button**: if [MG4 Clima](https://github.com/ernestomicco2026-cell/HVAC-Clima-MG4) is installed it opens it
  directly (the new Tesla-style climate screen), without briefly showing the original climate. Without MG4 Clima
  everything stays as before.

#### 0.3.4
- **The home opens by itself at start-up**: the logs of this version show the MG home often arriving *after* the
  launcher (29 to 81 seconds later), when the start-up check had already ended. Now, until the MG home has appeared,
  the launcher waits for it (up to 3 minutes) and then comes back to the front; *Press Home automatically* also
  retries instead of trying once. Rear camera, CarPlay/Android Auto, calls and an MG home opened on purpose are left alone.
- **No more crashes at start-up**: before the system is unlocked the launcher settings can't be read; the launcher now
  waits for the unlock instead of closing at every start.
- **Large battery percentage** (Settings → Home): swaps km and percentage.

#### 0.3.3
Fixes from testing on the SWI69 (EH32 LL R45 firmware), made with this version's original services.
- **360°/camera button**: the launcher reads the car's camera configuration, like the original MG home. If the car has
  no cameras the button does not appear; if it has them, it opens the same app as the original home (rear camera, AVM
  or 360° view).
- **Switching from radio to Bluetooth** fixed: the launcher asks the car's Media app to change source with the same
  command as the original home, instead of taking the audio itself. No more play/pause flipping.
- **Uninstall from the car**: settings → *Uninstall MG4 Launcher*. It restores the original MG home as default and
  removes the launcher, no computer needed.
- **Bigger inside/outside temperature and battery percentage**, brighter and easy to read while driving.

#### 0.3.2
Same changes as the SWI68 versions 0.8.2 and 0.8.3, with the SWI69 services.
- **Grouped buttons** in the bar: **Climate** (A/C, AUTO, recirculation). One tap opens a panel with big tiles above the
  bar (it closes when you tap outside or by itself after a few seconds); long press: A/C. They also work with the large
  bar, which now has the mini player again. They can be turned off in settings (*Grouped buttons*). The **Comfort**
  group (heated seats and steering wheel) does not appear: on the SWI69 the car's original apps don't use these commands.
- **LKA** (lane keeping) and **OPD** (One Pedal Drive) in the bar, with the car's real state and the same commands as the
  Vehicle settings app: manual command only, nothing automatic at start-up. They only appear if the car has them; they
  can be hidden.
- **Radio logo packs per country**, for FM and DAB: downloaded once (with an integrity check) and then they work
  offline; automatic country (from the car's **time zone**, then the launcher language, confirmed by DAB stations) or
  one or more countries of your choice, *Update* and *Delete* in settings, install from a USB stick. DAB names starting
  with `#` and station variants (e.g. RTL 102.5) find their logo.
- **Station names always shown**: the station list and the favourites always show logo, name and frequency (or DAB+).
  Only the large cover keeps the logo on its own, with the name next to it.
- **Restart of a CarPlay/Android Auto dongle** that does not connect: only with a recognised wireless dongle (never with a
  wired phone or a USB stick), at most 2 attempts per start, never during a call. Adjustable wait and a *Restart
  CarPlay/AA* button in settings.
- Lighter launcher: logs without repetitive system lines, unused texts and icons removed, lighter car images (identical),
  logos no longer inside the app.

#### 0.3.1
**Fixes**
- **CarPlay / Android Auto**: previous, play/pause and next (Media panel and mini player) now work with wireless
  CarPlay adapters too (e.g. AutoKit). Like the original home, the launcher always sends the CarPlay/Android Auto
  service keys (press and release); Android's media commands are used only if that service is not connected.
- CarPlay play/pause is a single toggle key: it is pressed only if the state differs from the one wanted, so choosing
  the CarPlay source no longer pauses the music.
- When CarPlay or Android Auto start playing they become the active source, and the buttons control the phone.
- Diagnostics: every key sent with the service's answer, and the CarPlay playback state.

#### 0.3.0
New generation: same design and features as the SWI68 version 0.8.0, with the SWI69 services.

**New**
- **Charging buttons** (option, replacing the tiles under the car): charge limit (40…100 %), AC current (6 A, 8 A,
  16 A, Max) and start/stop, which detects by itself whether the car is plugged in to charge or for V2L. They use the
  same commands as the Energy app's Charge management, only with values the car accepts, and ask for confirmation
  before starting or stopping. When off, the car gets the space.
- **Recirculation** in the climate bar, with the same command as the original home (hidden if not supported).
- **Large bar** option: bigger climate buttons, the mini player makes room.
- **Date** next to the time (option, off by default), in the chosen language.
- Status shows only while charging or using V2L (type, power, time left): "Ready" and average consumption removed
  (the car always returned an invalid value).
- Tyre **pressure unit**: Automatic (as on the cluster), bar, kPa or psi.
- **Radio logos**: **MG4Launcher/loghi** folder for your own (takes priority), downloaded logos kept for good and
  reused offline, the logo replaces the name on the cover; room for a built-in logo pack.
- **Rear fog light**: Automatic (hidden if the system bar already shows its indicator), Show or Hide.
- **360°** button in the bar, opening the cameras like the original home.
- **Press Home automatically after power-on** (off, 5, 10, 15, 20 or 30 seconds): once only, only over the MG home.
- **What's new** popup on the first start after an update.
- **Polish** language.
- Settings as on SWI68: **Use as default home** switch and **workshop mode** (1, 3 or 7 days with the MG home),
  optional update notice at the top.

**Fixes**
- **Radio ↔ Bluetooth switch**: before starting the music the launcher asks the car for the Bluetooth audio source,
  like the original Media app (the car used to stay on the radio). After 3 seconds the result goes to the logs; if it
  did not start, the Bluetooth page of the Media app opens. With CarPlay connected a notice explains that the iPhone
  audio goes through CarPlay.
- **CarPlay / Android Auto** as the active source: next and play/pause control the phone.
- Installed on an **SWI68** car (or on a device that is not an MG4 SWI69) it shows a notice with a link to the right
  version and does not try to connect.
- If an original app is missing its main screen opens; if it is missing altogether the button is disabled (logged
  once, not on every tap).
- Inside temperature: if the car does not provide it, it is not read again and the option is hidden.
- Empty battery-manager values no longer cause an error every 2 seconds.
- Radio logos without network: retries pause instead of thousands of errors.
- Log upload: a file that is already there no longer stays in the queue.
- The home has its final size from the first frame: the car no longer shrinks when tyre pressure arrives.
- The Map and CarPlay tabs clearly say they are shortcuts; while guiding with CarPlay / Android Auto the panel shows
  the next manoeuvre.
- Your 0.2.x settings (language, decimals, TPMS, inside temperature) are kept.

#### 0.2.7
- **The launcher starts when the car switches on**: if at start-up the system opens the original MG home instead of the
  launcher, the launcher comes back to the front by itself (at most 3 times, and only in the first minute after
  switching on). It does nothing if another app is in front (reversing camera, CarPlay, Android Auto, call, system
  notices) or if you opened the MG home on purpose from the settings. If your car doesn't have the problem, the check
  does nothing.
- **Faster start**: the launcher turns on a small accessibility service by itself ("MG4 Launcher · quick start"),
  which Android connects right at system start-up, before the boot-completed signal (which arrives about 30 seconds
  after switching on). The launcher then comes back to the front as soon as the MG home appears, instead of waiting.
  The service only sees which app is in front, no content, and only works in the first minute after switching on or
  waking the screen; any other accessibility services already on stay as they were. The first check remains as a
  fallback if the service is not active.
- **MG home opened by the Home button**: on some SWI69 the Home button (or an app that remaps buttons, such as
  MG4 Control) opens the MG home by name, ignoring the default home. Now, with the launcher set as home, the service
  replaces the MG home every time it appears, not only at switch-on. It does nothing if you opened it on purpose from
  the launcher settings or if another app is in front; if the MG home comes back more than 3 times in 10 seconds it
  stops for 2 minutes. Without the service only the switch-on check remains.
- At start-up the launcher confirms it is the default home, in case a system update reset it.
- **Android settings** and **Android files** at the end of the car's apps (Apps page), with names and icons different
  from the MG ones; each appears only if the car really has that app. The MG Settings and Files stay as before.
- Apps page: the section title is "CAR" again (0.2.6 showed "Car").
- Diagnostics: new entries for start-up (switch-on, app in front, home recovery, default home, start-up timings,
  accessibility service, MG home replaced from the Home button, default home, button-remapping apps) and for the
  system apps.

#### 0.2.6
- **New settings**: section menu on the left (Car, Home, Appearance, Driving, System) and content on the right,
  no scrolling. Large rows with a short explanation, switches and buttons that follow "Control size", day/night
  theme colours. With right-hand drive the menu moves to the right.
- **Version always visible** at the bottom of the menu, with **Install** when a new version is available.
- **Bluetooth music switching to the radio after a notification**: if the radio starts on its own right after the
  music (Bluetooth, USB or online) pauses, after about 2.5 seconds the launcher resumes the source you were
  listening to. It does nothing if you chose the radio yourself (source, band, station), and at most twice a minute.
- **Inside temperature** can be turned on in the settings (Home section), off by default. When on and the car does
  not provide it, "— °" is shown, never 0°.
- Diagnostics: new entries for the automatic music resume.

#### 0.2.5
- **Control size** in the settings: Normal, Large (×1.15) and Extra large (×1.3), touch controls only.
- **Driving side** (same as car, left or right): with right-hand drive the home screen is mirrored.
- Top-left corner kept free on cars that always show the system light indicator.
- Online music: the button only appears on cars where the feature is enabled (it used to disappear when tapped).

#### 0.2.4
- Inside temperature hidden when the car does not provide it (it could show "0° inside").
- Tyre pressure: if the car service returns 0, the launcher tries the Android car system properties
  (with a new read-only permission).

#### 0.2.3
- **Battery percentage with one decimal** (e.g. 88.1%), can be turned on in the settings.
- **Tyre pressure (TPMS)** under the wheels of the car picture (front under the front wheel, rear under the rear one, in the
  unit chosen on the cluster; amber when the car reports a problem), can be turned on in the settings.
- **Inside temperature** under the outside one, when the car provides it.

#### 0.2.2
- Correct software name (**SWI69**) and repository name (**Mg4-Launcher-SWI69**). If the old Mg4-Launcher-SW169
  repository was saved in the settings, the launcher switches to the new one for updates by itself.

#### 0.2.1
- Correct software name: **SWI69** (not SW169) in the repository, APK files and log folder.

#### 0.2.0
- **Clock** in the battery panel, as large as the range; percentage next to the battery bar.
- **Larger climate controls** for use while driving: temperature and fan with 68 dp buttons on a chip background,
  new **A/C** and **AUTO** buttons; 100 dp bottom bar and a more compact mini player.
- **Fog lights**: rear (and front, if fitted) straight from the bottom bar.
- **Bluetooth and Wi-Fi indicators** (4 bars) at the top right.
- With more than 4 media sources, only the icon for the unselected ones.

#### 0.1.4
- **Automatic log upload** to the developer's private repository (at start, every 30 minutes, with Save log; queued
  when offline), with a switch and status in the settings.
- **Discreet new-version notice** at the bottom right with Update / Later, checked every 6 hours.

#### 0.1.3
- More reliable updates: no more 403 error while checking.

#### 0.1.2
- Redesigned navigation card with phone status and an Open CarPlay / Android Auto button.
- Radio: station list next to the controls (DAB from the radio service, FM from scan and listened stations),
  FM / DAB on top of the list, ★ for favourites, Scan / Refresh; layout adapted to the screen.
- **Multilingual**: Italian, English, Spanish, German, Portuguese, French, Turkish; chosen in the settings, with
  **Same as car** following the system language.

#### 0.1.1
- Cameras button removed: MG4 cars with SWI69 have no 360° camera.
- Navigation only through CarPlay / Android Auto: Home / Work buttons, the "MG" button and the default-navigator
  setting removed; the launcher no longer connects to the MG navigation service.

#### 0.1.0
- First version for **SWI69 Color Radio**, with the design and fixes of SWI68 version 0.4.1.
- Car services rewritten for SWI69 (`caradapter` hub, CarService `bms` properties, standard Android media sessions).
- Climate range **16–30 °C**; radio favourites kept by the launcher; V2L and the car open the Energy app;
  Cameras button like the original SWI69 home; MG navigator button only when present; updates only from this repository.

</details>

<details>
<summary><b>For developers: building, how it talks to the car, notes</b></summary>

#### Building

The launcher is built with the included `build.sh` script, without Gradle; some required Android tools are not in
the repository and must be added to `tools/`. The version is in `version.properties`, the texts of the 7 languages in
`tools/strings.py`. The published APKs are in the `releases/` folder.

#### How it talks to the car

The launcher uses the same system services as the original **SWI69 Color Radio** home: vehicle and battery, climate,
lights, media, radio and CarPlay / Android Auto. It reads the data and sends the car only the commands you touch
(climate, fog lights, sources and tracks); it doesn't change anything in the system.

The CarPlay / Android Auto map can't be shown inside the launcher:
the Map panel shows the phone's directions and opens CarPlay / Android Auto full screen.

#### Notes

- The car image is derived from an official MG photo; trademarks and images belong to their respective owners.
- FM station logos come from [radio-browser.info](https://www.radio-browser.info), a free public database.

</details>

---

> Progetto amatoriale e **non ufficiale**: non è affiliato né approvato da MG Motor o SAIC Motor.
> I nomi MG / MG4 servono solo a indicare l'auto compatibile (infotainment SWI69). Installalo e usalo a tuo rischio.
>
> Hobby project, **not official**: not affiliated with or endorsed by MG Motor or SAIC Motor.
> The MG / MG4 names only identify the compatible car (SWI69 infotainment). Install and use it at your own risk.
