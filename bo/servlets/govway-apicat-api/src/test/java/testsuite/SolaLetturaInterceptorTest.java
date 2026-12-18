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
package testsuite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.SolaLetturaInterceptor;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity.Ruolo;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.servlets.model.Configurazione;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;

/**
 * Modalita` sola lettura (Issue 477): con generale.sola_lettura=true le scritture sono rifiutate
 * con 403 AUT.403.SOLA.LETTURA per tutti tranne il gestore; restano disponibili le letture, comprese
 * quelle esposte in POST, e le operazioni personali (profilo, notifiche, registrazione, proprie
 * impostazioni).
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
public class SolaLetturaInterceptorTest {

	private static final String UTENTE_GESTORE = "gestore";
	private static final String UTENTE_ORGANIZZAZIONE = "cesare";

	@Mock
	private SecurityContext securityContext;

	@Mock
	private Authentication authentication;

	@Autowired
	private SolaLetturaInterceptor interceptor;

	@Autowired
	private Configurazione configurazione;

	@Autowired
	private UtenteService utenteService;

	@Autowired
	private WebApplicationContext webApplicationContext;

	@BeforeEach
	public void setUp() {
		MockitoAnnotations.openMocks(this);
		when(this.securityContext.getAuthentication()).thenReturn(this.authentication);
		SecurityContextHolder.setContext(this.securityContext);
		impostaUtente(UTENTE_ORGANIZZAZIONE);
	}

	@AfterEach
	public void tearDown() {
		this.configurazione.getGenerale().setSolaLettura(false);
		SecurityContextHolder.clearContext();
	}

	// ==================== flag disattivo ====================

	@Test
	public void testDefaultConfigurazioneDiTestNonInSolaLettura() {
		assertFalse(this.configurazione.getGenerale().isSolaLettura());
	}

	@Test
	public void testDefaultFalseSeChiaveAssente() throws Exception {
		ObjectMapper om = new ObjectMapper();
		om.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
		Configurazione letta = om.readValue("{\"generale\":{\"site\":\"https://esempio.it\"}}", Configurazione.class);
		assertFalse(letta.getGenerale().isSolaLettura());
	}

	@Test
	public void testFlagDisattivoScritturaConsentita() {
		assertTrue(consentita("POST", "/api/v1/servizi"));
		assertTrue(consentita("DELETE", "/api/v1/adesioni/123"));
	}

	// ==================== flag attivo: utente non gestore ====================

	@Test
	public void testSolaLetturaScrittureBloccate() {
		solaLettura();
		assertBloccata("POST", "/api/v1/servizi");
		assertBloccata("PUT", "/api/v1/servizi/123");
		assertBloccata("DELETE", "/api/v1/servizi/123");
		assertBloccata("PATCH", "/api/v1/servizi/123");
		assertBloccata("POST", "/api/v1/servizi/123/stato");
		assertBloccata("POST", "/api/v1/adesioni");
		assertBloccata("POST", "/api/v1/adesioni/123/stato");
		assertBloccata("PUT", "/api/v1/adesioni/123/collaudo/client/profilo");
		assertBloccata("POST", "/api/v1/adesioni/123/messaggi");
	}

	@Test
	public void testSolaLetturaOperazioniPersonaliConsentite() {
		solaLettura();
		assertTrue(consentita("PUT", "/api/v1/profilo"));
		assertTrue(consentita("PUT", "/api/v1/profilo/organizzazione"));
		assertTrue(consentita("DELETE", "/api/v1/profilo/organizzazione"));
		assertTrue(consentita("POST", "/api/v1/profilo/email/invia-codice"));
		assertTrue(consentita("POST", "/api/v1/profilo/email/verifica-codice"));
		assertTrue(consentita("PUT", "/api/v1/notifiche/123"));
		assertTrue(consentita("POST", "/api/v1/registrazione/completa"));
		assertTrue(consentita("DELETE", "/api/v1/registrazione/organizzazione"));
	}

	@Test
	public void testSolaLetturaOperazioniPersonaliNonAllargabili() {
		solaLettura();
		assertBloccata("DELETE", "/api/v1/profilo");
		assertBloccata("DELETE", "/api/v1/notifiche/123");
		assertBloccata("PUT", "/api/v1/notifiche/123/altro");
		assertBloccata("PUT", "/api/v1/registrazione/completa");
		assertBloccata("PUT", "/api/v1/utenti/" + idUtente(UTENTE_ORGANIZZAZIONE));
		assertBloccata("DELETE", "/api/v1/utenti/" + idUtente(UTENTE_ORGANIZZAZIONE) + "/settings");
	}

	@Test
	public void testSolaLetturaImpostazioniSoloProprie() {
		solaLettura();
		String proprio = idUtente(UTENTE_ORGANIZZAZIONE);
		assertTrue(consentita("PUT", "/api/v1/utenti/" + proprio + "/settings"));
		assertTrue(consentita("PUT", "/api/v1/utenti/" + proprio.toUpperCase() + "/settings/notifiche"));

		String altrui = idUtente(UTENTE_GESTORE);
		assertBloccata("PUT", "/api/v1/utenti/" + altrui + "/settings");
		assertBloccata("PUT", "/api/v1/utenti/" + altrui + "/settings/notifiche");
	}

	@Test
	public void testSolaLetturaImpostazioniUtenteNonRegistratoBloccate() {
		solaLettura();
		when(this.authentication.getPrincipal()).thenReturn(new InfoProfilo("nuovo.utente"));
		assertBloccata("PUT", "/api/v1/utenti/nuovo.utente/settings");
	}

	@Test
	public void testSolaLetturaScrittureVersoPdndBloccate() {
		solaLettura();
		assertBloccata("POST", "/pdnd/v1/collaudo/agreements/123/approve");
		assertBloccata("POST", "/pdnd/v1/produzione/purposes/123/suspend");
		assertBloccata("POST", "/pdnd/v1/collaudo/attributes");
		assertBloccata("DELETE", "/pdnd/v1/collaudo/organizations/origin/IPA/externalId/ente/attributes/codice");
	}

	@Test
	public void testSolaLetturaLettureConsentite() {
		solaLettura();
		assertTrue(consentita("GET", "/api/v1/servizi"));
		assertTrue(consentita("GET", "/api/v1/adesioni/123"));
		assertTrue(consentita("GET", "/api/v1/configurazione"));
		assertTrue(consentita("HEAD", "/api/v1/servizi"));
		assertTrue(consentita("OPTIONS", "/api/v1/servizi"));
		assertTrue(consentita("GET", "/monitor/v1/collaudo/erogazioni/ente/diagnostica/transazioni/123"));
	}

	@Test
	public void testSolaLetturaPostDiLetturaConsentite() {
		solaLettura();
		assertTrue(consentita("POST", "/api/v1/tools/lista-risorse-api"));
		assertTrue(consentita("POST", "/api/v1/tools/lista-operazioni-wsdl"));
		assertTrue(consentita("POST", "/monitor/v1/collaudo/erogazioni/ente/report/andamento-temporale"));
		assertTrue(consentita("POST", "/monitor/v1/produzione/fruizioni/ente/report/distribuzione-esiti"));
		assertTrue(consentita("POST", "/monitor/v1/collaudo/erogazioni/ente/diagnostica/lista-transazioni"));
		assertTrue(consentita("POST", "/monitor/v1/collaudo/fruizioni/ente/diagnostica/lista-transazioni"));
		assertTrue(consentita("POST", "/monitor/v1/collaudo/diagnostica/lista-transazioni-id"));
		assertTrue(consentita("POST", "/oidc/v1/token"));
		assertTrue(consentita("POST", "/oidc/v1/revoke"));
		assertTrue(consentita("POST", "/pdnd/v1/collaudo/organizations/origin/IPA/externalId/ente/eservices"));
	}

	@Test
	public void testSolaLetturaEccezioniNonAllargabili() {
		solaLettura();
		// stesse operazioni con un metodo diverso o un path piu` lungo restano bloccate
		assertBloccata("PUT", "/api/v1/tools/lista-risorse-api");
		assertBloccata("POST", "/api/v1/tools/lista-risorse-api/altro");
		assertBloccata("DELETE", "/monitor/v1/collaudo/erogazioni/ente/report/andamento-temporale");
		assertBloccata("POST", "/pdnd/v1/collaudo/organizations/origin/IPA/externalId/ente/attributes/codice");
	}

	@Test
	public void testSolaLetturaMockPdndConsentiti() {
		solaLettura();
		SecurityContextHolder.clearContext();
		assertTrue(consentita("POST", "/pdnd/mock/v3/collaudo/agreements/123/approve"));
		assertTrue(consentita("POST", "/pdnd/mock/produzione/purposes/123/suspend"));
	}

	@Test
	public void testSolaLetturaContextPathIgnorato() {
		solaLettura();
		assertTrue(consentita("POST", "/govcat-api", "/govcat-api/oidc/v1/token"));
		assertThrows(NotAuthorizedException.class, () -> preHandle("POST", "/govcat-api", "/govcat-api/api/v1/servizi"));
	}

	@Test
	public void testSolaLetturaCoordinatoreBloccato() {
		solaLettura();
		UtenteEntity coordinatore = this.utenteService.findByPrincipal(UTENTE_ORGANIZZAZIONE).get();
		coordinatore.setRuolo(Ruolo.COORDINATORE);
		try {
			when(this.authentication.getPrincipal()).thenReturn(new InfoProfilo(UTENTE_ORGANIZZAZIONE, coordinatore, List.of()));
			assertBloccata("POST", "/api/v1/servizi");
		} finally {
			coordinatore.setRuolo(Ruolo.RUOLO_ORGANIZZAZIONE);
		}
	}

	@Test
	public void testSolaLetturaAnonimoEUtenteNonRegistrato() {
		solaLettura();
		when(this.authentication.getPrincipal()).thenReturn(null);
		assertBloccata("POST", "/api/v1/adesioni");

		// l'utente JWT non ancora registrato puo` completare la registrazione, non scrivere altro
		when(this.authentication.getPrincipal()).thenReturn(new InfoProfilo("nuovo.utente"));
		assertTrue(consentita("POST", "/api/v1/registrazione/completa"));
		assertBloccata("POST", "/api/v1/adesioni");
	}

	// ==================== flag attivo: gestore ====================

	@Test
	public void testSolaLetturaGestoreConsentito() {
		solaLettura();
		impostaUtente(UTENTE_GESTORE);
		assertTrue(consentita("POST", "/api/v1/servizi"));
		assertTrue(consentita("PUT", "/api/v1/servizi/123"));
		assertTrue(consentita("DELETE", "/api/v1/adesioni/123"));
		assertTrue(consentita("POST", "/api/v1/adesioni/123/stato"));
		assertTrue(consentita("POST", "/pdnd/v1/collaudo/agreements/123/approve"));
	}

	// ==================== catena completa ====================

	@Test
	public void testSolaLetturaRispostaProblem403() throws Exception {
		solaLettura();
		MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
		String body = mockMvc.perform(post("/api/v1/servizi").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isForbidden())
				.andReturn().getResponse().getContentAsString();
		assertTrue(body.contains(ErrorCode.AUT_403_SOLA_LETTURA.getCode()), body);
	}

	// ==================== utilita` ====================

	private String idUtente(String principal) {
		return this.utenteService.findByPrincipal(principal).get().getIdUtente();
	}

	private void solaLettura() {
		this.configurazione.getGenerale().setSolaLettura(true);
	}

	private void impostaUtente(String principal) {
		InfoProfilo infoProfilo = new InfoProfilo(principal, this.utenteService.findByPrincipal(principal).get(), List.of());
		when(this.authentication.getPrincipal()).thenReturn(infoProfilo);
	}

	private boolean consentita(String method, String path) {
		return consentita(method, "", path);
	}

	private boolean consentita(String method, String contextPath, String uri) {
		return preHandle(method, contextPath, uri);
	}

	private boolean preHandle(String method, String contextPath, String uri) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
		request.setContextPath(contextPath);
		return this.interceptor.preHandle(request, new MockHttpServletResponse(), null);
	}

	private void assertBloccata(String method, String path) {
		NotAuthorizedException e = assertThrows(NotAuthorizedException.class, () -> preHandle(method, "", path),
				method + " " + path + " doveva essere bloccata");
		assertEquals(ErrorCode.AUT_403_SOLA_LETTURA, e.getErrorCode());
	}
}
