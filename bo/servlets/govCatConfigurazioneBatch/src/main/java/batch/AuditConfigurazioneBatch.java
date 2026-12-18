/*
 * GovCat - GovWay API Catalogue
 * https://github.com/link-it/govcat
 *
 * Copyright (c) 2021-2026 Link.it srl (https://link.it).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3, as published by
 * the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package batch;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.govway.catalogo.core.dao.repositories.AuditOperazioneRepository;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.AuditOperazioneUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Registro di audit delle configurazioni automatiche eseguite dal batch (Issue 411): una riga per
 * ogni tentativo di configurazione di un'adesione su GovWay, con origine {@link OrigineOperazione#BATCH}
 * e l'utente per conto del quale il batch opera (chi ha richiesto lo stato "in configurazione").
 *
 * La riga si scrive in una transazione propria e un errore finisce solo nel log: il registro non deve
 * bloccare la configurazione delle adesioni (es. tabella non ancora creata durante un aggiornamento).
 */
@Component
public class AuditConfigurazioneBatch {

	static final String OPERAZIONE = "configurazioneAutomaticaAdesione";
	static final String TIPO_RISORSA = "adesioni";
	static final String MODALITA = "BATCH";
	/** Codice d'errore della configurazione non eseguita perche' manca l'utente per conto del quale operare. */
	static final String AUTORE_NON_DETERMINATO = "AUTORE_NON_DETERMINATO";

	private static final Logger logger = LoggerFactory.getLogger(AuditConfigurazioneBatch.class);

	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private AuditOperazioneRepository auditOperazioneRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	/**
	 * @param adesione adesione dopo l'esito della configurazione (stato e stato di configurazione aggiornati)
	 * @param autore utente per conto del quale opera il batch, nullo se non determinato
	 * @param statoPrecedente stato dell'adesione prima della configurazione
	 * @param inizio istante di inizio della configurazione (millisecondi)
	 * @param codiceErrore esito negativo (es. KO_TEMPORANEO), nullo se la configurazione e` riuscita
	 * @param messaggio messaggio d'errore della configurazione
	 */
	public void registra(AdesioneEntity adesione, UtenteEntity autore, String statoPrecedente, long inizio,
			String codiceErrore, String messaggio) {
		AuditOperazioneEntity operazione = null;
		try {
			operazione = crea(adesione, autore, statoPrecedente, inizio, codiceErrore, messaggio);
			AuditOperazioneEntity daSalvare = AuditOperazioneUtils.normalizza(operazione);
			TransactionTemplate tx = new TransactionTemplate(this.transactionManager);
			tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
			tx.executeWithoutResult(s -> this.auditOperazioneRepository.save(daSalvare));
		} catch(Exception e) {
			logger.error("Registrazione nel registro di audit della configurazione dell'adesione [" + adesione.getIdAdesione()
					+ "] non riuscita: " + operazione, e);
		}
	}

	static AuditOperazioneEntity crea(AdesioneEntity adesione, UtenteEntity autore, String statoPrecedente, long inizio,
			String codiceErrore, String messaggio) throws Exception {
		AuditOperazioneEntity o = new AuditOperazioneEntity();
		o.setIdOperazione(UUID.randomUUID().toString());
		o.setData(new Date(inizio));
		o.setDurata(System.currentTimeMillis() - inizio);
		o.setOrigine(OrigineOperazione.BATCH);
		o.setAmbito(AMBITO.CONFIGURAZIONE_GOVWAY);
		o.setTipoOperazione(TIPO_OPERAZIONE.SCRITTURA);
		o.setOperazione(OPERAZIONE);
		o.setModalitaAutenticazione(MODALITA);
		o.setTipoRisorsa(TIPO_RISORSA);
		o.setIdRisorsa(adesione.getIdAdesione());
		AuditOperazioneUtils.setAdesione(o, adesione);

		if(autore != null) {
			o.setIdUtente(autore.getIdUtente());
			o.setPrincipal(autore.getPrincipal());
			o.setRuolo(autore.getRuolo() != null ? autore.getRuolo().name() : null);
			o.setRuoloPdnd(autore.getRuoloPdnd() != null ? autore.getRuoloPdnd().name() : null);
		}

		o.setEsito(codiceErrore == null ? ESITO.OK : ESITO.KO);
		o.setCodiceErrore(codiceErrore);

		Map<String, Object> dettaglio = new LinkedHashMap<>();
		dettaglio.put("stato_precedente", statoPrecedente);
		dettaglio.put("stato", adesione.getStato());
		dettaglio.put("stato_configurazione", adesione.getStatoConfigurazione() != null ? adesione.getStatoConfigurazione().name() : null);
		dettaglio.put("tentativo", adesione.getTentativi());
		dettaglio.put("messaggio", messaggio);
		o.setDettaglio(JSON.writeValueAsString(dettaglio));
		return o;
	}
}
