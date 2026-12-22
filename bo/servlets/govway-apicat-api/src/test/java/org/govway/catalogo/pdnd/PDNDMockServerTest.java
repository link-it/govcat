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
package org.govway.catalogo.pdnd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.pdnd.controllers.PDNDMockServer;
import org.govway.catalogo.servlets.pdnd.mockserver.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.mockserver.model.PurposeState;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Verifica i dati del mock PDND v1, coerenti con quelli del mock v3: stessi identificativi
 * di organizzazioni, e-service, accordi e finalita'.
 */
class PDNDMockServerTest {

	private static final UUID ID_SCONOSCIUTO = UUID.fromString("33333333-3333-3333-3333-333333333333");

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void gliOggettiSonoRestituitiPerIdentificativo(String ambiente) {
		PDNDMockServer server = new PDNDMockServer(ambiente);

		assertEquals(AgreementState.PENDING,
				server.getAgreement(PDNDMockServerV3Test.ACCORDO_IN_ATTESA).getBody().getState());
		assertEquals(AgreementState.ACTIVE,
				server.getAgreement(PDNDMockServerV3Test.ACCORDO_ATTIVO).getBody().getState());

		assertEquals(PurposeState.WAITING_FOR_APPROVAL,
				server.getPurpose(PDNDMockServerV3Test.finalita(5)).getBody().getState());
		assertEquals(5000, server.getPurpose(PDNDMockServerV3Test.FINALITA_IN_ATTESA).getBody()
				.getWaitingForApproval().getThroughput());

		assertEquals("Ente Capofila",
				server.getOrganization(PDNDMockServerV3Test.TENANT_CAPOFILA).getBody().getName());
		assertEquals("c_esempio",
				server.getOrganization(PDNDMockServerV3Test.TENANT_COMUNE).getBody().getExternalId().getId());

		// l'alternanza tra le due varianti di attributi resta, ma l'e-service e' quello richiesto
		for(int i = 0; i < 2; i++) {
			assertEquals("Protocollo Esempio SOAP",
					server.getEService(PDNDMockServerV3Test.ESERVICE_SOAP).getBody().getName());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void gliIdentificativiSconosciutiOttengonoLOggettoDiDefault(String ambiente) {
		PDNDMockServer server = new PDNDMockServer(ambiente);

		assertNotNull(server.getAgreement(ID_SCONOSCIUTO).getBody().getId());
		assertNotNull(server.getPurpose(ID_SCONOSCIUTO).getBody().getId());
		assertNotNull(server.getEService(ID_SCONOSCIUTO).getBody().getId());

		// nome derivato dall'identificativo, che resta quello richiesto
		assertEquals(ID_SCONOSCIUTO, server.getOrganization(ID_SCONOSCIUTO).getBody().getId());
		assertFalse(server.getOrganization(ID_SCONOSCIUTO).getBody().getName().isEmpty());

		assertThrows(NotFoundException.class,
				() -> server.getAgreement(UUID.fromString("eeeee404-0000-0000-0000-000000000000")));
	}
}
