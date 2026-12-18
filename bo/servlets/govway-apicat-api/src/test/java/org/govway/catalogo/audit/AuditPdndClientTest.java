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
package org.govway.catalogo.audit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.UUID;

import org.govway.catalogo.pdnd.controllers.IPDNDClient;
import org.govway.catalogo.servlets.pdnd.model.Agreement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Segnalazione al registro di audit delle operazioni invocate sulla PDND (Issue 411).
 */
class AuditPdndClientTest {

	private static final UUID ID = UUID.randomUUID();

	@AfterEach
	void tearDown() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	void operazioneSegnalataEDelegata() {
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
		AuditContesto contesto = new AuditContesto();
		contesto.inizia();
		IPDNDClient client = mock(IPDNDClient.class);
		ResponseEntity<Agreement> risposta = ResponseEntity.ok(new Agreement());
		when(client.getAgreement(ID)).thenReturn(risposta);

		IPDNDClient tracciato = AuditPdndClient.traccia(client, contesto, "collaudo");

		assertSame(risposta, tracciato.getAgreement(ID));
		verify(client).getAgreement(ID);
		assertTrue(contesto.getRaccolta().orElseThrow().getOperazioniPdnd().contains("collaudo:getAgreement"));
	}

	@Test
	void eserviceDellAccordoRestituitoSegnalato() {
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
		AuditContesto contesto = new AuditContesto();
		contesto.inizia();
		IPDNDClient client = mock(IPDNDClient.class);
		UUID eservice = UUID.randomUUID();
		Agreement accordo = new Agreement();
		accordo.setEserviceId(eservice);
		when(client.approveAgreement(ID)).thenReturn(ResponseEntity.ok(accordo));

		AuditPdndClient.traccia(client, contesto, "collaudo").approveAgreement(ID);

		assertEquals(java.util.Set.of(eservice.toString()), contesto.getRaccolta().orElseThrow().getEservicePdnd());
	}

	@Test
	void eccezioneDelClientPropagataInvariata() {
		IPDNDClient client = mock(IPDNDClient.class);
		IllegalStateException errore = new IllegalStateException("PDND non raggiungibile");
		when(client.getAgreement(ID)).thenThrow(errore);

		IPDNDClient tracciato = AuditPdndClient.traccia(client, new AuditContesto(), "produzione");

		assertSame(errore, assertThrows(IllegalStateException.class, () -> tracciato.getAgreement(ID)));
	}

	/** Nome dell'oggetto PDND restituito: usato come nome della risorsa se non c'e` un'API del catalogo. */
	@Test
	void nomeDellAttributoRestituitoSegnalato() {
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
		AuditContesto contesto = new AuditContesto();
		contesto.inizia();
		IPDNDClient client = mock(IPDNDClient.class);
		org.govway.catalogo.servlets.pdnd.model.Attribute attributo = new org.govway.catalogo.servlets.pdnd.model.Attribute();
		attributo.setName("Iscrizione albo");
		when(client.getAttribute(ID)).thenReturn(ResponseEntity.ok(attributo));

		AuditPdndClient.traccia(client, contesto, "collaudo").getAttribute(ID);

		org.govway.catalogo.core.orm.entity.AuditOperazioneEntity o = new org.govway.catalogo.core.orm.entity.AuditOperazioneEntity();
		contesto.getRaccolta().orElseThrow().applicaRisorsa(o);
		assertEquals("Iscrizione albo", o.getDescrizioneRisorsa());
	}

	/** Elenco di accordi: si segnalano gli e-service di tutti, l'API si determina solo se e` uno. */
	@Test
	void eserviceDegliAccordiRestituitiSegnalati() {
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
		AuditContesto contesto = new AuditContesto();
		contesto.inizia();
		UUID eservice = UUID.randomUUID();
		Agreement a1 = new Agreement();
		a1.setEserviceId(eservice);
		Agreement a2 = new Agreement();
		a2.setEserviceId(eservice);
		org.govway.catalogo.servlets.pdnd.model.Agreements accordi = new org.govway.catalogo.servlets.pdnd.model.Agreements();
		accordi.setAgreements(java.util.List.of(a1, a2));

		AuditPdndClient.segnala(accordi, contesto);

		assertEquals(java.util.Set.of(eservice.toString()), contesto.getRaccolta().orElseThrow().getEservicePdnd());
	}
}
