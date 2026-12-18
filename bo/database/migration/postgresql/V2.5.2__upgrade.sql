-- Upgrade del database dalla versione 2.5.1 alla versione 2.5.2
--
-- Contiene tutte le modifiche da applicare per passare dalla 2.5.1 alla 2.5.2, una sezione per
-- issue. Lo script e` idempotente: si puo` rieseguire senza effetti collaterali.
-- Dopo il ritiro della versione precedente del software eseguire V2.5.2__cleanup.sql.


-- =============================================================================================
-- Issue 479: piu` soggetti per dominio e soggetto dell'API
-- =============================================================================================
--
--   soggetti_domini   soggetti del dominio (molti a molti: un soggetto puo` stare in piu` domini
--                     della stessa organizzazione). Comprende sempre il soggetto referente del
--                     dominio (domini.id_soggetto_referente), che diventa il soggetto di default.
--   api.id_soggetto   soggetto dell'API, uno dei soggetti del dominio del servizio: erogatore su
--                     GovWay per le erogazioni, fruitore interno per le fruizioni. Con nome e
--                     versione determina l'univocita` dell'API.
--
-- Migrazione: ogni dominio riceve come unico soggetto il proprio referente e ogni API il
-- referente del dominio del suo servizio, cioe` il soggetto che finora le veniva attribuito
-- implicitamente: configurazione GovWay, monitoraggio e univocita` restano identici.
--
-- Retrocompatibilita` con la versione precedente del software: la colonna api.id_soggetto e`
-- nullable e le foreign key sono ON DELETE CASCADE / SET NULL, cosi` la versione precedente,
-- che non le conosce, puo` continuare a creare API e a cancellare domini e soggetti.
--
-- Lo script va rieseguito subito prima di avviare la nuova versione, per allineare domini e API
-- creati nel frattempo dalla versione precedente. Se nel frattempo la versione precedente ha
-- cambiato il referente di un dominio, le API gia` migrate mantengono il soggetto precedente, che
-- resta tra i soggetti del dominio: il gestore puo` cambiarlo dall'API.

CREATE TABLE IF NOT EXISTS soggetti_domini (
    id_dominio BIGINT NOT NULL,
    id_soggetto BIGINT NOT NULL,
    PRIMARY KEY (id_dominio, id_soggetto),
    CONSTRAINT fk_soggetti_domini_dominio FOREIGN KEY (id_dominio) REFERENCES domini(id) ON DELETE CASCADE,
    CONSTRAINT fk_soggetti_domini_soggetto FOREIGN KEY (id_soggetto) REFERENCES soggetti(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_soggetti_domini_soggetto ON soggetti_domini (id_soggetto);

ALTER TABLE api ADD COLUMN IF NOT EXISTS id_soggetto BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_api_soggetto') THEN
        ALTER TABLE api ADD CONSTRAINT fk_api_soggetto FOREIGN KEY (id_soggetto) REFERENCES soggetti(id) ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_api_soggetto ON api (id_soggetto);

-- Il referente di ogni dominio e` uno dei suoi soggetti
INSERT INTO soggetti_domini (id_dominio, id_soggetto)
SELECT d.id, d.id_soggetto_referente
FROM domini d
WHERE d.id_soggetto_referente IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM soggetti_domini sd
                  WHERE sd.id_dominio = d.id AND sd.id_soggetto = d.id_soggetto_referente);

-- Le API senza soggetto prendono il referente del dominio del servizio
UPDATE api a
SET id_soggetto = d.id_soggetto_referente
FROM api_servizi aps
JOIN servizi s ON s.id = aps.id_servizio
JOIN domini d ON d.id = s.id_dominio
WHERE aps.id_api = a.id
  AND a.id_soggetto IS NULL;


-- =============================================================================================
-- Issue 411: registro di audit delle operazioni
-- =============================================================================================
--
--   audit_operazioni        una riga per operazione tracciata: scritture sulle API del catalogo,
--                           richieste verso la PDND e il monitoraggio GovWay, letture di dati
--                           riservati e configurazioni eseguite dal batch. Riporta chi (utente,
--                           ruoli, organizzazione di sessione, modalita` di autenticazione; mai il
--                           token), quando, su quale risorsa (metodo, path e query string con i
--                           valori dei parametri riservati mascherati), con quale esito, un dettaglio
--                           sintetico in JSON e, se abilitata l'analisi dei contenuti
--                           (audit.analisi_contenuti in configurazione.json), le modifiche
--                           applicate o il payload della richiesta (contenuti). Non ha foreign
--                           key: le righe sono una fotografia e restano consultabili anche dopo
--                           la cancellazione di utenti, servizi e adesioni.
--   stati_adesione.origine  UTENTE o BATCH: distingue nello storico i cambi di stato eseguiti dal
--                           batch di configurazione automatica (per conto dell'utente indicato).
--
-- Retrocompatibilita` con la versione precedente del software: la tabella e` nuova e la colonna
-- origine e` nullable, senza vincoli; la versione precedente le ignora. Nelle righe esistenti, e in
-- quelle scritte dalla versione precedente nel periodo di convivenza, origine resta nulla e vale
-- come cambio di stato di un utente: i cambi di stato fatti dal batch prima della 2.5.2 non sono
-- distinguibili e non vengono migrati. Nessun cleanup necessario.
--
-- La pulizia del registro e` a cura dell'applicazione se si valorizza la property
-- audit.conservazione_giorni (default: nessuna pulizia).

CREATE SEQUENCE IF NOT EXISTS seq_audit_operazioni START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS audit_operazioni (
    id BIGINT NOT NULL,
    id_operazione VARCHAR(255) NOT NULL,
    data TIMESTAMP(6) NOT NULL,
    durata BIGINT,
    origine VARCHAR(255) NOT NULL,
    ambito VARCHAR(255) NOT NULL,
    tipo_operazione VARCHAR(255) NOT NULL,
    operazione VARCHAR(255) NOT NULL,
    metodo_http VARCHAR(255),
    path VARCHAR(4000),
    query VARCHAR(4000),
    ambiente VARCHAR(255),
    tipo_risorsa VARCHAR(255),
    id_risorsa VARCHAR(255),
    descrizione_risorsa VARCHAR(1024),
    id_servizio VARCHAR(255),
    id_adesione VARCHAR(255),
    id_api VARCHAR(255),
    id_organizzazione_erogatrice VARCHAR(255),
    id_organizzazione_aderente VARCHAR(255),
    id_utente VARCHAR(255),
    principal VARCHAR(255),
    ruolo VARCHAR(255),
    ruolo_pdnd VARCHAR(255),
    id_organizzazione VARCHAR(255),
    nome_organizzazione VARCHAR(255),
    ruolo_organizzazione VARCHAR(255),
    ruoli_risorsa VARCHAR(1024),
    modalita_autenticazione VARCHAR(255),
    token_issuer VARCHAR(1024),
    token_subject VARCHAR(255),
    token_id VARCHAR(255),
    token_client VARCHAR(255),
    esito VARCHAR(255) NOT NULL,
    stato_http INTEGER,
    codice_errore VARCHAR(255),
    dettaglio TEXT,
    contenuti TEXT,
    PRIMARY KEY (id),
    CONSTRAINT uk_audit_operazioni_id_operazione UNIQUE (id_operazione)
);

-- contenuti e query: aggiunte dopo la prima stesura della tabella, per le installazioni che l'hanno gia` creata
ALTER TABLE audit_operazioni ADD COLUMN IF NOT EXISTS contenuti TEXT;
ALTER TABLE audit_operazioni ADD COLUMN IF NOT EXISTS query VARCHAR(4000);

CREATE INDEX IF NOT EXISTS idx_audit_operazioni_data ON audit_operazioni (data);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_utente ON audit_operazioni (id_utente);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_risorsa ON audit_operazioni (tipo_risorsa, id_risorsa);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_servizio ON audit_operazioni (id_servizio);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_adesione ON audit_operazioni (id_adesione);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_api ON audit_operazioni (id_api);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_org ON audit_operazioni (id_organizzazione);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_org_erog ON audit_operazioni (id_organizzazione_erogatrice);
CREATE INDEX IF NOT EXISTS idx_audit_operazioni_org_ader ON audit_operazioni (id_organizzazione_aderente);

ALTER TABLE stati_adesione ADD COLUMN IF NOT EXISTS origine VARCHAR(255);
