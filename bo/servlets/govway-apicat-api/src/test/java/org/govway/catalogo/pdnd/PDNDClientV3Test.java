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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.govway.catalogo.exception.ClientApiException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.pdnd.controllers.PDNDClientV3;
import org.govway.catalogo.servlets.pdnd.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.model.AttributeKind;
import org.govway.catalogo.servlets.pdnd.model.AttributeValidity;
import org.govway.catalogo.servlets.pdnd.model.AttributeValidityState;
import org.govway.catalogo.servlets.pdnd.model.Events;
import org.govway.catalogo.servlets.pdnd.model.EService;
import org.govway.catalogo.servlets.pdnd.model.EServiceAttribute;
import org.govway.catalogo.servlets.pdnd.model.EServiceDescriptorState;
import org.govway.catalogo.servlets.pdnd.model.EServiceTechnology;
import org.govway.catalogo.servlets.pdnd.model.EServices;
import org.govway.catalogo.servlets.pdnd.model.PurposeState;
import org.govway.catalogo.servlets.pdnd.model.Subscribers;
import org.govway.catalogo.servlets.pdnd.v3.client.api.GatewayApi;
import org.govway.catalogo.servlets.pdnd.v3.client.api.impl.ApiException;
import org.govway.catalogo.servlets.pdnd.v3.model.AgreementEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.AttributeEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.CertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.ClientEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.ConsumerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorDeclaredAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorVerifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceEvent;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceTemplateEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.KeyEvent;
import org.govway.catalogo.servlets.pdnd.v3.model.KeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.ProducerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.ProducerKeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.ProducerKeychainEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.PurposeEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.PurposeTemplateEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantCertifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantCertifiedAttributeSeed;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantCertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantDeclaredAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantDeclaredAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantEvents;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantVerifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantVerifiedAttributeVerifier;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantVerifiedAttributeVerifiers;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantVerifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.VerifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.Agreement;
import org.govway.catalogo.servlets.pdnd.v3.model.Agreements;
import org.govway.catalogo.servlets.pdnd.v3.model.CertifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.DeclaredAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.Documents;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptor;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorCertifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorCertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorDeclaredAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorVerifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptors;
import org.govway.catalogo.servlets.pdnd.v3.model.ExternalId;
import org.govway.catalogo.servlets.pdnd.v3.model.Purpose;
import org.govway.catalogo.servlets.pdnd.v3.model.PurposeVersion;
import org.govway.catalogo.servlets.pdnd.v3.model.PurposeVersionState;
import org.govway.catalogo.servlets.pdnd.v3.model.Tenant;
import org.govway.catalogo.servlets.pdnd.v3.model.TenantKind;
import org.govway.catalogo.servlets.pdnd.v3.model.Tenants;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import okhttp3.Call;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Verifica l'adattamento delle risposte dell'API PDND v3 verso il modello dati dell'API
 * PDND esposta da GovCat, che resta quello dell'API PDND v1.
 */
class PDNDClientV3Test {

	private static final UUID PRODUCER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID CONSUMER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID ESERVICE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
	private static final UUID DESCRIPTOR_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
	private static final UUID AGREEMENT_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
	private static final UUID PURPOSE_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
	private static final UUID ATTRIBUTE_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");
	private static final UUID ATTRIBUTO_DICHIARATO = UUID.fromString("99999999-9999-9999-9999-999999999999");
	private static final UUID ATTRIBUTO_VERIFICATO = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
	private static final UUID ATTRIBUTO_CERCATO = UUID.fromString("88888888-8888-8888-8888-888888888555");
	private static final UUID DOCUMENT_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
	private static final OffsetDateTime IERI = OffsetDateTime.now().minusDays(1);

	/** Delimitatore del multipart con cui la PDND restituisce i file di un descrittore. */
	private static final String BOUNDARY = "confine";


	// ==================== operazioni ricostruite sulla v3 ====================

	@Test
	void gliAttributiDellAccordoRiportanoLaValiditaPerIlFruitore() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		when(api.getAgreement(AGREEMENT_ID)).thenReturn(
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE));

		// attributi richiesti dal descrittore dell'e-service
		when(api.getEServiceDescriptorCertifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorCertifiedAttributes().results(List.of(
					new EServiceDescriptorCertifiedAttribute().groupIndex(0)
						.attribute(certificato(ATTRIBUTE_ID, "L5")))));
		when(api.getEServiceDescriptorDeclaredAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorDeclaredAttributes().results(List.of(
					new EServiceDescriptorDeclaredAttribute().groupIndex(0)
						.attribute(new DeclaredAttribute().id(ATTRIBUTO_DICHIARATO).name("dichiarato")))));
		when(api.getEServiceDescriptorVerifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorVerifiedAttributes().results(List.of(
					new EServiceDescriptorVerifiedAttribute().groupIndex(0)
						.attribute(new VerifiedAttribute().id(ATTRIBUTO_VERIFICATO).name("verificato")))));

		// attributi posseduti dal fruitore: il certificato e' valido, il dichiarato e' revocato
		when(api.getTenantCertifiedAttributes(eq(CONSUMER_ID), eq(0), any()))
			.thenReturn(new TenantCertifiedAttributes().results(List.of(
					new TenantCertifiedAttribute().id(ATTRIBUTE_ID).assignedAt(IERI))));
		when(api.getTenantDeclaredAttributes(eq(CONSUMER_ID), eq(0), any(), isNull()))
			.thenReturn(new TenantDeclaredAttributes().results(List.of(
					new TenantDeclaredAttribute().id(ATTRIBUTO_DICHIARATO).assignedAt(IERI).revokedAt(IERI))));
		when(api.getTenantVerifiedAttributes(eq(CONSUMER_ID), eq(0), any()))
			.thenReturn(new TenantVerifiedAttributes().results(List.of(
					new TenantVerifiedAttribute().id(ATTRIBUTO_VERIFICATO).assignedAt(IERI))));

		// l'attributo verificato e' stato verificato dall'erogatore dell'accordo
		when(api.getTenantVerifiedAttributeVerifiers(eq(CONSUMER_ID), eq(ATTRIBUTO_VERIFICATO), eq(0), any()))
			.thenReturn(new TenantVerifiedAttributeVerifiers().results(List.of(
					new TenantVerifiedAttributeVerifier().id(PRODUCER_ID).verifiedAt(IERI)
						.expiresAt(IERI.plusYears(1)))));

		org.govway.catalogo.servlets.pdnd.model.Attributes response =
				new PDNDClientV3(api).getAgreementAttributes(AGREEMENT_ID).getBody();

		assertEquals(AttributeValidity.VALID, validita(response.getCertified(), ATTRIBUTE_ID));
		assertEquals(AttributeValidity.INVALID, validita(response.getDeclared(), ATTRIBUTO_DICHIARATO));
		assertEquals(AttributeValidity.VALID, validita(response.getVerified(), ATTRIBUTO_VERIFICATO));
	}

	@Test
	void unAttributoVerificatoDaAltriNonEValidoPerLAccordo() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		when(api.getAgreement(AGREEMENT_ID)).thenReturn(
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE));
		when(api.getEServiceDescriptorCertifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorCertifiedAttributes());
		when(api.getEServiceDescriptorDeclaredAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorDeclaredAttributes());
		when(api.getEServiceDescriptorVerifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorVerifiedAttributes().results(List.of(
					new EServiceDescriptorVerifiedAttribute().groupIndex(0)
						.attribute(new VerifiedAttribute().id(ATTRIBUTO_VERIFICATO).name("verificato")))));
		when(api.getTenantCertifiedAttributes(eq(CONSUMER_ID), eq(0), any()))
			.thenReturn(new TenantCertifiedAttributes());
		when(api.getTenantDeclaredAttributes(eq(CONSUMER_ID), eq(0), any(), isNull()))
			.thenReturn(new TenantDeclaredAttributes());
		when(api.getTenantVerifiedAttributes(eq(CONSUMER_ID), eq(0), any()))
			.thenReturn(new TenantVerifiedAttributes().results(List.of(
					new TenantVerifiedAttribute().id(ATTRIBUTO_VERIFICATO).assignedAt(IERI))));

		// verificato da un'organizzazione diversa dall'erogatore, e con verifica scaduta
		when(api.getTenantVerifiedAttributeVerifiers(eq(CONSUMER_ID), eq(ATTRIBUTO_VERIFICATO), eq(0), any()))
			.thenReturn(new TenantVerifiedAttributeVerifiers().results(List.of(
					new TenantVerifiedAttributeVerifier().id(CONSUMER_ID).verifiedAt(IERI),
					new TenantVerifiedAttributeVerifier().id(PRODUCER_ID).verifiedAt(IERI).expiresAt(IERI))));

		org.govway.catalogo.servlets.pdnd.model.Attributes response =
				new PDNDClientV3(api).getAgreementAttributes(AGREEMENT_ID).getBody();

		assertEquals(AttributeValidity.INVALID, validita(response.getVerified(), ATTRIBUTO_VERIFICATO));
	}

	@Test
	void lAssegnazionePerCodiceRisolveIlCodiceNelRegistroDegliAttributi() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Tenants tenants = new Tenants();
		tenants.setResults(List.of(tenant()));
		when(api.getTenants(eq(0), any(), eq("c_h501"), isNull())).thenReturn(tenants);

		// il codice cercato si trova nella seconda pagina del registro
		when(api.getCertifiedAttributes(eq(0), any())).thenReturn(
				new CertifiedAttributes().results(pagina("L1", 50)));
		when(api.getCertifiedAttributes(eq(50), any())).thenReturn(
				new CertifiedAttributes().results(List.of(certificato(ATTRIBUTO_CERCATO, "L5"))));

		new PDNDClientV3(api).upsertTenant("IPA", "c_h501", "L5");

		ArgumentCaptor<TenantCertifiedAttributeSeed> seed =
				ArgumentCaptor.forClass(TenantCertifiedAttributeSeed.class);
		verify(api).assignTenantCertifiedAttribute(eq(CONSUMER_ID), seed.capture());
		assertEquals(ATTRIBUTO_CERCATO, seed.getValue().getId());
	}

	@Test
	void ilCodiceRisoltoNonVieneRicercatoUnaSecondaVolta() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Tenants tenants = new Tenants();
		tenants.setResults(List.of(tenant()));
		when(api.getTenants(eq(0), any(), eq("c_h501"), isNull())).thenReturn(tenants);
		when(api.getCertifiedAttributes(eq(0), any())).thenReturn(
				new CertifiedAttributes().results(List.of(certificato(ATTRIBUTO_CERCATO, "L5"))));

		PDNDClientV3 client = new PDNDClientV3(api);
		client.upsertTenant("IPA", "c_h501", "L5");
		client.revokeTenantAttribute("IPA", "c_h501", "L5");

		verify(api, times(1)).getCertifiedAttributes(eq(0), any());
		verify(api).revokeTenantCertifiedAttribute(CONSUMER_ID, ATTRIBUTO_CERCATO);
	}

	@Test
	void unCodiceInesistenteNonVieneTrovato() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Tenants tenants = new Tenants();
		tenants.setResults(List.of(tenant()));
		when(api.getTenants(eq(0), any(), eq("c_h501"), isNull())).thenReturn(tenants);
		when(api.getCertifiedAttributes(eq(0), any())).thenReturn(
				new CertifiedAttributes().results(List.of(certificato(ATTRIBUTO_CERCATO, "L5"))));

		PDNDClientV3 client = new PDNDClientV3(api);

		assertThrows(NotFoundException.class, () -> client.upsertTenant("IPA", "c_h501", "L99"));
	}

	// ==================== eventi ====================

	@Test
	void gliEventiSonoNumeratiPerPosizioneNelFlusso() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getEServicesEvents(any(), isNull(), isNull())).thenReturn(
				new EServiceEvents().events(List.of(eventoEService(1), eventoEService(2), eventoEService(3))));

		Events response = new PDNDClientV3(api).getEservicesEventsFromId(0L, 10).getBody();

		assertEquals(3, response.getEvents().size());
		assertEquals(1L, response.getEvents().get(0).getEventId());
		assertEquals(3L, response.getEvents().get(2).getEventId());
		assertEquals(3L, response.getLastEventId());
		assertEquals("ESERVICE", response.getEvents().get(0).getObjectType());
		assertEquals(ESERVICE_ID.toString(), response.getEvents().get(0).getObjectId().get("eserviceId"));
	}

	@Test
	void laLetturaDegliEventiRiprendeDallaPosizioneIndicata() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getEServicesEvents(any(), isNull(), isNull())).thenReturn(
				new EServiceEvents().events(List.of(eventoEService(1), eventoEService(2), eventoEService(3))));

		Events response = new PDNDClientV3(api).getEservicesEventsFromId(2L, 10).getBody();

		// i primi due eventi sono gia' stati consegnati
		assertEquals(1, response.getEvents().size());
		assertEquals(3L, response.getEvents().get(0).getEventId());
	}

	@Test
	void ilFlussoUnicoAggregaGliEventiInOrdineCronologico() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getEServicesEvents(any(), isNull(), isNull())).thenReturn(
				new EServiceEvents().events(List.of(eventoEService(1), eventoEService(3))));
		when(api.getKeyEvents(any(), isNull())).thenReturn(
				new KeyEvents().events(List.of(eventoChiave(2))));
		when(api.getAgreementsEvents(any(), isNull(), isNull())).thenReturn(new AgreementEvents().events(List.of()));
		when(api.getPurposeEvents(any(), isNull(), isNull())).thenReturn(new PurposeEvents().events(List.of()));
		when(api.getTenantEvents(any(), isNull())).thenReturn(new TenantEvents().events(List.of()));
		when(api.getAttributesEvents(any(), isNull())).thenReturn(new AttributeEvents().events(List.of()));
		when(api.getClientEvents(any(), isNull())).thenReturn(new ClientEvents().events(List.of()));
		when(api.getProducerKeyEvents(any(), isNull())).thenReturn(new ProducerKeyEvents().events(List.of()));
		when(api.getProducerKeychainEvents(any(), isNull())).thenReturn(new ProducerKeychainEvents().events(List.of()));
		when(api.getConsumerDelegationEvents(any(), isNull())).thenReturn(new ConsumerDelegationEvents().events(List.of()));
		when(api.getProducerDelegationEvents(any(), isNull())).thenReturn(new ProducerDelegationEvents().events(List.of()));
		when(api.getEServiceTemplateEvents(any(), isNull())).thenReturn(new EServiceTemplateEvents().events(List.of()));
		when(api.getPurposeTemplateEvents(any(), isNull())).thenReturn(new PurposeTemplateEvents().events(List.of()));

		Events response = new PDNDClientV3(api).getEventsFromId(0L, 10).getBody();

		assertEquals(3, response.getEvents().size());
		assertEquals("ESERVICE", response.getEvents().get(0).getObjectType());
		assertEquals("KEY", response.getEvents().get(1).getObjectType());
		assertEquals("ESERVICE", response.getEvents().get(2).getObjectType());
		assertEquals(2L, response.getEvents().get(1).getEventId());
	}

	// ==================== accordi ====================

	@Test
	void gliAccordiInBozzaNonSonoEsposti() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Agreements agreements = new Agreements();
		agreements.setResults(List.of(
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE),
				agreement(UUID.randomUUID(), org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.DRAFT)));

		when(api.getAgreements(eq(0), any(), isNull(), any(), any(), any(), any())).thenReturn(agreements);

		org.govway.catalogo.servlets.pdnd.model.Agreements response =
				new PDNDClientV3(api).getAgreements(PRODUCER_ID, null, ESERVICE_ID, null, null).getBody();

		assertEquals(1, response.getAgreements().size());
		assertEquals(AGREEMENT_ID, response.getAgreements().get(0).getId());
		assertEquals(AgreementState.ACTIVE, response.getAgreements().get(0).getState());
	}

	@Test
	void lApprovazioneDellAccordoRiportaIlNuovoStato() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.approveAgreement(AGREEMENT_ID)).thenReturn(
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE));

		org.govway.catalogo.servlets.pdnd.model.Agreement response =
				new PDNDClientV3(api).approveAgreement(AGREEMENT_ID).getBody();

		assertEquals(AGREEMENT_ID, response.getId());
		assertEquals(AgreementState.ACTIVE, response.getState());
	}

	@Test
	void lApprovazioneDellaFinalitaRiportaIlNuovoStato() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.approvePurpose(PURPOSE_ID)).thenReturn(purpose(PurposeVersionState.ACTIVE, 1000));

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).approvePurpose(PURPOSE_ID).getBody();

		assertEquals(PURPOSE_ID, response.getId());
		assertEquals(PurposeState.ACTIVE, response.getState());
		assertEquals(1000, response.getThroughput());
	}

	@Test
	void ilRifiutoDellaPrimaAttivazioneRendeRifiutataLaFinalita() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		ArgumentCaptor<org.govway.catalogo.servlets.pdnd.v3.model.PurposeRejection> inviato =
				ArgumentCaptor.forClass(org.govway.catalogo.servlets.pdnd.v3.model.PurposeRejection.class);
		when(api.rejectPurpose(eq(PURPOSE_ID), inviato.capture())).thenReturn(finalitaRifiutata());

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).rejectPurpose(PURPOSE_ID, rifiutoFinalita()).getBody();

		assertEquals(MOTIVO_RIFIUTO, inviato.getValue().getRejectionReason());
		assertEquals(PURPOSE_ID, response.getId());
		assertEquals(PurposeState.REJECTED, response.getState());
		assertEquals(MOTIVO_RIFIUTO, response.getRejectionReason());
	}

	@Test
	void ilRifiutoDiUnAumentoLasciaLaFinalitaNelloStatoCorrente() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Purpose finalita = purpose(PurposeVersionState.ACTIVE, 1000);
		finalita.setRejectedVersion(new PurposeVersion()
				.id(UUID.randomUUID())
				.state(PurposeVersionState.REJECTED)
				.dailyCalls(50000)
				.rejectionReason(MOTIVO_RIFIUTO));
		when(api.rejectPurpose(eq(PURPOSE_ID), any())).thenReturn(finalita);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).rejectPurpose(PURPOSE_ID, rifiutoFinalita()).getBody();

		assertEquals(PurposeState.ACTIVE, response.getState());
		assertEquals(1000, response.getThroughput());
		assertNull(response.getWaitingForApproval());
		assertNull(response.getRejectionReason());
	}

	@Test
	void ilConflittoDelRifiutoDellaFinalitaEPropagato() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.rejectPurpose(eq(PURPOSE_ID), any())).thenThrow(
				new ApiException(409, "Conflict"));

		PDNDClientV3 client = new PDNDClientV3(api);
		org.govway.catalogo.servlets.pdnd.model.PurposeRejection rifiuto = rifiutoFinalita();
		ClientApiException e = assertThrows(ClientApiException.class, () -> client.rejectPurpose(PURPOSE_ID, rifiuto));

		assertEquals(409, e.getE().getCode());
	}

	@Test
	void lEserviceDellaFinalitaEDatoAllOsservatore() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.approvePurpose(PURPOSE_ID)).thenReturn(purpose(PurposeVersionState.ACTIVE, 1000));
		java.util.List<UUID> eservice = new java.util.ArrayList<>();
		PDNDClientV3 client = new PDNDClientV3(api);
		client.setOsservatoreEservice(eservice::add);

		client.approvePurpose(PURPOSE_ID);

		assertEquals(java.util.List.of(ESERVICE_ID), eservice);
	}

	@Test
	void ilRifiutoDellAccordoInoltraLaMotivazione() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Agreement rifiutato =
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.REJECTED);
		rifiutato.setRejectionReason("La richiesta non riporta la finalita' del trattamento dei dati");

		ArgumentCaptor<org.govway.catalogo.servlets.pdnd.v3.model.AgreementRejection> inviato =
				ArgumentCaptor.forClass(org.govway.catalogo.servlets.pdnd.v3.model.AgreementRejection.class);
		when(api.rejectAgreement(eq(AGREEMENT_ID), inviato.capture())).thenReturn(rifiutato);

		org.govway.catalogo.servlets.pdnd.model.AgreementRejection rifiuto =
				new org.govway.catalogo.servlets.pdnd.model.AgreementRejection();
		rifiuto.setReason("La richiesta non riporta la finalita' del trattamento dei dati");

		org.govway.catalogo.servlets.pdnd.model.Agreement response =
				new PDNDClientV3(api).rejectAgreement(AGREEMENT_ID, rifiuto).getBody();

		assertEquals(rifiuto.getReason(), inviato.getValue().getReason());
		assertEquals(AgreementState.REJECTED, response.getState());
		assertEquals(rifiuto.getReason(), response.getRejectionReason());
	}

	@Test
	void laSospensioneDellAccordoRiportaChiLHaDisposta() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Agreement sospeso =
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.SUSPENDED);
		sospeso.setSuspendedByProducer(true);
		sospeso.setSuspendedByConsumer(true);
		sospeso.setSuspendedByPlatform(false);
		when(api.suspendAgreement(AGREEMENT_ID)).thenReturn(sospeso);

		org.govway.catalogo.servlets.pdnd.model.Agreement response =
				new PDNDClientV3(api).suspendAgreement(AGREEMENT_ID).getBody();

		assertEquals(AgreementState.SUSPENDED, response.getState());
		assertEquals(true, response.isSuspendedByProducer());
		assertEquals(true, response.isSuspendedByConsumer());
		assertEquals(false, response.isSuspendedByPlatform());
	}

	@Test
	void laRiattivazioneDellAccordoRiportaLoStatoRestituitoDallaPdnd() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		// sospeso anche dal fruitore: la PDND lo lascia sospeso
		Agreement riattivato =
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.SUSPENDED);
		riattivato.setSuspendedByProducer(false);
		riattivato.setSuspendedByConsumer(true);
		when(api.unsuspendAgreement(AGREEMENT_ID)).thenReturn(riattivato);

		org.govway.catalogo.servlets.pdnd.model.Agreement response =
				new PDNDClientV3(api).unsuspendAgreement(AGREEMENT_ID).getBody();

		assertEquals(AgreementState.SUSPENDED, response.getState());
		assertEquals(false, response.isSuspendedByProducer());
		assertEquals(true, response.isSuspendedByConsumer());
	}

	@Test
	void laSospensioneDellaFinalitaRiportaChiLHaDisposta() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Purpose sospesa = purpose(PurposeVersionState.SUSPENDED, 1000);
		sospesa.setSuspendedByProducer(true);
		when(api.suspendPurpose(PURPOSE_ID)).thenReturn(sospesa);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).suspendPurpose(PURPOSE_ID).getBody();

		assertEquals(PurposeState.SUSPENDED, response.getState());
		assertEquals(true, response.isSuspendedByProducer());
	}

	@Test
	void laRiattivazioneDellaFinalitaRiportaLoStatoRestituitoDallaPdnd() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		// sospesa anche dal fruitore: la PDND la lascia sospesa
		Purpose riattivata = purpose(PurposeVersionState.SUSPENDED, 1000);
		riattivata.setSuspendedByProducer(false);
		riattivata.setSuspendedByConsumer(true);
		when(api.unsuspendPurpose(PURPOSE_ID)).thenReturn(riattivata);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).unsuspendPurpose(PURPOSE_ID).getBody();

		assertEquals(PurposeState.SUSPENDED, response.getState());
		assertEquals(false, response.isSuspendedByProducer());
		assertEquals(true, response.isSuspendedByConsumer());
	}

	@Test
	void iSottoscrittoriRiportanoChiHaSospesoLAccordo() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Agreement sospeso =
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.SUSPENDED);
		sospeso.setSuspendedByProducer(true);
		sospeso.setSuspendedByConsumer(false);

		Agreements agreements = new Agreements();
		agreements.setResults(List.of(sospeso));

		when(api.getAgreements(eq(0), any(), isNull(), any(), any(), any(), any())).thenReturn(agreements);
		when(api.getTenant(CONSUMER_ID)).thenReturn(tenant());

		Subscribers response = new PDNDClientV3(api).getSubscribers(PRODUCER_ID, ESERVICE_ID).getBody();

		assertEquals(AgreementState.SUSPENDED, response.getSubscribers().get(0).getState());
		assertEquals(true, response.getSubscribers().get(0).isSuspendedByProducer());
		assertEquals(false, response.getSubscribers().get(0).isSuspendedByConsumer());
	}

	@Test
	void iSottoscrittoriRiportanoIDatiDellOrganizzazione() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Agreements agreements = new Agreements();
		agreements.setResults(List.of(
				agreement(AGREEMENT_ID, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE)));

		when(api.getAgreements(eq(0), any(), isNull(), any(), any(), any(), any())).thenReturn(agreements);
		when(api.getTenant(CONSUMER_ID)).thenReturn(tenant());

		Subscribers response = new PDNDClientV3(api).getSubscribers(PRODUCER_ID, ESERVICE_ID).getBody();

		assertEquals(1, response.getSubscribers().size());
		assertEquals(CONSUMER_ID, response.getSubscribers().get(0).getConsumerId());
		// l'identificativo dell'accordo consente di approvarlo direttamente dalla lista fruitori
		assertEquals(AGREEMENT_ID, response.getSubscribers().get(0).getAgreementId());
		assertEquals("Comune di Test", response.getSubscribers().get(0).getName());
		// la v3 non espone la categoria IPA: viene riportata la tipologia di tenant
		assertEquals("PA", response.getSubscribers().get(0).getCategory());
		assertEquals("IPA", response.getSubscribers().get(0).getExternalId().getOrigin());
		assertEquals("c_h501", response.getSubscribers().get(0).getExternalId().getId());
		assertEquals(AgreementState.ACTIVE, response.getSubscribers().get(0).getState());
	}


	// ==================== finalita' ====================

	@Test
	void laFinalitaRiportaChiamateGiornaliereEStatoDellaVersioneCorrente() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getPurpose(PURPOSE_ID)).thenReturn(purpose(PurposeVersionState.ACTIVE, 500));

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		assertEquals(PURPOSE_ID, response.getId());
		assertEquals(500, response.getThroughput());
		assertEquals(PurposeState.ACTIVE, response.getState());
	}

	@Test
	void laFinalitaRiportaTitoloEVersioneInAttesaDiApprovazione() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Purpose finalita = purpose(PurposeVersionState.ACTIVE, 1000);
		finalita.setTitle("Consultazione anagrafica");
		finalita.setWaitingForApprovalVersion(new PurposeVersion()
				.id(UUID.randomUUID())
				.state(PurposeVersionState.WAITING_FOR_APPROVAL)
				.dailyCalls(20000));

		when(api.getPurpose(PURPOSE_ID)).thenReturn(finalita);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		assertEquals("Consultazione anagrafica", response.getTitle());
		// la previsione di carico corrente resta quella attiva
		assertEquals(1000, response.getThroughput());
		assertEquals(PurposeState.ACTIVE, response.getState());
		// la richiesta del fruitore in attesa di approvazione e' esposta a parte
		assertEquals(20000, response.getWaitingForApproval().getThroughput());
	}

	@Test
	void unaFinalitaSenzaRichiesteInAttesaNonRiportaLaVersioneInApprovazione() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getPurpose(PURPOSE_ID)).thenReturn(purpose(PurposeVersionState.ACTIVE, 1000));

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		assertNull(response.getWaitingForApproval());
	}

	@Test
	void laFinalitaInAttesaDellaPrimaApprovazioneRiportaLaVersioneInAttesa() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Purpose finalita = purpose(PurposeVersionState.WAITING_FOR_APPROVAL, 5000);
		finalita.setWaitingForApprovalVersion(finalita.getCurrentVersion());
		finalita.setCurrentVersion(null);
		when(api.getPurpose(PURPOSE_ID)).thenReturn(finalita);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		// senza versione corrente lo stato dice che la quota non e' ancora concessa (Issue 486)
		assertEquals(PurposeState.WAITING_FOR_APPROVAL, response.getState());
		assertEquals(5000, response.getThroughput());
		assertEquals(5000, response.getWaitingForApproval().getThroughput());
	}

	@Test
	void laFinalitaRifiutataEEspostaConStatoEMotivo() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getPurpose(PURPOSE_ID)).thenReturn(finalitaRifiutata());

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		// Issue 505: prima era un INT.500.PDND (stato non rappresentabile nel modello esposto)
		assertEquals(PurposeState.REJECTED, response.getState());
		assertEquals("Finalita' rifiutata", response.getTitle());
		assertEquals(2000, response.getThroughput());
		assertEquals(MOTIVO_RIFIUTO, response.getRejectionReason());
		assertNull(response.getWaitingForApproval());
	}

	@Test
	void unAumentoRifiutatoNonRendeRifiutataLaFinalita() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Purpose finalita = purpose(PurposeVersionState.ACTIVE, 1000);
		finalita.setRejectedVersion(new PurposeVersion()
				.id(UUID.randomUUID())
				.state(PurposeVersionState.REJECTED)
				.dailyCalls(50000));
		when(api.getPurpose(PURPOSE_ID)).thenReturn(finalita);

		org.govway.catalogo.servlets.pdnd.model.Purpose response =
				new PDNDClientV3(api).getPurpose(PURPOSE_ID).getBody();

		assertEquals(PurposeState.ACTIVE, response.getState());
		assertEquals(1000, response.getThroughput());
		// il motivo del rifiuto dell'aumento non e' riportato: lo stato esposto e' della versione corrente
		assertNull(response.getRejectionReason());
	}

	@Test
	void leFinalitaRifiutateSonoEsposteNellElenco() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		org.govway.catalogo.servlets.pdnd.v3.model.Purposes purposes =
				new org.govway.catalogo.servlets.pdnd.v3.model.Purposes();
		purposes.setResults(List.of(finalitaRifiutata()));

		when(api.getAgreementPurposes(eq(AGREEMENT_ID), any(), eq(0))).thenReturn(purposes);

		org.govway.catalogo.servlets.pdnd.model.Purposes response =
				new PDNDClientV3(api).getAgreementPurposes(AGREEMENT_ID).getBody();

		assertEquals(1, response.getPurposes().size());
		assertEquals(PurposeState.REJECTED, response.getPurposes().get(0).getState());
		assertEquals(MOTIVO_RIFIUTO, response.getPurposes().get(0).getRejectionReason());
	}

	@Test
	void leFinalitaConStatoNonRappresentabileNonSonoEsposte() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		org.govway.catalogo.servlets.pdnd.v3.model.Purposes purposes =
				new org.govway.catalogo.servlets.pdnd.v3.model.Purposes();
		Purpose senzaVersioni = purpose(PurposeVersionState.ACTIVE, 100);
		senzaVersioni.setCurrentVersion(null);
		purposes.setResults(List.of(senzaVersioni));

		when(api.getAgreementPurposes(eq(AGREEMENT_ID), any(), eq(0))).thenReturn(purposes);

		org.govway.catalogo.servlets.pdnd.model.Purposes response =
				new PDNDClientV3(api).getAgreementPurposes(AGREEMENT_ID).getBody();

		assertTrue(response.getPurposes().isEmpty());
	}


	// ==================== attributi ====================

	@Test
	void laRicercaDellAttributoProsegueSuiTipiSuccessiviInCasoDi404() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		when(api.getCertifiedAttribute(ATTRIBUTE_ID)).thenThrow(new ApiException(404, "not found"));

		DeclaredAttribute declared = new DeclaredAttribute();
		declared.setId(ATTRIBUTE_ID);
		declared.setName("Attributo dichiarato");
		when(api.getDeclaredAttribute(ATTRIBUTE_ID)).thenReturn(declared);

		org.govway.catalogo.servlets.pdnd.model.Attribute response =
				new PDNDClientV3(api).getAttribute(ATTRIBUTE_ID).getBody();

		assertEquals(ATTRIBUTE_ID, response.getId());
		assertEquals(AttributeKind.DECLARED, response.getKind());
		verify(api, never()).getVerifiedAttribute(any());
	}

	@Test
	void gliErroriDiversiDa404NonInnescanoLaRicercaSuiTipiSuccessivi() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		when(api.getCertifiedAttribute(ATTRIBUTE_ID)).thenThrow(new ApiException(500, "errore"));

		PDNDClientV3 client = new PDNDClientV3(api);

		assertThrows(ClientApiException.class, () -> client.getAttribute(ATTRIBUTE_ID));
		verify(api, never()).getDeclaredAttribute(any());
	}


	// ==================== e-service ====================

	@Test
	void lEServiceRiportaVersioneStatoUrlEAttributiDelDescrittoreCorrente() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		mockEService(api);

		EService response = new PDNDClientV3(api).getEService(ESERVICE_ID).getBody();

		assertEquals(ESERVICE_ID, response.getId());
		assertEquals("Anagrafe", response.getName());
		assertEquals(EServiceTechnology.REST, response.getTechnology());
		assertEquals(PRODUCER_ID, response.getProducer().getId());
		assertEquals("PA", response.getProducer().getCategory());

		// dati provenienti dal descrittore
		assertEquals("2", response.getVersion());
		assertEquals(EServiceDescriptorState.PUBLISHED, response.getState());
		assertEquals(List.of("https://example.gov.it/anagrafe/v2"), response.getServerUrls());

		// un gruppo con due attributi diventa un'alternativa in OR
		assertEquals(1, response.getAttributes().getCertified().size());
		EServiceAttribute certified = response.getAttributes().getCertified().get(0);
		assertNull(certified.getSingle());
		assertEquals(2, certified.getGroup().size());
		assertEquals("L5", certified.getGroup().get(0).getCode());
		assertEquals("IPA", certified.getGroup().get(0).getOrigin());
	}

	@Test
	void laListaEServiceDiUnEnteApplicaIlFiltroPerAttributo() throws Exception {
		GatewayApi api = mock(GatewayApi.class);
		mockEService(api);

		Tenants tenants = new Tenants();
		tenants.setResults(List.of(tenantProduttore()));
		when(api.getTenants(eq(0), any(), eq("c_h501"), isNull())).thenReturn(tenants);

		org.govway.catalogo.servlets.pdnd.v3.model.EServices eservices =
				new org.govway.catalogo.servlets.pdnd.v3.model.EServices();
		eservices.setResults(List.of(eservice()));
		when(api.getEServices(eq(0), any(), any(), any(), any(), any(), any(), any(), any(), any()))
			.thenReturn(eservices);

		PDNDClientV3 client = new PDNDClientV3(api);

		EServices conAttributo = client.getOrganizationEServices("IPA", "c_h501", "IPA", "L5").getBody();
		assertEquals(1, conAttributo.getEservices().size());

		EServices senzaAttributo = client.getOrganizationEServices("IPA", "c_h501", "IPA", "L9").getBody();
		assertTrue(senzaAttributo.getEservices().isEmpty());
	}

	@Test
	void iDescrittoriInBozzaNonSonoEsposti() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		EServiceDescriptors descriptors = new EServiceDescriptors();
		descriptors.setResults(List.of(
				descriptor(DESCRIPTOR_ID, "2",
						org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState.PUBLISHED),
				descriptor(UUID.randomUUID(), "3",
						org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState.DRAFT)));

		when(api.getEServiceDescriptors(eq(ESERVICE_ID), eq(0), any(), isNull())).thenReturn(descriptors);
		when(api.getEServiceDescriptorDocuments(eq(ESERVICE_ID), any(), eq(0), any())).thenReturn(new Documents());

		org.govway.catalogo.servlets.pdnd.model.EServiceDescriptors response =
				new PDNDClientV3(api).getEServiceDescriptors(ESERVICE_ID).getBody();

		assertEquals(1, response.getDescriptors().size());
		assertEquals(DESCRIPTOR_ID, response.getDescriptors().get(0).getId());
	}

	@Test
	void ilDescrittoreRiportaIDocumentiPubblicati() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		when(api.getEServiceDescriptor(ESERVICE_ID, DESCRIPTOR_ID)).thenReturn(
				descriptor(DESCRIPTOR_ID, "2",
						org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState.PUBLISHED));

		org.govway.catalogo.servlets.pdnd.v3.model.Document document =
				new org.govway.catalogo.servlets.pdnd.v3.model.Document();
		document.setId(UUID.randomUUID());
		document.setName("openapi.yaml");
		document.setContentType("application/yaml");

		Documents documents = new Documents();
		documents.setResults(List.of(document));
		when(api.getEServiceDescriptorDocuments(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(documents);

		org.govway.catalogo.servlets.pdnd.model.EServiceDescriptor response =
				new PDNDClientV3(api).getEServiceDescriptor(ESERVICE_ID, DESCRIPTOR_ID).getBody();

		assertEquals(1, response.getDocs().size());
		assertEquals("openapi.yaml", response.getDocs().get(0).getName());
		assertEquals("application/yaml", response.getDocs().get(0).getContentType());
		// l'API v3 non espone i metadati dell'interfaccia del descrittore
		assertNull(response.getInterface());
	}


	@Test
	void ilDocumentoScaricatoRiportaContenutoNomeEContentType() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		String corpo = multipart("openapi.yaml", "application/yaml", "openapi: 3.0.3");
		Call chiamata = chiamata(risposta(200, "multipart/form-data; boundary=" + BOUNDARY, corpo));
		when(api.downloadEServiceDescriptorDocumentCall(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(DOCUMENT_ID), isNull()))
			.thenReturn(chiamata);

		ResponseEntity<Resource> response =
				new PDNDClientV3(api).downloadEServiceDescriptorDocument(ESERVICE_ID, DESCRIPTOR_ID, DOCUMENT_ID);

		assertEquals("openapi: 3.0.3", contenuto(response));
		assertEquals(MediaType.parseMediaType("application/yaml"), response.getHeaders().getContentType());
		assertEquals("openapi.yaml", response.getHeaders().getContentDisposition().getFilename());
	}

	@Test
	void lInterfacciaScaricataSenzaNomePrendeQuelloPredefinito() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		// multipart con la sola parte obbligatoria: la PDND non espone i metadati dell'interfaccia
		String corpo = "--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"file\"\r\n\r\n"
				+ "openapi: 3.0.3\r\n"
				+ "--" + BOUNDARY + "--\r\n";

		Call chiamata = chiamata(risposta(200, "multipart/form-data; boundary=" + BOUNDARY, corpo));
		when(api.downloadEServiceDescriptorInterfaceCall(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), isNull()))
			.thenReturn(chiamata);

		ResponseEntity<Resource> response =
				new PDNDClientV3(api).downloadEServiceDescriptorInterface(ESERVICE_ID, DESCRIPTOR_ID);

		assertEquals("openapi: 3.0.3", contenuto(response));
		assertEquals("interface", response.getHeaders().getContentDisposition().getFilename());
		// senza la parte contentType il file viene restituito come binario
		assertEquals(MediaType.APPLICATION_OCTET_STREAM, response.getHeaders().getContentType());
	}

	/**
	 * La specifica PDND prevede una risposta multipart: se il gateway restituisce il file da solo,
	 * il download continua a funzionare.
	 */
	@Test
	void ilDocumentoRestituitoSenzaMultipartVieneScaricatoUgualmente() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Call chiamata = chiamata(risposta(200, "application/yaml", "openapi: 3.0.3"));
		when(api.downloadEServiceDescriptorDocumentCall(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(DOCUMENT_ID), isNull()))
			.thenReturn(chiamata);

		ResponseEntity<Resource> response =
				new PDNDClientV3(api).downloadEServiceDescriptorDocument(ESERVICE_ID, DESCRIPTOR_ID, DOCUMENT_ID);

		assertEquals("openapi: 3.0.3", contenuto(response));
		assertEquals(MediaType.parseMediaType("application/yaml"), response.getHeaders().getContentType());
		assertEquals(DOCUMENT_ID.toString(), response.getHeaders().getContentDisposition().getFilename());
	}

	@Test
	void unDocumentoInesistenteRiportaLErroreDellaPdnd() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		Call chiamata = chiamata(risposta(404, "application/problem+json", "{\"status\":404}"));
		when(api.downloadEServiceDescriptorDocumentCall(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(DOCUMENT_ID), isNull()))
			.thenReturn(chiamata);

		PDNDClientV3 client = new PDNDClientV3(api);

		ClientApiException e = assertThrows(ClientApiException.class,
				() -> client.downloadEServiceDescriptorDocument(ESERVICE_ID, DESCRIPTOR_ID, DOCUMENT_ID));

		assertEquals(404, e.getE().getCode());
	}


	// ==================== paginazione ====================

	@Test
	void leCollezioniPaginateVengonoScorseFinoAllUltimaPagina() throws Exception {
		GatewayApi api = mock(GatewayApi.class);

		List<Agreement> primaPagina = new ArrayList<>();
		for(int i = 0; i < 50; i++) {
			primaPagina.add(agreement(UUID.randomUUID(),
					org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE));
		}

		Agreements pagina1 = new Agreements();
		pagina1.setResults(primaPagina);

		Agreements pagina2 = new Agreements();
		pagina2.setResults(List.of(agreement(AGREEMENT_ID,
				org.govway.catalogo.servlets.pdnd.v3.model.AgreementState.ACTIVE)));

		when(api.getAgreements(eq(0), any(), any(), any(), any(), any(), any())).thenReturn(pagina1);
		when(api.getAgreements(eq(50), any(), any(), any(), any(), any(), any())).thenReturn(pagina2);

		org.govway.catalogo.servlets.pdnd.model.Agreements response =
				new PDNDClientV3(api).getAgreements(null, null, null, null, null).getBody();

		assertEquals(51, response.getAgreements().size());
	}


	// ==================== dati di test ====================

	private Agreement agreement(UUID id, org.govway.catalogo.servlets.pdnd.v3.model.AgreementState state) {
		Agreement agreement = new Agreement();
		agreement.setId(id);
		agreement.setEserviceId(ESERVICE_ID);
		agreement.setDescriptorId(DESCRIPTOR_ID);
		agreement.setProducerId(PRODUCER_ID);
		agreement.setConsumerId(CONSUMER_ID);
		agreement.setState(state);
		return agreement;
	}

	private Tenant tenant() {
		Tenant tenant = new Tenant();
		tenant.setId(CONSUMER_ID);
		tenant.setName("Comune di Test");
		tenant.setKind(TenantKind.PA);

		ExternalId externalId = new ExternalId();
		externalId.setOrigin("IPA");
		externalId.setValue("c_h501");
		tenant.setExternalId(externalId);

		return tenant;
	}

	private Tenant tenantProduttore() {
		Tenant tenant = tenant();
		tenant.setId(PRODUCER_ID);
		return tenant;
	}

	private static final String MOTIVO_RIFIUTO = "Il carico richiesto non e' sostenibile dal servizio";

	/** Finalita' con la sola versione rifiutata, come la restituisce la PDND v3. */
	private Purpose finalitaRifiutata() {
		Purpose finalita = purpose(PurposeVersionState.REJECTED, 2000);
		finalita.setTitle("Finalita' rifiutata");
		finalita.getCurrentVersion().setRejectionReason(MOTIVO_RIFIUTO);
		finalita.setRejectedVersion(finalita.getCurrentVersion());
		finalita.setCurrentVersion(null);
		return finalita;
	}

	private org.govway.catalogo.servlets.pdnd.model.PurposeRejection rifiutoFinalita() {
		org.govway.catalogo.servlets.pdnd.model.PurposeRejection rifiuto =
				new org.govway.catalogo.servlets.pdnd.model.PurposeRejection();
		rifiuto.setRejectionReason(MOTIVO_RIFIUTO);
		return rifiuto;
	}

	private Purpose purpose(PurposeVersionState state, int dailyCalls) {
		PurposeVersion version = new PurposeVersion();
		version.setId(UUID.randomUUID());
		version.setState(state);
		version.setDailyCalls(dailyCalls);

		Purpose purpose = new Purpose();
		purpose.setId(PURPOSE_ID);
		purpose.setEserviceId(ESERVICE_ID);
		purpose.setConsumerId(CONSUMER_ID);
		purpose.setCurrentVersion(version);

		return purpose;
	}

	private org.govway.catalogo.servlets.pdnd.v3.model.EService eservice() {
		org.govway.catalogo.servlets.pdnd.v3.model.EService eservice =
				new org.govway.catalogo.servlets.pdnd.v3.model.EService();
		eservice.setId(ESERVICE_ID);
		eservice.setProducerId(PRODUCER_ID);
		eservice.setName("Anagrafe");
		eservice.setDescription("E-service di test");
		eservice.setTechnology(org.govway.catalogo.servlets.pdnd.v3.model.EServiceTechnology.REST);
		return eservice;
	}

	private EServiceDescriptor descriptor(UUID id, String version,
			org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState state) {
		EServiceDescriptor descriptor = new EServiceDescriptor();
		descriptor.setId(id);
		descriptor.setVersion(version);
		descriptor.setState(state);
		descriptor.setServerUrls(List.of("https://example.gov.it/anagrafe/v" + version));
		return descriptor;
	}

	/**
	 * Predispone le risposte necessarie alla ricostruzione di un e-service nel modello v1:
	 * e-service, organizzazione erogatrice, descrittori e attributi del descrittore.
	 */
	private void mockEService(GatewayApi api) throws ApiException {
		when(api.getEService(ESERVICE_ID)).thenReturn(eservice());
		when(api.getTenant(PRODUCER_ID)).thenReturn(tenantProduttore());

		EServiceDescriptors descriptors = new EServiceDescriptors();
		descriptors.setResults(List.of(
				descriptor(UUID.randomUUID(), "1",
						org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState.DEPRECATED),
				descriptor(DESCRIPTOR_ID, "2",
						org.govway.catalogo.servlets.pdnd.v3.model.EServiceDescriptorState.PUBLISHED)));
		when(api.getEServiceDescriptors(eq(ESERVICE_ID), eq(0), any(), isNull())).thenReturn(descriptors);

		EServiceDescriptorCertifiedAttributes certified = new EServiceDescriptorCertifiedAttributes();
		certified.setResults(List.of(
				certifiedAttribute(0, "L5"),
				certifiedAttribute(0, "L6")));
		when(api.getEServiceDescriptorCertifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(certified);

		when(api.getEServiceDescriptorDeclaredAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorDeclaredAttributes());
		when(api.getEServiceDescriptorVerifiedAttributes(eq(ESERVICE_ID), eq(DESCRIPTOR_ID), eq(0), any()))
			.thenReturn(new EServiceDescriptorVerifiedAttributes());
	}

	private AttributeValidity validita(java.util.Set<AttributeValidityState> attributi, UUID id) {
		return attributi.stream().filter(a -> id.equals(a.getId())).findFirst()
				.map(AttributeValidityState::getValidity)
				.orElseThrow(() -> new AssertionError("attributo [" + id + "] non presente nella risposta"));
	}

	private CertifiedAttribute certificato(UUID id, String code) {
		return new CertifiedAttribute().id(id).code(code).origin("IPA").name("Attributo " + code)
				.description("Attributo certificato");
	}

	private List<CertifiedAttribute> pagina(String prefissoCodice, int quanti) {
		List<CertifiedAttribute> attributi = new ArrayList<>();
		for(int i = 0; i < quanti; i++) {
			attributi.add(certificato(UUID.randomUUID(), prefissoCodice + i));
		}
		return attributi;
	}

	private EServiceEvent eventoEService(int minuto) {
		return new EServiceEvent()
				.id(UUID.nameUUIDFromBytes(("eservice-" + minuto).getBytes()))
				.eventType(EServiceEvent.EventTypeEnum.ESERVICE_DESCRIPTOR_PUBLISHED)
				.eventTimestamp(IERI.plusMinutes(minuto))
				.eserviceId(ESERVICE_ID)
				.descriptorId(DESCRIPTOR_ID);
	}

	private KeyEvent eventoChiave(int minuto) {
		return new KeyEvent()
				.id(UUID.nameUUIDFromBytes(("key-" + minuto).getBytes()))
				.eventType(KeyEvent.EventTypeEnum.ADDED)
				.eventTimestamp(IERI.plusMinutes(minuto))
				.kid("kid-" + minuto)
				.clientId(CONSUMER_ID);
	}

	private EServiceDescriptorCertifiedAttribute certifiedAttribute(int groupIndex, String code) {
		CertifiedAttribute attribute = new CertifiedAttribute();
		attribute.setId(UUID.randomUUID());
		attribute.setCode(code);
		attribute.setOrigin("IPA");
		attribute.setName("Attributo " + code);

		EServiceDescriptorCertifiedAttribute descriptorAttribute = new EServiceDescriptorCertifiedAttribute();
		descriptorAttribute.setGroupIndex(groupIndex);
		descriptorAttribute.setAttribute(attribute);

		return descriptorAttribute;
	}

	/** Multipart nella forma restituita dalla PDND per il download di un file. */
	private String multipart(String nome, String contentType, String contenuto) {
		return "--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"file\"; filename=\"" + nome + "\"\r\n"
				+ "Content-Type: " + contentType + "\r\n\r\n"
				+ contenuto + "\r\n"
				+ "--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"filename\"\r\n\r\n"
				+ nome + "\r\n"
				+ "--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"contentType\"\r\n\r\n"
				+ contentType + "\r\n"
				+ "--" + BOUNDARY + "--\r\n";
	}

	private Call chiamata(Response response) throws IOException {
		Call call = mock(Call.class);
		when(call.execute()).thenReturn(response);
		return call;
	}

	private Response risposta(int codice, String contentType, String corpo) {
		return new Response.Builder()
				.request(new Request.Builder().url("https://pdnd.example.gov.it/v3/download").build())
				.protocol(Protocol.HTTP_1_1)
				.code(codice)
				.message(codice == 200 ? "OK" : "Not Found")
				// il corpo e' passato come byte: da stringa okhttp aggiungerebbe il charset al content type
				.body(ResponseBody.create(corpo.getBytes(StandardCharsets.UTF_8), okhttp3.MediaType.parse(contentType)))
				.build();
	}

	private String contenuto(ResponseEntity<Resource> response) throws IOException {
		return new String(response.getBody().getInputStream().readAllBytes(), StandardCharsets.UTF_8);
	}
}
