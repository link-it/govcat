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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.pdnd.controllers.PDNDMockServerV3;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Agreement;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Agreements;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Document;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EService;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptor;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptorState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceEvent;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceTechnology;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Purpose;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeVersionState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Purposes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Tenant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

/**
 * Verifica i dati e il comportamento del mock PDND v3: lettura dei dati simulati nei modelli
 * generati, ricerca per identificativo, paginazione e filtri, stato in memoria di accordi e
 * finalita' secondo le regole della PDND.
 *
 * Gli identificativi sono quelli concordati con il dataset dell'ambiente di test.
 */
class PDNDMockServerV3Test {

	static final UUID TENANT_CAPOFILA = tenant(1);
	static final UUID TENANT_COMUNE = tenant(2);
	static final UUID TENANT_ADERENTE = tenant(3);
	static final UUID TENANT_AGENZIA = tenant(4);

	static final UUID ESERVICE_REST = UUID.fromString("e5e70000-0000-4000-8000-000000000001");
	static final UUID ESERVICE_SOAP = UUID.fromString("e5e70000-0000-4000-8000-000000000002");
	static final UUID ESERVICE_AUDIT = UUID.fromString("e5e70000-0000-4000-8000-000000000003");
	static final UUID ESERVICE_AGENZIA = UUID.fromString("e5e70000-0000-4000-8000-000000000004");

	static final UUID DESCRITTORE_REST = UUID.fromString("de5c0000-0000-4000-8000-000000000001");
	static final UUID DESCRITTORE_SOAP = UUID.fromString("de5c0000-0000-4000-8000-000000000002");

	static final UUID ACCORDO_ATTIVO = accordo(1);
	static final UUID ACCORDO_IN_ATTESA = accordo(2);
	static final UUID ACCORDO_SOSPESO_DA_EROGATORE = accordo(3);
	static final UUID ACCORDO_RIFIUTATO = accordo(4);
	static final UUID ACCORDO_SOSPESO_DA_ENTRAMBI = accordo(9);
	static final UUID ACCORDO_SOSPESO_DALLA_PIATTAFORMA = accordo(10);
	static final UUID ACCORDO_FRUIZIONE = accordo(13);

	static final UUID FINALITA_ATTIVA = finalita(1);
	static final UUID FINALITA_IN_ATTESA = finalita(3);
	static final UUID FINALITA_SOSPESA_DA_EROGATORE = finalita(4);
	static final UUID FINALITA_PRIMA_APPROVAZIONE = finalita(5);
	static final UUID FINALITA_SOSPESA_DAL_FRUITORE = finalita(10);
	static final UUID FINALITA_SOSPESA_DA_ENTRAMBI = finalita(11);
	static final UUID FINALITA_FRUIZIONE = finalita(12);

	static final UUID CLIENT_COMUNE = UUID.fromString("c1e70000-0000-4000-8000-000000000001");
	static final String KID_COMUNE = "kid-esempio-01";

	private static final UUID ID_SCONOSCIUTO = UUID.fromString("33333333-3333-3333-3333-333333333333");
	private static final UUID ID_NON_TROVATO = UUID.fromString("eeeee404-0000-0000-0000-000000000000");

	private static final String MOTIVAZIONE = "La richiesta non riporta la finalita' del trattamento dei dati";

	static UUID tenant(int n) {
		return UUID.fromString(String.format("7e570000-0000-4000-8000-%012d", n));
	}

	static UUID accordo(int n) {
		return UUID.fromString(String.format("a9e70000-0000-4000-8000-%012d", n));
	}

	static UUID finalita(int n) {
		return UUID.fromString(String.format("90e70000-0000-4000-8000-%012d", n));
	}

	// ==================== dati simulati ====================

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void leRisposteSimulateSonoLeggibili(String ambiente) {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		assertNotNull(server.getStatus().getBody().getStatus());

		assertNotNull(server.getTenant(TENANT_CAPOFILA).getBody().getExternalId().getValue());
		assertNotNull(server.getTenant(TENANT_CAPOFILA).getBody().getKind());
		assertFalse(server.getTenants(0, 50, "ente_capofila", null).getBody().getResults().isEmpty());

		assertNotNull(server.getEService(ESERVICE_REST).getBody().getProducerId());
		assertFalse(server.getEServices(0, 50, null, null, null, null, null, null, null, null)
				.getBody().getResults().isEmpty());

		assertNotNull(server.getEServiceDescriptor(ESERVICE_REST, DESCRITTORE_REST).getBody().getState());
		assertFalse(server.getEServiceDescriptors(ESERVICE_REST, 0, 50, null).getBody().getResults().isEmpty());
		assertFalse(server.getEServiceDescriptorDocuments(ESERVICE_REST, DESCRITTORE_REST, 0, 50).getBody()
				.getResults().isEmpty());

		assertNotNull(server.getEServiceDescriptorCertifiedAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().get(0).getAttribute().getCode());
		assertFalse(server.getEServiceDescriptorDeclaredAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().isEmpty());
		assertFalse(server.getEServiceDescriptorVerifiedAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().isEmpty());

		assertNotNull(server.getAgreement(ACCORDO_ATTIVO).getBody().getState());
		assertFalse(server.getAgreements(0, 50, null, null, null, null, null).getBody().getResults().isEmpty());
		assertFalse(server.getAgreementPurposes(ACCORDO_ATTIVO, 50, 0).getBody().getResults().isEmpty());

		assertNotNull(server.getPurpose(FINALITA_ATTIVA).getBody().getCurrentVersion().getDailyCalls());
		assertNotNull(server.getPurposeAgreement(FINALITA_ATTIVA).getBody().getId());

		assertNotNull(server.getClient(CLIENT_COMUNE).getBody().getConsumerId());
		assertNotNull(server.getJWKByKid(KID_COMUNE).getBody().getJwk().getKty());

		UUID certificato = server.getCertifiedAttributes(0, 50).getBody().getResults().get(0).getId();
		assertNotNull(server.getCertifiedAttribute(certificato).getBody().getCode());
		UUID dichiarato = server.getEServiceDescriptorDeclaredAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().get(0).getAttribute().getId();
		assertNotNull(server.getDeclaredAttribute(dichiarato).getBody().getName());
		UUID verificato = server.getEServiceDescriptorVerifiedAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().get(0).getAttribute().getId();
		assertNotNull(server.getVerifiedAttribute(verificato).getBody().getName());
	}

	/**
	 * Identificativi e nomi sono il contratto con il dataset dell'ambiente di test.
	 */
	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void iDatiSimulatiRispettanoLaSpecificaDelDataset(String ambiente) {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		assertTenant(server, TENANT_CAPOFILA, "Ente Capofila", "ente_capofila");
		assertTenant(server, TENANT_COMUNE, "Comune di Esempio", "c_esempio");
		assertTenant(server, TENANT_ADERENTE, "Ente Aderente", "ente_aderente");
		assertTenant(server, TENANT_AGENZIA, "Agenzia Nazionale Esempio", "ag_naz_esempio");

		assertEquals("Anagrafe Esempio REST", server.getEService(ESERVICE_REST).getBody().getName());
		assertEquals("Protocollo Esempio SOAP", server.getEService(ESERVICE_SOAP).getBody().getName());
		assertEquals(EServiceTechnology.SOAP, server.getEService(ESERVICE_SOAP).getBody().getTechnology());
		assertEquals("Certificati Esempio Audit", server.getEService(ESERVICE_AUDIT).getBody().getName());
		assertEquals("Residenza Nazionale Esempio", server.getEService(ESERVICE_AGENZIA).getBody().getName());
		assertEquals(TENANT_AGENZIA, server.getEService(ESERVICE_AGENZIA).getBody().getProducerId());

		// un descrittore pubblicato per e-service, numerato come l'e-service
		for(int n = 1; n <= 4; n++) {
			UUID eservice = UUID.fromString(String.format("e5e70000-0000-4000-8000-%012d", n));
			UUID descrittore = UUID.fromString(String.format("de5c0000-0000-4000-8000-%012d", n));
			assertEquals(EServiceDescriptorState.PUBLISHED,
					server.getEServiceDescriptor(eservice, descrittore).getBody().getState());
		}

		// accordi dell'e-service REST, uno per stato nell'ordine della specifica
		AgreementState[] statiAccordi = {AgreementState.ACTIVE, AgreementState.PENDING, AgreementState.SUSPENDED,
				AgreementState.REJECTED, AgreementState.ARCHIVED, AgreementState.MISSING_CERTIFIED_ATTRIBUTES,
				AgreementState.DRAFT};
		for(int i = 0; i < statiAccordi.length; i++) {
			Agreement accordo = server.getAgreement(accordo(i + 1)).getBody();
			assertEquals(statiAccordi[i], accordo.getState());
			assertEquals(ESERVICE_REST, accordo.getEserviceId());
		}

		// finalita', una per caso
		assertEquals(1000, versioneCorrente(server, 1).getDailyCalls());
		assertEquals(PurposeVersionState.ACTIVE, versioneCorrente(server, 1).getState());
		assertEquals(100, versioneCorrente(server, 2).getDailyCalls());
		assertEquals(PurposeVersionState.ACTIVE, versioneCorrente(server, 3).getState());
		assertEquals(PurposeVersionState.WAITING_FOR_APPROVAL,
				server.getPurpose(finalita(3)).getBody().getWaitingForApprovalVersion().getState());
		assertEquals(PurposeVersionState.SUSPENDED, versioneCorrente(server, 4).getState());
		Purpose soloInAttesa = server.getPurpose(finalita(5)).getBody();
		assertNull(soloInAttesa.getCurrentVersion());
		assertEquals(PurposeVersionState.WAITING_FOR_APPROVAL, soloInAttesa.getWaitingForApprovalVersion().getState());
		Purpose soloRifiutata = server.getPurpose(finalita(6)).getBody();
		assertNull(soloRifiutata.getCurrentVersion());
		assertNull(soloRifiutata.getWaitingForApprovalVersion());
		assertEquals(PurposeVersionState.REJECTED, soloRifiutata.getRejectedVersion().getState());
		assertEquals(PurposeVersionState.ARCHIVED, versioneCorrente(server, 7).getState());
		assertEquals(PurposeVersionState.DRAFT, versioneCorrente(server, 8).getState());
		assertEquals(PurposeVersionState.ACTIVE, versioneCorrente(server, 9).getState());
		assertEquals(PurposeVersionState.REJECTED, server.getPurpose(finalita(9)).getBody().getRejectedVersion().getState());
	}

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void iDatiSimulatiNonRiportanoEntiReali(String ambiente) {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		for(Tenant tenant: server.getTenants(0, 50, null, null).getBody().getResults()) {
			assertTrue(tenant.getName().contains("Esempio") || tenant.getName().startsWith("Ente "),
					"nome di tenant non generico: " + tenant.getName());
		}
	}

	private void assertTenant(PDNDMockServerV3 server, UUID id, String nome, String ipa) {
		Tenant tenant = server.getTenant(id).getBody();
		assertEquals(nome, tenant.getName());
		assertEquals("IPA", tenant.getExternalId().getOrigin());
		assertEquals(ipa, tenant.getExternalId().getValue());
	}

	private org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeVersion versioneCorrente(
			PDNDMockServerV3 server, int n) {
		return server.getPurpose(finalita(n)).getBody().getCurrentVersion();
	}

	/**
	 * I dati simulati coprono l'intero ciclo di vita, cosi' da consentire la prova di tutte
	 * le azioni disponibili sui fruitori senza dipendere da un ambiente PDND reale.
	 */
	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void gliAccordiSimulatiCopronoTuttiGliStati(String ambiente) {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		List<Agreement> accordi = server.getAgreements(0, 50, null, null, null, null, List.of(ESERVICE_REST))
				.getBody().getResults();

		for(AgreementState stato: AgreementState.values()) {
			assertTrue(accordi.stream().anyMatch(a -> stato.equals(a.getState())),
					"manca un accordo simulato in stato " + stato);
		}

		// le tre sospensioni sono distinte: la riattivazione dell'erogatore non sempre riattiva l'accordo
		assertTrue(accordi.stream().anyMatch(a -> Boolean.TRUE.equals(a.isSuspendedByProducer())
				&& !Boolean.TRUE.equals(a.isSuspendedByConsumer())));
		assertTrue(accordi.stream().anyMatch(a -> Boolean.TRUE.equals(a.isSuspendedByConsumer())
				&& !Boolean.TRUE.equals(a.isSuspendedByProducer())));
		assertTrue(accordi.stream().anyMatch(a -> Boolean.TRUE.equals(a.isSuspendedByProducer())
				&& Boolean.TRUE.equals(a.isSuspendedByConsumer())));
		assertTrue(accordi.stream().anyMatch(a -> Boolean.TRUE.equals(a.isSuspendedByPlatform())));

		// l'accordo rifiutato riporta la motivazione, come nella PDND
		assertTrue(accordi.stream().anyMatch(a -> AgreementState.REJECTED.equals(a.getState())
				&& a.getRejectionReason() != null));
	}

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void leFinalitaSimulateCopronoTuttiGliStati(String ambiente) {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		List<Purpose> finalita = server.getAgreementPurposes(ACCORDO_ATTIVO, 50, 0).getBody().getResults();

		for(PurposeVersionState stato: PurposeVersionState.values()) {
			assertTrue(finalita.stream().anyMatch(p -> stato.equals(statoVersione(p))),
					"manca una finalita' simulata in stato " + stato);
		}

		assertTrue(finalita.stream().anyMatch(p -> Boolean.TRUE.equals(p.isSuspendedByProducer())
				&& !Boolean.TRUE.equals(p.isSuspendedByConsumer())));
		assertTrue(finalita.stream().anyMatch(p -> Boolean.TRUE.equals(p.isSuspendedByConsumer())
				&& !Boolean.TRUE.equals(p.isSuspendedByProducer())));
		assertTrue(finalita.stream().anyMatch(p -> Boolean.TRUE.equals(p.isSuspendedByProducer())
				&& Boolean.TRUE.equals(p.isSuspendedByConsumer())));

		// finalita' in attesa della prima approvazione: non ha una versione corrente
		assertTrue(finalita.stream().anyMatch(p -> p.getCurrentVersion() == null
				&& p.getWaitingForApprovalVersion() != null));
	}

	/**
	 * Stato della finalita' con la stessa precedenza applicata dal client: versione corrente,
	 * altrimenti quella in attesa di approvazione, altrimenti quella rifiutata.
	 */
	private PurposeVersionState statoVersione(Purpose purpose) {
		if(purpose.getCurrentVersion() != null) {
			return purpose.getCurrentVersion().getState();
		}
		if(purpose.getWaitingForApprovalVersion() != null) {
			return purpose.getWaitingForApprovalVersion().getState();
		}
		return purpose.getRejectedVersion() != null ? purpose.getRejectedVersion().getState() : null;
	}

	// ==================== ricerca per identificativo ====================

	@Test
	void gliOggettiSonoRestituitiPerIdentificativo() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertEquals(ESERVICE_SOAP, server.getEService(ESERVICE_SOAP).getBody().getId());
		assertEquals(DESCRITTORE_SOAP, server.getEServiceDescriptor(ESERVICE_SOAP, DESCRITTORE_SOAP).getBody().getId());
		assertEquals(ACCORDO_IN_ATTESA, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getId());
		assertEquals(AgreementState.PENDING, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
		assertEquals(FINALITA_IN_ATTESA, server.getPurpose(FINALITA_IN_ATTESA).getBody().getId());
		assertEquals(TENANT_AGENZIA, server.getTenant(TENANT_AGENZIA).getBody().getId());
		assertEquals(CLIENT_COMUNE, server.getClient(CLIENT_COMUNE).getBody().getId());
		assertEquals(KID_COMUNE, server.getJWKByKid(KID_COMUNE).getBody().getJwk().getKid());
	}

	@Test
	void unIdentificativoSconosciutoOttieneNonTrovato() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertThrows(NotFoundException.class, () -> server.getAgreement(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getPurpose(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getPurposeAgreement(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getAgreementPurposes(ID_SCONOSCIUTO, 50, 0));
		assertThrows(NotFoundException.class, () -> server.getEService(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getEServiceDescriptors(ID_SCONOSCIUTO, 0, 50, null));
		assertThrows(NotFoundException.class, () -> server.getEServiceDescriptor(ESERVICE_REST, ID_SCONOSCIUTO));
		// il descrittore esiste, ma appartiene a un altro e-service
		assertThrows(NotFoundException.class, () -> server.getEServiceDescriptor(ESERVICE_REST, DESCRITTORE_SOAP));
		assertThrows(NotFoundException.class,
				() -> server.getEServiceDescriptorDocuments(ESERVICE_REST, ID_SCONOSCIUTO, 0, 50));
		assertThrows(NotFoundException.class, () -> server.getTenant(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getTenantCertifiedAttributes(ID_SCONOSCIUTO, 0, 50));
		assertThrows(NotFoundException.class, () -> server.getClient(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getJWKByKid("kid-sconosciuto"));
		assertThrows(NotFoundException.class, () -> server.getCertifiedAttribute(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getDeclaredAttribute(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.getVerifiedAttribute(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.approveAgreement(ID_SCONOSCIUTO));
		assertThrows(NotFoundException.class, () -> server.suspendPurpose(ID_SCONOSCIUTO));
	}

	/**
	 * Il client ricava il tipo di un attributo provando in sequenza certificati, dichiarati e
	 * verificati: ogni registro deve rispondere 404 per gli attributi degli altri.
	 */
	@Test
	void ogniAttributoEPresenteSoloNelProprioRegistro() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		UUID dichiarato = server.getEServiceDescriptorDeclaredAttributes(ESERVICE_REST, DESCRITTORE_REST, 0, 50)
				.getBody().getResults().get(0).getAttribute().getId();

		assertThrows(NotFoundException.class, () -> server.getCertifiedAttribute(dichiarato));
		assertEquals(dichiarato, server.getDeclaredAttribute(dichiarato).getBody().getId());
		assertThrows(NotFoundException.class, () -> server.getVerifiedAttribute(dichiarato));
	}

	@Test
	void gliIdentificativiConvenzionaliSimulanoGliErrori() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertThrows(NotFoundException.class, () -> server.getAgreement(ID_NON_TROVATO));
		assertThrows(BadRequestException.class,
				() -> server.getAgreement(UUID.fromString("eeeee400-0000-0000-0000-000000000000")));
		assertThrows(InternalException.class,
				() -> server.getPurpose(UUID.fromString("eeeee500-0000-0000-0000-000000000000")));
	}

	// ==================== paginazione e filtri ====================

	@Test
	void leCollezioniSonoPaginate() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Agreements tutti = server.getAgreements(0, 50, null, null, null, null, null).getBody();
		int totale = tutti.getResults().size();
		assertEquals(totale, tutti.getPagination().getTotalCount());
		assertTrue(totale > 3, "servono piu' accordi simulati per verificare la paginazione");

		Agreements prima = server.getAgreements(0, 3, null, null, null, null, null).getBody();
		assertEquals(3, prima.getResults().size());
		assertEquals(totale, prima.getPagination().getTotalCount());
		assertEquals(0, prima.getPagination().getOffset());
		assertEquals(3, prima.getPagination().getLimit());

		Agreements seconda = server.getAgreements(3, 3, null, null, null, null, null).getBody();
		assertEquals(tutti.getResults().get(3).getId(), seconda.getResults().get(0).getId());

		// l'ultima pagina e' parziale, oltre la fine la pagina e' vuota
		assertEquals(1, server.getAgreements(totale - 1, 3, null, null, null, null, null).getBody()
				.getResults().size());
		Agreements oltre = server.getAgreements(totale, 3, null, null, null, null, null).getBody();
		assertTrue(oltre.getResults().isEmpty());
		assertEquals(totale, oltre.getPagination().getTotalCount());

		// tutte le pagine insieme restituiscono l'intera collezione, senza ripetizioni
		Set<UUID> visti = new java.util.HashSet<>();
		for(int offset = 0; offset < totale; offset += 4) {
			server.getAgreements(offset, 4, null, null, null, null, null).getBody().getResults()
					.forEach(a -> assertTrue(visti.add(a.getId())));
		}
		assertEquals(totale, visti.size());

		assertThrows(BadRequestException.class, () -> server.getAgreements(-1, 3, null, null, null, null, null));
		assertThrows(BadRequestException.class, () -> server.getAgreements(0, 0, null, null, null, null, null));
	}

	@Test
	void gliAccordiSonoFiltrabili() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		List<Agreement> soap = server.getAgreements(0, 50, null, null, null, null, List.of(ESERVICE_SOAP))
				.getBody().getResults();
		assertFalse(soap.isEmpty());
		assertTrue(soap.stream().allMatch(a -> ESERVICE_SOAP.equals(a.getEserviceId())));

		List<Agreement> sospesi = server.getAgreements(0, 50, List.of(AgreementState.SUSPENDED), null, null, null,
				List.of(ESERVICE_REST)).getBody().getResults();
		assertEquals(4, sospesi.size());
		assertTrue(sospesi.stream().allMatch(a -> AgreementState.SUSPENDED.equals(a.getState())));

		List<Agreement> diAgenzia = server.getAgreements(0, 50, null, List.of(TENANT_AGENZIA), null, null, null)
				.getBody().getResults();
		assertEquals(List.of(ACCORDO_FRUIZIONE), diAgenzia.stream().map(Agreement::getId).toList());

		List<Agreement> delComune = server.getAgreements(0, 50, List.of(AgreementState.ACTIVE), null,
				List.of(TENANT_COMUNE), null, null).getBody().getResults();
		assertTrue(delComune.stream().allMatch(a -> TENANT_COMUNE.equals(a.getConsumerId())));
		assertEquals(3, delComune.size());

		assertTrue(server.getAgreements(0, 50, null, null, null, List.of(ID_SCONOSCIUTO), null).getBody()
				.getResults().isEmpty());
	}

	@Test
	void leFinalitaDiUnAccordoSonoQuelleDelSuoFruitoreSullEService() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Purposes finalita = server.getAgreementPurposes(ACCORDO_ATTIVO, 50, 0).getBody();
		assertTrue(finalita.getResults().stream().allMatch(p -> TENANT_COMUNE.equals(p.getConsumerId())
				&& ESERVICE_REST.equals(p.getEserviceId())));
		assertEquals(finalita.getResults().size(), finalita.getPagination().getTotalCount());

		assertEquals(List.of(FINALITA_FRUIZIONE), server.getAgreementPurposes(ACCORDO_FRUIZIONE, 50, 0).getBody()
				.getResults().stream().map(Purpose::getId).toList());

		// l'accordo in attesa non ha ancora finalita'
		assertTrue(server.getAgreementPurposes(ACCORDO_IN_ATTESA, 50, 0).getBody().getResults().isEmpty());

		Purposes pagina = server.getAgreementPurposes(ACCORDO_ATTIVO, 2, 2).getBody();
		assertEquals(2, pagina.getResults().size());
		assertEquals(finalita.getResults().get(2).getId(), pagina.getResults().get(0).getId());
	}

	@Test
	void gliEServiceSonoFiltrabili() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertEquals(4, server.getEServices(0, 50, null, null, null, null, null, null, null, null).getBody()
				.getPagination().getTotalCount());

		List<EService> diCapofila = server.getEServices(0, 50, List.of(TENANT_CAPOFILA), null, null, null, null,
				null, null, null).getBody().getResults();
		assertEquals(3, diCapofila.size());

		List<EService> soap = server.getEServices(0, 50, null, null, null, EServiceTechnology.SOAP, null, null, null,
				null).getBody().getResults();
		assertEquals(List.of(ESERVICE_SOAP), soap.stream().map(EService::getId).toList());

		List<EService> perNome = server.getEServices(0, 50, null, null, "residenza", null, null, null, null, null)
				.getBody().getResults();
		assertEquals(List.of(ESERVICE_AGENZIA), perNome.stream().map(EService::getId).toList());
	}

	@Test
	void iDescrittoriSonoQuelliDellEService() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		List<EServiceDescriptor> rest = server.getEServiceDescriptors(ESERVICE_REST, 0, 50, null).getBody().getResults();
		assertEquals(Set.of(EServiceDescriptorState.DEPRECATED, EServiceDescriptorState.PUBLISHED,
				EServiceDescriptorState.DRAFT), rest.stream().map(EServiceDescriptor::getState).collect(Collectors.toSet()));

		List<EServiceDescriptor> pubblicati = server.getEServiceDescriptors(ESERVICE_REST, 0, 50,
				EServiceDescriptorState.PUBLISHED).getBody().getResults();
		assertEquals(List.of(DESCRITTORE_REST), pubblicati.stream().map(EServiceDescriptor::getId).toList());

		assertEquals(1, server.getEServiceDescriptors(ESERVICE_SOAP, 0, 50, null).getBody().getResults().size());
	}

	@Test
	void iTenantSonoCercatiPerCodiceIpa() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertEquals(List.of(TENANT_COMUNE), server.getTenants(0, 50, "c_esempio", null).getBody().getResults()
				.stream().map(Tenant::getId).toList());
		assertTrue(server.getTenants(0, 50, "codice_sconosciuto", null).getBody().getResults().isEmpty());
		assertTrue(server.getTenants(0, 50, null, "00000000000").getBody().getResults().isEmpty());
	}

	// ==================== stato degli accordi ====================

	@Test
	void lApprovazioneDellAccordoERilettaFinoAlReset() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertEquals(AgreementState.ACTIVE, server.approveAgreement(ACCORDO_IN_ATTESA).getBody().getState());
		assertEquals(AgreementState.ACTIVE, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
		assertTrue(server.getAgreements(0, 50, List.of(AgreementState.ACTIVE), null, null, null, null).getBody()
				.getResults().stream().anyMatch(a -> ACCORDO_IN_ATTESA.equals(a.getId())));

		server.reset();

		assertEquals(AgreementState.PENDING, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
	}

	@Test
	void loStatoESeparatoPerAmbiente() {
		PDNDMockServerV3 collaudo = new PDNDMockServerV3("collaudo");
		PDNDMockServerV3 produzione = new PDNDMockServerV3("produzione");

		collaudo.approveAgreement(ACCORDO_IN_ATTESA);

		assertEquals(AgreementState.ACTIVE, collaudo.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
		assertEquals(AgreementState.PENDING, produzione.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
	}

	@Test
	void laRispostaNonEsponeLoStatoInterno() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		// modificare la risposta non deve alterare lo stato del mock
		server.getAgreement(ACCORDO_IN_ATTESA).getBody().setState(AgreementState.ARCHIVED);

		assertEquals(AgreementState.PENDING, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
	}

	@Test
	void ilRifiutoDellAccordoERilettoConLaMotivazione() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		AgreementRejection rifiuto = new AgreementRejection();
		rifiuto.setReason(MOTIVAZIONE);

		Agreement rifiutato = server.rejectAgreement(ACCORDO_IN_ATTESA, rifiuto).getBody();
		assertEquals(AgreementState.REJECTED, rifiutato.getState());
		assertEquals(MOTIVAZIONE, rifiutato.getRejectionReason());

		Agreement riletto = server.getAgreement(ACCORDO_IN_ATTESA).getBody();
		assertEquals(AgreementState.REJECTED, riletto.getState());
		assertEquals(MOTIVAZIONE, riletto.getRejectionReason());
	}

	@Test
	void unOperazioneNonAmmessaDalloStatoNonModificaLAccordo() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertThrows(ConflictException.class, () -> server.approveAgreement(ACCORDO_ATTIVO));
		assertThrows(ConflictException.class, () -> server.rejectAgreement(ACCORDO_RIFIUTATO, null));
		assertThrows(ConflictException.class, () -> server.suspendAgreement(ACCORDO_IN_ATTESA));
		assertThrows(ConflictException.class, () -> server.suspendAgreement(ACCORDO_SOSPESO_DA_EROGATORE));
		assertThrows(ConflictException.class, () -> server.unsuspendAgreement(ACCORDO_ATTIVO));
		assertThrows(ConflictException.class, () -> server.unsuspendAgreement(ACCORDO_SOSPESO_DALLA_PIATTAFORMA));

		assertEquals(AgreementState.ACTIVE, server.getAgreement(ACCORDO_ATTIVO).getBody().getState());
		assertEquals(AgreementState.PENDING, server.getAgreement(ACCORDO_IN_ATTESA).getBody().getState());
	}

	@Test
	void laSospensioneDellAccordoERilettaELaRiattivazioneLaRevoca() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Agreement sospeso = server.suspendAgreement(ACCORDO_ATTIVO).getBody();
		assertEquals(AgreementState.SUSPENDED, sospeso.getState());
		assertEquals(true, sospeso.isSuspendedByProducer());
		assertNotNull(sospeso.getSuspendedAt());

		Agreement riletto = server.getAgreement(ACCORDO_ATTIVO).getBody();
		assertEquals(AgreementState.SUSPENDED, riletto.getState());
		assertEquals(true, riletto.isSuspendedByProducer());

		server.unsuspendAgreement(ACCORDO_ATTIVO);

		Agreement riattivato = server.getAgreement(ACCORDO_ATTIVO).getBody();
		assertEquals(AgreementState.ACTIVE, riattivato.getState());
		assertEquals(false, riattivato.isSuspendedByProducer());
		assertNull(riattivato.getSuspendedAt());
	}

	@Test
	void laRiattivazioneDellAccordoNonSbloccaLaSospensioneDelFruitore() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Agreement soloErogatore = server.unsuspendAgreement(ACCORDO_SOSPESO_DA_EROGATORE).getBody();
		assertEquals(AgreementState.ACTIVE, soloErogatore.getState());
		assertEquals(false, soloErogatore.isSuspendedByProducer());

		// sospeso anche dal fruitore: la revoca dell'erogatore non basta a riattivarlo
		server.unsuspendAgreement(ACCORDO_SOSPESO_DA_ENTRAMBI);
		Agreement entrambi = server.getAgreement(ACCORDO_SOSPESO_DA_ENTRAMBI).getBody();
		assertEquals(AgreementState.SUSPENDED, entrambi.getState());
		assertEquals(false, entrambi.isSuspendedByProducer());
		assertEquals(true, entrambi.isSuspendedByConsumer());
	}

	@Test
	void lAccordoDiUnaFinalitaEQuelloDelSuoFruitore() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Purpose finalita = server.getPurpose(FINALITA_ATTIVA).getBody();
		Agreement accordo = server.getPurposeAgreement(FINALITA_ATTIVA).getBody();

		assertEquals(ACCORDO_ATTIVO, accordo.getId());
		assertEquals(finalita.getConsumerId(), accordo.getConsumerId());
		assertEquals(finalita.getEserviceId(), accordo.getEserviceId());

		assertEquals(ACCORDO_FRUIZIONE, server.getPurposeAgreement(FINALITA_FRUIZIONE).getBody().getId());

		// l'accordo sospeso resta quello della finalita'
		server.suspendAgreement(ACCORDO_ATTIVO);
		assertEquals(AgreementState.SUSPENDED, server.getPurposeAgreement(FINALITA_ATTIVA).getBody().getState());
	}

	// ==================== stato delle finalita' ====================

	@Test
	void lApprovazioneDiUnaFinalitaAttivaLaVersioneInAttesa() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Purpose iniziale = server.getPurpose(FINALITA_IN_ATTESA).getBody();
		Integer richieste = iniziale.getWaitingForApprovalVersion().getDailyCalls();
		UUID versione = iniziale.getWaitingForApprovalVersion().getId();

		server.approvePurpose(FINALITA_IN_ATTESA);

		Purpose approvata = server.getPurpose(FINALITA_IN_ATTESA).getBody();
		assertNull(approvata.getWaitingForApprovalVersion());
		assertEquals(versione, approvata.getCurrentVersion().getId());
		assertEquals(PurposeVersionState.ACTIVE, approvata.getCurrentVersion().getState());
		assertEquals(richieste, approvata.getCurrentVersion().getDailyCalls());

		// non c'e' piu' nulla da approvare
		assertThrows(ConflictException.class, () -> server.approvePurpose(FINALITA_IN_ATTESA));
	}

	@Test
	void laPrimaApprovazioneAttivaLaFinalita() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		server.approvePurpose(FINALITA_PRIMA_APPROVAZIONE);

		Purpose approvata = server.getPurpose(FINALITA_PRIMA_APPROVAZIONE).getBody();
		assertEquals(PurposeVersionState.ACTIVE, approvata.getCurrentVersion().getState());
		assertNotNull(approvata.getCurrentVersion().getFirstActivationAt());
	}

	@Test
	void ilRifiutoDellaPrimaAttivazioneLasciaLaSolaVersioneRifiutata() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		PurposeRejection rifiuto = new PurposeRejection();
		rifiuto.setRejectionReason("Il carico richiesto non e' sostenibile");

		server.rejectPurpose(FINALITA_PRIMA_APPROVAZIONE, rifiuto);

		Purpose rifiutata = server.getPurpose(FINALITA_PRIMA_APPROVAZIONE).getBody();
		assertNull(rifiutata.getWaitingForApprovalVersion());
		assertNull(rifiutata.getCurrentVersion());
		assertEquals(PurposeVersionState.REJECTED, rifiutata.getRejectedVersion().getState());
		assertEquals(rifiuto.getRejectionReason(), rifiutata.getRejectedVersion().getRejectionReason());
	}

	@Test
	void ilRifiutoDiUnAumentoMantieneLaVersioneCorrente() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		PurposeRejection rifiuto = new PurposeRejection();
		rifiuto.setRejectionReason("Il carico richiesto non e' sostenibile");

		server.rejectPurpose(FINALITA_IN_ATTESA, rifiuto);

		Purpose rifiutata = server.getPurpose(FINALITA_IN_ATTESA).getBody();
		assertNull(rifiutata.getWaitingForApprovalVersion());
		assertEquals(PurposeVersionState.ACTIVE, rifiutata.getCurrentVersion().getState());
		assertEquals(PurposeVersionState.REJECTED, rifiutata.getRejectedVersion().getState());

		assertThrows(ConflictException.class, () -> server.rejectPurpose(FINALITA_ATTIVA, rifiuto));
	}

	@Test
	void laSospensioneDellaFinalitaERilettaELaRiattivazioneLaRevoca() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		server.suspendPurpose(FINALITA_ATTIVA);

		Purpose sospesa = server.getPurpose(FINALITA_ATTIVA).getBody();
		assertEquals(true, sospesa.isSuspendedByProducer());
		assertEquals(PurposeVersionState.SUSPENDED, sospesa.getCurrentVersion().getState());
		assertNotNull(sospesa.getCurrentVersion().getSuspendedAt());

		assertThrows(ConflictException.class, () -> server.suspendPurpose(FINALITA_ATTIVA));

		server.unsuspendPurpose(FINALITA_ATTIVA);

		Purpose riattivata = server.getPurpose(FINALITA_ATTIVA).getBody();
		assertEquals(false, riattivata.isSuspendedByProducer());
		assertEquals(PurposeVersionState.ACTIVE, riattivata.getCurrentVersion().getState());

		assertThrows(ConflictException.class, () -> server.unsuspendPurpose(FINALITA_ATTIVA));
	}

	@Test
	void laRiattivazioneDellaFinalitaNonSbloccaLaSospensioneDelFruitore() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		Purpose soloErogatore = server.unsuspendPurpose(FINALITA_SOSPESA_DA_EROGATORE).getBody();
		assertEquals(false, soloErogatore.isSuspendedByProducer());
		assertEquals(PurposeVersionState.ACTIVE, soloErogatore.getCurrentVersion().getState());

		Purpose entrambi = server.unsuspendPurpose(FINALITA_SOSPESA_DA_ENTRAMBI).getBody();
		assertEquals(false, entrambi.isSuspendedByProducer());
		assertEquals(true, entrambi.isSuspendedByConsumer());
		assertEquals(PurposeVersionState.SUSPENDED, entrambi.getCurrentVersion().getState());

		// sospesa dal solo fruitore: l'erogatore puo' aggiungere la propria sospensione
		Purpose aggiunta = server.suspendPurpose(FINALITA_SOSPESA_DAL_FRUITORE).getBody();
		assertEquals(true, aggiunta.isSuspendedByProducer());
		assertEquals(true, aggiunta.isSuspendedByConsumer());
	}

	@Test
	void ilResetRipristinaLoStatoIniziale() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		server.suspendPurpose(FINALITA_ATTIVA);
		server.approvePurpose(FINALITA_IN_ATTESA);
		server.suspendAgreement(ACCORDO_ATTIVO);

		server.reset();

		assertEquals(PurposeVersionState.ACTIVE, server.getPurpose(FINALITA_ATTIVA).getBody().getCurrentVersion()
				.getState());
		assertNotNull(server.getPurpose(FINALITA_IN_ATTESA).getBody().getWaitingForApprovalVersion());
		assertEquals(AgreementState.ACTIVE, server.getAgreement(ACCORDO_ATTIVO).getBody().getState());
	}

	/**
	 * Le operazioni concorrenti sullo stesso accordo sono serializzate: delle sospensioni
	 * simultanee una sola riesce, le altre trovano l'accordo gia' sospeso dall'erogatore.
	 */
	@Test
	void leOperazioniConcorrentiSonoSerializzate() throws Exception {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		ExecutorService esecutore = Executors.newFixedThreadPool(8);
		try {
			List<Future<Boolean>> esiti = new ArrayList<>();
			for(int i = 0; i < 16; i++) {
				esiti.add(esecutore.submit(() -> {
					try {
						server.suspendAgreement(ACCORDO_ATTIVO);
						return true;
					} catch(ConflictException e) {
						return false;
					}
				}));
			}

			int riuscite = 0;
			for(Future<Boolean> esito: esiti) {
				riuscite += esito.get() ? 1 : 0;
			}
			assertEquals(1, riuscite);
		} finally {
			esecutore.shutdownNow();
		}
	}

	// ==================== documenti ed eventi ====================

	@Test
	void ilMockDegliEventiRiprendeDallUltimoEventoRicevuto() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		List<EServiceEvent> tutti = server.getEServicesEvents(50, null, null).getBody().getEvents();
		assertTrue(tutti.size() > 1, "servono piu' eventi simulati per verificare la ripresa");

		List<EServiceEvent> successivi = server.getEServicesEvents(50, null, tutti.get(0).getId())
				.getBody().getEvents();

		assertEquals(tutti.size() - 1, successivi.size());
		assertEquals(tutti.get(1).getId(), successivi.get(0).getId());
	}

	/** Gli eventi fanno riferimento a oggetti presenti nel mock. */
	@Test
	void gliEventiRiguardanoOggettiSimulati() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		server.getEServicesEvents(50, null, null).getBody().getEvents()
				.forEach(e -> server.getEServiceDescriptor(e.getEserviceId(), e.getDescriptorId()));
		server.getAgreementsEvents(50, null, null).getBody().getEvents()
				.forEach(e -> server.getAgreement(e.getAgreementId()));
		server.getPurposeEvents(50, null, null).getBody().getEvents()
				.forEach(e -> server.getPurpose(e.getPurposeId()));
		server.getKeyEvents(50, null).getBody().getEvents()
				.forEach(e -> server.getJWKByKid(e.getKid()));
	}

	@Test
	void ilRegistroAttributiSimulatoContienePiuCodici() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		// consente di verificare la risoluzione di un codice nel registro
		assertTrue(server.getCertifiedAttributes(0, 50).getBody().getResults().size() > 1);
	}

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void iDocumentiElencatiSonoScaricabili(String ambiente) throws IOException {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		Document documento = server.getEServiceDescriptorDocuments(ESERVICE_REST, DESCRITTORE_REST, 0, 50).getBody()
				.getResults().get(0);

		ResponseEntity<Resource> response =
				server.downloadEServiceDescriptorDocument(ESERVICE_REST, DESCRITTORE_REST, documento.getId());

		String corpo = contenuto(response);
		assertTrue(corpo.contains("name=\"file\"; filename=\"" + documento.getName() + "\""),
				"il multipart non riporta il file: " + corpo);
		assertTrue(corpo.contains(documento.getContentType()));
		assertTrue(corpo.contains("openapi: 3.0.3"), "il documento simulato non e' stato allegato");

		// il delimitatore dichiarato e' quello utilizzato nel corpo
		String boundary = response.getHeaders().getContentType().getParameter("boundary");
		assertNotNull(boundary);
		assertTrue(corpo.startsWith("--" + boundary));
		assertTrue(corpo.endsWith("--" + boundary + "--\r\n"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"collaudo", "produzione"})
	void lInterfacciaDelDescrittoreDipendeDallaTecnologia(String ambiente) throws IOException {
		PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

		String rest = contenuto(server.downloadEServiceDescriptorInterface(ESERVICE_REST, DESCRITTORE_REST));
		assertTrue(rest.contains("filename=\"interface.yaml\""), "il multipart non riporta l'interfaccia: " + rest);
		assertTrue(rest.contains("openapi: 3.0.3"));

		String soap = contenuto(server.downloadEServiceDescriptorInterface(ESERVICE_SOAP, DESCRITTORE_SOAP));
		assertTrue(soap.contains("filename=\"interface.wsdl\""), "il multipart non riporta l'interfaccia: " + soap);
		assertTrue(soap.contains("wsdl:definitions"));
	}

	@Test
	void unDocumentoNonElencatoNonEScaricabile() {
		PDNDMockServerV3 server = new PDNDMockServerV3("collaudo");

		assertThrows(NotFoundException.class,
				() -> server.downloadEServiceDescriptorDocument(ESERVICE_REST, DESCRITTORE_REST, UUID.randomUUID()));
		assertThrows(NotFoundException.class,
				() -> server.downloadEServiceDescriptorInterface(ESERVICE_REST, DESCRITTORE_SOAP));
	}

	private String contenuto(ResponseEntity<Resource> response) throws IOException {
		return new String(response.getBody().getInputStream().readAllBytes(), StandardCharsets.UTF_8);
	}
}
