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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Map;

import org.govway.catalogo.core.dao.repositories.AuditOperazioneRepository;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Riga di audit delle configurazioni del batch (Issue 411).
 */
class AuditConfigurazioneBatchTest {

	private AdesioneEntity adesione;
	private UtenteEntity autore;

	@BeforeEach
	void setUp() {
		OrganizzazioneEntity erogatrice = new OrganizzazioneEntity();
		erogatrice.setIdOrganizzazione("org-erogatrice");
		SoggettoEntity referente = new SoggettoEntity();
		referente.setOrganizzazione(erogatrice);
		DominioEntity dominio = new DominioEntity();
		dominio.setSoggettoReferente(referente);
		ServizioEntity servizio = new ServizioEntity();
		servizio.setIdServizio("servizio-1");
		servizio.setNome("Anagrafe");
		servizio.setVersione("1");
		servizio.setDominio(dominio);

		OrganizzazioneEntity aderente = new OrganizzazioneEntity();
		aderente.setIdOrganizzazione("org-aderente");
		SoggettoEntity soggetto = new SoggettoEntity();
		soggetto.setNome("Comune");
		soggetto.setOrganizzazione(aderente);

		adesione = new AdesioneEntity();
		adesione.setIdAdesione("adesione-1");
		adesione.setServizio(servizio);
		adesione.setSoggetto(soggetto);
		adesione.setStato("collaudo_configurato");
		adesione.setTentativi(1);

		autore = new UtenteEntity();
		autore.setIdUtente("utente-1");
		autore.setPrincipal("mrossi");
		autore.setRuolo(UtenteEntity.Ruolo.AMMINISTRATORE);
	}

	@Test
	void rigaConfigurazioneRiuscita() throws Exception {
		AuditOperazioneEntity o = AuditConfigurazioneBatch.crea(adesione, autore, "collaudo_in_configurazione", System.currentTimeMillis(), null, null);

		assertEquals(OrigineOperazione.BATCH, o.getOrigine());
		assertEquals(AMBITO.CONFIGURAZIONE_GOVWAY, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.SCRITTURA, o.getTipoOperazione());
		assertEquals(AuditConfigurazioneBatch.OPERAZIONE, o.getOperazione());
		assertEquals(ESITO.OK, o.getEsito());
		assertNull(o.getCodiceErrore());
		assertEquals("adesioni", o.getTipoRisorsa());
		assertEquals("adesione-1", o.getIdRisorsa());
		assertEquals("adesione-1", o.getIdAdesione());
		assertEquals("servizio-1", o.getIdServizio());
		assertEquals("org-erogatrice", o.getIdOrganizzazioneErogatrice());
		assertEquals("org-aderente", o.getIdOrganizzazioneAderente());
		assertEquals("Anagrafe v1 - Comune", o.getDescrizioneRisorsa());
		// il batch opera per conto dell'utente che ha richiesto la configurazione
		assertEquals("utente-1", o.getIdUtente());
		assertEquals("mrossi", o.getPrincipal());
		assertEquals("AMMINISTRATORE", o.getRuolo());
		assertEquals("BATCH", o.getModalitaAutenticazione());

		Map<String, Object> dettaglio = new ObjectMapper().readValue(o.getDettaglio(), new TypeReference<Map<String, Object>>() {});
		assertEquals("collaudo_in_configurazione", dettaglio.get("stato_precedente"));
		assertEquals("collaudo_configurato", dettaglio.get("stato"));
		assertEquals(1, dettaglio.get("tentativo"));
	}

	@Test
	void rigaConfigurazioneFallitaSenzaAutore() throws Exception {
		adesione.setStato("collaudo_in_configurazione");
		adesione.setStatoConfigurazione(AdesioneEntity.STATO_CONFIGURAZIONE.RETRY);

		AuditOperazioneEntity o = AuditConfigurazioneBatch.crea(adesione, null, "collaudo_in_configurazione", System.currentTimeMillis(),
				"KO_TEMPORANEO", "GovWay non raggiungibile");

		assertEquals(ESITO.KO, o.getEsito());
		assertEquals("KO_TEMPORANEO", o.getCodiceErrore());
		assertNull(o.getIdUtente());
		Map<String, Object> dettaglio = new ObjectMapper().readValue(o.getDettaglio(), new TypeReference<Map<String, Object>>() {});
		assertEquals("RETRY", dettaglio.get("stato_configurazione"));
		assertEquals("GovWay non raggiungibile", dettaglio.get("messaggio"));
	}

	@Test
	void erroreDelRegistroNonBloccaLaConfigurazione() {
		AuditOperazioneRepository repository = mock(AuditOperazioneRepository.class);
		when(repository.save(any())).thenThrow(new RuntimeException("relation audit_operazioni does not exist"));
		PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
		when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

		AuditConfigurazioneBatch audit = new AuditConfigurazioneBatch();
		ReflectionTestUtils.setField(audit, "auditOperazioneRepository", repository);
		ReflectionTestUtils.setField(audit, "transactionManager", tm);

		assertDoesNotThrow(() -> audit.registra(adesione, autore, "collaudo_in_configurazione", System.currentTimeMillis(), null, null));
		verify(repository).save(any());
		verify(tm).rollback(any());
	}
}
