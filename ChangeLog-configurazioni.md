# ChangeLog delle configurazioni applicative

Raccoglie, versione per versione, le modifiche alle configurazioni applicative di GovCat che
contano quando si fa l'upgrade di un'installazione: chiavi nuove, rimosse o rinominate, default
cambiati, chiavi diventate obbligatorie o opzionali, modifiche di semantica.
Il dettaglio funzionale delle modifiche resta nel `ChangeLog`; qui c'è solo l'impatto sulle
configurazioni e cosa fare all'upgrade.

Le versioni precedenti alla 2.5.1 non sono censite.

## Configurazioni censite

| Configurazione | Componente | File esterno di installazione | Default nel progetto |
|---|---|---|---|
| Proprietà API | `govcat-api.war` | `/var/govcat/conf/govcat-api.properties` | `bo/servlets/govway-apicat-api/src/main/resources/govcat-api.properties` (placeholder risolti al build dai filter, vedi `src/main/plugin/filters/api.filter.properties`) |
| Proprietà stampe | `govcat-api.war` | `/var/govcat/conf/govcat-stampe.properties` | `bo/servlets/govway-apicat-api/src/main/resources/govcat-stampe.properties` |
| Proprietà batch | `govcat-batch.war` | `/var/govcat/conf/govcat-batch-configurazione.properties` | `bo/servlets/govCatConfigurazioneBatch/src/main/resources/govcat-batch-configurazione.properties` |
| Proprietà configuratore GovWay | `govcat-batch.war` | `/var/govcat/conf/govcat-configuratore.properties` (percorso modificabile con `org.govway.api.catalogo.configuratore.resource.path`) | `bo/servlets/govCatConfigurazioneBatch/src/main/resources/properties/govcat-configuratore.properties` (fino alla 2.5.0 nel jar del configuratore, `configuratore/src/main/resources/properties/`) |
| Configurazione funzionale (workflow, profili, monitoraggio, ...) | API, batch | `/var/govcat/conf/configurazione.json` | `src/main/plugin/plugin/configurazione.json` |
| Proprietà web | `govcat-web.war` | `/var/govcat/conf/govcat-web.properties` | `web/src/main/resources/govcat-web.properties` |
| Configurazione frontend | `govcat-web.war` | `/var/govcat/conf/app-config.json` (override servito dal web) | `frontend/angular/projects/apicat-app/src/assets/config/app-config.json` |
| Logging | tutti i WAR | `/var/govcat/conf/log4j2-govcat-api.xml` (API), `log4j2-govcat-batch.xml` (batch), `log4j2-govcat-web.xml` (web); fino alla 2.5.1 `log4j2.xml`, `govcat-batch-log4j2.xml`, `govcat-web-log4j2.xml` (percorsi modificabili con `org.govway.api.catalogo.log4j2.path`, `org.govway.api.catalogo.batch.log4j2.path`, `org.govway.catalogo.web.log4j2.path`) | `*/src/main/resources/log4j2-govcat-*.xml` (configurazione del WAR), `*/src/main/resources/log4j2-esterno.xml` (modello del file esterno) |

## Legenda

- **Modifica**: `Aggiunta`, `Rimossa`, `Rinominata`, `Default cambiato`, `Semantica cambiata`,
  `Resa opzionale`, `Resa obbligatoria`, `Deprecata`.
- **Azione all'upgrade**:
  - `Nessuna`: chi non la usa non deve fare nulla e il comportamento resta quello di prima.
  - `Valutare`: nessun intervento obbligatorio, ma conviene rivedere il valore.
  - `Obbligatoria`: senza intervento l'installazione non parte o cambia comportamento.

## 2.5.2

### Proprietà batch (`govcat-batch-configurazione.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `db.query.timeout_secondi` | Aggiunta | `300` | `Nessuna`: timeout di ogni singola query JPA del batch; alla scadenza la query viene annullata sul database. Non conta il tempo delle chiamate a GovWay. `0` disattiva il limite. | Issue 500 |

### Proprietà API (`govcat-api.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `audit.abilitato` | Aggiunta | `true` | `Nessuna`: abilita il registro di audit delle operazioni (tabella `audit_operazioni`, da creare con `V2.5.2__upgrade.sql` prima dell'avvio). Con `false` non si registra nulla dalle API; il batch registra comunque le configurazioni automatiche. | Issue 411 |
| `audit.conservazione_giorni` | Aggiunta | `0` = nessuna pulizia | `Valutare`: il registro contiene dati personali; valorizzare con i giorni di conservazione decisi dall'ente per far cancellare le righe più vecchie all'applicazione. | Issue 411 |
| `audit.pulizia.cron` / `audit.pulizia.dimensione_blocco` | Aggiunta | `0 30 3 * * *` / `1000` | `Nessuna`: pianificazione della pulizia del registro (solo con `audit.conservazione_giorni` maggiore di 0) e numero di righe cancellate per transazione. | Issue 411 |
| `audit.digest.algoritmo` | Aggiunta | `SHA-256` | `Nessuna`: algoritmo del digest con cui i contenuti del registro di audit (`audit.analisi_contenuti` = `diff` o `payload`) identificano i file e i contenuti binari senza riportarli. Ammessi `SHA-256`, `SHA-384`, `SHA-512`, `SHA-512/256`, `SHA3-256`, `SHA3-384` e `SHA3-512` (maiuscole o minuscole indifferenti); un altro valore, compresi MD5 e SHA-1, blocca l'avvio dell'API. Ogni riga riporta l'algoritmo usato, quindi cambiarlo non invalida quelle già salvate. Letta all'avvio. | Issue 411 |
| `db.query.timeout_secondi` | Aggiunta | `300` | `Valutare`: timeout di ogni singola query JPA (elenchi, ricerche, conteggi); alla scadenza la query viene annullata sul database e l'API risponde con errore. Prima non c'era limite e una query continuava a girare anche dopo l'abbandono del client. Tenerlo sotto l'eventuale `statement_timeout` impostato sull'utenza del database; `0` disattiva il limite. | Issue 500 |

### Configurazione funzionale (`configurazione.json`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `servizio.api.profili[].domini` (`dominio`, `intermediato`, `url_invocazione`, `url_prefix_collaudo`, `url_prefix_produzione`) | Semantica cambiata | assente = profilo ammesso in tutti i domini | `Nessuna`: gli elementi diventano oggetti; il solo nome del dominio, come finora, resta accettato ed equivale a un oggetto con il solo `dominio`, senza effetti sulla URL. Per differenziare la URL di invocazione predefinita per profilo e dominio si valorizzano i campi della URL (stessa semantica degli omonimi del dominio), eventualmente con voci distinte per i servizi intermediati (`intermediato: true`, fruizioni) e non intermediati (`false`, erogazioni). I valori prevalgono su quelli di dominio, soggetto e configurazione generale, non su quelli di API e servizio. Due voci con lo stesso dominio e lo stesso `intermediato` ma URL diverse, o una voce senza `dominio`, impediscono l'avvio dell'API. Dare URL diverse a profili che stanno sulla stessa API la rende non salvabile (400 `VAL.400.PROFILO.URL.INVOCAZIONE`) e, per le API già esistenti, fa valere il primo profilo nell'ordine della configurazione. La console va aggiornata insieme al backend. | Issue 497 |
| `audit.analisi_contenuti` | Aggiunta | `disabled` | `Valutare`: analisi dei contenuti delle operazioni del registro di audit. `diff` salva le sole modifiche applicate al database dalle operazioni riuscite, `payload` parametri e body della richiesta (file in base64 omessi, valori riservati mascherati), `disabled` nulla; i contenuti salvati si leggono con GET /audit/{id_operazione} e non si mostrano più se la chiave torna a `disabled`. Contengono dati personali e aumentano lo spazio occupato dal registro (`payload` più di `diff`): valutarli insieme ad `audit.conservazione_giorni`. Richiede la colonna `contenuti` di `audit_operazioni` (`V2.5.2__upgrade.sql`). Letta all'avvio: per cambiarla serve il riavvio dell'API. | Issue 411 |
| `generale.sola_lettura` | Aggiunta | `false` | `Nessuna`: con `true` il catalogo passa in modalità sola lettura: tutti gli utenti tranne il gestore consultano servizi e adesioni come prima, ma ogni scrittura (creazione, modifica, cancellazione, cambio di stato, scritture verso la PDND) è rifiutata con 403 `AUT.403.SOLA.LETTURA`. Restano disponibili le operazioni di consultazione esposte in POST (monitoraggio, analisi delle specifiche, token OIDC) e le operazioni personali (profilo, cambio email, richiesta di associazione a un'organizzazione, notifiche segnate come lette, registrazione dei nuovi utenti, proprie impostazioni). Il batch non è interessato. La chiave è letta all'avvio: per cambiarla serve il riavvio dell'API. | Issue 477 |
| `servizio.api.profili[].soggetti` | Semantica cambiata | assente = il profilo non limita il soggetto | `Valutare`: l'ordine della lista ora conta. Il soggetto delle nuove API con il profilo è il primo della lista che appartiene al dominio del servizio (prima la lista ammetteva il profilo solo se conteneva il soggetto referente del dominio). Senza lista si usa il soggetto di default del dominio, come finora. Con più soggetti nei domini conviene elencare nei profili i soggetti giusti nell'ordine di preferenza. | Issue 479 |
| `pdnd[].nome_soggetto` | Semantica cambiata | nessuno | `Valutare`: con più soggetti per dominio la console cerca il produttore PDND (`id_producer`) con il soggetto dell'API, non più con il soggetto referente del dominio, e senza ripiegare sul soggetto di default. Serve una voce `pdnd[]` per ogni soggetto dei domini associato ad API pubblicate su PDND, anche con lo stesso `id_producer`, altrimenti le azioni PDND di quelle API non sono disponibili. Con un solo soggetto per dominio nulla cambia. | Issue 479 |

### Proprietà configuratore GovWay (`govcat-configuratore.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `org.govway.api.catalogo.configuratore.resource.path` | Aggiunta | percorso fissato al build (`/var/govcat/conf/govcat-configuratore.properties`) | `Nessuna`: percorso del file esterno del configuratore, indicato come quello degli altri file di configurazione (system property, ad esempio `-Dorg.govway.api.catalogo.configuratore.resource.path=...`, variabile d'ambiente `ORG_GOVWAY_API_CATALOGO_CONFIGURATORE_RESOURCE_PATH` o chiave di `govcat-batch-configurazione.properties`). Senza valore resta il percorso di prima, indicato da `configuratore.ConfigurazioneExecutor.localProperties` nel file del WAR. Il file del configuratore non è più nel jar del configuratore né in `govcat-api.war`, ma solo in `govcat-batch.war` (`WEB-INF/classes/properties/`): chi lo personalizzava rimaneggiando il jar deve spostare le personalizzazioni nel file esterno. | Issue 508 |

### Logging (file log4j2)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `org.govway.api.catalogo.log4j2.path` / `org.govway.api.catalogo.batch.log4j2.path` / `org.govway.catalogo.web.log4j2.path` | Default cambiato | `/var/govcat/conf/log4j2-govcat-api.xml` / `log4j2-govcat-batch.xml` / `log4j2-govcat-web.xml` (prima `log4j2.xml` / `govcat-batch-log4j2.xml` / `govcat-web-log4j2.xml`) | `Nessuna`: senza la property, se manca il file con il nome nuovo si legge ancora quello con il nome precedente; conviene comunque rinominarlo. Chi valorizza la property non è interessato. La configurazione inclusa nei WAR non si chiama più `log4j2.xml` ma `log4j2-govcat-api.xml`, `log4j2-govcat-batch.xml` e `log4j2-govcat-web.xml`: log4j non la carica più da solo all'avvio della webapp e prima che Spring Boot applichi la configurazione scritta in console i soli errori, senza toccare `/var/govcat/logs`. Il file per la fase di avvio indicato con `log4j2.configurationFile` in `catalina.properties`, usato come workaround con la 2.5.0, non serve più e si può rimuovere. | Issue 509 |
| `logging.level.org.springframework.batch` / `logging.level.org.springframework` (batch) | Rimossa | nessuno: decide il file log4j2 (prima `DEBUG` / `INFO` dall'`application.properties` del jar `business`, che prevaleva sul log4j2) | `Valutare`: i livelli di Spring nel batch sono quelli del file log4j2; nella configurazione del WAR e nel modello `log4j2-esterno.xml` i logger `org.springframework`, `org.hibernate` e root passano da `debug` a `info` (restano a `debug` i logger `batch` e `configuratore`), e l'appender `hibernate` scrive in `govcat-configurazione-batch_hibernate.log` invece che in `govcat-configurazione-batch.log`, già usato dall'appender `batch`. Chi usa un file esterno creato dal modello della 2.5.0 o precedente deve riportare a mano le stesse modifiche, altrimenti tutto Spring finisce a `debug`. La system property `logging.level.org.springframework.batch` in `catalina.properties`, usata come workaround con la 2.5.0, non serve più e si può rimuovere. | Issue 510 |

## 2.5.1

### Proprietà batch (`govcat-batch-configurazione.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `configurazione-automatica.batch.utente_configuratore` | Semantica cambiata, Resa opzionale | nessuno (prima `lorenzo.gestore` nel file del WAR) | `Valutare`: l'autore del cambio di stato dopo la configurazione automatica ora è l'utente che ha richiesto la configurazione; la proprietà è usata solo come fallback, se questo non risulta dallo storico. Se il fallback non è valorizzato o l'utente non esiste, l'adesione va in configurazione `KO` senza invocare GovWay e si ripristina con il retry della configurazione automatica. Chi la valorizzava nel file esterno può lasciarla come fallback. | Issue 422 |

### Proprietà API (`govcat-api.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `monitor.audit.pool_size` | Aggiunta | `10` | `Nessuna`: numero di thread per recuperare l'audit delle transazioni nelle liste con `includi_audit`. | Issue 404 |
| `pdnd.finalita.cache.enabled` / `.ttl` / `.maxElements` | Aggiunta | `true` / `300` secondi / `1000` | `Nessuna`: cache delle finalità lette dalla PDND per il confronto con le quote del rate limiting; serve solo se è configurata `adesione.rate_limiting.finalita`. | Issue 446 |

### Configurazione funzionale (`configurazione.json`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `servizio.note_vetrina` (`abilitato`, `ruoli_abilitati`) | Aggiunta | assente = note non mostrate in vetrina | `Nessuna`: per mostrare le note del servizio nella pagina di vetrina impostare `abilitato` a `true` e indicare in `ruoli_abilitati` i ruoli dell'utente sul servizio che le vedono (`richiedente`, `referente`, `referente_superiore`, `gestore`; i ruoli tecnici valgono come i non tecnici, il gestore solo se elencato, lista vuota = nessuno). Regola la sola visualizzazione: l'API del dettaglio servizio restituisce le note come prima. | Issue 484 |
| `monitoraggio.audit_abilitato` | Aggiunta | assente = disabilitato | `Valutare`: va abilitata per avere il monitoraggio di audit. | Issue 404 |
| `monitoraggio.proprieta_audit` (`nome_gruppo`, `nome_proprieta`, `ambiente`) | Aggiunta | assente | `Valutare`: indica per ciascun ambiente le proprietà custom delle API con il pattern di audit; serve se `audit_abilitato` è `true`. | Issue 404 |
| `servizio.api.profili[].rate_limiting` (`periodi`, `quota_totale`, `quota_fruitore`, con `required` e `ruoli_abilitati`) | Aggiunta | assente = sola quota totale con tutti i periodi; per i profili con `pdnd_type` quota totale e quota fruitore con il solo periodo `giorno` | `Valutare`: le proprietà custom di rate limiting esistenti non vengono migrate ai nuovi campi (il configuratore continua a leggerle). | Issue 402 |
| `servizio.api.profili[].profilo_govway` | Semantica cambiata | assente | `Valutare`: oltre che dal batch e dalle transazioni è usata anche dalle statistiche per scegliere il profilo di interoperabilità con cui interrogare il monitoraggio, quando il soggetto non ha un tipo gateway. Nel monitoraggio il tipo gateway del soggetto ora prevale su questa chiave, come nel batch. Va valorizzata sui profili usati da API non ModI, altrimenti le loro statistiche restano vuote. | Issue 440 |
| `monitoraggio.profilo_govway_default` | Semantica cambiata | `ModI` nella configurazione distribuita | `Valutare`: per statistiche e transazioni è ora solo l'ultimo fallback, dopo `soggetto.profilo_gateway_default`, come nel batch (prima le statistiche usavano sempre questa chiave e le transazioni la usavano subito dopo `profilo_govway` dei profili). Con `soggetto.profilo_gateway_default` valorizzato, le API i cui profili non dichiarano `profilo_govway` sono monitorate con quel profilo, lo stesso con cui le configura il batch. | Issue 440 |
| `monitoraggio.ruoli_abilitati` | Semantica cambiata | lista vuota nella configurazione distribuita | `Valutare`: prima era applicata solo dal frontend, ora anche dalle API di transazioni e statistiche, che rispondono 403 agli utenti senza un ruolo abilitato sul servizio (il ruolo `referente` vale solo per i referenti del servizio, non per gli operatori API dell'organizzazione). Il gestore è sempre ammesso dalle API, anche se non è nella lista. Verificare che la lista comprenda i ruoli che devono consultare il monitoraggio. | Issue 449 |
| `adesione.rate_limiting.stati_autorizzati.collaudo` / `.produzione` | Aggiunta | assente = ricavati dagli stati del workflow (da `autorizzato_collaudo` / `autorizzato_produzione` in poi) | `Valutare` solo con workflow personalizzati i cui nomi di stato non seguono le convenzioni. | Issue 402 |
| `adesione.rate_limiting.finalita.collaudo` / `.produzione` (`nome_gruppo`, `nome_proprieta`) | Aggiunta | assente = nessun confronto con le finalità PDND | `Valutare`: indica per ambiente la proprietà custom delle adesioni con l'identificativo della finalità PDND. Con la chiave valorizzata il riepilogo del rate limiting confronta la quota giornaliera delle adesioni autorizzate con quella della finalità, e il batch legge da lì la finalità da configurare su GovWay al posto della property `configuratore.ScenarioMtlsFruizioniPdnd.<ambiente>.purposeId`. Il gruppo deve essere fra le `adesione.proprieta_custom`, con una classe dato dello stesso ambiente, altrimenti l'API non parte. Per renderla obbligatoria prima della configurazione: classe dato `collaudo_pdnd` / `produzione_pdnd` e la stessa classe fra i `dati_obbligatori` della voce `in_configurazione_*` del workflow delle adesioni. | Issue 446 |

### Proprietà configuratore GovWay (`govcat-configuratore.properties`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `configuratore.ScenarioMtlsFruizioniPdnd.<ambiente>.rateLimiting` | Deprecata, Semantica cambiata | assente | `Valutare`: lo scenario configura una policy per ogni periodo (minuti, orario, giornaliero) delle quote di rate limiting dell'adesione; la property vale solo per le adesioni senza quote, con il comportamento della 2.5.0. Le quote vanno reinserite nel rate limiting delle adesioni: non c'è migrazione automatica dalle proprietà custom. | Issue 446 |
| `configuratore.ScenarioMtlsFruizioniPdnd.<ambiente>.purposeId` | Deprecata | assente | `Valutare`: vale solo se il `configurazione.json` non indica `adesione.rate_limiting.finalita` per l'ambiente; conviene spostare il riferimento nella nuova chiave, usata anche dal riepilogo del rate limiting. | Issue 446 |

### Configurazione frontend (`app-config.json`)

| Chiave | Modifica | Default | Azione all'upgrade | Riferimento |
|---|---|---|---|---|
| `AppConfig.Services.rateLimitingMock` | Aggiunta | `false` | `Nessuna`: dati di esempio solo per sviluppo, in installazione deve restare `false`. | Issue 402 |
