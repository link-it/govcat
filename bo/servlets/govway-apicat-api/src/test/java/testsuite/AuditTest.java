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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

import java.time.OffsetDateTime;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.services.AdesioneService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.servlets.model.Grant;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.OrganizationContext;
import org.govway.catalogo.controllers.AuditController;
import org.govway.catalogo.controllers.OrganizzazioniController;
import org.govway.catalogo.controllers.UtentiController;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.RuoloOrganizzazione;
import org.govway.catalogo.core.services.AuditService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.Audit;
import org.govway.catalogo.servlets.model.AzioneModificaAuditEnum;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ModificaAudit;
import org.govway.catalogo.servlets.model.AmbitoAuditEnum;
import org.govway.catalogo.servlets.model.EsitoAuditEnum;
import org.govway.catalogo.servlets.model.ItemAudit;
import org.govway.catalogo.servlets.model.Organizzazione;
import org.govway.catalogo.servlets.model.OrganizzazioneCreate;
import org.govway.catalogo.servlets.model.OrigineOperazioneEnum;
import org.govway.catalogo.servlets.model.PagedModelItemAudit;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.RuoloOrganizzazioneEnum;
import org.govway.catalogo.servlets.model.RuoloPdndEnum;
import org.govway.catalogo.servlets.model.RuoloUtenteEnum;
import org.govway.catalogo.servlets.model.UtenteCreate;
import org.govway.catalogo.servlets.model.UtenteOrganizzazioneCreate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ricerca nel registro di audit (Issue 411): filtri e visibilita` per ruolo.
 *
 * Le righe sono scritte con {@link AuditService#registra}, che usa una transazione propria e non
 * viene annullata a fine test: ogni test le distingue con un'operazione univoca.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
@Transactional
public class AuditTest {

	private static final String UTENTE_GESTORE = "gestore";
	private static final String UTENTE_ORGANIZZAZIONE = "cesare";

	@Mock
	private SecurityContext securityContext;

	@Mock
	private Authentication authentication;

	@Autowired
	private AuditController auditController;

	@Autowired
	private AuditService auditService;

	@Autowired
	private Configurazione configurazione;

	@Autowired
	private UtenteService utenteService;

	@Autowired
	private UtentiController utentiController;

	@Autowired
	private OrganizzazioniController organizzazioniController;

	@Autowired
	private OrganizzazioneService organizzazioneService;

	@Autowired
	private OrganizationContext organizationContext;

	private String operazione;

	/** Dipendenze del controller sostituite da mock nel test, da ripristinare. */
	private final Map<String, Object> originali = new HashMap<>();

	@BeforeEach
	public void setUp() {
		MockitoAnnotations.initMocks(this);
		SecurityContextHolder.setContext(this.securityContext);
		autentica(UTENTE_GESTORE);
		this.operazione = "test-" + UUID.randomUUID();
		this.organizationContext.setIdOrganizzazione(null);
		this.organizationContext.setRuoloOrganizzazione(null);
		this.organizationContext.setInitialized(false);
	}

	@AfterEach
	public void tearDown() {
		Object controller = AopTestUtils.getTargetObject(this.auditController);
		this.originali.forEach((campo, valore) -> ReflectionTestUtils.setField(controller, campo, valore));
		this.originali.clear();
		SecurityContextHolder.clearContext();
	}

	@Test
	public void gestoreVedeTuttoIlRegistro() {
		registra(idUtente(UTENTE_ORGANIZZAZIONE), null, ESITO.OK);
		registra(idUtente(UTENTE_GESTORE), null, ESITO.KO);
		registra(null, null, ESITO.OK);

		assertEquals(3, cerca().size());
	}

	@Test
	public void utenteVedeSoloLeProprieOperazioni() {
		AuditOperazioneEntity propria = registra(idUtente(UTENTE_ORGANIZZAZIONE), null, ESITO.OK);
		registra(idUtente(UTENTE_GESTORE), null, ESITO.OK);

		autentica(UTENTE_ORGANIZZAZIONE);

		List<ItemAudit> righe = cerca();
		assertEquals(1, righe.size());
		assertEquals(propria.getIdOperazione(), righe.get(0).getIdOperazione().toString());
	}

	@Test
	public void amministratoreOrganizzazioneVedeLeOperazioniDellaSuaOrganizzazione() {
		Organizzazione org = creaOrganizzazione("org-audit-" + UUID.randomUUID());
		String idOrg = org.getIdOrganizzazione().toString();
		creaUtente("amm.org.audit." + UUID.randomUUID(), org, RuoloOrganizzazioneEnum.AMMINISTRATORE_ORGANIZZAZIONE);

		AuditOperazioneEntity contesto = registra(idUtente(UTENTE_GESTORE), idOrg, ESITO.OK);
		AuditOperazioneEntity erogatrice = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		erogatrice.setIdOrganizzazioneErogatrice(idOrg);
		this.auditService.registra(erogatrice);
		AuditOperazioneEntity aderente = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		aderente.setIdOrganizzazioneAderente(idOrg);
		this.auditService.registra(aderente);
		AuditOperazioneEntity altra = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		altra.setIdOrganizzazioneErogatrice(UUID.randomUUID().toString());
		this.auditService.registra(altra);

		// senza contesto di sessione l'amministratore vede solo le proprie operazioni (nessuna)
		assertEquals(0, cerca().size());

		simulaContestoSessione(org, RuoloOrganizzazione.AMMINISTRATORE_ORGANIZZAZIONE);
		Set<String> visibili = cerca().stream().map(i -> i.getIdOperazione().toString()).collect(Collectors.toSet());
		assertEquals(Set.of(contesto.getIdOperazione(), erogatrice.getIdOperazione(), aderente.getIdOperazione()), visibili);

		// con un ruolo diverso da amministratore nella stessa organizzazione la visibilita` non si allarga
		simulaContestoSessione(org, RuoloOrganizzazione.OPERATORE_API);
		assertEquals(0, cerca().size());
	}

	@Test
	public void filtriDiRicerca() {
		AuditOperazioneEntity ko = registra(idUtente(UTENTE_ORGANIZZAZIONE), null, ESITO.KO);
		registra(idUtente(UTENTE_ORGANIZZAZIONE), null, ESITO.OK);
		AuditOperazioneEntity batch = nuova(idUtente(UTENTE_ORGANIZZAZIONE), ESITO.OK);
		batch.setOrigine(OrigineOperazione.BATCH);
		batch.setAmbito(AMBITO.CONFIGURAZIONE_GOVWAY);
		batch.setRuoliRisorsa("gestore,referente");
		batch.setDettaglio("{\"stato\":\"collaudo_configurato\"}");
		this.auditService.registra(batch);

		List<ItemAudit> soloKo = this.auditController.listAudit(null, null, null, null, null, null, null, this.operazione, null,
				null, null, null, null, null, EsitoAuditEnum.KO, null, 0, 20, null).getBody().getContent();
		assertEquals(1, soloKo.size());
		assertEquals(ko.getIdOperazione(), soloKo.get(0).getIdOperazione().toString());

		List<ItemAudit> soloBatch = this.auditController.listAudit(null, null, null, null, OrigineOperazioneEnum.BATCH,
				AmbitoAuditEnum.CONFIGURAZIONE_GOVWAY, null, this.operazione, null, null, null, null, null, null, null, null, 0, 20, null)
				.getBody().getContent();
		assertEquals(1, soloBatch.size());
		assertEquals(List.of(Ruolo.GESTORE, Ruolo.REFERENTE), soloBatch.get(0).getRuoliRisorsa());
		assertEquals("collaudo_configurato", soloBatch.get(0).getDettaglio().get("stato"));

		List<ItemAudit> futuro = this.auditController.listAudit(OffsetDateTime.now().plusDays(1), null, null, null, null, null,
				null, this.operazione, null, null, null, null, null, null, null, null, 0, 20, null).getBody().getContent();
		assertTrue(futuro.isEmpty());

		List<ItemAudit> perUtente = this.auditController.listAudit(null, null, UUID.fromString(idUtente(UTENTE_ORGANIZZAZIONE)),
				"CESARE", null, null, null, this.operazione, null, null, null, null, null, null, null, null, 0, 20, null)
				.getBody().getContent();
		assertEquals(3, perUtente.size());
	}

	@Test
	public void ruoliConIValoriDellApiEFiltroPerApi() {
		String idApi = UUID.randomUUID().toString();
		AuditOperazioneEntity conRuoli = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		conRuoli.setIdApi(idApi);
		conRuoli.setRuolo("AMMINISTRATORE");
		conRuoli.setRuoloPdnd("ADMIN");
		conRuoli.setRuoloOrganizzazione("OPERATORE_API");
		this.auditService.registra(conRuoli);
		AuditOperazioneEntity nonPrevisto = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		nonPrevisto.setRuolo("RUOLO_NON_PIU_PREVISTO");
		this.auditService.registra(nonPrevisto);

		List<ItemAudit> perApi = this.auditController.listAudit(null, null, null, null, null, null, null, this.operazione,
				null, null, null, null, UUID.fromString(idApi), null, null, null, 0, 20, null).getBody().getContent();
		assertEquals(1, perApi.size());
		ItemAudit item = perApi.get(0);
		assertEquals(UUID.fromString(idApi), item.getIdApi());
		assertEquals(RuoloUtenteEnum.GESTORE, item.getRuolo());
		assertEquals(RuoloPdndEnum.ADMIN, item.getRuoloPdnd());
		assertEquals(RuoloOrganizzazioneEnum.OPERATORE_API, item.getRuoloOrganizzazione());

		// un valore non piu` previsto non impedisce la lettura del registro
		ItemAudit senzaRuolo = cerca().stream()
				.filter(i -> i.getIdOperazione().toString().equals(nonPrevisto.getIdOperazione())).findFirst().orElseThrow();
		assertNull(senzaRuolo.getRuolo());
	}

	@Test
	public void ordinamentoPredefinitoDallaPiuRecente() {
		AuditOperazioneEntity vecchia = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		vecchia.setData(new Date(System.currentTimeMillis() - 60_000));
		this.auditService.registra(vecchia);
		AuditOperazioneEntity recente = registra(idUtente(UTENTE_GESTORE), null, ESITO.OK);

		PagedModelItemAudit pagina = this.auditController.listAudit(null, null, null, null, null, null, null, this.operazione, null,
				null, null, null, null, null, null, null, 0, 1, null).getBody();
		assertEquals(1, pagina.getContent().size());
		assertEquals(recente.getIdOperazione(), pagina.getContent().get(0).getIdOperazione().toString());
		assertEquals(2L, pagina.getPage().getTotalElements());
	}

	/**
	 * GET /audit/{id_operazione}: dettaglio con i contenuti salvati, mostrati solo se l'analisi dei
	 * contenuti non e` disabilitata ora.
	 */
	@Test
	public void dettaglioConIContenutiSeLAnalisiEAbilitata() {
		AuditOperazioneEntity o = nuova(idUtente(UTENTE_GESTORE), ESITO.OK);
		o.setDescrizioneRisorsa("Anagrafe v1");
		o.setQuery("ambiente=collaudo&secret=******");
		o.setContenuti("{\"modalita\":\"diff\",\"modifiche\":[{\"entita\":\"servizio\",\"id\":\"srv-1\",\"azione\":\"modifica\","
				+ "\"campi\":[{\"campo\":\"stato\",\"prima\":\"bozza\",\"dopo\":\"pubblicato\"}]}]}");
		assertTrue(this.auditService.registra(o));
		UUID id = UUID.fromString(o.getIdOperazione());

		AnalisiContenutiAuditEnum configurata = this.configurazione.getAudit().getAnalisiContenuti();
		try {
			this.configurazione.getAudit().setAnalisiContenuti(AnalisiContenutiAuditEnum.DIFF);
			Audit audit = this.auditController.getAudit(id).getBody();
			assertEquals(id, audit.getIdOperazione());
			assertEquals("Anagrafe v1", audit.getDescrizioneRisorsa());
			assertEquals("ambiente=collaudo&secret=******", audit.getQuery());
			assertEquals(AnalisiContenutiAuditEnum.DIFF, audit.getContenuti().getModalita());
			ModificaAudit modifica = audit.getContenuti().getModifiche().get(0);
			assertEquals("servizio", modifica.getEntita());
			assertEquals(AzioneModificaAuditEnum.MODIFICA, modifica.getAzione());
			assertEquals("stato", modifica.getCampi().get(0).getCampo());
			assertEquals("bozza", modifica.getCampi().get(0).getPrima());
			assertEquals("pubblicato", modifica.getCampi().get(0).getDopo());

			this.configurazione.getAudit().setAnalisiContenuti(AnalisiContenutiAuditEnum.DISABLED);
			assertNull(this.auditController.getAudit(id).getBody().getContenuti());
		} finally {
			this.configurazione.getAudit().setAnalisiContenuti(configurata);
		}
	}

	/** Un'operazione che l'utente non vede nella lista risponde 404 come una inesistente. */
	@Test
	public void dettaglioNonVisibileNonTrovato() {
		AuditOperazioneEntity altrui = registra(idUtente(UTENTE_GESTORE), null, ESITO.OK);
		AuditOperazioneEntity propria = registra(idUtente(UTENTE_ORGANIZZAZIONE), null, ESITO.OK);

		autentica(UTENTE_ORGANIZZAZIONE);

		assertEquals(propria.getIdOperazione(), this.auditController.getAudit(UUID.fromString(propria.getIdOperazione()))
				.getBody().getIdOperazione().toString());
		NotFoundException e = assertThrows(NotFoundException.class,
				() -> this.auditController.getAudit(UUID.fromString(altrui.getIdOperazione())));
		assertEquals(ErrorCode.AUD_404, e.getErrorCode());
		assertThrows(NotFoundException.class, () -> this.auditController.getAudit(UUID.randomUUID()));
	}

	/**
	 * Audit di un servizio: chi vi ha un ruolo da referente vede le operazioni di tutti sul servizio e
	 * sulle sue adesioni; il registro senza filtro resta limitato alle proprie operazioni.
	 */
	@Test
	public void referenteServizioVedeTutteLeOperazioniDelServizio() {
		Scenario sc = new Scenario();
		conRuoli(sc, List.of(Ruolo.REFERENTE), false, List.of());
		autentica(UTENTE_ORGANIZZAZIONE);

		assertEquals(Set.of(sc.servizio.getIdOperazione(), sc.adesione.getIdOperazione(), sc.propria.getIdOperazione()),
				ids(cerca(sc.idServizio, null)));
		assertEquals(Set.of(sc.propria.getIdOperazione()), ids(cerca()));
		assertEquals(sc.adesione.getIdOperazione(), dettaglio(sc.adesione));
	}

	/** Il solo richiedente del servizio vede le operazioni sul servizio, non quelle sulle adesioni. */
	@Test
	public void richiedenteServizioNonVedeLeAdesioni() {
		Scenario sc = new Scenario();
		conRuoli(sc, List.of(Ruolo.RICHIEDENTE), false, List.of());
		autentica(UTENTE_ORGANIZZAZIONE);

		assertEquals(Set.of(sc.servizio.getIdOperazione(), sc.propria.getIdOperazione()), ids(cerca(sc.idServizio, null)));
		assertEquals(sc.servizio.getIdOperazione(), dettaglio(sc.servizio));
		assertThrows(NotFoundException.class, () -> dettaglio(sc.adesione));
	}

	/** Senza ruolo sul servizio, o per un package, si vedono solo le proprie operazioni. */
	@Test
	public void senzaRuoloOPackageSoloLeProprieOperazioni() {
		Scenario sc = new Scenario();
		conRuoli(sc, List.of(), false, List.of());
		autentica(UTENTE_ORGANIZZAZIONE);
		assertEquals(Set.of(sc.propria.getIdOperazione()), ids(cerca(sc.idServizio, null)));
		assertThrows(NotFoundException.class, () -> dettaglio(sc.servizio));

		conRuoli(sc, List.of(Ruolo.REFERENTE), true, List.of());
		assertEquals(Set.of(sc.propria.getIdOperazione()), ids(cerca(sc.idServizio, null)));
		assertThrows(NotFoundException.class, () -> dettaglio(sc.servizio));
	}

	/** Chi ha un ruolo sull'adesione ne vede tutte le operazioni, non quelle del solo servizio. */
	@Test
	public void ruoloSullAdesioneVedeTutteLeSueOperazioni() {
		Scenario sc = new Scenario();
		conRuoli(sc, List.of(), false, List.of(Ruolo.RICHIEDENTE));
		autentica(UTENTE_ORGANIZZAZIONE);

		assertEquals(Set.of(sc.adesione.getIdOperazione()), ids(cerca(null, sc.idAdesione)));
		assertEquals(sc.adesione.getIdOperazione(), dettaglio(sc.adesione));
		assertThrows(NotFoundException.class, () -> dettaglio(sc.servizio));

		conRuoli(sc, List.of(), false, List.of());
		assertTrue(cerca(null, sc.idAdesione).isEmpty());
		assertThrows(NotFoundException.class, () -> dettaglio(sc.adesione));
	}

	/** Senza audit.analisi_contenuti nel file la configurazione esposta riporta il default effettivo. */
	@Test
	public void analisiContenutiDisabilitataPerDefault() {
		assertEquals(AnalisiContenutiAuditEnum.DISABLED, this.configurazione.getAudit().getAnalisiContenuti());
	}

	@Test
	public void utenteAnonimoNonAutorizzato() {
		when(this.authentication.getPrincipal()).thenReturn(null);
		assertThrows(NotAuthorizedException.class, this::cerca);
	}

	/** Operazioni di altri utenti su un servizio, su una sua adesione e su un altro servizio, piu` una propria. */
	private final class Scenario {
		final UUID idServizio = UUID.randomUUID();
		final UUID idAdesione = UUID.randomUUID();
		final AuditOperazioneEntity servizio = suServizio(this.idServizio, null, idUtente(UTENTE_GESTORE));
		final AuditOperazioneEntity adesione = suServizio(this.idServizio, this.idAdesione, idUtente(UTENTE_GESTORE));
		final AuditOperazioneEntity altroServizio = suServizio(UUID.randomUUID(), null, idUtente(UTENTE_GESTORE));
		final AuditOperazioneEntity propria = suServizio(this.idServizio, null, idUtente(UTENTE_ORGANIZZAZIONE));
	}

	private AuditOperazioneEntity suServizio(UUID idServizio, UUID idAdesione, String idUtente) {
		AuditOperazioneEntity o = nuova(idUtente, ESITO.OK);
		o.setIdServizio(idServizio.toString());
		o.setIdAdesione(idAdesione != null ? idAdesione.toString() : null);
		assertTrue(this.auditService.registra(o));
		return o;
	}

	/**
	 * Ruoli dell'utente sul servizio e sull'adesione dello scenario: servizi, adesioni e autorizzazioni
	 * del controller sostituiti da mock fino alla fine del test.
	 */
	private void conRuoli(Scenario sc, List<Ruolo> ruoliServizio, boolean isPackage, List<Ruolo> ruoliAdesione) {
		ServizioEntity servizio = new ServizioEntity();
		servizio.setIdServizio(sc.idServizio.toString());
		servizio.set_package(isPackage);
		AdesioneEntity adesione = new AdesioneEntity();
		adesione.setIdAdesione(sc.idAdesione.toString());

		ServizioService servizi = mock(ServizioService.class);
		when(servizi.find(sc.idServizio)).thenReturn(Optional.of(servizio));
		AdesioneService adesioni = mock(AdesioneService.class);
		when(adesioni.findByIdAdesione(sc.idAdesione.toString())).thenReturn(Optional.of(adesione));
		ServizioAuthorization autServizio = mock(ServizioAuthorization.class);
		when(autServizio.getGrant(servizio)).thenReturn(new Grant().ruoli(ruoliServizio));
		AdesioneAuthorization autAdesione = mock(AdesioneAuthorization.class);
		when(autAdesione.getGrant(adesione)).thenReturn(new Grant().ruoli(ruoliAdesione));

		sostituisci("servizioService", servizi);
		sostituisci("adesioneService", adesioni);
		sostituisci("servizioAuthorization", autServizio);
		sostituisci("adesioneAuthorization", autAdesione);
	}

	private void sostituisci(String campo, Object mock) {
		Object controller = AopTestUtils.getTargetObject(this.auditController);
		this.originali.putIfAbsent(campo, ReflectionTestUtils.getField(controller, campo));
		ReflectionTestUtils.setField(controller, campo, mock);
	}

	private List<ItemAudit> cerca(UUID idServizio, UUID idAdesione) {
		return this.auditController.listAudit(null, null, null, null, null, null, null, this.operazione, null, null, idServizio,
				idAdesione, null, null, null, null, 0, 50, null).getBody().getContent();
	}

	private static Set<String> ids(List<ItemAudit> righe) {
		return righe.stream().map(i -> i.getIdOperazione().toString()).collect(Collectors.toSet());
	}

	private String dettaglio(AuditOperazioneEntity o) {
		return this.auditController.getAudit(UUID.fromString(o.getIdOperazione())).getBody().getIdOperazione().toString();
	}

	private List<ItemAudit> cerca() {
		return this.auditController.listAudit(null, null, null, null, null, null, null, this.operazione, null, null, null, null,
				null, null, null, null, 0, 50, null).getBody().getContent();
	}

	private AuditOperazioneEntity nuova(String idUtente, ESITO esito) {
		AuditOperazioneEntity o = new AuditOperazioneEntity();
		o.setIdOperazione(UUID.randomUUID().toString());
		o.setData(new Date());
		o.setOrigine(OrigineOperazione.UTENTE);
		o.setAmbito(AMBITO.CATALOGO);
		o.setTipoOperazione(TIPO_OPERAZIONE.SCRITTURA);
		o.setOperazione(this.operazione);
		o.setIdUtente(idUtente);
		o.setPrincipal(idUtente != null ? principal(idUtente) : null);
		o.setEsito(esito);
		return o;
	}

	private AuditOperazioneEntity registra(String idUtente, String idOrganizzazione, ESITO esito) {
		AuditOperazioneEntity o = nuova(idUtente, esito);
		o.setIdOrganizzazione(idOrganizzazione);
		assertTrue(this.auditService.registra(o));
		return o;
	}

	private String principal(String idUtente) {
		return this.utenteService.find(UUID.fromString(idUtente)).map(u -> u.getPrincipal()).orElse(null);
	}

	private String idUtente(String principal) {
		return this.utenteService.findByPrincipal(principal).get().getIdUtente();
	}

	private void autentica(String principal) {
		InfoProfilo info = CommonUtils.getInfoProfilo(principal, this.utenteService);
		when(this.authentication.getPrincipal()).thenReturn(info);
		when(this.securityContext.getAuthentication()).thenReturn(this.authentication);
	}

	private Organizzazione creaOrganizzazione(String nome) {
		OrganizzazioneCreate oc = CommonUtils.getOrganizzazioneCreate();
		oc.setNome(nome);
		return this.organizzazioniController.createOrganizzazione(oc).getBody();
	}

	private void creaUtente(String principal, Organizzazione org, RuoloOrganizzazioneEnum ruolo) {
		UtenteCreate uc = CommonUtils.getUtenteCreate();
		uc.setPrincipal(principal);
		uc.setEmailAziendale(principal + "@test.it");
		uc.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
		UtenteOrganizzazioneCreate assoc = new UtenteOrganizzazioneCreate();
		assoc.setIdOrganizzazione(org.getIdOrganizzazione());
		assoc.setRuoloOrganizzazione(ruolo);
		uc.setOrganizzazioni(List.of(assoc));
		this.utentiController.createUtente(uc);
		autentica(principal);
	}

	private void simulaContestoSessione(Organizzazione organizzazione, RuoloOrganizzazione ruolo) {
		OrganizzazioneEntity orgEntity = this.organizzazioneService.find(organizzazione.getIdOrganizzazione()).get();
		this.organizationContext.setIdOrganizzazione(orgEntity.getId());
		this.organizationContext.setRuoloOrganizzazione(ruolo);
		this.organizationContext.setInitialized(true);
	}
}
