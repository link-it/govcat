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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.govway.catalogo.ControllerAdvisor;
import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OrganizationContext;
import org.govway.catalogo.RequestUtils;
import org.govway.catalogo.audit.AuditContesto.Raccolta;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.RuoloOrganizzazione;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.AdesioneService;
import org.govway.catalogo.core.services.ApiService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.security.OidcClaimsExtractor;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.Ruolo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletWebRequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Perimetro e contenuto delle righe del registro di audit costruite da una richiesta HTTP (Issue 411).
 */
class AuditOperazioneFactoryTest {

	/** Metodi con il nome delle operazioni: il registro usa il nome del metodo come operationId. */
	static class Controller {
		public void updateAdesione() {}
		public void listAdesioni() {}
		public void getRateLimitingServizio() {}
		public void getClientSecret() {}
		public void approveAgreement() {}
		public void getOrganizationEServices() {}
		public void listTransazioniErogazione() {}
		public void updateStatoAdesione() {}
		public void token() {}
		public void listaRisorseApi() {}
		public void createDominio() {}
		public void updateApi() {}
		public void createAllegatoServizio() {}
		public void deleteServizio() {}
		public void getEService() {}
		public void approvePurpose() {}
		public void getAttribute() {}
		public void statoBackendErogazione() {}
	}

	private static final String ID_SERVIZIO = "2f7c3a52-55a1-4a4e-9a0b-0c1d2e3f4a5b";
	private static final String ID_API = "7d1e2f3a-4b5c-4d6e-8f90-a1b2c3d4e5f6";
	private static final String ESERVICE = "0b9c8d7e-6f5a-4b3c-9d2e-1f0a9b8c7d6e";

	private AuditOperazioneFactory factory;
	private AuditContesto contesto;
	private RequestUtils requestUtils;
	private OrganizationContext organizationContext;
	private OrganizzazioneService organizzazioneService;
	private OidcClaimsExtractor claims;
	private MockHttpServletRequest request;
	private MockHttpServletResponse response;
	private ServizioService servizioService;
	private ApiService apiService;
	private ServizioAuthorization servizioAuthorization;

	@SuppressWarnings("unchecked")
	@BeforeEach
	void setUp() {
		this.requestUtils = mock(RequestUtils.class);
		this.organizationContext = new OrganizationContext();
		this.organizzazioneService = mock(OrganizzazioneService.class);
		this.claims = mock(OidcClaimsExtractor.class);
		ObjectProvider<OidcClaimsExtractor> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(this.claims);

		this.factory = new AuditOperazioneFactory();
		ReflectionTestUtils.setField(this.factory, "requestUtils", this.requestUtils);
		ReflectionTestUtils.setField(this.factory, "organizationContext", this.organizationContext);
		ReflectionTestUtils.setField(this.factory, "organizzazioneService", this.organizzazioneService);
		ReflectionTestUtils.setField(this.factory, "oidcClaimsExtractor", provider);
		ReflectionTestUtils.setField(this.factory, "authenticationMode", "OIDC_JWT");

		this.contesto = new AuditContesto();
		this.servizioService = mock(ServizioService.class);
		when(this.servizioService.runTransactionSenzaModifiche(any(Supplier.class)))
				.thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
		this.apiService = mock(ApiService.class);
		this.servizioAuthorization = mock(ServizioAuthorization.class);
		ReflectionTestUtils.setField(this.factory, "auditContesto", this.contesto);
		ReflectionTestUtils.setField(this.factory, "servizioService", this.servizioService);
		ReflectionTestUtils.setField(this.factory, "adesioneService", mock(AdesioneService.class));
		ReflectionTestUtils.setField(this.factory, "apiService", this.apiService);
		ReflectionTestUtils.setField(this.factory, "servizioAuthorization", this.servizioAuthorization);
		ReflectionTestUtils.setField(this.factory, "adesioneAuthorization", mock(AdesioneAuthorization.class));
		ReflectionTestUtils.setField(this.factory, "auditContenuti", new AuditContenuti());
		this.response = new MockHttpServletResponse();
	}

	@AfterEach
	void tearDown() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	void scritturaDelCatalogoConUtenteOrganizzazioneEToken() {
		richiesta("PUT", "/govcat-api/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));
		utente("mrossi", UtenteEntity.Ruolo.RUOLO_ORGANIZZAZIONE, UtenteEntity.RuoloPdnd.ADMIN);
		OrganizzazioneEntity org = new OrganizzazioneEntity();
		org.setIdOrganizzazione("org-1");
		org.setNome("Comune");
		this.organizationContext.setIdOrganizzazione(7L);
		this.organizationContext.setRuoloOrganizzazione(RuoloOrganizzazione.AMMINISTRATORE_ORGANIZZAZIONE);
		this.organizationContext.setInitialized(true);
		when(this.organizzazioneService.findById(7L)).thenReturn(Optional.of(org));
		when(this.claims.hasJwtClaims()).thenReturn(true);
		when(this.claims.getClaimAsString("iss")).thenReturn("https://idp/realms/govcat");
		when(this.claims.getClaimAsString("sub")).thenReturn("sub-1");
		when(this.claims.getClaimAsString("jti")).thenReturn("jti-1");
		when(this.claims.getClaimAsString("azp")).thenReturn("govcat-console");

		AuditOperazioneEntity o = crea("updateAdesione");

		assertNotNull(o.getIdOperazione());
		assertEquals(OrigineOperazione.UTENTE, o.getOrigine());
		assertEquals(AMBITO.CATALOGO, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.SCRITTURA, o.getTipoOperazione());
		assertEquals("updateAdesione", o.getOperazione());
		assertEquals("PUT", o.getMetodoHttp());
		assertEquals("/api/v1/adesioni/ade-1", o.getPath());
		assertNull(o.getQuery());
		assertEquals("adesioni", o.getTipoRisorsa());
		assertEquals("ade-1", o.getIdRisorsa());
		assertEquals("id-mrossi", o.getIdUtente());
		assertEquals("mrossi", o.getPrincipal());
		assertEquals("RUOLO_ORGANIZZAZIONE", o.getRuolo());
		assertEquals("ADMIN", o.getRuoloPdnd());
		assertEquals("org-1", o.getIdOrganizzazione());
		assertEquals("Comune", o.getNomeOrganizzazione());
		assertEquals("AMMINISTRATORE_ORGANIZZAZIONE", o.getRuoloOrganizzazione());
		assertEquals("OIDC_JWT", o.getModalitaAutenticazione());
		assertEquals("https://idp/realms/govcat", o.getTokenIssuer());
		assertEquals("sub-1", o.getTokenSubject());
		assertEquals("jti-1", o.getTokenId());
		assertEquals("govcat-console", o.getTokenClient());
		assertEquals(ESITO.OK, o.getEsito());
		assertEquals(200, o.getStatoHttp());
		assertNull(o.getCodiceErrore());
		assertNull(o.getDettaglio());
	}

	/**
	 * Monitoraggio senza un'API del catalogo collegata: il nome della risorsa e` quello dell'erogazione
	 * GovWay del path, con il soggetto.
	 */
	@Test
	void monitoraggioSenzaApiConIlNomeDellErogazioneDelPath() {
		richiesta("GET", "/monitor/v1/collaudo/erogazioni/Ente/PetStore/1/backend/stato",
				"/monitor/v1/{ambiente}/erogazioni/{soggetto}/{name}/{version}/backend/stato",
				Map.of("ambiente", "collaudo", "soggetto", "Ente", "name", "PetStore", "version", "1"));

		AuditOperazioneEntity o = crea("statoBackendErogazione");

		assertEquals("PetStore v1 - Ente", o.getDescrizioneRisorsa());
		assertEquals("Ente", o.getIdRisorsa());
	}

	@Test
	void monitoraggioSenzaApiConIlSoggettoDelPath() {
		richiesta("POST", "/monitor/v1/collaudo/erogazioni/Ente/diagnostica/lista-transazioni",
				"/monitor/v1/{ambiente}/erogazioni/{soggetto}/diagnostica/lista-transazioni",
				Map.of("ambiente", "collaudo", "soggetto", "Ente"));

		assertEquals("Ente", crea("listTransazioniErogazione").getDescrizioneRisorsa());
	}

	/**
	 * Operazione PDND senza un'API del catalogo: il nome della risorsa e` quello dell'oggetto letto
	 * dalla PDND (qui un attributo), che non prevale mai su quello dell'API.
	 */
	@Test
	void operazionePdndSenzaApiConIlNomeDellOggettoPdnd() {
		richiesta("GET", "/pdnd/v1/collaudo/attributes/att-1", "/pdnd/v1/{ambiente}/attributes/{attributeId}",
				Map.of("ambiente", "collaudo", "attributeId", "att-1"));
		this.contesto.registraDescrizioneRipiego("Iscrizione albo");

		AuditOperazioneEntity o = crea("getAttribute");

		assertEquals("Iscrizione albo", o.getDescrizioneRisorsa());
		assertEquals("att-1", o.getIdRisorsa());
	}

	@Test
	void nomeDellOggettoPdndNonPrevaleSullApi() {
		richiesta("POST", "/pdnd/v1/collaudo/purposes/fin-1/approve", "/pdnd/v1/{ambiente}/purposes/{purposeId}/approve",
				Map.of("ambiente", "collaudo", "purposeId", "fin-1"));
		this.contesto.registraDescrizioneRipiego("Finalita` di prova");
		this.contesto.registraApi(api());

		assertEquals("Anagrafe API v2", crea("approvePurpose").getDescrizioneRisorsa());
	}

	/** Con l'analisi dei contenuti disabilitata (default) la riga non ha contenuti, ma ha la query string. */
	@Test
	void nessunContenutoConAnalisiDisabilitata() {
		richiesta("PUT", "/api/v1/domini/dom-1", "/api/v1/domini/{id_dominio}", Map.of("id_dominio", "dom-1"));
		this.request.setQueryString("a=b");
		this.request.setParameter("a", "b");

		AuditOperazioneEntity o = crea("createDominio");
		assertNull(o.getContenuti());
		assertEquals("a=b", o.getQuery());
	}

	/**
	 * Query string salvata come ricevuta (codificata, parametri ripetuti e senza valore compresi),
	 * con i valori dei parametri riservati mascherati anche se il nome e` codificato.
	 */
	@Test
	void queryComeRicevutaConIRiservatiMascherati() {
		MockHttpServletRequest r = new MockHttpServletRequest();
		r.setQueryString("q=Mario%20Rossi&stato=a&stato=b&client_secret=xyz&vuoto=&flag&codice%5Fverifica=123&Password=p%3Dw");

		assertEquals("q=Mario%20Rossi&stato=a&stato=b&client_secret=******&vuoto=&flag&codice%5Fverifica=******&Password=******",
				AuditOperazioneFactory.getQuery(r));
	}

	/** Senza query string niente; oltre la lunghezza della colonna troncata. */
	@Test
	void queryAssenteOTroncata() {
		MockHttpServletRequest r = new MockHttpServletRequest();
		assertNull(AuditOperazioneFactory.getQuery(r));
		r.setQueryString("");
		assertNull(AuditOperazioneFactory.getQuery(r));

		r.setQueryString("q=" + "x".repeat(AuditOperazioneFactory.MAX_LUNGHEZZA_QUERY));
		String query = AuditOperazioneFactory.getQuery(r);
		assertEquals(AuditOperazioneFactory.MAX_LUNGHEZZA_QUERY, query.length());
		assertTrue(query.startsWith("q=xxx") && query.endsWith("... [troncato]"), query);

		// nome con codifica non valida: riportato com'e`
		r.setQueryString("a%ZZ=1");
		assertEquals("a%ZZ=1", AuditOperazioneFactory.getQuery(r));
	}

	@Test
	void letturaDelCatalogoNonTracciata() {
		richiesta("GET", "/api/v1/adesioni", "/api/v1/adesioni", Map.of());
		assertNull(crea("listAdesioni"));
	}

	@Test
	void letturaDelCatalogoCheInterrogaLaPdndTracciataComePdnd() {
		richiesta("GET", "/api/v1/servizi/srv-1/rate-limiting", "/api/v1/servizi/{id_servizio}/rate-limiting", Map.of("id_servizio", "srv-1"));
		this.contesto.registraOperazionePdnd("collaudo", "getPurpose");

		AuditOperazioneEntity o = crea("getRateLimitingServizio");

		assertEquals(AMBITO.PDND, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.LETTURA, o.getTipoOperazione());
		assertEquals("{\"operazioni_pdnd\":[\"collaudo:getPurpose\"]}", o.getDettaglio());
	}

	@Test
	void letturaDiUnDatoRiservatoTracciata() {
		richiesta("GET", "/api/v1/client/cl-1/secret", "/api/v1/client/{id_client}/secret", Map.of("id_client", "cl-1"));
		this.contesto.richiediTracciamento();

		AuditOperazioneEntity o = crea("getClientSecret");

		assertEquals(AMBITO.CATALOGO, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.LETTURA, o.getTipoOperazione());
		assertEquals("client", o.getTipoRisorsa());
		assertEquals("cl-1", o.getIdRisorsa());
	}

	@Test
	void scritturaPdndConAmbienteERisorsa() {
		richiesta("POST", "/pdnd/v1/produzione/agreements/agr-1/approve", "/pdnd/v1/{ambiente}/agreements/{agreementId}/approve",
				Map.of("ambiente", "produzione", "agreementId", "agr-1"));

		AuditOperazioneEntity o = crea("approveAgreement");

		assertEquals(AMBITO.PDND, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.SCRITTURA, o.getTipoOperazione());
		assertEquals("produzione", o.getAmbiente());
		assertEquals("agreements", o.getTipoRisorsa());
		assertEquals("agr-1", o.getIdRisorsa());
	}

	@Test
	void ricercaPdndInPostELetturaTracciata() {
		richiesta("POST", "/pdnd/v1/collaudo/organizations/origin/IPA/externalId/x/eservices",
				"/pdnd/v1/{ambiente}/organizations/origin/{origin}/externalId/{externalId}/eservices",
				Map.of("ambiente", "collaudo", "origin", "IPA", "externalId", "x"));

		AuditOperazioneEntity o = crea("getOrganizationEServices");

		assertEquals(AMBITO.PDND, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.LETTURA, o.getTipoOperazione());
		assertEquals("organizations", o.getTipoRisorsa());
		assertNull(o.getIdRisorsa());
	}

	@Test
	void monitoraggioSempreInLetturaConServizioRegistrato() {
		richiesta("POST", "/monitor/v1/collaudo/erogazioni/Ente/diagnostica/lista-transazioni",
				"/monitor/v1/{ambiente}/erogazioni/{soggetto}/diagnostica/lista-transazioni",
				Map.of("ambiente", "collaudo", "soggetto", "Ente"));
		ServizioEntity servizio = servizio();
		this.contesto.registraServizio(servizio, () -> List.of(Ruolo.REFERENTE, Ruolo.REFERENTE_TECNICO));

		AuditOperazioneEntity o = crea("listTransazioniErogazione");

		assertEquals(AMBITO.MONITORAGGIO, o.getAmbito());
		assertEquals(TIPO_OPERAZIONE.LETTURA, o.getTipoOperazione());
		assertEquals("collaudo", o.getAmbiente());
		assertEquals("erogazioni", o.getTipoRisorsa());
		assertEquals("Ente", o.getIdRisorsa());
		assertEquals("srv-1", o.getIdServizio());
		assertEquals("Anagrafe v1", o.getDescrizioneRisorsa());
		assertEquals("org-erogatrice", o.getIdOrganizzazioneErogatrice());
		assertEquals("referente,referente_tecnico", o.getRuoliRisorsa());
	}

	@Test
	void ruoliNonCalcolatiPerUnaRisorsaNonAncoraPersistita() {
		richiesta("POST", "/api/v1/servizi", "/api/v1/servizi", Map.of());
		ServizioEntity servizio = servizio();
		servizio.setId(null);

		this.contesto.registraServizio(servizio, () -> { throw new AssertionError("ruoli calcolati su un servizio nuovo"); });

		AuditOperazioneEntity o = crea("updateAdesione");
		assertEquals("srv-1", o.getIdServizio());
		assertNull(o.getRuoliRisorsa());
	}

	@Test
	void erroreNelCalcoloDeiRuoliNonBloccaIlTracciamento() {
		richiesta("PUT", "/api/v1/servizi/srv-1", "/api/v1/servizi/{id_servizio}", Map.of("id_servizio", "srv-1"));

		assertDoesNotThrow(() -> this.contesto.registraServizio(servizio(), () -> { throw new IllegalStateException("lazy"); }));

		assertNotNull(crea("updateAdesione"));
	}

	@Test
	void piuRisorseNellaStessaRichiestaNonVengonoAttribuite() {
		richiesta("PUT", "/api/v1/adesioni/stato", "/api/v1/adesioni/stato", Map.of());
		ServizioEntity primo = servizio();
		ServizioEntity secondo = servizio();
		secondo.setIdServizio("srv-2");
		this.contesto.registraServizio(primo, List::of);
		this.contesto.registraServizio(secondo, List::of);
		this.contesto.registraCambioStato("srv-1", "bozza", "richiesto_collaudo");
		this.contesto.registraCambioStato("srv-2", "bozza", "richiesto_collaudo");

		AuditOperazioneEntity o = crea("updateStatoAdesione");

		assertNull(o.getIdServizio());
		assertTrue(o.getDettaglio().contains("\"id\":\"srv-1\"") && o.getDettaglio().contains("\"id\":\"srv-2\""), o.getDettaglio());
	}

	@Test
	void nomeEIdentificativoDellaRisorsaCreata() {
		richiesta("POST", "/api/v1/domini", "/api/v1/domini", Map.of());
		this.contesto.registraRisorsa("dom-1", "Anagrafi");
		this.contesto.registraRisorsa("dom-2", "registrazione successiva ignorata");

		AuditOperazioneEntity o = crea("createDominio");

		assertEquals("domini", o.getTipoRisorsa());
		assertEquals("dom-1", o.getIdRisorsa());
		assertEquals("Anagrafi", o.getDescrizioneRisorsa());
		assertNull(o.getIdServizio());
	}

	@Test
	void apiModificataConIlSuoNomeEIlServizio() {
		richiesta("PUT", "/api/v1/api/" + ID_API, "/api/v1/api/{id_api}", Map.of("id_api", ID_API));
		ApiEntity api = api();
		this.contesto.registraApi(api);
		this.contesto.registraServizio(api.getServizio(), () -> List.of(Ruolo.REFERENTE));

		AuditOperazioneEntity o = crea("updateApi");

		assertEquals(ID_API, o.getIdRisorsa());
		assertEquals(ID_API, o.getIdApi());
		assertEquals("Anagrafe API v2", o.getDescrizioneRisorsa());
		assertEquals("srv-1", o.getIdServizio());
		assertEquals("referente", o.getRuoliRisorsa());
		verifyNoInteractions(this.apiService);
	}

	@Test
	void scritturaSuUnElementoDelServizioRegistraIlServizioDelPath() {
		richiesta("POST", "/api/v1/servizi/" + ID_SERVIZIO + "/allegati", "/api/v1/servizi/{id_servizio}/allegati",
				Map.of("id_servizio", ID_SERVIZIO));
		ServizioEntity servizio = servizio();
		when(this.servizioService.find(UUID.fromString(ID_SERVIZIO))).thenReturn(Optional.of(servizio));
		when(this.servizioAuthorization.getRuoliUtenteSessione(servizio)).thenReturn(List.of(Ruolo.REFERENTE_TECNICO));

		AuditOperazioneEntity o = crea("createAllegatoServizio");

		assertEquals(ID_SERVIZIO, o.getIdRisorsa());
		assertEquals("srv-1", o.getIdServizio());
		assertEquals("Anagrafe v1", o.getDescrizioneRisorsa());
		assertEquals("org-erogatrice", o.getIdOrganizzazioneErogatrice());
		assertEquals("referente_tecnico", o.getRuoliRisorsa());
	}

	@Test
	void cancellazioneConLaRisorsaRegistrataPrimaNonRileggeIlServizio() {
		richiesta("DELETE", "/api/v1/servizi/" + ID_SERVIZIO, "/api/v1/servizi/{id_servizio}", Map.of("id_servizio", ID_SERVIZIO));
		this.contesto.registraServizio(servizio(), () -> List.of(Ruolo.GESTORE));

		AuditOperazioneEntity o = crea("deleteServizio");

		assertEquals("Anagrafe v1", o.getDescrizioneRisorsa());
		assertEquals("gestore", o.getRuoliRisorsa());
		verify(this.servizioService, never()).find(any(UUID.class));
	}

	@Test
	void operazionePdndCollegataAllApiDellEservice() {
		richiesta("GET", "/pdnd/v1/collaudo/eservices/" + ESERVICE, "/pdnd/v1/{ambiente}/eservices/{eserviceId}",
				Map.of("ambiente", "collaudo", "eserviceId", ESERVICE));
		ApiEntity api = api();
		when(this.apiService.findByEstensione("identificativo_eservice_pdnd", ESERVICE, 2)).thenReturn(List.of(api));
		when(this.servizioAuthorization.getRuoliUtenteSessione(api.getServizio())).thenReturn(List.of(Ruolo.GESTORE));

		AuditOperazioneEntity o = crea("getEService");

		assertEquals(AMBITO.PDND, o.getAmbito());
		assertEquals("eservices", o.getTipoRisorsa());
		assertEquals(ESERVICE, o.getIdRisorsa());
		assertEquals(ID_API, o.getIdApi());
		assertEquals("Anagrafe API v2", o.getDescrizioneRisorsa());
		assertEquals("srv-1", o.getIdServizio());
		assertEquals("org-erogatrice", o.getIdOrganizzazioneErogatrice());
		assertEquals("gestore", o.getRuoliRisorsa());
	}

	@Test
	void eserviceDellaRispostaPdndCollegatoAllApi() {
		richiesta("POST", "/pdnd/v1/collaudo/purposes/p-1/approve", "/pdnd/v1/{ambiente}/purposes/{purposeId}/approve",
				Map.of("ambiente", "collaudo", "purposeId", "p-1"));
		this.contesto.registraEservicePdnd(ESERVICE);
		when(this.apiService.findByEstensione("identificativo_eservice_pdnd", ESERVICE, 2)).thenReturn(List.of(api()));

		AuditOperazioneEntity o = crea("approvePurpose");

		assertEquals("purposes", o.getTipoRisorsa());
		assertEquals("p-1", o.getIdRisorsa());
		assertEquals(ID_API, o.getIdApi());
		assertEquals("srv-1", o.getIdServizio());
	}

	@Test
	void eserviceCollegatoAPiuApiNonAttribuito() {
		richiesta("GET", "/pdnd/v1/collaudo/eservices/" + ESERVICE, "/pdnd/v1/{ambiente}/eservices/{eserviceId}",
				Map.of("ambiente", "collaudo", "eserviceId", ESERVICE));
		when(this.apiService.findByEstensione("identificativo_eservice_pdnd", ESERVICE, 2)).thenReturn(List.of(api(), api()));

		AuditOperazioneEntity o = crea("getEService");

		assertNull(o.getIdApi());
		assertNull(o.getIdServizio());
		assertNull(o.getDescrizioneRisorsa());
	}

	@Test
	void monitoraggioConApiEAdesioneDeiFiltri() {
		richiesta("POST", "/monitor/v1/collaudo/erogazioni/Ente/diagnostica/lista-transazioni",
				"/monitor/v1/{ambiente}/erogazioni/{soggetto}/diagnostica/lista-transazioni",
				Map.of("ambiente", "collaudo", "soggetto", "Ente"));
		ApiEntity api = api();
		this.contesto.registraServizio(api.getServizio(), () -> List.of(Ruolo.REFERENTE));
		this.contesto.registraApi(api);
		this.contesto.registraAdesioneConsultata(adesione(api.getServizio()));

		AuditOperazioneEntity o = crea("listTransazioniErogazione");

		assertEquals("srv-1", o.getIdServizio());
		assertEquals(ID_API, o.getIdApi());
		assertEquals("Anagrafe API v2", o.getDescrizioneRisorsa());
		assertEquals("ade-1", o.getIdAdesione());
		assertEquals("org-aderente", o.getIdOrganizzazioneAderente());
		assertEquals("Ente", o.getIdRisorsa());
		verifyNoInteractions(this.apiService);
	}

	@Test
	void dettaglioConValoriNulli() {
		richiesta("PUT", "/api/v1/api/api-1", "/api/v1/api/{id_api}", Map.of("id_api", "api-1"));
		this.contesto.registraDettaglio("quote_api", "id_api", null, "prima", Map.of(), "dopo", Map.of("COLLAUDO/GIORNO", 10));

		AuditOperazioneEntity o = crea("updateAdesione");

		assertEquals("{\"quote_api\":{\"id_api\":null,\"prima\":{},\"dopo\":{\"COLLAUDO/GIORNO\":10}}}", o.getDettaglio());
	}

	@Test
	void strumentiInPostSenzaModificheNonTracciati() {
		richiesta("POST", "/api/v1/tools/lista-risorse-api", "/api/v1/tools/lista-risorse-api", Map.of());
		assertNull(crea("listaRisorseApi"));
	}

	@Test
	void verificaCheckOnlyNonTracciata() {
		richiesta("PUT", "/api/v1/adesioni/ade-1/stato", "/api/v1/adesioni/{id_adesione}/stato", Map.of("id_adesione", "ade-1"));
		this.request.setParameter("check_only", "true");
		assertNull(crea("updateStatoAdesione"));
	}

	@Test
	void richiesteFuoriPerimetroNonTracciate() {
		richiesta("POST", "/oidc/v1/token", "/oidc/v1/token", Map.of());
		assertNull(crea("token"));

		richiesta("POST", "/api/v1/adesioni", "/api/v1/adesioni", Map.of());
		assertNull(this.factory.crea(this.request, this.response, new Object(), null, raccolta()));
	}

	@Test
	void erroreGestitoConCodice() {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));
		this.response.setStatus(404);
		this.request.setAttribute(DispatcherServlet.EXCEPTION_ATTRIBUTE, new NotFoundException(ErrorCode.ADE_404, Map.of("idAdesione", "ade-1")));

		AuditOperazioneEntity o = crea("updateAdesione");

		assertEquals(ESITO.KO, o.getEsito());
		assertEquals(404, o.getStatoHttp());
		assertEquals(ErrorCode.ADE_404.getCode(), o.getCodiceErrore());
	}

	@Test
	void eccezioneNonGestitaComeErroreInterno() {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));

		AuditOperazioneEntity o = this.factory.crea(this.request, this.response, handler("updateAdesione"),
				new IllegalStateException("boom"), raccolta());

		assertEquals(ESITO.KO, o.getEsito());
		assertEquals(500, o.getStatoHttp());
		assertEquals("IllegalStateException", o.getCodiceErrore());
	}

	@Test
	void erroreConParametriComeNellaRisposta() throws Exception {
		richiesta("PUT", "/api/v1/domini/dom-1", "/api/v1/domini/{id_dominio}", Map.of("id_dominio", "dom-1"));
		Map<String, String> params = Map.of("nomeSoggetto", "ENTE_B", "dominio", "Dominio", "numeroApi", "2");

		rispondi(advisor().handleBadRequest(new BadRequestException(ErrorCode.DOM_400_SOGGETTO_IN_USO, params)));
		AuditOperazioneEntity o = crea("updateAdesione");

		assertEquals(ESITO.KO, o.getEsito());
		assertEquals(400, o.getStatoHttp());
		assertEquals(ErrorCode.DOM_400_SOGGETTO_IN_USO.getCode(), o.getCodiceErrore());
		assertEquals(Map.of("errori", List.of(Map.of("params", params))), errore(o));
	}

	@Test
	void erroreDiValidazioneConCodiceECampi() throws Exception {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));
		BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Campo(), "body");
		binding.addError(new FieldError("body", "nomeCampo", null, false, new String[] {"NotNull"}, null, "obbligatorio"));
		MethodParameter parametro = new MethodParameter(Controller.class.getMethod("updateAdesione"), -1);

		rispondi(advisor().handleException(new MethodArgumentNotValidException(parametro, binding), new ServletWebRequest(this.request)));
		AuditOperazioneEntity o = crea("updateAdesione");

		// prima del registro dell'errore la colonna riportava MethodArgumentNotValidException
		assertEquals(ErrorCode.VAL_400_REQUIRED.getCode(), o.getCodiceErrore());
		assertEquals(Map.of("errori", List.of(Map.of(
				"params", Map.of("campo", "nome_campo"),
				"campi", List.of(Map.of("nome_campo", "nome_campo"))))), errore(o));
	}

	@Test
	void erroreInternoConIdentificativoDelLog() throws Exception {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));

		rispondi(advisor().handleGenericException(new IllegalStateException("boom"), new ServletWebRequest(this.request)));
		AuditOperazioneEntity o = crea("updateAdesione");

		assertEquals(500, o.getStatoHttp());
		assertEquals(ErrorCode.SYS_500.getCode(), o.getCodiceErrore());
		Map<String, Object> errore = errore(o);
		String idErrore = (String) errore.get("id_errore");
		assertNotNull(idErrore);
		assertEquals(List.of(Map.of("params", Map.of("idErrore", idErrore))), errore.get("errori"));
	}

	@Test
	void rispostaSenzaErroreNonRegistraErrore() {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));
		AuditOperazioneEntity o = crea("updateAdesione");
		assertNull(o.getCodiceErrore());
		assertNull(o.getDettaglio());
	}

	@Test
	void utenteAnonimoEUtenteNonRegistrato() {
		richiesta("POST", "/api/v1/adesioni", "/api/v1/adesioni", Map.of());
		AuditOperazioneEntity anonimo = crea("updateAdesione");
		assertNull(anonimo.getPrincipal());
		assertEquals(AuditOperazioneFactory.MODALITA_ANONIMO, anonimo.getModalitaAutenticazione());

		when(this.requestUtils.getPrincipal(false)).thenReturn(new InfoProfilo("nuovo.utente"));
		AuditOperazioneEntity nonRegistrato = crea("updateAdesione");
		assertEquals("nuovo.utente", nonRegistrato.getPrincipal());
		assertNull(nonRegistrato.getIdUtente());
		assertEquals("OIDC_JWT", nonRegistrato.getModalitaAutenticazione());
	}

	@Test
	void interceptorNonPropagaErroriDelRegistro() {
		richiesta("PUT", "/api/v1/adesioni/ade-1", "/api/v1/adesioni/{id_adesione}", Map.of("id_adesione", "ade-1"));
		AuditOperazioneFactory factoryGuasto = mock(AuditOperazioneFactory.class);
		when(factoryGuasto.crea(any(), any(), any(), any(), any())).thenThrow(new IllegalStateException("guasto"));
		AuditInterceptor interceptor = new AuditInterceptor();
		ReflectionTestUtils.setField(interceptor, "auditContesto", this.contesto);
		ReflectionTestUtils.setField(interceptor, "factory", factoryGuasto);
		ReflectionTestUtils.setField(interceptor, "abilitato", true);

		assertTrue(interceptor.preHandle(this.request, this.response, handler("updateAdesione")));
		assertDoesNotThrow(() -> interceptor.afterCompletion(this.request, this.response, handler("updateAdesione"), null));
	}

	@Test
	void contestoSenzaRichiestaNonFaNulla() {
		RequestContextHolder.resetRequestAttributes();
		assertDoesNotThrow(() -> {
			this.contesto.registraCambioStato("x", "a", "b");
			this.contesto.registraDettaglio("k", "v", 1);
			this.contesto.registraOperazionePdnd("collaudo", "getPurpose");
			this.contesto.richiediTracciamento();
			this.contesto.registraServizio(servizio(), () -> { throw new AssertionError(); });
		});
		assertTrue(this.contesto.getRaccolta().isEmpty());
	}

	private void richiesta(String metodo, String uri, String pattern, Map<String, String> variabili) {
		this.request = new MockHttpServletRequest(metodo, uri);
		if(uri.startsWith("/govcat-api")) {
			this.request.setContextPath("/govcat-api");
		}
		this.request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, pattern);
		this.request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, new HashMap<>(variabili));
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(this.request, this.response));
		this.contesto.inizia();
	}

	private ControllerAdvisor advisor() {
		ControllerAdvisor advisor = new ControllerAdvisor();
		ReflectionTestUtils.setField(advisor, "auditContesto", this.contesto);
		return advisor;
	}

	/** Stato HTTP della risposta prodotta dall'advisor, come lo imposterebbe il converter. */
	private void rispondi(ResponseEntity<Object> risposta) {
		this.response.setStatus(risposta.getStatusCode().value());
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> errore(AuditOperazioneEntity o) throws Exception {
		Map<String, Object> dettaglio = new ObjectMapper().readValue(o.getDettaglio(), Map.class);
		return (Map<String, Object>) dettaglio.get("errore");
	}

	private Raccolta raccolta() {
		return this.contesto.getRaccolta().orElseThrow();
	}

	private AuditOperazioneEntity crea(String operazione) {
		return this.factory.crea(this.request, this.response, handler(operazione), null, raccolta());
	}

	private static HandlerMethod handler(String operazione) {
		try {
			return new HandlerMethod(new Controller(), operazione);
		} catch(NoSuchMethodException e) {
			throw new IllegalArgumentException(e);
		}
	}

	private void utente(String principal, UtenteEntity.Ruolo ruolo, UtenteEntity.RuoloPdnd ruoloPdnd) {
		UtenteEntity u = new UtenteEntity();
		u.setIdUtente("id-" + principal);
		u.setPrincipal(principal);
		u.setRuolo(ruolo);
		u.setRuoloPdnd(ruoloPdnd);
		when(this.requestUtils.getPrincipal(false)).thenReturn(new InfoProfilo(principal, u, List.of()));
	}

	private static ApiEntity api() {
		ApiEntity api = new ApiEntity();
		api.setIdApi(ID_API);
		api.setNome("Anagrafe API");
		api.setVersione(2);
		api.getServizi().add(servizio());
		return api;
	}

	private static AdesioneEntity adesione(ServizioEntity servizio) {
		OrganizzazioneEntity org = new OrganizzazioneEntity();
		org.setIdOrganizzazione("org-aderente");
		SoggettoEntity soggetto = new SoggettoEntity();
		soggetto.setOrganizzazione(org);
		soggetto.setNome("Comune");
		AdesioneEntity adesione = new AdesioneEntity();
		adesione.setIdAdesione("ade-1");
		adesione.setServizio(servizio);
		adesione.setSoggetto(soggetto);
		return adesione;
	}

	private static ServizioEntity servizio() {
		OrganizzazioneEntity org = new OrganizzazioneEntity();
		org.setIdOrganizzazione("org-erogatrice");
		SoggettoEntity referente = new SoggettoEntity();
		referente.setOrganizzazione(org);
		DominioEntity dominio = new DominioEntity();
		dominio.setSoggettoReferente(referente);
		ServizioEntity s = new ServizioEntity();
		s.setId(1L);
		s.setIdServizio("srv-1");
		s.setNome("Anagrafe");
		s.setVersione("1");
		s.setDominio(dominio);
		return s;
	}
}
