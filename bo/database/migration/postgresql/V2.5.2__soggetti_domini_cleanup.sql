-- Cleanup: piu` soggetti per dominio e soggetto dell'API (Issue 479)
-- Version: 2.5.2
--
-- Da eseguire solo dopo il ritiro della versione precedente del software (< 2.5.2), che non
-- valorizza api.id_soggetto e non aggiorna soggetti_domini. Riallinea gli ultimi dati scritti
-- dalla versione precedente e rende obbligatorio il soggetto dell'API.

INSERT INTO soggetti_domini (id_dominio, id_soggetto)
SELECT d.id, d.id_soggetto_referente
FROM domini d
WHERE d.id_soggetto_referente IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM soggetti_domini sd
                  WHERE sd.id_dominio = d.id AND sd.id_soggetto = d.id_soggetto_referente);

UPDATE api a
SET id_soggetto = d.id_soggetto_referente
FROM api_servizi aps
JOIN servizi s ON s.id = aps.id_servizio
JOIN domini d ON d.id = s.id_dominio
WHERE aps.id_api = a.id
  AND a.id_soggetto IS NULL;

ALTER TABLE api ALTER COLUMN id_soggetto SET NOT NULL;
