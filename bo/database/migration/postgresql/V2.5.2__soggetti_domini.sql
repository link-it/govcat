-- Migration: piu` soggetti per dominio e soggetto dell'API (Issue 479)
-- Version: 2.5.2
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
-- Lo script e` idempotente. Va rieseguito subito prima di avviare la nuova versione, per
-- allineare domini e API creati nel frattempo dalla versione precedente. Se nel frattempo la
-- versione precedente ha cambiato il referente di un dominio, le API gia` migrate mantengono il
-- soggetto precedente, che resta tra i soggetti del dominio: il gestore puo` cambiarlo dall'API.
-- Dopo il ritiro della versione precedente eseguire V2.5.2__soggetti_domini_cleanup.sql.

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
