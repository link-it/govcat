package testsuite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.commons.codec.binary.Base64;
import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.authorization.DominioAuthorization;
import org.govway.catalogo.controllers.APIController;
import org.govway.catalogo.controllers.AdesioniController;
import org.govway.catalogo.controllers.DominiController;
import org.govway.catalogo.controllers.GruppiController;
import org.govway.catalogo.controllers.OrganizzazioniController;
import org.govway.catalogo.controllers.ServiziController;
import org.govway.catalogo.controllers.SoggettiController;
import org.govway.catalogo.controllers.TassonomieController;
import org.govway.catalogo.controllers.UtentiController;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.services.ClasseUtenteService;
import org.govway.catalogo.core.services.DominioService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.services.DisclaimerService;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.RichiestaNonValidaSemanticamenteException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.servlets.model.AmbienteEnum;
import org.govway.catalogo.servlets.model.API;
import org.govway.catalogo.servlets.model.APICreate;
import org.govway.catalogo.servlets.model.ApiUpdate;
import org.govway.catalogo.servlets.model.APIDatiAmbienteUpdate;
import org.govway.catalogo.servlets.model.ConfigurazioneRateLimitingQuota;
import org.govway.catalogo.servlets.model.ConfigurazioneRateLimitingStatiAutorizzati;
import org.govway.catalogo.servlets.model.ConfigurazioneAdesione;
import org.govway.catalogo.servlets.model.ConfigurazioneAdesioneRateLimiting;
import org.govway.catalogo.servlets.model.ConfigurazioneApi;
import org.govway.catalogo.servlets.model.ConfigurazioneServizio;
import org.govway.catalogo.servlets.model.ConfigurazioneWorkflow;
import org.govway.catalogo.services.RateLimitingRegole;
import org.govway.catalogo.servlets.model.ConfigurazioneProfiloRateLimiting;
import org.govway.catalogo.servlets.model.ConfigurazioneProfilo;
import org.govway.catalogo.servlets.model.APIDatiAmbienteCreate;
import org.govway.catalogo.servlets.model.APIDatiErogazione;
import org.govway.catalogo.servlets.model.Adesione;
import org.govway.catalogo.servlets.model.AdesioneCreate;
import org.govway.catalogo.servlets.model.Allegato;
import org.govway.catalogo.servlets.model.AllegatoItemCreate;
import org.govway.catalogo.servlets.model.AllegatoMessaggio;
import org.govway.catalogo.servlets.model.AllegatoMessaggioCreate;
import org.govway.catalogo.servlets.model.AllegatoUpdate;
import org.govway.catalogo.servlets.model.AuthTypeApiResource;
import org.govway.catalogo.servlets.model.AuthTypeApiResourceProprietaCustom;
import org.govway.catalogo.servlets.model.Categoria;
import org.govway.catalogo.servlets.model.CategoriaCreate;
import org.govway.catalogo.servlets.model.CategoriaFiglioCreate;
import org.govway.catalogo.servlets.model.CategorieCreate;
import org.govway.catalogo.servlets.model.DatiGenericiServizioUpdate;
import org.govway.catalogo.servlets.model.DocumentoCreate;
import org.govway.catalogo.servlets.model.DocumentoUpdate.TipoDocumentoEnum;
import org.govway.catalogo.servlets.model.DocumentoUpdateId;
import org.govway.catalogo.servlets.model.DocumentoUpdateNew;
import org.govway.catalogo.servlets.model.Dominio;
import org.govway.catalogo.servlets.model.FiltroArchiviatiEnum;
import org.govway.catalogo.servlets.model.DominioCreate;
import org.govway.catalogo.servlets.model.ItemRateLimitingFruitore;
import org.govway.catalogo.servlets.model.PagedModelItemRateLimitingFruitore;
import org.govway.catalogo.servlets.model.RateLimitingAdesione;
import org.govway.catalogo.servlets.model.RateLimitingAdesioneApi;
import org.govway.catalogo.servlets.model.RateLimitingApi;
import org.govway.catalogo.servlets.model.RateLimitingPeriodoEnum;
import org.govway.catalogo.servlets.model.RateLimitingRiepilogo;
import org.govway.catalogo.servlets.model.RateLimitingServizio;
import org.govway.catalogo.servlets.model.RateLimitingServizioApi;
import org.govway.catalogo.servlets.model.TargetComunicazioneServizioEnum;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.GrantType;
import org.govway.catalogo.servlets.model.Gruppo;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomAdesioneProprietaList;
import org.govway.catalogo.servlets.model.ConfigurazioneRateLimitingFinalita;
import org.govway.catalogo.servlets.model.ConfigurazioneRiferimentoProprietaCustom;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomProprieta;
import org.govway.catalogo.servlets.model.RateLimitingAdesioneFinalita;
import org.govway.catalogo.servlets.model.RateLimitingFinalita;
import org.govway.catalogo.servlets.model.RateLimitingFinalitaErroreEnum;
import org.govway.catalogo.servlets.model.RateLimitingFinalitaEsitoEnum;
import org.govway.catalogo.pdnd.controllers.IPDNDClient;
import org.govway.catalogo.services.RateLimitingFinalitaService;
import org.govway.catalogo.exception.UpdateEntitaComplessaNonValidaSemanticamenteException;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.CheckDati;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomProprietaList;
import org.govway.catalogo.servlets.model.ConfigurazioneProfiloCustomProprietaText;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.TipoConfigurazioneCustomProprieta;
import org.govway.catalogo.servlets.model.GruppoCreate;
import org.govway.catalogo.servlets.model.IdentificativoServizioUpdate;
import org.govway.catalogo.servlets.model.ItemGruppo;
import org.govway.catalogo.servlets.model.ItemMessaggio;
import org.govway.catalogo.servlets.model.ItemServizio;
import org.govway.catalogo.servlets.model.ItemServizioGruppo;
import org.govway.catalogo.servlets.model.ListItemCategoria;
import org.govway.catalogo.servlets.model.ListItemGruppo;
import org.govway.catalogo.servlets.model.MessaggioCreate;
import org.govway.catalogo.servlets.model.MessaggioUpdate;
import org.govway.catalogo.servlets.model.OkKoEnum;
import org.govway.catalogo.servlets.model.Organizzazione;
import org.govway.catalogo.servlets.model.OrganizzazioneCreate;
import org.govway.catalogo.servlets.model.PagedModelAllegato;
import org.govway.catalogo.servlets.model.PagedModelComponente;
import org.govway.catalogo.servlets.model.PagedModelItemComunicazione;
import org.govway.catalogo.servlets.model.ItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemMessaggio;
import org.govway.catalogo.servlets.model.PagedModelItemOrganizzazione;
import org.govway.catalogo.servlets.model.PagedModelItemServizio;
import org.govway.catalogo.servlets.model.PagedModelItemServizioGruppo;
import org.govway.catalogo.servlets.model.PagedModelReferente;
import org.govway.catalogo.servlets.model.ProtocolloEnum;
import org.govway.catalogo.servlets.model.Referente;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.RuoloOrganizzazioneEnum;
import org.govway.catalogo.servlets.model.RuoloAPIEnum;
import org.govway.catalogo.servlets.model.RuoloUtenteEnum;
import org.govway.catalogo.servlets.model.Servizio;
import org.govway.catalogo.servlets.model.ServizioCreate;
import org.govway.catalogo.servlets.model.ServizioDisclaimer;
import org.govway.catalogo.servlets.model.ServizioUpdate;
import org.govway.catalogo.servlets.model.Soggetto;
import org.govway.catalogo.servlets.model.SoggettoCreate;
import org.govway.catalogo.servlets.model.StatoMessaggioServizioUpdate;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.StatoUtenteEnum;
import org.govway.catalogo.servlets.model.Tassonomia;
import org.govway.catalogo.servlets.model.TassonomiaCreate;
import org.govway.catalogo.servlets.model.TipoReferenteEnum;
import org.govway.catalogo.servlets.model.TipoServizio;
import org.govway.catalogo.servlets.model.TipoServizioGruppo;
import org.govway.catalogo.servlets.model.TipologiaAllegatoEnum;
import org.govway.catalogo.servlets.model.Utente;
import org.govway.catalogo.servlets.model.UtenteCreate;
import org.govway.catalogo.servlets.model.UtenteOrganizzazioneUpdate;
import org.govway.catalogo.servlets.model.UtenteOrganizzazioneCreate;
import org.govway.catalogo.servlets.model.UtenteUpdate;
import org.govway.catalogo.servlets.model.VisibilitaAllegatoEnum;
import org.govway.catalogo.servlets.model.VisibilitaDominioEnum;
import org.govway.catalogo.servlets.model.VisibilitaServizioEnum;
import org.junit.jupiter.api.TestInstance;
import org.springframework.data.domain.Pageable;

import org.hibernate.Hibernate;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@ExtendWith(SpringExtension.class)  // JUnit 5 extension
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
@Transactional
public class ServiziTest {

	@Mock
	private SecurityContext securityContext;

	@Mock
	private Authentication authentication;
	
	@Mock
	private DominioAuthorization authorization;
	
	@Mock
    private CoreAuthorization coreAuthorization;

	@Autowired
	UtenteService utenteService;
	
	@Autowired
	UtentiController controllerUtenti;
		
	@Autowired
	ClasseUtenteService classeUtenteService;
		
	@Autowired
	private OrganizzazioniController organizzazioniController;
	
	@Autowired
	private ServiziController serviziController;
	
	@Autowired
	private ServizioService servizioService;
	
	@Autowired
	private DominiController controller;
	
	@Autowired
	private DominioService service;
	
	@Autowired
    private SoggettiController soggettiController;
	
	@Autowired
	private UtentiController utentiController;
	
	@Autowired
	private APIController apiController;
	
	@Autowired
	private GruppiController gruppiController;
	
	@Autowired
	private TassonomieController tassonomieController;
	
	@Autowired
	private DominiController dominiController;

	@Autowired
	private DisclaimerService disclaimerService;

	@Autowired
	private AdesioniController adesioniController;

    @PersistenceContext
    private EntityManager entityManager;
	
	private static final String UTENTE_GESTORE = "gestore";
	
	private static UUID ID_UTENTE_GESTORE;
	
	private static final String UTENTE_NON_GESTORE = "utente_non_gestore";

	private static final String STATO_ARCHIVIATO = "archiviato";
	private static final String STATO_INIZIALE = "bozza";
	private static final String NOME_DOMINIO_SECONDARIO = "dominio_secondario";

	private static final String NOME_SERVIZIO_1 = "primo servizio - versione 3";
	private static final String NOME_SERVIZIO_2 = "secondo servizio - versione 11";
	private static final String NOME_SERVIZIO_3 = "terzo servizio - versione 2";
	
    @BeforeEach
    private void setUp() {
        MockitoAnnotations.initMocks(this);
        // Set up the mock security context and authentication
        when(this.securityContext.getAuthentication()).thenReturn(this.authentication);

        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);

        // Configura `coreAuthorization` per essere utilizzato nei test
        when(coreAuthorization.isAnounymous()).thenReturn(true);

        // Set the security context in the SecurityContextHolder
        SecurityContextHolder.setContext(this.securityContext);
        
        InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_GESTORE, utenteService);
        ID_UTENTE_GESTORE = UUID.fromString(info.utente.getIdUtente());
    }

    @AfterEach
    private void tearDown() {
        SecurityContextHolder.clearContext();
    }

    ResponseEntity<Organizzazione> response;
    ResponseEntity<Utente> responseUtente;
    ResponseEntity<Dominio> createdDominio;
    ResponseEntity<Soggetto> createdSoggetto;
    DocumentoCreate immagine = new DocumentoCreate();
    SoggettoCreate soggettoCreate = new SoggettoCreate();
    ServizioCreate servizioCreate = CommonUtils.getServizioCreate();

    UUID idOrganizzazione;
    private void setIdOrganizzazione(UUID id) {
    	this.idOrganizzazione= id;
    }
    
    ResponseEntity<Gruppo> responseGruppo;
    UUID idSoggetto;
    UUID idDominio;
    private void setIdDominio(UUID id) {
    	this.idDominio = id;
    }
    
    private Dominio getDominio() {
    	return this.getDominio(null, null);
    }

    private Dominio getDominio(Boolean multiAdesione, Boolean adesioneDisabilitata) {

    	OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
    	organizzazione.setIntermediata(false);

    	response = organizzazioniController.createOrganizzazione(organizzazione);
    	this.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
    	assertNotNull(response.getBody().getIdOrganizzazione());

    	SoggettoCreate soggettoCreate = new SoggettoCreate();
    	soggettoCreate.setSkipCollaudo(true);
    	soggettoCreate.setNome("nome_soggetto");
    	soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
    	soggettoCreate.setAderente(true);
    	soggettoCreate.setReferente(true);

    	createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
    	idSoggetto = createdSoggetto.getBody().getIdSoggetto();
    	assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

    	GruppoCreate gruppoCreate = CommonUtils.getGruppoCreate();
    	gruppoCreate.setNome("xyz");
    	responseGruppo = gruppiController.createGruppo(gruppoCreate);
    	assertEquals(HttpStatus.OK, responseGruppo.getStatusCode());

    	DominioCreate dominio = CommonUtils.getDominioCreate();
    	dominio.setSkipCollaudo(true);
    	dominio.setMultiAdesione(multiAdesione);
    	dominio.setAdesioneDisabilitata(adesioneDisabilitata);

    	dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
    	ResponseEntity<Dominio> createdDominio = dominiController.createDominio(dominio);

    	this.setIdDominio(createdDominio.getBody().getIdDominio());
    	
    	return createdDominio.getBody();
    }

    private Servizio getServizio() {
    	Dominio dominio = this.getDominio();
    	ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setSkipCollaudo(true);

    	servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

    	servizioCreate.setIdDominio(dominio.getIdDominio());

    	if (immagine.getContent() != null) {
    		servizioCreate.setImmagine(immagine);
    	}

    	List<ReferenteCreate> referenti = new ArrayList<>();

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	referente.setIdUtente(ID_UTENTE_GESTORE);
    	referenti.add(referente);

    	servizioCreate.setReferenti(referenti);

    	ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);

    	Servizio servizio = createdServizio.getBody();

    	return servizio;
    }
    
    private void getMultiServizi() {
    	Dominio dominio = this.getDominio();
    	
    	this.setIdDominio(dominio.getIdDominio());
    	
    	ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setNome(NOME_SERVIZIO_1);

    	servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

    	servizioCreate.setIdDominio(dominio.getIdDominio());
    	
    	servizioCreate.setVersione("3");

    	if (immagine.getContent() != null) {
    		servizioCreate.setImmagine(immagine);
    	}

    	List<ReferenteCreate> referenti = new ArrayList<>();

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	referente.setIdUtente(ID_UTENTE_GESTORE);
    	referenti.add(referente);

    	servizioCreate.setReferenti(referenti);

    	serviziController.createServizio(servizioCreate);
    	
    	//Creo un secondo servizio
    	servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setNome(NOME_SERVIZIO_2);
    	
    	servizioCreate.setVersione("11");

    	servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

    	servizioCreate.setIdDominio(dominio.getIdDominio());

    	servizioCreate.setReferenti(referenti);
    	
    	serviziController.createServizio(servizioCreate);
    	
    	//Creo un terzo servizio
    	servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setNome(NOME_SERVIZIO_3);
    	
    	servizioCreate.setVersione("2");

    	servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

    	servizioCreate.setIdDominio(dominio.getIdDominio());

    	servizioCreate.setReferenti(referenti);

    	serviziController.createServizio(servizioCreate);
    }
    
    private void getMultiServizi(int numServizi) {
    	Dominio dominio = this.getDominio();
    	
    	this.setIdDominio(dominio.getIdDominio());
    	List<ReferenteCreate> referenti = null;
    	ServizioCreate servizioCreate = null;
    	Random random = new Random();
    	for(int n = 0; n < numServizi; n++) {
    		servizioCreate = CommonUtils.getServizioCreate();
    		
    		servizioCreate.setNome(CommonUtils.NOME_SERVIZIO + n);
    		
    		servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

        	servizioCreate.setIdDominio(dominio.getIdDominio());
        	
        	String versione = String.valueOf(1+random.nextInt(5));
        	
        	servizioCreate.setVersione(versione);
        	
        	referenti = new ArrayList<>();

        	ReferenteCreate referente = new ReferenteCreate();
        	referente.setTipo(TipoReferenteEnum.REFERENTE);
        	referente.setIdUtente(ID_UTENTE_GESTORE);
        	referenti.add(referente);

        	servizioCreate.setReferenti(referenti);

        	serviziController.createServizio(servizioCreate);
    	}
    }
    
    @Test
    void testCreateAllegatoServizioSuccess() {
        OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
        organizzazione.setIntermediata(false);
        ResponseEntity<Organizzazione> response = organizzazioniController.createOrganizzazione(organizzazione);
        assertNotNull(response.getBody().getIdOrganizzazione());

        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("gestore");
        soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
        assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

        DominioCreate dominio = CommonUtils.getDominioCreate();
        dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
        ResponseEntity<Dominio> createdDominio = controller.createDominio(dominio);
        assertEquals(HttpStatus.OK, createdDominio.getStatusCode());

        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(createdDominio.getBody().getIdDominio());
        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);

        UtenteCreate utente = CommonUtils.getUtenteCreate();
        CommonUtils.setOrganizzazione(utente, response.getBody().getIdOrganizzazione());
        utente.setRuolo(RuoloUtenteEnum.GESTORE);
        ResponseEntity<Utente> responseUtente = utentiController.createUtente(utente);

        referente.setIdUtente(responseUtente.getBody().getIdUtente());
        List<ReferenteCreate> referenti = new ArrayList<>();
        referenti.add(referente);
        servizioCreate.setReferenti(referenti);

        ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);
        assertEquals(HttpStatus.OK, createdServizio.getStatusCode());
        assertNotNull(createdServizio.getBody());

        AllegatoItemCreate allegatoCreate = new AllegatoItemCreate();
        allegatoCreate.setContent(Base64.encodeBase64String("contenut di test".getBytes()));
        allegatoCreate.setDescrizione("questa è la descrizione di test");
        allegatoCreate.setVisibilita(VisibilitaAllegatoEnum.PUBBLICO);
        allegatoCreate.setTipologia(TipologiaAllegatoEnum.GENERICO);
        allegatoCreate.setFilename("nomeallegato.pdf");

        List<AllegatoItemCreate> lista = new ArrayList<>();
        lista.add(allegatoCreate);

        ResponseEntity<List<Allegato>> responseListAllegato = serviziController.createAllegatoServizio(createdServizio.getBody().getIdServizio(), lista);
        assertEquals(HttpStatus.OK, responseListAllegato.getStatusCode());

        List<Allegato> allegati = responseListAllegato.getBody();
        assertNotNull(allegati);
        assertEquals(1, allegati.size());
        assertEquals("nomeallegato.pdf", allegati.get(0).getFilename());
    }

    @Test
    void testCreateAllegatoServizioVisibilitaNonConsentita() {
        OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
        organizzazione.setIntermediata(false);
        ResponseEntity<Organizzazione> response = organizzazioniController.createOrganizzazione(organizzazione);
        assertNotNull(response.getBody().getIdOrganizzazione());

        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("gestore");
        soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
        soggettoCreate.setReferente(true);
        ResponseEntity<Soggetto> createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
        assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

        DominioCreate dominio = CommonUtils.getDominioCreate();
        dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
        ResponseEntity<Dominio> createdDominio = controller.createDominio(dominio);
        assertEquals(HttpStatus.OK, createdDominio.getStatusCode());

        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(createdDominio.getBody().getIdDominio());

        UtenteCreate utente = CommonUtils.getUtenteCreate();
        CommonUtils.setOrganizzazione(utente, response.getBody().getIdOrganizzazione());
        utente.setRuolo(RuoloUtenteEnum.GESTORE);
        ResponseEntity<Utente> responseUtente = utentiController.createUtente(utente);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(responseUtente.getBody().getIdUtente());

        List<ReferenteCreate> referenti = new ArrayList<>();
        referenti.add(referente);
        servizioCreate.setReferenti(referenti);

        ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);
        assertEquals(HttpStatus.OK, createdServizio.getStatusCode());

        AllegatoItemCreate allegatoCreate = new AllegatoItemCreate();
        allegatoCreate.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        allegatoCreate.setDescrizione("Descrizione test");
        allegatoCreate.setTipologia(TipologiaAllegatoEnum.GENERICO);
        allegatoCreate.setVisibilita(VisibilitaAllegatoEnum.ADESIONE); // Visibilità non consentita
        allegatoCreate.setFilename("testAllegato.pdf");

        List<AllegatoItemCreate> allegati = new ArrayList<>();
        allegati.add(allegatoCreate);

        Exception exception = assertThrows(BadRequestException.class, () -> {
            serviziController.createAllegatoServizio(createdServizio.getBody().getIdServizio(), allegati);
        });
        assertTrue(exception.getMessage().contains("SRV.400.INVALID"));  // Error code check
    }

    @Test
    void testCreateAllegatoServizioDuplicato() {
        OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
        organizzazione.setIntermediata(false);
        ResponseEntity<Organizzazione> response = organizzazioniController.createOrganizzazione(organizzazione);
        assertNotNull(response.getBody().getIdOrganizzazione());

        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("gestore");
        soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
        soggettoCreate.setReferente(true);
        ResponseEntity<Soggetto> createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
        assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

        DominioCreate dominio = CommonUtils.getDominioCreate();
        dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
        ResponseEntity<Dominio> createdDominio = controller.createDominio(dominio);
        assertEquals(HttpStatus.OK, createdDominio.getStatusCode());

        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(createdDominio.getBody().getIdDominio());

        UtenteCreate utente = CommonUtils.getUtenteCreate();
        CommonUtils.setOrganizzazione(utente, response.getBody().getIdOrganizzazione());
        utente.setRuolo(RuoloUtenteEnum.GESTORE);
        ResponseEntity<Utente> responseUtente = utentiController.createUtente(utente);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(responseUtente.getBody().getIdUtente());

        List<ReferenteCreate> referenti = new ArrayList<>();
        referenti.add(referente);
        servizioCreate.setReferenti(referenti);

        ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);
        assertEquals(HttpStatus.OK, createdServizio.getStatusCode());

        AllegatoItemCreate allegatoCreate = new AllegatoItemCreate();
        allegatoCreate.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        allegatoCreate.setDescrizione("Descrizione test");
        allegatoCreate.setTipologia(TipologiaAllegatoEnum.GENERICO);
        allegatoCreate.setVisibilita(VisibilitaAllegatoEnum.PUBBLICO);
        allegatoCreate.setFilename("testAllegato.pdf");

        List<AllegatoItemCreate> allegati = new ArrayList<>();
        allegati.add(allegatoCreate);
        allegati.add(allegatoCreate); // Aggiungiamo lo stesso allegato due volte per simulare il duplicato

        Exception exception = assertThrows(BadRequestException.class, () -> {
            serviziController.createAllegatoServizio(createdServizio.getBody().getIdServizio(), allegati);
        });

        assertTrue(exception.getMessage().contains("SRV.400.DUPLICATE"));  // Error code check
    }

    @Test
    void testCreateReferenteServizioAutorizzazioneFallita() {
        Servizio servizio = this.getServizio();

        ReferenteCreate referenteCreate = new ReferenteCreate();
        referenteCreate.setTipo(TipoReferenteEnum.REFERENTE);
        referenteCreate.setIdUtente(UUID.randomUUID());

        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        assertThrows(NotAuthorizedException.class, () -> {
            serviziController.createReferenteServizio(servizio.getIdServizio(), null, referenteCreate);
        });

    }
    
    @Test
    void testCreateReferenteServizioUtenteAnonimo() {
        Servizio servizio = this.getServizio();

        ReferenteCreate referenteCreate = new ReferenteCreate();
        referenteCreate.setTipo(TipoReferenteEnum.REFERENTE);
        referenteCreate.setIdUtente(UUID.randomUUID());

        this.tearDown();

        assertThrows(NotAuthorizedException.class, () -> {
            serviziController.createReferenteServizio(servizio.getIdServizio(), null, referenteCreate);
        });

    }

    @Test
    void testCreateReferenteServizioDuplicato() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        ReferenteCreate referenteCreate = new ReferenteCreate();
        referenteCreate.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        referenteCreate.setIdUtente(ID_UTENTE_GESTORE);

        ResponseEntity<Referente> response = serviziController.createReferenteServizio(idServizio, null, referenteCreate);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        // la seconda aggiunta dello stesso utente con lo stesso tipo deve essere rifiutata
        Exception exception = assertThrows(ConflictException.class, () -> {
            serviziController.createReferenteServizio(idServizio, null, referenteCreate);
        });

        assertTrue(exception.getMessage().contains("SRV.409.REFERENT"));

        ResponseEntity<PagedModelReferente> referenti = serviziController.listReferentiServizio(idServizio, null, null, 0, 10, null);
        assertEquals(2, referenti.getBody().getContent().size());
    }

    // Issue 457: l'autorizzazione precede il controllo di duplicazione. Chi non ha ruolo sul servizio
    // riceve 403 anche se il referente e` gia` presente, non SRV.409.REFERENT
    @Test
    void testCreateReferenteServizioDuplicatoUtenteSenzaRuolo() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();
        // servizio pubblico e pubblicato: visibile all'utente senza ruolo, che arriva al controllo di autorizzazione
        impostaServizio(idServizio, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO,
                org.govway.catalogo.core.orm.entity.TipoServizio.API);
        creaUtenteSenzaRuoli();

        ReferenteCreate referenteCreate = new ReferenteCreate();
        referenteCreate.setTipo(TipoReferenteEnum.REFERENTE);
        referenteCreate.setIdUtente(ID_UTENTE_GESTORE);

        CommonUtils.getSessionUtente(UTENTE_SENZA_RUOLI, securityContext, authentication, utenteService);

        NotAuthorizedException e = assertThrows(NotAuthorizedException.class, () -> {
            serviziController.createReferenteServizio(idServizio, null, referenteCreate);
        });
        assertEquals(ErrorCode.WFL_403_DATA_NOT_MODIFIABLE, e.getErrorCode());
        assertNotNull(e.getParameters().get("dati"));
    }

    // Issue 457: il grant e` calcolato prima di aggiungere il referente, quindi chi non ha ruolo
    // sul servizio non puo` diventarne referente aggiungendo se stesso
    @Test
    void testCreateReferenteServizioSeStessoUtenteSenzaRuolo() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();
        // servizio pubblico e pubblicato: visibile all'utente senza ruolo, che arriva al controllo di autorizzazione
        impostaServizio(idServizio, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO,
                org.govway.catalogo.core.orm.entity.TipoServizio.API);
        creaUtenteSenzaRuoli();

        CommonUtils.getSessionUtente(UTENTE_SENZA_RUOLI, securityContext, authentication, utenteService);
        InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_SENZA_RUOLI, utenteService);

        ReferenteCreate referenteCreate = new ReferenteCreate();
        referenteCreate.setTipo(TipoReferenteEnum.REFERENTE);
        referenteCreate.setIdUtente(UUID.fromString(info.utente.getIdUtente()));

        NotAuthorizedException e = assertThrows(NotAuthorizedException.class, () -> {
            serviziController.createReferenteServizio(idServizio, null, referenteCreate);
        });
        assertEquals(ErrorCode.WFL_403_DATA_NOT_MODIFIABLE, e.getErrorCode());
    }

    // Issue 457: referenti obbligatori per un servizio non package, con il campo indicato
    @Test
    void testCreateServizioSenzaReferenti() {
        Dominio dominio = this.getDominio();
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(dominio.getIdDominio());
        servizioCreate.setReferenti(null);

        BadRequestException e = assertThrows(BadRequestException.class, () -> serviziController.createServizio(servizioCreate));
        assertEquals(ErrorCode.VAL_400_REQUIRED, e.getErrorCode());
        assertEquals("referenti", e.getParameters().get("campo"));
    }

    // Issue 457: chi non puo` creare servizi riceve 403 prima della validazione dei referenti
    @Test
    void testCreateServizioSenzaReferentiUtenteSenzaRuolo() {
        Dominio dominio = this.getDominio();
        creaUtenteSenzaRuoli();
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(dominio.getIdDominio());
        servizioCreate.setReferenti(null);

        CommonUtils.getSessionUtente(UTENTE_SENZA_RUOLI, securityContext, authentication, utenteService);

        assertThrows(NotAuthorizedException.class, () -> serviziController.createServizio(servizioCreate));
    }

    @Test
    void testCreateAllegatoMessaggioServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        MessaggioCreate messaggio = new MessaggioCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));

        ResponseEntity<ItemMessaggio> itemMessaggio = serviziController.createMessaggioServizio(idServizio, messaggio);

        AllegatoMessaggioCreate allegatoCreate = new AllegatoMessaggioCreate();
        allegatoCreate.setFilename("allegato_test.pdf");
        allegatoCreate.setContent(Base64.encodeBase64String("contenuto test".getBytes()));

        ResponseEntity<AllegatoMessaggio> response = serviziController.createAllegatoMessaggioServizio(idServizio, itemMessaggio.getBody().getIdMessaggio(), allegatoCreate);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        AllegatoMessaggio allegatoRisultato = response.getBody();
        assertNotNull(allegatoRisultato);
        assertEquals("allegato_test.pdf", allegatoRisultato.getFilename());
    }

    @Test
    void testCreateAllegatoMessaggioServizioMessaggioNotFound() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        UUID idMessaggioNonEsistente = UUID.randomUUID();

        AllegatoMessaggioCreate allegatoCreate = new AllegatoMessaggioCreate();
        allegatoCreate.setFilename("allegato_test.pdf");
        allegatoCreate.setContent(Base64.encodeBase64String("contenuto test".getBytes()));

        Exception exception = assertThrows(NotFoundException.class, () -> {
            serviziController.createAllegatoMessaggioServizio(idServizio, idMessaggioNonEsistente, allegatoCreate);
        });

        assertTrue(exception.getMessage().contains("DOC.404"));  // Error code check
    }

    @Test
    void testDownloadAllegatoServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        AllegatoItemCreate allegatoCreate = new AllegatoItemCreate();
        allegatoCreate.setFilename("allegato_test.pdf");
        allegatoCreate.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        allegatoCreate.setVisibilita(VisibilitaAllegatoEnum.PUBBLICO);
        allegatoCreate.setTipologia(TipologiaAllegatoEnum.GENERICO);

        List<AllegatoItemCreate> allegati = new ArrayList<>();
        allegati.add(allegatoCreate);

        ResponseEntity<List<Allegato>> responseListAllegato = serviziController.createAllegatoServizio(idServizio, allegati);
        UUID idAllegato = UUID.fromString(responseListAllegato.getBody().get(0).getUuid());

        ResponseEntity<Resource> response = serviziController.downloadAllegatoServizio(idServizio, idAllegato);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("attachment; filename=allegato_test.pdf", response.getHeaders().get("Content-Disposition").get(0));
    }

    @Test
    void testDownloadAllegatoServizioNotFound() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        UUID idAllegatoNonEsistente = UUID.randomUUID();

        Exception exception = assertThrows(NotFoundException.class, () -> {
            serviziController.downloadAllegatoServizio(idServizio, idAllegatoNonEsistente);
        });

        assertTrue(exception.getMessage().contains("DOC"));  // Error code check
    }

    @Test
    void testListComunicazioniServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        StatoUpdate stato = new StatoUpdate();
        stato.setStato("bozza");
        stato.setCommento("commento prova");
        /*
         //TODO:
        serviziController.updateStatoServizio(idServizio, stato);

        MessaggioCreate messaggio = new MessaggioCreate();
        messaggio.setTesto("Testo del messaggio");
        messaggio.setOggetto("Oggetto Test");
        
        serviziController.createMessaggioServizio(idServizio, messaggio);

        ResponseEntity<PagedModelItemComunicazione> response = serviziController.listComunicazioniServizio(idServizio, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        List<ItemComunicazione> comunicazioni = response.getBody().getContent();
        assertEquals(2, comunicazioni.size());

        ItemComunicazione messaggioC = comunicazioni.stream()
            .filter(c -> c.getTipo().equals(TipoComunicazione.MESSAGGIO))
            .findFirst().orElse(null);
        assertNotNull(messaggioC);
        assertEquals(messaggio.getOggetto(), messaggioC.getOggetto());
        assertEquals(messaggio.getTesto(), messaggioC.getTesto());
        */
    }

    @Test
    void testListComunicazioniServizioNotFound() {
        UUID idServizioNonEsistente = UUID.randomUUID();

        Exception exception = assertThrows(NotFoundException.class, () -> {
            serviziController.listComunicazioniServizio(idServizioNonEsistente, 0, 10, null);
        });

        assertTrue(exception.getMessage().startsWith("SRV") || exception.getMessage().startsWith("COM"));  // Error code check
    }

    @Test
    void testListMessaggiServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        MessaggioCreate messaggioCreate = new MessaggioCreate();
        messaggioCreate.setOggetto("Oggetto Test");
        messaggioCreate.setTesto("Testo del messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));

        ResponseEntity<ItemMessaggio> responseMessaggio = serviziController.createMessaggioServizio(idServizio, messaggioCreate);
        assertEquals(HttpStatus.OK, responseMessaggio.getStatusCode());

        ResponseEntity<PagedModelItemMessaggio> response = serviziController.listMessaggiServizio(idServizio, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        List<ItemMessaggio> messaggi = response.getBody().getContent();
        assertEquals(messaggioCreate.getOggetto(), messaggi.get(0).getOggetto());
        assertEquals(messaggioCreate.getTesto(), messaggi.get(0).getTesto());
    }

    @Test
    void testListMessaggiServizioWithSearchQuery() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        MessaggioCreate messaggioCreate = new MessaggioCreate();
        messaggioCreate.setOggetto("Oggetto Test");
        messaggioCreate.setTesto("Questo è un messaggio di test per la ricerca");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));

        ResponseEntity<ItemMessaggio> responseMessaggio = serviziController.createMessaggioServizio(idServizio, messaggioCreate);
        assertEquals(HttpStatus.OK, responseMessaggio.getStatusCode());

        ResponseEntity<PagedModelItemMessaggio> response = serviziController.listMessaggiServizio(idServizio, "ricerca", 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        List<ItemMessaggio> messaggi = response.getBody().getContent();
        assertEquals(1, messaggi.size());
        assertTrue(messaggi.get(0).getTesto().contains("ricerca"));
    }

    @Test
    void testListReferentiServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        ResponseEntity<PagedModelReferente> response = serviziController.listReferentiServizio(idServizio, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        List<Referente> referenti = response.getBody().getContent();
        assertEquals(1, referenti.size());
    }

    @Test
    void testListReferentiServizioWithSearchQuery() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        ResponseEntity<PagedModelReferente> response = serviziController.listReferentiServizio(idServizio, "Mario", null, 0, 10, null);
        //System.out.println(response.getBody().getContent().get(0));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        List<Referente> referenti = response.getBody().getContent();
        assertEquals(1, referenti.size());
    }

    private ServizioCreate getServizioCreateOpzioniAdesione(Dominio dominio, Boolean multiAdesione, Boolean adesioneDisabilitata) {
    	ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setSkipCollaudo(true);
    	servizioCreate.setIdDominio(dominio.getIdDominio());
    	servizioCreate.setMultiAdesione(multiAdesione);
    	servizioCreate.setAdesioneDisabilitata(adesioneDisabilitata);

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	referente.setIdUtente(ID_UTENTE_GESTORE);
    	servizioCreate.setReferenti(List.of(referente));
    	return servizioCreate;
    }

    private IdentificativoServizioUpdate getIdentificativoOpzioniAdesione(Boolean multiAdesione, Boolean adesioneDisabilitata) {
    	IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
    	identificativo.setNome(CommonUtils.NOME_SERVIZIO);
    	identificativo.setVersione(CommonUtils.VERSIONE_SERVIZIO);
    	identificativo.setIdDominio(idDominio);
    	identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
    	identificativo.setMultiAdesione(multiAdesione);
    	identificativo.setAdesioneDisabilitata(adesioneDisabilitata);
    	identificativo.setTipo(TipoServizio.API);
    	identificativo.setPackage(false);
    	return identificativo;
    }

    @Test
    void testCreateServizioDominioMultiAdesioneServizioNonMultiAdesione() {
    	Dominio dominio = this.getDominio(true, null);
    	assertTrue(dominio.isMultiAdesione());

    	ServizioCreate servizioCreate = this.getServizioCreateOpzioniAdesione(dominio, false, false);

    	BadRequestException e = assertThrows(BadRequestException.class, () -> serviziController.createServizio(servizioCreate));
    	assertEquals(ErrorCode.SRV_400_MULTI_ADESIONE, e.getErrorCode());
    }

    @Test
    void testCreateServizioDominioMultiAdesioneServizioMultiAdesione() {
    	Dominio dominio = this.getDominio(true, null);

    	ResponseEntity<Servizio> response = serviziController.createServizio(this.getServizioCreateOpzioniAdesione(dominio, true, false));

    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertTrue(response.getBody().isMultiAdesione());
    }

    @Test
    void testCreateServizioDominioAdesioneDisabilitataServizioAdesioneAbilitata() {
    	Dominio dominio = this.getDominio(null, true);
    	assertTrue(dominio.isAdesioneDisabilitata());

    	ServizioCreate servizioCreate = this.getServizioCreateOpzioniAdesione(dominio, false, false);

    	BadRequestException e = assertThrows(BadRequestException.class, () -> serviziController.createServizio(servizioCreate));
    	assertEquals(ErrorCode.SRV_400_ADESIONE_DISABILITATA, e.getErrorCode());
    }

    @Test
    void testCreateServizioDominioAdesioneDisabilitataServizioAdesioneDisabilitata() {
    	Dominio dominio = this.getDominio(null, true);

    	ResponseEntity<Servizio> response = serviziController.createServizio(this.getServizioCreateOpzioniAdesione(dominio, false, true));

    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertTrue(response.getBody().isAdesioneDisabilitata());
    }

    @Test
    void testCreateServizioDominioSenzaOpzioniAdesioneServizioLibero() {
    	Dominio dominio = this.getDominio(false, false);

    	ResponseEntity<Servizio> response = serviziController.createServizio(this.getServizioCreateOpzioniAdesione(dominio, false, false));

    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertFalse(response.getBody().isMultiAdesione());
    	assertFalse(response.getBody().isAdesioneDisabilitata());
    }

    @Test
    void testUpdateServizioDominioMultiAdesioneServizioNonMultiAdesione() {
    	Dominio dominio = this.getDominio(true, true);
    	Servizio servizio = serviziController.createServizio(this.getServizioCreateOpzioniAdesione(dominio, true, true)).getBody();

    	ServizioUpdate servizioUpdate = new ServizioUpdate();
    	servizioUpdate.setIdentificativo(this.getIdentificativoOpzioniAdesione(false, true));

    	BadRequestException e = assertThrows(BadRequestException.class, () -> serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate));
    	assertEquals(ErrorCode.SRV_400_MULTI_ADESIONE, e.getErrorCode());
    }

    @Test
    void testUpdateServizioDominioAdesioneDisabilitataServizioAdesioneAbilitata() {
    	Dominio dominio = this.getDominio(true, true);
    	Servizio servizio = serviziController.createServizio(this.getServizioCreateOpzioniAdesione(dominio, true, true)).getBody();

    	ServizioUpdate servizioUpdate = new ServizioUpdate();
    	servizioUpdate.setIdentificativo(this.getIdentificativoOpzioniAdesione(true, false));

    	BadRequestException e = assertThrows(BadRequestException.class, () -> serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate));
    	assertEquals(ErrorCode.SRV_400_ADESIONE_DISABILITATA, e.getErrorCode());
    }

    @Test
    void testUpdateServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        ServizioUpdate servizioUpdate = new ServizioUpdate();
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome("Nuovo Nome");
        identificativo.setVersione("2");
        identificativo.setIdDominio(idDominio);
        identificativo.setIdSoggettoErogatore(idSoggetto);
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setMultiAdesione(true);
        identificativo.setTipo(TipoServizio.API);
        identificativo.setPackage(false);
        servizioUpdate.setIdentificativo(identificativo);

        DatiGenericiServizioUpdate datiGenerici = new DatiGenericiServizioUpdate();
        datiGenerici.setDescrizione("Nuova descrizione");
        datiGenerici.setDescrizioneSintetica("stessa descrizione");
        servizioUpdate.setDatiGenerici(datiGenerici);

        ResponseEntity<Servizio> response = serviziController.updateServizio(idServizio, null, servizioUpdate);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Nuovo Nome", response.getBody().getNome());
        assertEquals("2", response.getBody().getVersione());
        assertEquals("Nuova descrizione", response.getBody().getDescrizione());
    }

    // Issue 497: il campo package e` facoltativo, se assente il servizio non e` un package
    @Test
    void testCreateServizioSenzaPackage() {
        Dominio dominio = this.getDominio();
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setPackage(null);
        servizioCreate.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(dominio.getIdDominio());

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(List.of(referente));

        ResponseEntity<Servizio> response = serviziController.createServizio(servizioCreate);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(false, response.getBody().isPackage());
    }

    // Issue 497: il campo package e` facoltativo anche in modifica
    @Test
    void testUpdateServizioSenzaPackage() {
        Servizio servizio = this.getServizio();

        ServizioUpdate servizioUpdate = new ServizioUpdate();
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome(servizio.getNome());
        identificativo.setVersione(servizio.getVersione());
        identificativo.setIdDominio(idDominio);
        identificativo.setIdSoggettoErogatore(idSoggetto);
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setMultiAdesione(true);
        identificativo.setTipo(TipoServizio.API);
        identificativo.setPackage(null);
        servizioUpdate.setIdentificativo(identificativo);

        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(false, response.getBody().isPackage());
    }

    @Test
    void testUpdateServizioNotFound() {
        UUID idServizioNonEsistente = UUID.randomUUID();

        ServizioUpdate servizioUpdate = new ServizioUpdate();
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome("Nuovo Nome");
        identificativo.setVersione("2");
        identificativo.setIdDominio(UUID.randomUUID());
        identificativo.setIdSoggettoErogatore(UUID.randomUUID());
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setMultiAdesione(true);
        identificativo.setPackage(false);
        identificativo.setTipo(TipoServizio.API);
        servizioUpdate.setIdentificativo(identificativo);

        DatiGenericiServizioUpdate datiGenerici = new DatiGenericiServizioUpdate();
        datiGenerici.setDescrizione("Nuova descrizione");
        datiGenerici.setDescrizioneSintetica("stessa descrizione");
        servizioUpdate.setDatiGenerici(datiGenerici);

        assertThrows(NotFoundException.class, () -> {
            serviziController.updateServizio(idServizioNonEsistente, null, servizioUpdate);
        });
    }

    @Test
	public void testUpdateServizioConflict() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un altro servizio con lo stesso nome e versione
	    ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
	    servizioCreate.setNome("NuovoServizio");
		servizioCreate.setIdSoggettoErogatore(idSoggetto);
		servizioCreate.setIdDominio(idDominio);
		ReferenteCreate referente = new ReferenteCreate();
		referente.setTipo(TipoReferenteEnum.REFERENTE);

		referente.setIdUtente(ID_UTENTE_GESTORE);
		List<ReferenteCreate> referenti = new ArrayList<ReferenteCreate>();
		referenti.add(referente);
		servizioCreate.setReferenti(referenti);
		
		ResponseEntity<Servizio> servizio2 = serviziController.createServizio(servizioCreate);

	    // Creazione di un aggiornamento di servizio con lo stesso nome e versione
	    ServizioUpdate servizioUpdate = new ServizioUpdate();
	    IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
	    identificativo.setNome(servizio.getNome());
	    identificativo.setVersione(servizio.getVersione());
	    identificativo.setIdDominio(idDominio);
	    identificativo.setIdSoggettoErogatore(idSoggetto);
	    identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
	    identificativo.setAdesioneDisabilitata(false);
	    identificativo.setMultiAdesione(true);
	    identificativo.setTipo(TipoServizio.GENERICO);
	    servizioUpdate.setIdentificativo(identificativo);
	    
	    // Test per conflitto di identificativo
	    assertThrows(ConflictException.class, () -> {
	        serviziController.updateServizio(servizio2.getBody().getIdServizio(), null, servizioUpdate);
	    });
	}

	@Test
	public void testCreateServizioConflictCaseInsensitive() {
		Servizio servizio = this.getServizio();

		ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
		servizioCreate.setNome(servizio.getNome().toUpperCase());
		servizioCreate.setVersione(servizio.getVersione());
		servizioCreate.setIdSoggettoErogatore(idSoggetto);
		servizioCreate.setIdDominio(idDominio);
		ReferenteCreate referente = new ReferenteCreate();
		referente.setTipo(TipoReferenteEnum.REFERENTE);
		referente.setIdUtente(ID_UTENTE_GESTORE);
		List<ReferenteCreate> referenti = new ArrayList<>();
		referenti.add(referente);
		servizioCreate.setReferenti(referenti);

		assertThrows(ConflictException.class, () -> {
			serviziController.createServizio(servizioCreate);
		});
	}

	@Test
	public void testUpdateServizioConflictCaseInsensitive() {
		Servizio primo = this.getServizio();

		ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
		servizioCreate.setNome("AltroServizio");
		servizioCreate.setVersione(primo.getVersione());
		servizioCreate.setIdSoggettoErogatore(idSoggetto);
		servizioCreate.setIdDominio(idDominio);
		ReferenteCreate referente = new ReferenteCreate();
		referente.setTipo(TipoReferenteEnum.REFERENTE);
		referente.setIdUtente(ID_UTENTE_GESTORE);
		List<ReferenteCreate> referenti = new ArrayList<>();
		referenti.add(referente);
		servizioCreate.setReferenti(referenti);
		ResponseEntity<Servizio> secondo = serviziController.createServizio(servizioCreate);

		ServizioUpdate servizioUpdate = new ServizioUpdate();
		IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
		identificativo.setNome(primo.getNome().toUpperCase());
		identificativo.setVersione(primo.getVersione());
		identificativo.setIdDominio(idDominio);
		identificativo.setIdSoggettoErogatore(idSoggetto);
		identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
		identificativo.setAdesioneDisabilitata(false);
		identificativo.setMultiAdesione(true);
		identificativo.setTipo(TipoServizio.GENERICO);
		servizioUpdate.setIdentificativo(identificativo);

		assertThrows(ConflictException.class, () -> {
			serviziController.updateServizio(secondo.getBody().getIdServizio(), null, servizioUpdate);
		});
	}

	@Test
	public void testUpdateServizioCambioSoloCaseSuccess() {
		Servizio servizio = this.getServizio();

		ServizioUpdate servizioUpdate = new ServizioUpdate();
		IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
		identificativo.setNome(servizio.getNome().toUpperCase());
		identificativo.setVersione(servizio.getVersione());
		identificativo.setIdDominio(idDominio);
		identificativo.setIdSoggettoErogatore(idSoggetto);
		identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
		identificativo.setAdesioneDisabilitata(false);
		identificativo.setMultiAdesione(true);
		identificativo.setTipo(TipoServizio.API);
		identificativo.setPackage(false);
		servizioUpdate.setIdentificativo(identificativo);

		ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(servizio.getNome().toUpperCase(), response.getBody().getNome());
	}

	/**
	 * Issue 325: il criterio di univocita` del servizio comprende il dominio, quindi lo stesso
	 * nome e versione possono essere riusati su un dominio diverso.
	 */
	@Test
	public void testCreateServizioStessoNomeVersioneDominioDiverso() {
		Servizio servizio = this.getServizio();
		UUID idDominioSecondario = this.creaDominio(NOME_DOMINIO_SECONDARIO);

		Servizio omonimo = this.creaServizio(servizio.getNome(), servizio.getVersione(), idDominioSecondario);

		assertNotNull(omonimo);
		assertEquals(servizio.getNome(), omonimo.getNome());
		assertEquals(servizio.getVersione(), omonimo.getVersione());
		assertEquals(idDominioSecondario, omonimo.getDominio().getIdDominio());
	}

	/**
	 * Issue 325: sullo stesso dominio nome e versione restano in conflitto.
	 */
	@Test
	public void testCreateServizioStessoNomeVersioneStessoDominio() {
		Servizio servizio = this.getServizio();

		assertThrows(ConflictException.class, () -> {
			this.creaServizio(servizio.getNome(), servizio.getVersione(), this.idDominio);
		});
	}

	/**
	 * Issue 325: il solo spostamento su un altro dominio, a nome e versione invariati, puo`
	 * creare un omonimo e deve essere intercettato anche se l'identificativo non cambia.
	 */
	@Test
	public void testUpdateServizioSpostamentoSuDominioConOmonimo() {
		Servizio primo = this.getServizio();
		UUID idDominioSecondario = this.creaDominio(NOME_DOMINIO_SECONDARIO);
		Servizio secondo = this.creaServizio(primo.getNome(), primo.getVersione(), idDominioSecondario);

		ServizioUpdate servizioUpdate = new ServizioUpdate();
		servizioUpdate.setIdentificativo(this.identificativoServizioUpdate(secondo, this.idDominio));

		assertThrows(ConflictException.class, () -> {
			serviziController.updateServizio(secondo.getIdServizio(), null, servizioUpdate);
		});
	}

	/**
	 * Issue 325: lo spostamento su un dominio dove non esistono omonimi resta consentito.
	 */
	@Test
	public void testUpdateServizioSpostamentoSuDominioLibero() {
		Servizio servizio = this.getServizio();
		UUID idDominioSecondario = this.creaDominio(NOME_DOMINIO_SECONDARIO);

		ServizioUpdate servizioUpdate = new ServizioUpdate();
		servizioUpdate.setIdentificativo(this.identificativoServizioUpdate(servizio, idDominioSecondario));

		ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(idDominioSecondario, response.getBody().getDominio().getIdDominio());
	}

	/**
	 * Issue 325: la dis-archiviazione torna possibile quando l'omonimo attivo sta su un altro
	 * dominio, mentre resta bloccata se sta sullo stesso.
	 */
	@Test
	public void testUpdateStatoServizioDisarchiviazioneOmonimoAltroDominio() {
		Servizio servizio = this.getServizio();
		this.archivia(servizio.getIdServizio());

		UUID idDominioSecondario = this.creaDominio(NOME_DOMINIO_SECONDARIO);
		this.creaServizio(servizio.getNome(), servizio.getVersione(), idDominioSecondario);

		StatoUpdate statoUpdate = new StatoUpdate();
		statoUpdate.setStato(STATO_INIZIALE);
		ResponseEntity<Servizio> response = serviziController.updateStatoServizio(servizio.getIdServizio(), statoUpdate, null);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(STATO_INIZIALE, response.getBody().getStato());
	}

	@Test
	public void testUpdateStatoServizioDisarchiviazioneOmonimoStessoDominio() {
		Servizio servizio = this.getServizio();
		this.archivia(servizio.getIdServizio());

		this.creaServizio(servizio.getNome(), servizio.getVersione(), this.idDominio);

		StatoUpdate statoUpdate = new StatoUpdate();
		statoUpdate.setStato(STATO_INIZIALE);

		assertThrows(ConflictException.class, () -> {
			serviziController.updateStatoServizio(servizio.getIdServizio(), statoUpdate, null);
		});
	}

	/**
	 * Dominio aggiuntivo sullo stesso soggetto referente, per verificare l'univocita` per dominio.
	 */
	private UUID creaDominio(String nome) {
		DominioCreate dominio = CommonUtils.getDominioCreate();
		dominio.setNome(nome);
		dominio.setSkipCollaudo(true);
		dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());

		ResponseEntity<Dominio> createdDominio = dominiController.createDominio(dominio);
		assertEquals(HttpStatus.OK, createdDominio.getStatusCode());

		return createdDominio.getBody().getIdDominio();
	}

	private Servizio creaServizio(String nome, String versione, UUID idDominio) {
		ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
		servizioCreate.setNome(nome);
		servizioCreate.setVersione(versione);
		servizioCreate.setSkipCollaudo(true);
		servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
		servizioCreate.setIdDominio(idDominio);

		ReferenteCreate referente = new ReferenteCreate();
		referente.setTipo(TipoReferenteEnum.REFERENTE);
		referente.setIdUtente(ID_UTENTE_GESTORE);
		servizioCreate.setReferenti(Arrays.asList(referente));

		return serviziController.createServizio(servizioCreate).getBody();
	}

	private IdentificativoServizioUpdate identificativoServizioUpdate(Servizio servizio, UUID idDominio) {
		IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
		identificativo.setNome(servizio.getNome());
		identificativo.setVersione(servizio.getVersione());
		identificativo.setIdDominio(idDominio);
		identificativo.setIdSoggettoErogatore(idSoggetto);
		identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
		identificativo.setAdesioneDisabilitata(false);
		identificativo.setMultiAdesione(true);
		identificativo.setTipo(TipoServizio.API);
		identificativo.setPackage(false);
		return identificativo;
	}

    @Test
    void testUpdateStatoServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        // Creazione di un aggiornamento di stato
        StatoUpdate statoServizioUpdate = new StatoUpdate();
        statoServizioUpdate.setStato("bozza");
        /*
         //TODO:
        // Invocazione del metodo updateStatoServizio
        ResponseEntity<Servizio> response = serviziController.updateStatoServizio(idServizio, statoServizioUpdate);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("IN_PROGRESS", response.getBody().getStato());
        */
    }

    /**
     * Con check_only la transizione e` solo verificata: stato, storico e notifiche del servizio
     * restano invariati, anche rileggendo l'entita` dal database (Issue 452).
     */
    @Test
    void testUpdateStatoServizioCheckOnlyNonModifica() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();
        this.entityManager.flush();
        this.entityManager.clear();

        String statoIniziale = this.getStatoServizioDb(idServizio);
        long statiIniziali = this.countDb("select count(s) from StatoServizioEntity s where s.servizio.idServizio = :id", idServizio);
        long notificheIniziali = this.countDb("select count(n) from NotificaEntity n where n.servizio.idServizio = :id", idServizio);

        // archiviazione: transizione che non richiede dati obbligatori sul servizio
        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato(STATO_ARCHIVIATO);

        ResponseEntity<Servizio> response = serviziController.updateStatoServizio(idServizio, statoUpdate, true);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(STATO_ARCHIVIATO, response.getBody().getStato());

        this.entityManager.flush();
        this.entityManager.clear();

        assertEquals(statoIniziale, this.getStatoServizioDb(idServizio));
        assertEquals(statoIniziale, serviziController.getServizio(idServizio).getBody().getStato());
        assertEquals(statiIniziali, this.countDb("select count(s) from StatoServizioEntity s where s.servizio.idServizio = :id", idServizio));
        assertEquals(notificheIniziali, this.countDb("select count(n) from NotificaEntity n where n.servizio.idServizio = :id", idServizio));

        // la transizione verificata resta eseguibile
        assertEquals(STATO_ARCHIVIATO, serviziController.updateStatoServizio(idServizio, statoUpdate, false).getBody().getStato());
        this.entityManager.flush();
        this.entityManager.clear();
        assertEquals(STATO_ARCHIVIATO, this.getStatoServizioDb(idServizio));
        assertEquals(statiIniziali + 1, this.countDb("select count(s) from StatoServizioEntity s where s.servizio.idServizio = :id", idServizio));
    }

    private String getStatoServizioDb(UUID idServizio) {
        return this.entityManager.createQuery("select s.stato from ServizioEntity s where s.idServizio = :id", String.class)
                .setParameter("id", idServizio.toString())
                .getSingleResult();
    }

    private long countDb(String jpql, UUID id) {
        return this.entityManager.createQuery(jpql, Long.class)
                .setParameter("id", id.toString())
                .getSingleResult();
    }

    @Test
    void testUpdateStatoServizioNotFound() {
        UUID idServizioNonEsistente = UUID.randomUUID();

        // Creazione di un aggiornamento di stato
        StatoUpdate statoServizioUpdate = new StatoUpdate();
        statoServizioUpdate.setStato("bozza");

        // Test per servizio non trovato
        assertThrows(NotFoundException.class, () -> {
            serviziController.updateStatoServizio(idServizioNonEsistente, statoServizioUpdate, null);
        });
    }

    @Test
    void testUpdateStatoServizioAuthorizationFailed() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        // Creazione di un aggiornamento di stato
        StatoUpdate statoServizioUpdate = new StatoUpdate();
        statoServizioUpdate.setStato("richiesto_collaudo");

        // Configura un InfoProfilo senza il ruolo richiesto
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Test per autorizzazione fallita
        Exception exception = assertThrows(NotAuthorizedException.class, () -> {
            serviziController.updateStatoServizio(idServizio, statoServizioUpdate, null);
        });

    }
    
    @Test
    void testUpdateStatoServizioUtenteAnonimo() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        // Creazione di un aggiornamento di stato
        StatoUpdate statoServizioUpdate = new StatoUpdate();
        statoServizioUpdate.setStato("richiesto_collaudo");

        this.tearDown();

        // Test per autorizzazione fallita
        Exception exception = assertThrows(NotAuthorizedException.class, () -> {
            serviziController.updateStatoServizio(idServizio, statoServizioUpdate, null);
        });

    }

    @Test
    void testUpdateStatoMessaggioServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();
        // archiviazione con comunicazione: transizione che non richiede dati obbligatori sul servizio
        StatoMessaggioServizioUpdate statoMessaggio = this.getStatoMessaggioServizioUpdate(STATO_ARCHIVIATO);

        ResponseEntity<Servizio> response = serviziController.updateStatoMessaggioServizio(idServizio, statoMessaggio);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(STATO_ARCHIVIATO, response.getBody().getStato());

        List<ItemMessaggio> messaggi = serviziController.listMessaggiServizio(idServizio, null, 0, 10, null).getBody().getContent();
        assertTrue(messaggi.stream().anyMatch(m -> statoMessaggio.getMessaggio().getOggetto().equals(m.getOggetto())
                && statoMessaggio.getMessaggio().getTesto().equals(m.getTesto())));
    }

    @Test
    void testUpdateStatoMessaggioServizioNotFound() {
        StatoMessaggioServizioUpdate statoMessaggio = this.getStatoMessaggioServizioUpdate("richiesto_collaudo");

        assertThrows(NotFoundException.class, () -> {
            serviziController.updateStatoMessaggioServizio(UUID.randomUUID(), statoMessaggio);
        });
    }

    @Test
    void testUpdateStatoMessaggioServizioAuthorizationFailed() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        StatoMessaggioServizioUpdate statoMessaggio = this.getStatoMessaggioServizioUpdate("richiesto_collaudo");

        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        assertThrows(NotAuthorizedException.class, () -> {
            serviziController.updateStatoMessaggioServizio(idServizio, statoMessaggio);
        });
    }

    private StatoMessaggioServizioUpdate getStatoMessaggioServizioUpdate(String stato) {
        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato(stato);
        statoUpdate.setCommento("commento cambio stato");

        MessaggioCreate messaggio = new MessaggioCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTesto("Testo del messaggio");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));

        StatoMessaggioServizioUpdate statoMessaggio = new StatoMessaggioServizioUpdate();
        statoMessaggio.setStato(statoUpdate);
        statoMessaggio.setMessaggio(messaggio);
        return statoMessaggio;
    }

    @Test
    void testListServiziSuccess() {
        Servizio servizio = this.getServizio();

        // Invocazione del metodo listServizi senza filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        //System.out.println(servizi);
        assertTrue(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizio.getIdServizio())));
    }

    @Test
    void testListServiziFiltroFruizione() {
        // Servizio in erogazione (fruizione = false)
        Servizio servizioErogazione = this.getServizio();

        // Servizio in fruizione (fruizione = true), sul dominio gia` creato da getServizio()
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setNome(NOME_SERVIZIO_1);
        servizioCreate.setSkipCollaudo(true);
        servizioCreate.setFruizione(true);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(this.idDominio);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        Servizio servizioFruizione = serviziController.createServizio(servizioCreate).getBody();

        // fruizione = true: solo il servizio in fruizione
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<ItemServizio> servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioFruizione.getIdServizio())));
        assertFalse(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioErogazione.getIdServizio())));

        // fruizione = false: solo il servizio in erogazione
        response = serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, false, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioErogazione.getIdServizio())));
        assertFalse(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioFruizione.getIdServizio())));

        // filtro non valorizzato: entrambi i servizi
        response = serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioErogazione.getIdServizio())));
        assertTrue(servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizioFruizione.getIdServizio())));
    }

    /**
     * Issue 376: filtro `api_erogate_aderente` di listServizi. true = servizi con almeno una API
     * erogata dal soggetto aderente; false = servizi senza alcuna API erogata dall'aderente
     * (inclusi quelli senza API); assente = nessun filtro.
     */
    @Test
    void testListServiziFiltroApiErogateAderente() {
        this.getDominio();

        // Due API erogate dall'aderente: il servizio non deve risultare duplicato
        UUID idSoloAderente = creaServizioSenzaApi(NOME_SERVIZIO_1);
        creaApi(idSoloAderente, "api_aderente_1", RuoloAPIEnum.ADERENTE);
        creaApi(idSoloAderente, "api_aderente_2", RuoloAPIEnum.ADERENTE);

        UUID idMisto = creaServizioSenzaApi(NOME_SERVIZIO_2);
        creaApi(idMisto, "api_aderente_3", RuoloAPIEnum.ADERENTE);
        creaApi(idMisto, "api_dominio_1", RuoloAPIEnum.DOMINIO);

        UUID idSoloDominio = creaServizioSenzaApi(NOME_SERVIZIO_3);
        creaApi(idSoloDominio, "api_dominio_2", RuoloAPIEnum.DOMINIO);

        UUID idSenzaApi = creaServizioSenzaApi("quarto servizio - versione 1");

        // true: servizi con almeno una API erogata dall'aderente
        List<UUID> conAderente = idServiziListati(true);
        assertEquals(1, conAderente.stream().filter(idSoloAderente::equals).count());
        assertTrue(conAderente.contains(idMisto));
        assertFalse(conAderente.contains(idSoloDominio));
        assertFalse(conAderente.contains(idSenzaApi));

        // false: servizi senza API erogate dall'aderente, compresi quelli senza API
        List<UUID> senzaAderente = idServiziListati(false);
        assertFalse(senzaAderente.contains(idSoloAderente));
        assertFalse(senzaAderente.contains(idMisto));
        assertTrue(senzaAderente.contains(idSoloDominio));
        assertTrue(senzaAderente.contains(idSenzaApi));

        // non valorizzato: tutti i servizi
        List<UUID> tutti = idServiziListati(null);
        assertTrue(tutti.containsAll(List.of(idSoloAderente, idMisto, idSoloDominio, idSenzaApi)));
        assertEquals(1, tutti.stream().filter(idSoloAderente::equals).count());
    }

    private UUID creaServizioSenzaApi(String nome) {
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setNome(nome);
        servizioCreate.setSkipCollaudo(true);
        servizioCreate.setIdDominio(this.idDominio);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        ResponseEntity<Servizio> created = serviziController.createServizio(servizioCreate);
        assertEquals(HttpStatus.OK, created.getStatusCode());
        return created.getBody().getIdServizio();
    }

    private void creaApi(UUID idServizio, String nomeApi, RuoloAPIEnum ruolo) {
        APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setNome(nomeApi);
        apiCreate.setRuolo(ruolo);
        apiCreate.setIdServizio(idServizio);
        assertEquals(HttpStatus.OK, apiController.createApi(apiCreate).getStatusCode());
    }

    private List<UUID> idServiziListati(Boolean apiErogateAderente) {
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, apiErogateAderente, null, 0, 10, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().getContent().stream().map(ItemServizio::getIdServizio).toList();
    }

    /**
     * Issue 346: i servizi archiviati sono esclusi di default da listServizi; il parametro
     * `archiviati` permette al gestore di includerli o di vedere solo quelli, e un filtro
     * `stato` che chiede esplicitamente lo stato archiviato prevale sull'esclusione implicita.
     */
    @Test
    void testListServiziFiltroArchiviati() {
        Servizio servizioAttivo = this.getServizio();
        Servizio servizioArchiviato = this.creaServizioArchiviato(NOME_SERVIZIO_1);

        // Nessun parametro: gli archiviati sono esclusi
        List<ItemServizio> servizi = this.listServiziArchiviati(null, null);
        assertTrue(this.contieneServizio(servizi, servizioAttivo));
        assertFalse(this.contieneServizio(servizi, servizioArchiviato));

        // archiviati=escludi: esplicita il default
        servizi = this.listServiziArchiviati(FiltroArchiviatiEnum.ESCLUDI, null);
        assertTrue(this.contieneServizio(servizi, servizioAttivo));
        assertFalse(this.contieneServizio(servizi, servizioArchiviato));

        // archiviati=includi: archiviati insieme agli altri
        servizi = this.listServiziArchiviati(FiltroArchiviatiEnum.INCLUDI, null);
        assertTrue(this.contieneServizio(servizi, servizioAttivo));
        assertTrue(this.contieneServizio(servizi, servizioArchiviato));

        // archiviati=solo: soltanto gli archiviati
        servizi = this.listServiziArchiviati(FiltroArchiviatiEnum.SOLO, null);
        assertFalse(this.contieneServizio(servizi, servizioAttivo));
        assertTrue(this.contieneServizio(servizi, servizioArchiviato));

        // stato=archiviato senza parametro: la richiesta esplicita prevale sull'esclusione di default
        servizi = this.listServiziArchiviati(null, Arrays.asList(STATO_ARCHIVIATO));
        assertFalse(this.contieneServizio(servizi, servizioAttivo));
        assertTrue(this.contieneServizio(servizi, servizioArchiviato));

        // stato=archiviato + archiviati=escludi: i due filtri esplicitamente in conflitto non lasciano nulla
        servizi = this.listServiziArchiviati(FiltroArchiviatiEnum.ESCLUDI, Arrays.asList(STATO_ARCHIVIATO));
        assertFalse(this.contieneServizio(servizi, servizioAttivo));
        assertFalse(this.contieneServizio(servizi, servizioArchiviato));
    }

    /**
     * Issue 346: il parametro `archiviati` e` riservato al gestore. Un referente del servizio,
     * che prima dell'archiviazione lo vede, non lo recupera nemmeno chiedendolo esplicitamente.
     */
    @Test
    void testListServiziFiltroArchiviatiNonGestore() {
        Servizio servizio = this.getServizio();

        UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
        utenteCreate.setPrincipal(UTENTE_NON_GESTORE);
        utenteCreate.setNome("Utente");
        utenteCreate.setCognome("Non gestore");
        CommonUtils.setOrganizzazione(utenteCreate, this.idOrganizzazione);
        UUID idUtenteNonGestore = utentiController.createUtente(utenteCreate).getBody().getIdUtente();

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(idUtenteNonGestore);
        serviziController.createReferenteServizio(servizio.getIdServizio(), null, referente);

        // Da referente il servizio non archiviato e` visibile
        CommonUtils.getSessionUtente(UTENTE_NON_GESTORE, securityContext, authentication, utenteService);
        assertTrue(this.contieneServizio(this.listServiziArchiviati(null, null), servizio));

        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        this.archivia(servizio.getIdServizio());

        // Archiviato resta invisibile qualunque valore assuma il parametro
        CommonUtils.getSessionUtente(UTENTE_NON_GESTORE, securityContext, authentication, utenteService);
        assertFalse(this.contieneServizio(this.listServiziArchiviati(null, null), servizio));
        assertFalse(this.contieneServizio(this.listServiziArchiviati(FiltroArchiviatiEnum.INCLUDI, null), servizio));
        assertFalse(this.contieneServizio(this.listServiziArchiviati(FiltroArchiviatiEnum.SOLO, null), servizio));
        assertFalse(this.contieneServizio(this.listServiziArchiviati(null, Arrays.asList(STATO_ARCHIVIATO)), servizio));
    }

    /**
     * Issue 346: lo stesso filtro vale su servizi_gruppi, dove l'esclusione deve portarsi dietro
     * anche i gruppi rimasti senza servizi visibili.
     */
    @Test
    void testListServiziGruppiFiltroArchiviati() {
        Servizio servizio = this.getServizio();
        UUID idGruppo = responseGruppo.getBody().getIdGruppo();
        serviziController.addGruppoServizio(servizio.getIdServizio(), idGruppo);

        // La vista SERVIZI_GRUPPI e` mappata con @Subselect: senza flush esplicito le entita`
        // create in questo test non sono ancora visibili alla query sulla vista.
        this.entityManager.flush();
        this.entityManager.clear();

        List<ItemServizioGruppo> content = this.listServiziGruppiArchiviati(null);
        assertTrue(this.contieneServizioGruppo(content, servizio.getIdServizio()));
        assertTrue(this.contieneGruppo(content, idGruppo));

        this.archivia(servizio.getIdServizio());
        this.entityManager.flush();
        this.entityManager.clear();

        // Default: sparisce il servizio archiviato e con esso il gruppo, rimasto senza servizi visibili
        content = this.listServiziGruppiArchiviati(null);
        assertFalse(this.contieneServizioGruppo(content, servizio.getIdServizio()));
        assertFalse(this.contieneGruppo(content, idGruppo));

        content = this.listServiziGruppiArchiviati(FiltroArchiviatiEnum.INCLUDI);
        assertTrue(this.contieneServizioGruppo(content, servizio.getIdServizio()));
        assertTrue(this.contieneGruppo(content, idGruppo));

        content = this.listServiziGruppiArchiviati(FiltroArchiviatiEnum.SOLO);
        assertTrue(this.contieneServizioGruppo(content, servizio.getIdServizio()));
        assertTrue(this.contieneGruppo(content, idGruppo));
    }

    private Servizio creaServizioArchiviato(String nome) {
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setNome(nome);
        servizioCreate.setSkipCollaudo(true);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(this.idDominio);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        Servizio servizio = serviziController.createServizio(servizioCreate).getBody();
        this.archivia(servizio.getIdServizio());
        return servizio;
    }

    private void archivia(UUID idServizio) {
        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato(STATO_ARCHIVIATO);
        serviziController.updateStatoServizio(idServizio, statoUpdate, null);
    }

    private List<ItemServizio> listServiziArchiviati(FiltroArchiviatiEnum archiviati, List<String> stato) {
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(null, null, null, null, null, null, stato, archiviati, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 100, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().getContent();
    }

    private List<ItemServizioGruppo> listServiziGruppiArchiviati(FiltroArchiviatiEnum archiviati) {
        ResponseEntity<PagedModelItemServizioGruppo> response = serviziController.listServiziGruppi(null, null, null, archiviati, null, 0, 100, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().getContent();
    }

    private boolean contieneServizio(List<ItemServizio> servizi, Servizio servizio) {
        return servizi.stream().anyMatch(s -> s.getIdServizio().equals(servizio.getIdServizio()));
    }

    private boolean contieneServizioGruppo(List<ItemServizioGruppo> content, UUID idServizio) {
        return content.stream().anyMatch(i -> TipoServizioGruppo.SERVIZIO.equals(i.getTipo()) && i.getId().equals(idServizio));
    }

    private boolean contieneGruppo(List<ItemServizioGruppo> content, UUID idGruppo) {
        return content.stream().anyMatch(i -> TipoServizioGruppo.GRUPPO.equals(i.getTipo()) && i.getId().equals(idGruppo));
    }

    @Test
    void testListServiziGruppiFruizioneESoggettoErogatore() {
        Dominio dominio = this.getDominio();

        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setSkipCollaudo(true);
        servizioCreate.setFruizione(true);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(dominio.getIdDominio());

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        Servizio servizio = serviziController.createServizio(servizioCreate).getBody();

        // Il gruppo deve contenere un servizio, altrimenti viene escluso dalla lista perche` vuoto
        serviziController.addGruppoServizio(servizio.getIdServizio(), responseGruppo.getBody().getIdGruppo());

        // La vista SERVIZI_GRUPPI e` mappata con @Subselect: senza flush esplicito le entita`
        // create in questo test non sono ancora visibili alla query sulla vista.
        this.entityManager.flush();
        this.entityManager.clear();

        ResponseEntity<PagedModelItemServizioGruppo> response = serviziController.listServiziGruppi(null, null, null, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        List<ItemServizioGruppo> content = response.getBody().getContent();

        // Elemento di tipo "servizio": fruizione e soggetto erogatore valorizzati come in listServizi
        ItemServizioGruppo itemServizio = content.stream()
                .filter(i -> TipoServizioGruppo.SERVIZIO.equals(i.getTipo()) && i.getId().equals(servizio.getIdServizio()))
                .findFirst().orElse(null);
        assertNotNull(itemServizio);
        assertEquals(Boolean.TRUE.equals(servizio.isFruizione()), itemServizio.isFruizione());
        assertNotNull(itemServizio.getSoggettoErogatore());
        assertEquals(servizio.getSoggettoErogatore().getIdSoggetto(), itemServizio.getSoggettoErogatore().getIdSoggetto());

        // Elementi di tipo "gruppo": i due campi non devono essere valorizzati
        List<ItemServizioGruppo> gruppi = content.stream()
                .filter(i -> TipoServizioGruppo.GRUPPO.equals(i.getTipo()))
                .collect(Collectors.toList());
        assertFalse(gruppi.isEmpty());
        gruppi.forEach(g -> {
            assertNull(g.isFruizione());
            assertNull(g.getSoggettoErogatore());
        });
    }

    @Autowired
    private Configurazione configurazione;

    private static final String UTENTE_SENZA_RUOLI = "utente_senza_ruoli_gruppi";

    // Utente abilitato senza ruolo applicativo, senza organizzazione e senza referenze: vede solo il ramo pubblico
    private void creaUtenteSenzaRuoli() {
        UtenteCreate utente = CommonUtils.getUtenteCreate();
        utente.setPrincipal(UTENTE_SENZA_RUOLI);
        utentiController.createUtente(utente);
    }

    private UUID creaServizio(String nome) {
        return creaServizio(nome, true);
    }

    private UUID creaServizio(String nome, boolean skipCollaudo) {
        return creaServizio(nome, skipCollaudo, null);
    }

    private UUID creaServizio(String nome, boolean skipCollaudo, List<String> tags) {
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setNome(nome);
        servizioCreate.setSkipCollaudo(skipCollaudo);
        servizioCreate.setTags(tags);
        servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
        servizioCreate.setIdDominio(this.idDominio);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        return serviziController.createServizio(servizioCreate).getBody().getIdServizio();
    }

    // Imposta direttamente stato, visibilita` e tipo del servizio, senza percorrere il workflow
    private void impostaServizio(UUID idServizio, String stato, org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA visibilita,
            org.govway.catalogo.core.orm.entity.TipoServizio tipo) {
        ServizioEntity entity = servizioService.find(idServizio).orElseThrow();
        entity.setStato(stato);
        entity.setVisibilita(visibilita);
        entity.setTipo(tipo);
        this.entityManager.flush();
    }

    private UUID creaGruppo(String nome, TipoServizio tipo, UUID padre) {
        GruppoCreate gruppoCreate = CommonUtils.getGruppoCreate();
        gruppoCreate.setNome(nome);
        gruppoCreate.setTipo(tipo);
        gruppoCreate.setPadre(padre);
        return gruppiController.createGruppo(gruppoCreate).getBody().getIdGruppo();
    }

    private void passaAUtenteSenzaRuoli() {
        // La vista SERVIZI_GRUPPI e` mappata con @Subselect: serve il flush per renderle visibili le modifiche
        this.entityManager.flush();
        this.entityManager.clear();
        CommonUtils.getSessionUtente(UTENTE_SENZA_RUOLI, securityContext, authentication, utenteService);
    }

    private List<UUID> idElementi(ResponseEntity<PagedModelItemServizioGruppo> response) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return response.getBody().getContent().stream().map(ItemServizioGruppo::getId).collect(Collectors.toList());
    }

    // Issue 373: un servizio pubblico in uno stato presente in servizio.stati_adesione_consentita ma non nella
    // lista storica (es. pubblicato_produzione_senza_collaudo) rendeva il gruppo visibile in elenco ma vuoto all'interno.
    @Test
    void testListServiziGruppiStatiAdesioneConsentitaDaConfigurazione() {
        List<String> statiOriginali = this.configurazione.getServizio().getStatiAdesioneConsentita();
        try {
            List<String> stati = new ArrayList<>(statiOriginali);
            stati.add("pubblicato_produzione_senza_collaudo");
            this.configurazione.getServizio().setStatiAdesioneConsentita(stati);

            this.getDominio();
            UUID idGruppo = responseGruppo.getBody().getIdGruppo();

            UUID idPubblico = creaServizio("servizio pubblico senza collaudo");
            UUID idPrivato = creaServizio("servizio privato");
            serviziController.addGruppoServizio(idPubblico, idGruppo);
            serviziController.addGruppoServizio(idPrivato, idGruppo);
            impostaServizio(idPubblico, "pubblicato_produzione_senza_collaudo", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.API);
            impostaServizio(idPrivato, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PRIVATO, org.govway.catalogo.core.orm.entity.TipoServizio.API);

            creaUtenteSenzaRuoli();
            passaAUtenteSenzaRuoli();

            // Il gruppo compare tra quelli di primo livello...
            List<UUID> primoLivello = idElementi(serviziController.listServiziGruppi(null, true, TipoServizio.API, null, null, 0, 10, null));
            assertTrue(primoLivello.contains(idGruppo));

            // ...e, aperto, mostra il solo servizio pubblico (quello privato resta invisibile all'utente senza ruoli)
            List<UUID> contenuto = idElementi(serviziController.listServiziGruppi(idGruppo, null, TipoServizio.API, null, null, 0, 10, null));
            assertEquals(List.of(idPubblico), contenuto);
        } finally {
            this.configurazione.getServizio().setStatiAdesioneConsentita(statiOriginali);
        }
    }

    // Le righe GRUPPO della vista hanno lo stato convenzionale 'pubblicato_produzione': non devono sparire se la
    // configurazione non lo include tra gli stati consentiti.
    @Test
    void testListServiziGruppiGruppoVisibileConStatiConfigurazioneSenzaPubblicatoProduzione() {
        List<String> statiOriginali = this.configurazione.getServizio().getStatiAdesioneConsentita();
        try {
            this.configurazione.getServizio().setStatiAdesioneConsentita(new ArrayList<>(List.of("pubblicato_collaudo")));

            this.getDominio();
            UUID idGruppo = responseGruppo.getBody().getIdGruppo();

            UUID idCollaudo = creaServizio("servizio pubblicato in collaudo");
            UUID idProduzione = creaServizio("servizio pubblicato in produzione");
            serviziController.addGruppoServizio(idCollaudo, idGruppo);
            serviziController.addGruppoServizio(idProduzione, idGruppo);
            impostaServizio(idCollaudo, "pubblicato_collaudo", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.API);
            impostaServizio(idProduzione, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.API);

            creaUtenteSenzaRuoli();
            passaAUtenteSenzaRuoli();

            List<UUID> primoLivello = idElementi(serviziController.listServiziGruppi(null, true, TipoServizio.API, null, null, 0, 10, null));
            assertTrue(primoLivello.contains(idGruppo));

            // Solo lo stato configurato rende visibile il servizio
            List<UUID> contenuto = idElementi(serviziController.listServiziGruppi(idGruppo, null, TipoServizio.API, null, null, 0, 10, null));
            assertEquals(List.of(idCollaudo), contenuto);
        } finally {
            this.configurazione.getServizio().setStatiAdesioneConsentita(statiOriginali);
        }
    }

    // Un gruppo API il cui unico contenuto visibile e` in un sottogruppo di tipo diverso non va restituito nel
    // catalogo API: aperto, risulterebbe vuoto perche` il sottogruppo e` escluso dal filtro sul tipo.
    @Test
    void testListServiziGruppiSottogruppoDiTipoDiversoNonRendeIlGruppoNonVuoto() {
        this.getDominio();
        UUID idGruppoApi = creaGruppo("gruppo api", TipoServizio.API, null);
        UUID idSottogruppoGenerico = creaGruppo("sottogruppo generico", TipoServizio.GENERICO, idGruppoApi);

        UUID idGenerico = creaServizio("servizio generico");
        impostaServizio(idGenerico, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.GENERICO);
        serviziController.addGruppoServizio(idGenerico, idSottogruppoGenerico);

        creaUtenteSenzaRuoli();
        this.entityManager.flush();
        this.entityManager.clear();

        // Gestore (idsServiziVisibili null): anche qui il tipo deve essere rispettato
        List<UUID> primoLivelloGestore = idElementi(serviziController.listServiziGruppi(null, true, TipoServizio.API, null, null, 0, 10, null));
        assertFalse(primoLivelloGestore.contains(idGruppoApi));

        passaAUtenteSenzaRuoli();

        List<UUID> primoLivello = idElementi(serviziController.listServiziGruppi(null, true, TipoServizio.API, null, null, 0, 10, null));
        assertFalse(primoLivello.contains(idGruppoApi));

        // Senza filtro sul tipo il gruppo resta visibile e il sottogruppo e` raggiungibile
        List<UUID> primoLivelloSenzaTipo = idElementi(serviziController.listServiziGruppi(null, true, null, null, null, 0, 10, null));
        assertTrue(primoLivelloSenzaTipo.contains(idGruppoApi));
        List<UUID> contenuto = idElementi(serviziController.listServiziGruppi(idGruppoApi, null, null, null, null, 0, 10, null));
        assertEquals(List.of(idSottogruppoGenerico), contenuto);
    }

    //TODO: ordinamento per versione non funzionante
    /*
    @Test
    void testListServiziSortedVersione() {
        this.getMultiServizi();

        List<String> sort = new ArrayList<>();
        sort.add("versione,asc");
        
        // Invocazione del metodo listServizi con filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
            null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, null, null, null, null, 0, 10, sort
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio filtrato sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        servizi.stream().forEach(s->{System.out.println(s.getNome());});
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_1)));
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_2)));
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_3)));
        //il primo elemento della lista deve essere il servizio con versione 1
        assertEquals(NOME_SERVIZIO_3, servizi.get(0).getNome(), "Ordinamento non rispettato!");
    }
  */  
    @Test
    void testListServiziSortedNameDesc() {
        this.getMultiServizi();

        List<String> sort = new ArrayList<>();
        sort.add("nome,desc");
        
        // Invocazione del metodo listServizi con filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
            null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, null, null, null, null, 0, 10, sort
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio filtrato sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_3)));
        // Verifica che il primo elemento sia quello che mi aspetto dall'ordinamento
        assertEquals(NOME_SERVIZIO_3, servizi.get(0).getNome());
    }
    
    @Test
    void testListServiziSortedNameAsc() {
        this.getMultiServizi();

        List<String> sort = new ArrayList<>();
        sort.add("nome,asc");
        
        // Invocazione del metodo listServizi con filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
            null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, null, null, null, null, 0, 10, sort
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio filtrato sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_3)));
        // Verifica che il primo elemento sia quello che mi aspetto dall'ordinamento
        assertEquals(NOME_SERVIZIO_1, servizi.get(0).getNome());
    }
    
    @Test
    void testListServiziMultiSorted() {
        this.getMultiServizi();

        List<String> sort = new ArrayList<>();
        sort.add("nome,asc");
        sort.add("dataCreazione,asc");
        sort.add("versione,desc");
        
        
        // Invocazione del metodo listServizi con filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
            null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, null, null, null, null, 0, 10, sort
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio filtrato sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(NOME_SERVIZIO_2)));
        // Verifica che il primo elemento sia quello che mi aspetto dall'ordinamento
        assertEquals(NOME_SERVIZIO_1, servizi.get(0).getNome());
    }
    
    @Test
    void testListServiziMultiPage() {
    	int numeroElementiPerPagina = 10;
    	int numeroTotaleDiElementi = 40;
        this.getMultiServizi(numeroTotaleDiElementi);
        for(int n = 0; n < (numeroTotaleDiElementi/numeroElementiPerPagina); n++) {
        	// Invocazione del metodo listServizi con filtri
            ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
                null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null, null, null, null, null, null, null, n, numeroElementiPerPagina, null
            );

            // Verifica del successo
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertFalse(response.getBody().getContent().isEmpty());
        }
    }
    
    @Test
    void testListServiziWithFilters() {
        Servizio servizio = this.getServizio();
        UUID idDominio = servizio.getDominio().getIdDominio();
        String nomeServizio = servizio.getNome();

        // Invocazione del metodo listServizi con filtri
        ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
            null, idDominio, null, null, null, null, null, null, null, null, null, false, false, null, null, null, nomeServizio, null, null, null, null, null, null, null, 0, 10, null
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il servizio filtrato sia presente nell'elenco
        List<ItemServizio> servizi = response.getBody().getContent();
        assertTrue(servizi.stream().anyMatch(s -> s.getNome().equals(nomeServizio)));
    }

    @Test
    void testListServiziInAttesaUnauthorized() {
        when(this.coreAuthorization.isAnounymous()).thenReturn(true);
        /*
         //TODO: controllare
        // Test per utente anonimo che richiede servizi in attesa
        Exception exception = assertThrows(BadRequestException.class, () -> {
            serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, true, false, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);
        });

        String expectedMessage = "Utente non registrato, impossibile recuperare servizi in attesa";
        assertTrue(exception.getMessage().contains(expectedMessage));
         */
    }

    @Test
    void testExportServiziSuccess() {
        Servizio servizio = this.getServizio();

        // Invocazione del metodo exportServizi senza filtri
        ResponseEntity<Resource> response = serviziController.exportServizi(
            null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null
        );

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getHeaders().get("Content-Disposition").get(0).contains("attachment; filename=servizi.csv"));
    }

    @Test
    void testExportServiziSoggettoErogatore() throws Exception {
        Dominio dominio = this.getDominio();
        String nomeReferenteDominio = createdSoggetto.getBody().getNome();

        // Ente erogatore distinto dal soggetto referente del dominio
        SoggettoCreate erogatoreCreate = new SoggettoCreate();
        erogatoreCreate.setNome("nome_soggetto_erogatore");
        erogatoreCreate.setIdOrganizzazione(this.idOrganizzazione);
        erogatoreCreate.setReferente(true);
        erogatoreCreate.setAderente(true);
        erogatoreCreate.setSkipCollaudo(true);
        ResponseEntity<Soggetto> erogatore = soggettiController.createSoggetto(erogatoreCreate);
        assertEquals(HttpStatus.OK, erogatore.getStatusCode());

        Servizio servizioErogazione = creaServizioConApi("servizio_export_erogazione", dominio.getIdDominio(),
                false, null, "api_export_erogazione").servizio();
        Servizio servizioFruizione = creaServizioConApi("servizio_export_fruizione", dominio.getIdDominio(),
                true, erogatore.getBody().getIdSoggetto(), "api_export_fruizione").servizio();

        // Il legame api-servizio e` scritto dal lato ApiEntity.servizi: la collection
        // ServizioEntity.api, gia` inizializzata in questa persistence context, non la vedrebbe.
        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = serviziController.exportServizi(
            null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Erogazione: l'erogatore è il soggetto referente del dominio
        assertEquals(nomeReferenteDominio, getColonnaCsv(csv, servizioErogazione, "Soggetto Erogatore"));

        // Fruizione: l'erogatore è l'ente erogatore del servizio, non il referente del dominio
        assertEquals("nome_soggetto_erogatore", getColonnaCsv(csv, servizioFruizione, "Soggetto Erogatore"));
    }

    @Test
    void testExportServiziNuoveColonne() throws Exception {
        Dominio dominio = this.getDominio();
        String nomeReferenteDominio = createdSoggetto.getBody().getNome();

        // Ente erogatore in un'organizzazione distinta da quella del referente del dominio
        OrganizzazioneCreate organizzazioneErogatore = CommonUtils.getOrganizzazioneCreate();
        organizzazioneErogatore.setNome("organizzazione_erogatore");
        ResponseEntity<Organizzazione> organizzazioneErogatoreCreata = organizzazioniController.createOrganizzazione(organizzazioneErogatore);
        assertEquals(HttpStatus.OK, organizzazioneErogatoreCreata.getStatusCode());

        SoggettoCreate erogatoreCreate = new SoggettoCreate();
        erogatoreCreate.setNome("nome_soggetto_erogatore");
        erogatoreCreate.setIdOrganizzazione(organizzazioneErogatoreCreata.getBody().getIdOrganizzazione());
        erogatoreCreate.setReferente(true);
        erogatoreCreate.setAderente(true);
        erogatoreCreate.setSkipCollaudo(true);
        ResponseEntity<Soggetto> erogatore = soggettiController.createSoggetto(erogatoreCreate);
        assertEquals(HttpStatus.OK, erogatore.getStatusCode());

        // Servizio in fruizione: ha sia erogatore (ente erogatore) sia fruitore (referente dominio)
        ServizioConApi creato = creaServizioConApi("servizio_export_colonne", dominio.getIdDominio(),
                true, erogatore.getBody().getIdSoggetto(), "api_export_colonne");
        Servizio servizio = creato.servizio();
        API api = creato.api();

        // Referente tecnico del servizio e referente del dominio, su utenti distinti dal gestore
        ReferenteCreate tecnicoServizio = new ReferenteCreate();
        tecnicoServizio.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        tecnicoServizio.setIdUtente(getIdUtente("cesare"));
        assertEquals(HttpStatus.OK,
                serviziController.createReferenteServizio(servizio.getIdServizio(), null, tecnicoServizio).getStatusCode());

        ReferenteCreate referenteDominio = new ReferenteCreate();
        referenteDominio.setTipo(TipoReferenteEnum.REFERENTE);
        referenteDominio.setIdUtente(getIdUtente("referente_dominio"));
        assertEquals(HttpStatus.OK,
                dominiController.createReferenteDominio(dominio.getIdDominio(), referenteDominio).getStatusCode());

        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = serviziController.exportServizi(
            null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Soggetti e dominio
        assertEquals("nome_soggetto_erogatore", getColonnaCsv(csv, servizio, "Soggetto Erogatore"));
        assertEquals(nomeReferenteDominio, getColonnaCsv(csv, servizio, "Soggetto Fruitore"));
        assertEquals(CommonUtils.NOME_DOMINIO, getColonnaCsv(csv, servizio, "Dominio"));

        // Organizzazioni dei soggetti, ciascuna subito dopo la colonna del proprio soggetto
        assertEquals("organizzazione_erogatore", getColonnaCsv(csv, servizio, "Organizzazione Erogatore"));
        assertEquals(CommonUtils.NOME_ORGANIZZAZIONE, getColonnaCsv(csv, servizio, "Organizzazione Fruitore"));
        List<String> headerSoggetti = parseCsv(csv).get(0);
        assertEquals(headerSoggetti.indexOf("Soggetto Erogatore") + 1, headerSoggetti.indexOf("Organizzazione Erogatore"));
        assertEquals(headerSoggetti.indexOf("Soggetto Fruitore") + 1, headerSoggetti.indexOf("Organizzazione Fruitore"));

        // Nome, versione e uuid su colonne distinte: la versione non è più incorporata nel nome
        assertEquals("servizio_export_colonne", getColonnaCsv(csv, servizio, "Servizio"));
        assertEquals(servizio.getVersione(), getColonnaCsv(csv, servizio, "Versione Servizio"));
        assertEquals(servizio.getIdServizio().toString(), getColonnaCsv(csv, servizio, "UUID Servizio"));
        assertEquals("api_export_colonne", getColonnaCsv(csv, servizio, "API"));
        assertEquals(String.valueOf(api.getVersione()), getColonnaCsv(csv, servizio, "Versione API"));
        assertEquals(api.getIdApi().toString(), getColonnaCsv(csv, servizio, "UUID API"));

        // Ruolo API: etichetta come nel frontend, subito dopo la tipologia
        assertEquals("Erogata dal soggetto aderente", getColonnaCsv(csv, servizio, "Ruolo API"));
        List<String> header = parseCsv(csv).get(0);
        assertEquals(header.indexOf("Tipologia API") + 1, header.indexOf("Ruolo API"));

        // Referenti: email aziendali, separate per tipo e per entità
        assertEquals("m.rossi@acme.inc", getColonnaCsv(csv, servizio, "Referenti Servizio"));
        assertEquals("cesare@acme.inc", getColonnaCsv(csv, servizio, "Referenti Tecnici Servizio"));
        assertEquals("refcme.inc", getColonnaCsv(csv, servizio, "Referenti Dominio"));
        assertEquals("", getColonnaCsv(csv, servizio, "Referenti Tecnici Dominio"));
    }

    @Test
    void testExportServiziSoggettoFruitoreVuotoPerErogazioni() throws Exception {
        Dominio dominio = this.getDominio();

        Servizio servizio = creaServizioConApi("servizio_export_erogazione", dominio.getIdDominio(),
                false, null, "api_export_erogazione").servizio();

        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = serviziController.exportServizi(
            null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Per un servizio in erogazione non esiste un fruitore interno: la colonna resta vuota
        assertEquals("", getColonnaCsv(csv, servizio, "Soggetto Fruitore"));
        assertEquals("", getColonnaCsv(csv, servizio, "Organizzazione Fruitore"));
        assertEquals(createdSoggetto.getBody().getNome(), getColonnaCsv(csv, servizio, "Soggetto Erogatore"));
        assertEquals(CommonUtils.NOME_ORGANIZZAZIONE, getColonnaCsv(csv, servizio, "Organizzazione Erogatore"));
    }

    @Test
    void testExportServiziColonnaIntermediato() throws Exception {
        Dominio dominio = this.getDominio();

        SoggettoCreate erogatoreCreate = new SoggettoCreate();
        erogatoreCreate.setNome("nome_soggetto_erogatore");
        erogatoreCreate.setIdOrganizzazione(this.idOrganizzazione);
        erogatoreCreate.setReferente(true);
        erogatoreCreate.setAderente(true);
        erogatoreCreate.setSkipCollaudo(true);
        ResponseEntity<Soggetto> erogatore = soggettiController.createSoggetto(erogatoreCreate);
        assertEquals(HttpStatus.OK, erogatore.getStatusCode());

        Servizio servizioErogazione = creaServizioConApi("servizio_export_erogazione", dominio.getIdDominio(),
                false, null, "api_export_erogazione").servizio();
        Servizio servizioFruizione = creaServizioConApi("servizio_export_fruizione", dominio.getIdDominio(),
                true, erogatore.getBody().getIdSoggetto(), "api_export_fruizione").servizio();

        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = serviziController.exportServizi(
            null, null, null, null, null, null, null, null, null, false, false, null, null, null, null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Intermediato riflette il flag fruizione del servizio
        assertEquals("No", getColonnaCsv(csv, servizioErogazione, "Intermediato"));
        assertEquals("Sì", getColonnaCsv(csv, servizioFruizione, "Intermediato"));
    }

    @Test
    void testExportServiziUrlInvocazionePerStato() throws Exception {
        Dominio dominio = this.getDominio();

        Servizio servizio = creaServizioConApi("servizio_export_url", dominio.getIdDominio(),
                false, null, "api_export_url").servizio();

        // stato -> {URL di collaudo attesa, URL di produzione attesa}
        java.util.Map<String, boolean[]> attese = new java.util.LinkedHashMap<>();
        attese.put("bozza", new boolean[] {true, false});
        attese.put("richiesto_collaudo", new boolean[] {true, false});
        attese.put("pubblicato_collaudo", new boolean[] {true, false});
        attese.put("richiesto_produzione", new boolean[] {true, true});
        attese.put("pubblicato_produzione", new boolean[] {true, true});
        attese.put("richiesto_produzione_senza_collaudo", new boolean[] {false, true});
        attese.put("pubblicato_produzione_senza_collaudo", new boolean[] {false, true});
        // L'archiviazione non indica l'ambiente di provenienza: entrambe le URL restano esposte
        attese.put("archiviato", new boolean[] {true, true});

        for(java.util.Map.Entry<String, boolean[]> attesa: attese.entrySet()) {
            String stato = attesa.getKey();
            this.entityManager.createQuery("UPDATE ServizioEntity s SET s.stato = :stato WHERE s.idServizio = :id")
                .setParameter("stato", stato)
                .setParameter("id", servizio.getIdServizio().toString())
                .executeUpdate();

            entityManager.flush();
            entityManager.clear();

            ResponseEntity<Resource> response = serviziController.exportServizi(
                null, null, null, null, null, null, FiltroArchiviatiEnum.INCLUDI, null, null, false, false, null, null, null, null, null
            );
            assertEquals(HttpStatus.OK, response.getStatusCode());

            String csv = new String(response.getBody().getContentAsByteArray());

            String urlCollaudo = getColonnaCsv(csv, servizio, "URL Invocazione (Coll)");
            String urlProduzione = getColonnaCsv(csv, servizio, "URL Invocazione (Prod)");
            assertEquals(attesa.getValue()[0], !urlCollaudo.isEmpty(), "URL di collaudo nello stato " + stato + ": " + urlCollaudo);
            assertEquals(attesa.getValue()[1], !urlProduzione.isEmpty(), "URL di produzione nello stato " + stato + ": " + urlProduzione);
        }
    }

    private record ServizioConApi(Servizio servizio, API api) {}

    private ServizioConApi creaServizioConApi(String nome, UUID idDominio, boolean fruizione,
            UUID idSoggettoErogatore, String nomeApi) {
        ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
        servizioCreate.setNome(nome);
        servizioCreate.setSkipCollaudo(true);
        servizioCreate.setIdDominio(idDominio);
        servizioCreate.setFruizione(fruizione);
        servizioCreate.setIdSoggettoErogatore(idSoggettoErogatore);

        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        servizioCreate.setReferenti(Arrays.asList(referente));

        ResponseEntity<Servizio> created = serviziController.createServizio(servizioCreate);
        assertEquals(HttpStatus.OK, created.getStatusCode());

        APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setNome(nomeApi);
        apiCreate.setIdServizio(created.getBody().getIdServizio());
        ResponseEntity<API> createdApi = apiController.createApi(apiCreate);
        assertEquals(HttpStatus.OK, createdApi.getStatusCode());

        return new ServizioConApi(created.getBody(), createdApi.getBody());
    }

    /**
     * Valore della colonna indicata, nella riga di CSV relativa al servizio indicato. La riga è
     * individuata tramite la colonna "UUID Servizio".
     */
    private String getColonnaCsv(String csv, Servizio servizio, String colonna) {
        List<List<String>> righe = parseCsv(csv);
        List<String> header = righe.get(0);

        int indiceUuid = header.indexOf("UUID Servizio");
        int indiceColonna = header.indexOf(colonna);
        assertTrue(indiceUuid >= 0 && indiceColonna >= 0, "Colonne non presenti nell'header: " + header);

        for(int i = 1; i < righe.size(); i++) {
            List<String> valori = righe.get(i);
            if(valori.size() > indiceUuid && valori.get(indiceUuid).equals(servizio.getIdServizio().toString())) {
                return valori.get(indiceColonna);
            }
        }

        fail("Servizio " + servizio.getIdServizio() + " non presente nel CSV: " + csv);
        return null;
    }

    /**
     * Parsing del CSV che tiene conto di virgole e newline all'interno dei valori quotati: le celle
     * dei referenti contengono più email separate da newline.
     */
    private List<List<String>> parseCsv(String csv) {
        List<List<String>> righe = new ArrayList<>();
        List<String> riga = new ArrayList<>();
        StringBuilder valore = new StringBuilder();
        boolean dentroQuote = false;

        for(int i = 0; i < csv.length(); i++) {
            char c = csv.charAt(i);

            if(dentroQuote) {
                if(c != '"') {
                    valore.append(c);
                } else if(i + 1 < csv.length() && csv.charAt(i + 1) == '"') {   // quote raddoppiato
                    valore.append('"');
                    i++;
                } else {
                    dentroQuote = false;
                }
            } else if(c == '"') {
                dentroQuote = true;
            } else if(c == ',') {
                riga.add(valore.toString());
                valore.setLength(0);
            } else if(c == '\n') {
                riga.add(valore.toString());
                righe.add(riga);
                riga = new ArrayList<>();
                valore.setLength(0);
            } else if(c != '\r') {
                valore.append(c);
            }
        }

        if(valore.length() > 0 || !riga.isEmpty()) {
            riga.add(valore.toString());
            righe.add(riga);
        }

        return righe;
    }

    private UUID getIdUtente(String principal) {
        return UUID.fromString(CommonUtils.getInfoProfilo(principal, utenteService).utente.getIdUtente());
    }

    @Test
    void testDeleteMessaggioServizioSuccess() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();

        MessaggioCreate messaggio = new MessaggioCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));
        ResponseEntity<ItemMessaggio> itemMessaggio = serviziController.createMessaggioServizio(idServizio, messaggio);
        UUID idMessaggio = itemMessaggio.getBody().getIdMessaggio();

        // Invocazione del metodo deleteMessaggioServizio
        ResponseEntity<Void> response = serviziController.deleteMessaggioServizio(idServizio, idMessaggio);

        // Verifica del successo
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    }

    @Test
    void testDeleteMessaggioServizioNotFound() {
        Servizio servizio = this.getServizio();
        UUID idServizio = servizio.getIdServizio();
        UUID idMessaggioNonEsistente = UUID.randomUUID();

        // Test per messaggio non trovato
        Exception exception = assertThrows(NotFoundException.class, () -> {
            serviziController.deleteMessaggioServizio(idServizio, idMessaggioNonEsistente);
        });

        assertTrue(exception.getMessage().contains("DOC.404"));  // Error code check
	}

	@Test
	public void testAddGruppoServizioAlreadyAssociated() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Associazione del gruppo al servizio
	    serviziController.addGruppoServizio(idServizio, idGruppo);

	    // Tentativo di ri-associare lo stesso gruppo
	    Exception exception = assertThrows(ConflictException.class, () -> {
	        serviziController.addGruppoServizio(idServizio, idGruppo);
	    });

        assertTrue(exception.getMessage().startsWith("GRP") || exception.getMessage().contains("409"));  // Error code check
	}

	@Test
	public void testAddGruppoServizioAuthorizationFailed() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.GENERICO);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Configura un utente senza autorizzazioni
	    CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

	    // Test per autorizzazione fallita
	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.addGruppoServizio(idServizio, idGruppo);
	    });
	}
	
	@Test
	public void testAddGruppoServizioUtenteAnonimo() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.GENERICO);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    this.tearDown();
	    
	    // Test per autorizzazione fallita
	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.addGruppoServizio(idServizio, idGruppo);
	    });
	}
	
	@Test
	public void testDeleteGruppoServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Associazione del gruppo al servizio
	    serviziController.addGruppoServizio(idServizio, idGruppo);

	    // Invocazione del metodo deleteGruppoServizio
	    ResponseEntity<Void> response = serviziController.deleteGruppoServizio(idServizio, idGruppo);

	    // Verifica del successo
	    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
	}

	@Test
	public void testDeleteGruppoServizioNotFound() {
	    // UUID del servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Test per servizio non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.deleteGruppoServizio(idServizioNonEsistente, idGruppo);
	    });
	}
	
	@Test
	public void testDeleteGruppoServizioGruppoNotFound() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // UUID del gruppo inesistente
	    UUID idGruppoNonEsistente = UUID.randomUUID();

	    // Test per gruppo non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.deleteGruppoServizio(idServizio, idGruppoNonEsistente);
	    });
	}

	@Test
	public void testDeleteGruppoServizioAuthorizationFailed() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Associazione del gruppo al servizio
	    serviziController.addGruppoServizio(idServizio, idGruppo);

	    // Configura un utente senza autorizzazioni
	    CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

	    // Test per autorizzazione fallita
	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.deleteGruppoServizio(idServizio, idGruppo);
	    });
	}
	
	@Test
	public void testDeleteGruppoServizioUtenteAnonimo() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Associazione del gruppo al servizio
	    serviziController.addGruppoServizio(idServizio, idGruppo);

	    this.tearDown();
	    
	    // Test per autorizzazione fallita
	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.deleteGruppoServizio(idServizio, idGruppo);
	    });
	}

	@Test
	public void testListGruppiServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di un gruppo
	    GruppoCreate gruppoCreate = new GruppoCreate();
	    gruppoCreate.setNome("Gruppo Test");
	    gruppoCreate.setTipo(TipoServizio.API);
	    ResponseEntity<Gruppo> gruppoResponse = gruppiController.createGruppo(gruppoCreate);
	    UUID idGruppo = gruppoResponse.getBody().getIdGruppo();

	    // Associazione del gruppo al servizio
	    serviziController.addGruppoServizio(idServizio, idGruppo);

	    // Invocazione del metodo listGruppiServizio
	    ResponseEntity<ListItemGruppo> response = serviziController.listGruppiServizio(idServizio);

	    // Verifica del successo
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    List<ItemGruppo> gruppi = response.getBody().getContent();
	    assertNotNull(gruppi);
	    assertFalse(gruppi.isEmpty());
	    assertEquals("Gruppo Test", gruppi.get(0).getNome());
	}

	@Test
	public void testListGruppiServizioNotFound() {
	    // UUID del servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Test per servizio non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.listGruppiServizio(idServizioNonEsistente);
	    });
	}

	@Test
	public void testGetGrantServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Invocazione del metodo getGrantServizio
	    ResponseEntity<Grant> response = serviziController.getGrantServizio(idServizio);

	    // Verifica del successo
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    Grant grant = response.getBody();
	    assertNotNull(grant);
	    assertNotNull(grant.getRuoli());
	    assertEquals(GrantType.SCRITTURA, grant.getIdentificativo());
	}
	
	@Test
	public void testGetGrantServizioNotFound() {
	    // UUID del servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Test per servizio non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.getGrantServizio(idServizioNonEsistente);
	    });
	}
	
	@Test
	public void testAddCategorieServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione delle categorie da associare
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");
	    
	    CategoriaCreate categoriaCreate2 = new CategoriaCreate();
	    categoriaCreate2.setNome("xyz2");
	    categoriaCreate2.setDescrizione("descrizione xyz2");
	    
	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    ResponseEntity<Categoria> responseCategoria2 = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate2);
	    UUID idCategoria1 = responseCategoria.getBody().getIdCategoria();
	    UUID idCategoria2 = responseCategoria2.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria1, idCategoria2));
	    
	    
	    
	    // Invocazione del metodo addCategorieServizio
	    ResponseEntity<ListItemCategoria> response = serviziController.addCategorieServizio(idServizio, categorieCreate);

	    // Verifica del successo
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    ListItemCategoria model = response.getBody();
	    assertNotNull(model);
	    assertEquals(2, model.getContent().size()); // Verifica che entrambe le categorie siano state aggiunte
	}

	@Test
	public void testAddCategorieServizioNotFound() {
	    // UUID del servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Creazione delle categorie da associare
	    UUID idCategoria = UUID.randomUUID();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria));

	    // Test per servizio non trovato
	    Exception exception = assertThrows(NotFoundException.class, () -> {
	        serviziController.addCategorieServizio(idServizioNonEsistente, categorieCreate);
	    });

        assertTrue(exception.getMessage().startsWith("SRV"));  // Error code check
	}

	@Test
	public void testAddCategorieServizioCategoriaNotFound() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // UUID di una categoria inesistente
	    UUID idCategoriaNonEsistente = UUID.randomUUID();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoriaNonEsistente));

	    // Test per categoria non trovata
	    Exception exception = assertThrows(NotFoundException.class, () -> {
	        serviziController.addCategorieServizio(idServizio, categorieCreate);
	    });

        assertTrue(exception.getMessage().startsWith("CAT") || exception.getMessage().startsWith("TAX"));  // Error code check
	}

	@Test
	public void testAddCategorieServizioCategoriaNonFoglia() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione delle categorie da associare
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");
	    
	    CategoriaFiglioCreate categoriaFiglioCreate = new CategoriaFiglioCreate();
	    categoriaFiglioCreate.setNome("categoria figlio");
	    categoriaFiglioCreate.setDescrizione("descrizione categoria figlio");
	    
	    categoriaCreate.setFigli(List.of(categoriaFiglioCreate));
	    
	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    // UUID di una categoria non foglia
	    UUID idCategoriaNonFoglia = responseCategoria.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoriaNonFoglia));
	    /*
	    //TODO:
	    // Test per categoria non foglia
	    Exception exception = assertThrows(ConflictException.class, () -> {
	        serviziController.addCategorieServizio(idServizio, categorieCreate);
	    });

	    String expectedMessage = "Impossibile associare la Categoria";
	    assertTrue(exception.getMessage().contains(expectedMessage));
	     */
	}

	@Test
	public void testAddCategorieServizioCategoriaGiaAssociata() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione delle categorie da associare
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");
	    
	    CategoriaCreate categoriaCreate2 = new CategoriaCreate();
	    categoriaCreate2.setNome("xyz2");
	    categoriaCreate2.setDescrizione("descrizione xyz2");
	    
	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    ResponseEntity<Categoria> responseCategoria2 = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate2);
	    UUID idCategoria1 = responseCategoria.getBody().getIdCategoria();
	    UUID idCategoria2 = responseCategoria2.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria1, idCategoria2));

	    // Aggiunta della categoria al servizio una prima volta
	    ResponseEntity<ListItemCategoria> response = serviziController.addCategorieServizio(idServizio, categorieCreate);

	    // Test per categoria già associata
	    Exception exception = assertThrows(ConflictException.class, () -> {
	        serviziController.addCategorieServizio(idServizio, categorieCreate);
	    });
	    //System.out.println(idCategoria1);
	    //System.out.println(idCategoria2);
	    //System.out.println(exception.getMessage());
        assertTrue(exception.getMessage().startsWith("CAT") || exception.getMessage().contains("409"));  // Error code check
	}

	@Test
	public void testDeleteCategoriaServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di una categoria e associazione al servizio
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");
	    
	    CategoriaCreate categoriaCreate2 = new CategoriaCreate();
	    categoriaCreate2.setNome("xyz2");
	    categoriaCreate2.setDescrizione("descrizione xyz2");
	    
	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    ResponseEntity<Categoria> responseCategoria2 = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate2);
	    UUID idCategoria1 = responseCategoria.getBody().getIdCategoria();
	    UUID idCategoria2 = responseCategoria2.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria1, idCategoria2));

	    serviziController.addCategorieServizio(idServizio, categorieCreate);

	    // Invocazione del metodo deleteCategoriaServizio
	    ResponseEntity<Void> response = serviziController.deleteCategoriaServizio(idServizio, idCategoria2);

	    // Verifica del successo
	    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
	}

	@Test
	public void testDeleteCategoriaServizioServizioNotFound() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di una categoria
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");

	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    UUID idCategoria = responseCategoria.getBody().getIdCategoria();

	    // UUID del servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Test per servizio non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.deleteCategoriaServizio(idServizioNonEsistente, idCategoria);
	    });
	}

	@Test
	public void testDeleteCategoriaServizioCategoriaNotFound() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // UUID di una categoria inesistente
	    UUID idCategoriaNonEsistente = UUID.randomUUID();

	    // Test per categoria non trovata
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.deleteCategoriaServizio(idServizio, idCategoriaNonEsistente);
	    });
	}

	@Test
	public void testDeleteCategoriaServizioAuthorizationFailed() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di una categoria e associazione al servizio
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");

	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    UUID idCategoria = responseCategoria.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria));

	    serviziController.addCategorieServizio(idServizio, categorieCreate);
	    //serviziController.deleteCategoriaServizio(idServizio, idCategoria);
	    // Configura un InfoProfilo senza il ruolo richiesto
	    CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

	    // Test per autorizzazione fallita
	    Exception exception = assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.deleteCategoriaServizio(idServizio, idCategoria);
	    });
	}
	
	@Test
	public void testDeleteCategoriaServizioUtenteAnonimo() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di una categoria e associazione al servizio
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");

	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    UUID idCategoria = responseCategoria.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria));

	    serviziController.addCategorieServizio(idServizio, categorieCreate);
	    
	    this.tearDown();
	    
	    // Test per autorizzazione fallita
	    Exception exception = assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.deleteCategoriaServizio(idServizio, idCategoria);
	    });
	}
	
	@Test
	public void testListCategorieServizioSuccess() {
	    // Creazione del servizio tramite getServizio
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Creazione di una categoria e associazione al servizio
	    TassonomiaCreate tassonomiaCreate = CommonUtils.getTassonomiaCreate();
	    ResponseEntity<Tassonomia> responseTassonomia = tassonomieController.createTassonomia(tassonomiaCreate);
	    assertEquals(HttpStatus.OK, responseTassonomia.getStatusCode());

	    UUID idTassonomia = responseTassonomia.getBody().getIdTassonomia();

	    CategoriaCreate categoriaCreate = new CategoriaCreate();
	    categoriaCreate.setNome("xyz");
	    categoriaCreate.setDescrizione("descrizione xyz");

	    CategoriaCreate categoriaCreate2 = new CategoriaCreate();
	    categoriaCreate2.setNome("abc");
	    categoriaCreate2.setDescrizione("descrizione abc");

	    ResponseEntity<Categoria> responseCategoria = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate);
	    ResponseEntity<Categoria> responseCategoria2 = tassonomieController.createTassonomiaCategoria(idTassonomia, categoriaCreate2);
	    UUID idCategoria1 = responseCategoria.getBody().getIdCategoria();
	    UUID idCategoria2 = responseCategoria2.getBody().getIdCategoria();

	    CategorieCreate categorieCreate = new CategorieCreate();
	    categorieCreate.setCategorie(List.of(idCategoria1, idCategoria2));

	    serviziController.addCategorieServizio(idServizio, categorieCreate);

	    // Invocazione del metodo listCategorieServizio
	    ResponseEntity<ListItemCategoria> response = serviziController.listCategorieServizio(idServizio);

	    // Verifica del successo
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    assertNotNull(response.getBody());
	    assertEquals(2, response.getBody().getContent().size());
	}

	@Test
	public void testListCategorieServizioNotFound() {
	    // UUID di un servizio inesistente
	    UUID idServizioNonEsistente = UUID.randomUUID();

	    // Test per servizio non trovato
	    assertThrows(NotFoundException.class, () -> {
	        serviziController.listCategorieServizio(idServizioNonEsistente);
	    });
	}

	@Test
	public void testListCategorieServizioNoCategories() {
	    // Creazione del servizio tramite getServizio senza aggiungere categorie
	    Servizio servizio = this.getServizio();
	    UUID idServizio = servizio.getIdServizio();

	    // Invocazione del metodo listCategorieServizio
	    ResponseEntity<ListItemCategoria> response = serviziController.listCategorieServizio(idServizio);

	    // Verifica che non ci siano categorie associate
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    assertNotNull(response.getBody());
	    assertTrue(response.getBody().getContent().isEmpty());
	}

	@Test
	void testListComunicazioniServizio_Success() {
		Servizio servizio = this.getServizio();

		MessaggioCreate messaggio = new MessaggioCreate();
        messaggio.setTesto("Testo del messaggio");
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO));

        serviziController.createMessaggioServizio(servizio.getIdServizio(), messaggio);
        entityManager.flush();
        entityManager.clear();
	    UUID idServizio = servizio.getIdServizio();
	    Integer page = 0;
	    Integer size = 10;
	    List<String> sort = Arrays.asList("data,desc");

	    ResponseEntity<PagedModelItemComunicazione> response = serviziController.listComunicazioniServizio(idServizio, page, size, sort);

	    assertNotNull(response);
	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    assertNotNull(response.getBody());
	    assertNotNull(response.getBody().getContent());
	    assertTrue(response.getBody().getContent().size() > 0);
	}

	/**
	 * Issue 423: storico dei cambi di stato dal piu` recente, con la creazione come ultimo elemento
	 * (senza stato precedente). Lo stato precedente dell'ultimo cambio di una pagina e` ricavato anche
	 * quando il cambio che lo precede sta nella pagina successiva.
	 */
	@Test
	void testListStoricoStatiServizio() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();
		this.archivia(idServizio);
		StatoUpdate statoUpdate = new StatoUpdate();
		statoUpdate.setStato(STATO_INIZIALE);
		serviziController.updateStatoServizio(idServizio, statoUpdate, null);
		entityManager.flush();
		entityManager.clear();

		ResponseEntity<PagedModelItemStoricoStato> response = serviziController.listStoricoStatiServizio(idServizio, 0, 20);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		List<ItemStoricoStato> storico = response.getBody().getContent();
		assertEquals(3, storico.size());
		assertStoricoStato(storico.get(0), STATO_ARCHIVIATO, STATO_INIZIALE);
		assertStoricoStato(storico.get(1), STATO_INIZIALE, STATO_ARCHIVIATO);
		assertStoricoStato(storico.get(2), null, STATO_INIZIALE);
		assertEquals(3L, response.getBody().getPage().getTotalElements());
		assertEquals(1L, response.getBody().getPage().getTotalPages());

		// una pagina per elemento: lo stato precedente arriva dal cambio della pagina successiva
		for(int page = 0; page < 3; page++) {
			ResponseEntity<PagedModelItemStoricoStato> pagina = serviziController.listStoricoStatiServizio(idServizio, page, 1);
			assertEquals(1, pagina.getBody().getContent().size());
			assertEquals(storico.get(page).getStato(), pagina.getBody().getContent().get(0).getStato());
			assertEquals(storico.get(page).getStatoPrecedente(), pagina.getBody().getContent().get(0).getStatoPrecedente());
			assertEquals(3L, pagina.getBody().getPage().getTotalPages());
		}

		// la creazione da sola nell'ultima pagina
		ResponseEntity<PagedModelItemStoricoStato> ultima = serviziController.listStoricoStatiServizio(idServizio, 1, 2);
		assertEquals(1, ultima.getBody().getContent().size());
		assertStoricoStato(ultima.getBody().getContent().get(0), null, STATO_INIZIALE);
		assertEquals(2L, ultima.getBody().getPage().getTotalPages());

		// oltre l'ultima pagina
		assertTrue(serviziController.listStoricoStatiServizio(idServizio, 3, 1).getBody().getContent().isEmpty());
	}

	@Test
	void testListStoricoStatiServizioSoloCreazione() {
		Servizio servizio = this.getServizio();

		ResponseEntity<PagedModelItemStoricoStato> response = serviziController.listStoricoStatiServizio(servizio.getIdServizio(), 0, 20);

		assertEquals(1, response.getBody().getContent().size());
		assertStoricoStato(response.getBody().getContent().get(0), null, STATO_INIZIALE);
		assertEquals(1L, response.getBody().getPage().getTotalElements());
	}

	@Test
	void testListStoricoStatiServizioPaginazioneNonValida() {
		UUID idServizio = this.getServizio().getIdServizio();

		assertThrows(BadRequestException.class, () -> serviziController.listStoricoStatiServizio(idServizio, 0, 0));
		assertThrows(BadRequestException.class, () -> serviziController.listStoricoStatiServizio(idServizio, -1, 10));
	}

	@Test
	void testListStoricoStatiServizioNotFound() {
		UUID idServizioNonEsistente = UUID.randomUUID();

		assertThrows(NotFoundException.class, () -> serviziController.listStoricoStatiServizio(idServizioNonEsistente, 0, 20));
	}

	private void assertStoricoStato(ItemStoricoStato item, String statoPrecedente, String stato) {
		assertEquals(statoPrecedente, item.getStatoPrecedente());
		assertEquals(stato, item.getStato());
		assertNotNull(item.getData());
		assertNotNull(item.getUtente());
	}
	
	@Test
	void testListComponentiPackageSuccess() {
		Servizio servizio = this.getServizio();
	    UUID idPackage = servizio.getIdServizio();
	    Pageable pageable = PageRequest.of(0, 10, Sort.by(Order.asc("nome"), Order.asc("versione")));

	    ResponseEntity<PagedModelComponente> response = serviziController.listComponentiPackage(idPackage, pageable);

	    assertEquals(HttpStatus.OK, response.getStatusCode());
	    assertNotNull(response.getBody());
	    assertNotNull(response.getBody().getContent());
	}

	@Test
	void testListComponentiPackageNotFound() {
	    UUID idPackageNonEsistente = UUID.randomUUID();
	    Pageable pageable = PageRequest.of(0, 10);

	    Exception exception = assertThrows(NotFoundException.class, () -> {
	        serviziController.listComponentiPackage(idPackageNonEsistente, pageable);
	    });
        assertTrue(exception.getMessage().contains("SRV.404"));  // Error code check
	}

	@Test
	void testListComponentiPackageAuthorizationFailed() {
	    UUID idPackage = UUID.randomUUID();
	    Pageable pageable = PageRequest.of(0, 10);

	    CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.listComponentiPackage(idPackage, pageable);
	    });
	}

	@Test
	void testListComponentiPackageUtenteAnonimo() {
	    UUID idPackage = UUID.randomUUID();
	    Pageable pageable = PageRequest.of(0, 10);

	    this.tearDown();

	    assertThrows(NotAuthorizedException.class, () -> {
	        serviziController.listComponentiPackage(idPackage, pageable);
	    });
	}

	@Test
	void testDeleteComponentePackageSuccess() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();
		
		
		OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
		organizzazione.setNome("Altro nome Organizzazione");
    	organizzazione.setIntermediata(false);

    	response = organizzazioniController.createOrganizzazione(organizzazione);
    	this.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
 
    	DominioCreate dominio = CommonUtils.getDominioCreate();
    	dominio.setNome("Altro dominio per package");
    	dominio.setSkipCollaudo(true);

    	dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
    	ResponseEntity<Dominio> createdDominio = dominiController.createDominio(dominio);

    	ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	servizioCreate.setNome("Altro servizio package");
    	servizioCreate.setPackage(true);
    	servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

    	servizioCreate.setIdDominio(createdDominio.getBody().getIdDominio());

    	List<ReferenteCreate> referenti = new ArrayList<>();

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	referente.setIdUtente(ID_UTENTE_GESTORE);
    	referenti.add(referente);

    	servizioCreate.setReferenti(referenti);

    	ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);

	    UUID idPackage = createdServizio.getBody().getIdServizio();
	    
	    serviziController.associaComponentePackage(idPackage, idServizio);
	    ResponseEntity<Void> response = serviziController.deleteComponentePackage(idPackage, idServizio);
	    
	    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
	}
	
	@Test
	void testDeleteComponentePackageAssociazioneNotFound() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();
		
	    UUID idPackage = idServizio;
	    
	    Exception exception = assertThrows(NotFoundException.class, () -> {
	    	serviziController.deleteComponentePackage(idPackage, idPackage);
	    });
	    assertTrue(exception.getMessage().contains("SRV"));  // Error code check
	}
	
	@Test
	void testAssociaComponentePackageNotFound2() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

	    UUID idPackage = UUID.randomUUID();


	    Exception exception = assertThrows(NotFoundException.class, () -> {
	    	serviziController.associaComponentePackage(idPackage, idServizio);
	    });

        assertTrue(exception.getMessage().contains("SRV"));  // Error code check
	}

	@Test
	void testCreateMessaggioServizioWithTargetPubblica() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

		MessaggioCreate messaggio = new MessaggioCreate();
		messaggio.setOggetto("Test Target Pubblica");
		messaggio.setTesto("Messaggio con target pubblica");
		// Tutti i target = comportamento "pubblica"
		messaggio.setTarget(Arrays.asList(
			TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO,
			TargetComunicazioneServizioEnum.REFERENTI_DOMINIO,
			TargetComunicazioneServizioEnum.RICHIEDENTE,
			TargetComunicazioneServizioEnum.ADERENTI
		));
		messaggio.setIncludiTecnici(true);

		ResponseEntity<ItemMessaggio> response = serviziController.createMessaggioServizio(idServizio, messaggio);

		assertNotNull(response.getBody());
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Test Target Pubblica", response.getBody().getOggetto());
	}

	@Test
	void testCreateMessaggioServizioWithTargetSoloReferenti() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

		MessaggioCreate messaggio = new MessaggioCreate();
		messaggio.setOggetto("Test Target Solo Referenti");
		messaggio.setTesto("Messaggio con target solo referenti");
		// Solo referenti = referenti servizio, dominio, richiedente
		messaggio.setTarget(Arrays.asList(
			TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO,
			TargetComunicazioneServizioEnum.REFERENTI_DOMINIO,
			TargetComunicazioneServizioEnum.RICHIEDENTE
		));
		messaggio.setIncludiTecnici(true);

		ResponseEntity<ItemMessaggio> response = serviziController.createMessaggioServizio(idServizio, messaggio);

		assertNotNull(response.getBody());
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Test Target Solo Referenti", response.getBody().getOggetto());
	}

	@Test
	void testCreateMessaggioServizioWithTargetSoloAderenti() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

		MessaggioCreate messaggio = new MessaggioCreate();
		messaggio.setOggetto("Test Target Solo Aderenti");
		messaggio.setTesto("Messaggio con target solo aderenti");
		// Solo aderenti
		messaggio.setTarget(Arrays.asList(TargetComunicazioneServizioEnum.ADERENTI));
		messaggio.setIncludiTecnici(false);

		ResponseEntity<ItemMessaggio> response = serviziController.createMessaggioServizio(idServizio, messaggio);

		assertNotNull(response.getBody());
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Test Target Solo Aderenti", response.getBody().getOggetto());
	}

	@Test
	void testCreateMessaggioServizioWithTargetSoloReferentiSenzaTecnici() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

		MessaggioCreate messaggio = new MessaggioCreate();
		messaggio.setOggetto("Test Solo Referenti Senza Tecnici");
		messaggio.setTesto("Messaggio con target solo referenti senza tecnici");
		// Solo referenti = referenti servizio, dominio, richiedente
		messaggio.setTarget(Arrays.asList(
			TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO,
			TargetComunicazioneServizioEnum.REFERENTI_DOMINIO,
			TargetComunicazioneServizioEnum.RICHIEDENTE
		));
		messaggio.setIncludiTecnici(false);

		ResponseEntity<ItemMessaggio> response = serviziController.createMessaggioServizio(idServizio, messaggio);

		assertNotNull(response.getBody());
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Test Solo Referenti Senza Tecnici", response.getBody().getOggetto());
	}

	@Test
	void testCreateMessaggioServizioWithTargetDefault() {
		Servizio servizio = this.getServizio();
		UUID idServizio = servizio.getIdServizio();

		// Messaggio con tutti i target specificati esplicitamente
		MessaggioCreate messaggio = new MessaggioCreate();
		messaggio.setOggetto("Test Target Default");
		messaggio.setTesto("Messaggio con tutti i target specificati esplicitamente");
		messaggio.setTarget(Arrays.asList(
			TargetComunicazioneServizioEnum.REFERENTI_SERVIZIO,
			TargetComunicazioneServizioEnum.REFERENTI_DOMINIO,
			TargetComunicazioneServizioEnum.RICHIEDENTE,
			TargetComunicazioneServizioEnum.ADERENTI
		));

		ResponseEntity<ItemMessaggio> response = serviziController.createMessaggioServizio(idServizio, messaggio);

		assertNotNull(response.getBody());
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Test Target Default", response.getBody().getOggetto());
	}

	@Test
	void testListServiziWithInvalidProfiloFilter() {
		// Test che verifica che un profilo non valido restituisce BadRequest
		List<String> profiloNonValido = Arrays.asList("PROFILO_INESISTENTE");

		assertThrows(BadRequestException.class, () -> {
			serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, profiloNonValido, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);
		});
	}

	@Test
	void testListServiziWithValidProfiloFilterNoResults() {
		// Test con profilo valido ma nessun servizio ha API con quel profilo
		// Dovrebbe restituire una lista vuota senza errori
		List<String> profiloValido = Arrays.asList("MODI_P1");

		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, profiloValido, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
		// La lista può essere vuota se non ci sono servizi con API associate a quel profilo
	}

	@Test
	void testListServiziWithMultipleValidProfiliFilter() {
		// Test con più profili validi (logica OR)
		List<String> profiliValidi = Arrays.asList("MODI_P1", "INTERNO_HTTPS");

		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, profiliValidi, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
	}

	/**
	 * Issue 500: il filtro per profilo e` una EXISTS e non un join per profilo. Il servizio
	 * compare una sola volta (anche nel conteggio della paginazione) quando piu` API e piu`
	 * tipi di autenticazione soddisfano piu` profili selezionati, e la semantica resta in OR.
	 */
	@Test
	void testListServiziFiltroProfiliMultipliSenzaDuplicati() {
		this.getDominio();
		UUID idServizioProfili = creaServizio("servizio_profili");
		creaApiConProfili(idServizioProfili, "API_PROFILI_1", "MODI_P1", "INTERNO_HTTPS");
		creaApiConProfili(idServizioProfili, "API_PROFILI_2", "MODI_P1", "INTERNO_HTTP_BASIC");
		UUID idServizioP3 = creaServizio("servizio_p3");
		creaApiConProfili(idServizioP3, "API_P3", "MODI_P3");
		creaServizio("servizio_senza_api");
		this.entityManager.flush();
		this.entityManager.clear();

		PagedModelItemServizio tutti = listServiziPerProfilo(List.of("MODI_P1", "MODI_P2", "INTERNO_HTTPS", "INTERNO_HTTP_BASIC"));
		assertEquals(List.of(idServizioProfili), tutti.getContent().stream().map(ItemServizio::getIdServizio).toList());
		assertEquals(1L, tutti.getPage().getTotalElements());

		PagedModelItemServizio inOr = listServiziPerProfilo(List.of("MODI_P3", "INTERNO_HTTPS"));
		assertEquals(Set.of(idServizioProfili, idServizioP3), inOr.getContent().stream().map(ItemServizio::getIdServizio).collect(Collectors.toSet()));
		assertEquals(2L, inOr.getPage().getTotalElements());

		assertTrue(listServiziPerProfilo(List.of("MODI_P2")).getContent().isEmpty());
	}

	/**
	 * Issue 500: il filtro per tag (una EXISTS per tag) mantiene la semantica in AND.
	 */
	@Test
	void testListServiziFiltroTagInAnd() {
		this.getDominio();
		UUID idServizioDueTag = creaServizio("servizio_due_tag", true, List.of("tag_a", "tag_b"));
		UUID idServizioUnTag = creaServizio("servizio_un_tag", true, List.of("tag_a"));
		this.entityManager.flush();
		this.entityManager.clear();

		PagedModelItemServizio entrambi = listServiziPerTag(List.of("tag_a", "tag_b"));
		assertEquals(List.of(idServizioDueTag), entrambi.getContent().stream().map(ItemServizio::getIdServizio).toList());
		assertEquals(1L, entrambi.getPage().getTotalElements());

		PagedModelItemServizio soloA = listServiziPerTag(List.of("tag_a"));
		assertEquals(Set.of(idServizioDueTag, idServizioUnTag), soloA.getContent().stream().map(ItemServizio::getIdServizio).collect(Collectors.toSet()));
		assertEquals(2L, soloA.getPage().getTotalElements());

		assertTrue(listServiziPerTag(List.of("tag_inesistente")).getContent().isEmpty());
	}

	/**
	 * Issue 500: le query JPA hanno un timeout di default (db.query.timeout_secondi, 300 secondi),
	 * cosi` il driver annulla sul database una query che non termina.
	 */
	@Test
	void testQueryTimeoutDiDefault() {
		Object timeout = this.entityManager.createQuery("select s from ServizioEntity s")
				.getHints().get(org.hibernate.jpa.SpecHints.HINT_SPEC_QUERY_TIMEOUT);
		assertEquals(300000, timeout);
	}

	private void creaApiConProfili(UUID idServizio, String nomeApi, String... profili) {
		APICreate apiCreate = CommonUtils.getAPICreate();
		apiCreate.setNome(nomeApi);
		apiCreate.setIdServizio(idServizio);
		apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
		APIDatiAmbienteCreate collaudo = new APIDatiAmbienteCreate();
		collaudo.setProtocollo(ProtocolloEnum.REST);
		apiCreate.setConfigurazioneCollaudo(collaudo);
		List<AuthTypeApiResource> authTypes = new ArrayList<>();
		for(int i = 0; i < profili.length; i++) {
			AuthTypeApiResource authType = new AuthTypeApiResource();
			authType.setProfilo(profili[i]);
			authType.setResources(List.of("risorsa" + i));
			authTypes.add(authType);
		}
		apiCreate.setGruppiAuthType(authTypes);
		assertEquals(HttpStatus.OK, apiController.createApi(apiCreate).getStatusCode());
	}

	private PagedModelItemServizio listServiziPerProfilo(List<String> profili) {
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, profili, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		return response.getBody();
	}

	private PagedModelItemServizio listServiziPerTag(List<String> tags) {
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, tags, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		return response.getBody();
	}

	@Test
	void testListServiziWithMixedValidAndInvalidProfiloFilter() {
		// Test con mix di profili validi e non validi - dovrebbe fallire
		List<String> profiloMisto = Arrays.asList("MODI_P1", "PROFILO_INESISTENTE");

		assertThrows(BadRequestException.class, () -> {
			serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, profiloMisto, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 10, null);
		});
	}

	@Test
	void testListServiziDashboardFilterAnonimo() {
		// Test che verifica che un utente anonimo non può usare il filtro dashboard
		when(this.coreAuthorization.isAnounymous()).thenReturn(true);
		/*
		 //TODO: controllare - il mock coreAuthorization non è iniettato nel controller
		assertThrows(BadRequestException.class, () -> {
			serviziController.listServizi(null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, null, null, null, null, null, null, null, 0, 10, null);
		});
		 */
	}

	@Test
	void testListServiziDashboardFilterAdmin() {
		// Test con utente admin e filtro dashboard
		when(this.coreAuthorization.isAnounymous()).thenReturn(false);
		when(this.coreAuthorization.isAdmin()).thenReturn(true);

		// Dovrebbe ritornare OK anche se non ci sono servizi negli stati configurati
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
	}

	@Test
	void testListServiziDashboardFilterCoordinatore() {
		// Test con utente coordinatore e filtro dashboard
		when(this.coreAuthorization.isAnounymous()).thenReturn(false);
		when(this.coreAuthorization.isAdmin()).thenReturn(false);
		when(this.coreAuthorization.isCoordinatore()).thenReturn(true);

		// Dovrebbe ritornare OK anche se non ci sono servizi negli stati configurati
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
	}

	@Test
	void testListServiziDashboardFilterFalse() {
		// Test con dashboard=false, dovrebbe comportarsi come la ricerca normale
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, null, null, null, null, false, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
	}

	@Test
	void testListServiziDashboardReferenteVedeBozza() {
		// RIPRODUZIONE: un referente (esplicito) di servizio deve vedere in dashboard
		// i propri servizi in stato bozza (stato iniziale del workflow).

		// 1) Creo un servizio (resta in bozza) con un referente NON gestore
		final String PRINCIPAL_REFERENTE = "utente_referente__servizio";
		UUID idReferente = UUID.fromString(CommonUtils.getInfoProfilo(PRINCIPAL_REFERENTE, utenteService).utente.getIdUtente());

		Dominio dominio = this.getDominio();

		// Policy 2.4.0: il referente deve essere associato all'organizzazione del servizio
		UtenteUpdate upReferente = new UtenteUpdate();
		upReferente.setPrincipal(PRINCIPAL_REFERENTE);
		CommonUtils.setOrganizzazione(upReferente, this.idOrganizzazione);
		upReferente.setStato(StatoUtenteEnum.ABILITATO);
		upReferente.setEmailAziendale("mail@aziendale.it");
		upReferente.setTelefonoAziendale("+39 0000000");
		upReferente.setNome("referente");
		upReferente.setCognome("servizio");
		upReferente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
		utentiController.updateUtente(idReferente, upReferente);

		ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
		servizioCreate.setSkipCollaudo(true);
		servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
		servizioCreate.setIdDominio(dominio.getIdDominio());

		ReferenteCreate referente = new ReferenteCreate();
		referente.setTipo(TipoReferenteEnum.REFERENTE);
		referente.setIdUtente(idReferente);
		servizioCreate.setReferenti(new ArrayList<>(List.of(referente)));

		Servizio servizio = serviziController.createServizio(servizioCreate).getBody();
		assertEquals("bozza", servizio.getStato());

		// 2) Passo la sessione al referente (non admin / non coordinatore)
		CommonUtils.getSessionUtente(PRINCIPAL_REFERENTE, securityContext, authentication, utenteService);

		// 3) Chiamo la dashboard
		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());

		// 4) Il servizio in bozza del referente deve essere presente
		boolean trovato = response.getBody().getContent().stream()
			.anyMatch(s -> s.getIdServizio().equals(servizio.getIdServizio()));
		assertTrue(trovato, "Il referente dovrebbe vedere in dashboard il proprio servizio in bozza");
	}

	@Test
	void testListServiziDashboardGestoreReferenteVedeBozza() {
		// RIPRODUZIONE scenario reale: un utente gestore/coordinatore che è ANCHE
		// referente deve vedere in dashboard i propri servizi in bozza, anche se gli
		// stati dashboard del ruolo gestore non includono la bozza.
		// (config di test: stati_dashboard gestore = ["richiesto_collaudo"])

		// getServizio() crea un servizio in bozza con ID_UTENTE_GESTORE come referente.
		// La sessione di default è il gestore (admin).
		Servizio servizio = this.getServizio();
		assertEquals("bozza", servizio.getStato());

		ResponseEntity<PagedModelItemServizio> response = serviziController.listServizi(
			null, null, null, null, null, null, null, null, null, null, null, null, null, null, true, null, null, null, null, null, null, null, null, null, 0, 10, null
		);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());

		boolean trovato = response.getBody().getContent().stream()
			.anyMatch(s -> s.getIdServizio().equals(servizio.getIdServizio()));
		assertTrue(trovato, "Il gestore che è anche referente dovrebbe vedere in dashboard il proprio servizio in bozza");
	}

	// =========================================================================
	// TEST getDisclaimersServizio
	// =========================================================================

	@Test
	void testGetDisclaimersServizioSuccessIt() {
		Servizio servizio = this.getServizio();

		ResponseEntity<List<ServizioDisclaimer>> response = serviziController.getDisclaimersServizio(servizio.getIdServizio(), "it", null);

		// L'endpoint non fallisce mai: senza chiavi "servizio.*" configurate la lista e' vuota
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());

		for (ServizioDisclaimer d : response.getBody()) {
			assertNotNull(d.getDisclaimer(), "Il campo 'disclaimer' non deve essere null");
			assertFalse(d.getDisclaimer().isBlank(), "Il testo del disclaimer non deve essere vuoto");
			assertNotNull(d.getContesto(), "Il campo 'contesto' non deve essere null");
			assertNotNull(d.getSeverity(), "Il campo 'severity' non deve essere null");
		}
	}

	@Test
	void testGetDisclaimersServizioSuccessEn() {
		Servizio servizio = this.getServizio();

		ResponseEntity<List<ServizioDisclaimer>> response = serviziController.getDisclaimersServizio(servizio.getIdServizio(), "en", null);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertNotNull(response.getBody());
	}

	@Test
	void testGetDisclaimersServizioFallbackLinguaNullOSconosciuta() {
		Servizio servizio = this.getServizio();

		// language_code null e lingua non supportata -> fallback a "it", nessun errore
		ResponseEntity<List<ServizioDisclaimer>> responseNull = serviziController.getDisclaimersServizio(servizio.getIdServizio(), null, null);
		assertEquals(HttpStatus.OK, responseNull.getStatusCode());
		assertNotNull(responseNull.getBody());

		ResponseEntity<List<ServizioDisclaimer>> responseFr = serviziController.getDisclaimersServizio(servizio.getIdServizio(), "fr", null);
		assertEquals(HttpStatus.OK, responseFr.getStatusCode());
		assertNotNull(responseFr.getBody());
	}

	@Test
	void testGetDisclaimersServizioProfiliAggiuntivi(@TempDir Path tempDir) throws Exception {
		Servizio servizio = this.getServizio();
		String stato = servizio.getStato();

		// yaml esterno con chiavi per un profilo configurato e per uno inesistente
		Files.writeString(tempDir.resolve("disclaimers_it.yml"), String.join("\n",
				"servizio." + stato + ".interno_https:",
				"  testo: DISCLAIMER_HTTPS",
				"  nome_gruppo: GruppoHttps",
				"servizio." + stato + ".profilo_inesistente: DISCLAIMER_INESISTENTE"));

		Object externalPathOriginale = ReflectionTestUtils.getField(disclaimerService, "externalPath");
		try {
			ReflectionTestUtils.setField(disclaimerService, "externalPath", tempDir.toString());
			disclaimerService.reload();

			// senza profili aggiuntivi il servizio (privo di API) non produce disclaimer di profilo
			List<ServizioDisclaimer> senzaProfili = serviziController
					.getDisclaimersServizio(servizio.getIdServizio(), "it", null).getBody();
			assertNotNull(senzaProfili);
			assertTrue(senzaProfili.stream().noneMatch(d -> d.getProfilo() != null));

			// il profilo non presente in configurazione viene ignorato
			ResponseEntity<List<ServizioDisclaimer>> response = serviziController.getDisclaimersServizio(
					servizio.getIdServizio(), "it", List.of("INTERNO_HTTPS", "PROFILO_INESISTENTE"));
			assertEquals(HttpStatus.OK, response.getStatusCode());
			List<ServizioDisclaimer> conProfili = response.getBody();
			assertNotNull(conProfili);

			List<ServizioDisclaimer> diProfilo = conProfili.stream().filter(d -> d.getProfilo() != null).toList();
			assertEquals(1, diProfilo.size());
			assertEquals("DISCLAIMER_HTTPS", diProfilo.get(0).getDisclaimer());
			assertEquals("INTERNO_HTTPS", diProfilo.get(0).getProfilo());
			assertEquals("GruppoHttps", diProfilo.get(0).getNomeGruppo());
			assertTrue(conProfili.stream().noneMatch(d -> "DISCLAIMER_INESISTENTE".equals(d.getDisclaimer())));

			// i disclaimer non di profilo restano invariati
			assertEquals(senzaProfili.size() + 1, conProfili.size());
		} finally {
			ReflectionTestUtils.setField(disclaimerService, "externalPath", externalPathOriginale);
			disclaimerService.reload();
		}
	}

	@Test
	void testGetDisclaimersPackage(@TempDir Path tempDir) throws Exception {
		ServizioCreate packageCreate = CommonUtils.getServizioCreate();
		packageCreate.setNome("Package disclaimer");
		packageCreate.setPackage(true);
		packageCreate.setIdDominio(this.getDominio().getIdDominio());
		packageCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());
		Servizio _package = serviziController.createServizio(packageCreate).getBody();
		String stato = _package.getStato();

		// un package usa le chiavi "package.*", senza fallback su quelle dei servizi
		Files.writeString(tempDir.resolve("disclaimers_it.yml"), String.join("\n",
				"package." + stato + ": DISCLAIMER_PACKAGE",
				"servizio." + stato + ": DISCLAIMER_SERVIZIO"));

		Object externalPathOriginale = ReflectionTestUtils.getField(disclaimerService, "externalPath");
		try {
			ReflectionTestUtils.setField(disclaimerService, "externalPath", tempDir.toString());
			disclaimerService.reload();

			ResponseEntity<List<ServizioDisclaimer>> response = serviziController.getDisclaimersServizio(_package.getIdServizio(), "it", null);

			assertEquals(HttpStatus.OK, response.getStatusCode());
			List<ServizioDisclaimer> disclaimers = response.getBody();
			assertNotNull(disclaimers);
			assertTrue(disclaimers.stream().anyMatch(d -> "DISCLAIMER_PACKAGE".equals(d.getDisclaimer())));
			assertTrue(disclaimers.stream().noneMatch(d -> "DISCLAIMER_SERVIZIO".equals(d.getDisclaimer())));
		} finally {
			ReflectionTestUtils.setField(disclaimerService, "externalPath", externalPathOriginale);
			disclaimerService.reload();
		}
	}

	@Test
	void testGetDisclaimersServizioNotFound() {
		UUID randomId = UUID.randomUUID();

		assertThrows(NotFoundException.class,
				() -> serviziController.getDisclaimersServizio(randomId, "it", null));
	}

	// ==================== proprieta' custom required e ruoli_abilitati ====================

	private static final String GRUPPO_RUOLI_ABILITATI = "GruppoRuoliAbilitatiTest";
	private static final String PROPRIETA_RUOLI_ABILITATI = "proprieta_obbligatoria";

	private ConfigurazioneCustomProprietaList aggiungiGruppoRequired(List<Ruolo> ruoliAbilitati) {
		return this.aggiungiGruppoRequired(ruoliAbilitati, ConfigurazioneClasseDato.IDENTIFICATIVO);
	}

	private ConfigurazioneCustomProprietaList aggiungiGruppoRequired(List<Ruolo> ruoliAbilitati, ConfigurazioneClasseDato classeDato) {
		ConfigurazioneProfiloCustomProprietaText proprieta = new ConfigurazioneProfiloCustomProprietaText();
		proprieta.setNome(PROPRIETA_RUOLI_ABILITATI);
		proprieta.setEtichetta("Proprieta' obbligatoria");
		proprieta.setTipo(TipoConfigurazioneCustomProprieta.TEXT);
		proprieta.setRequired(true);

		ConfigurazioneCustomProprietaList gruppo = new ConfigurazioneCustomProprietaList();
		gruppo.setNomeGruppo(GRUPPO_RUOLI_ABILITATI);
		gruppo.setLabelGruppo("Gruppo ruoli abilitati");
		gruppo.setClasseDato(classeDato);
		gruppo.setRuoliAbilitati(ruoliAbilitati);
		gruppo.setProprieta(List.of(proprieta));
		this.configurazione.getServizio().getApi().getProprietaCustom().add(gruppo);
		return gruppo;
	}

	private boolean isGruppoRichiesto(UUID idServizio, List<Ruolo> ruoliAbilitati) {
		ConfigurazioneCustomProprietaList gruppo = this.aggiungiGruppoRequired(ruoliAbilitati);
		StatoUpdate statoUpdate = new StatoUpdate();
		statoUpdate.setStato("richiesto_collaudo");
		try {
			serviziController.updateStatoServizio(idServizio, statoUpdate, true);
			return false;
		} catch (UpdateEntitaComplessaNonValidaSemanticamenteException e) {
			return e.getErrori().stream()
					.filter(err -> err.getCampi() != null)
					.flatMap(err -> err.getCampi().stream())
					.map(Campo::getNomeCampo)
					.anyMatch((GRUPPO_RUOLI_ABILITATI + "." + PROPRIETA_RUOLI_ABILITATI)::equals);
		} finally {
			this.configurazione.getServizio().getApi().getProprietaCustom().remove(gruppo);
		}
	}

	/**
	 * Una proprieta' custom required di un gruppo non visibile all'utente per ruoli_abilitati non
	 * gli viene richiesta al cambio stato (non potrebbe compilarla); resta obbligatoria per chi ha
	 * un ruolo abilitato. Il gestore qui e' gestore, referente e richiedente del servizio, ma non
	 * referente tecnico.
	 */
	@Test
	void testCambioStatoServizioProprietaRequiredRuoliAbilitati() {
		Servizio servizio = this.getServizio();
		APICreate apiCreate = CommonUtils.getAPICreate();
		apiCreate.setIdServizio(servizio.getIdServizio());
		assertEquals(HttpStatus.OK, apiController.createApi(apiCreate).getStatusCode());
		this.entityManager.flush();
		this.entityManager.clear();

		// ruoli_abilitati assente: visibile a tutti, quindi richiesta
		assertTrue(this.isGruppoRichiesto(servizio.getIdServizio(), null));
		// ruolo dell'utente abilitato: richiesta
		assertTrue(this.isGruppoRichiesto(servizio.getIdServizio(), List.of(Ruolo.GESTORE)));
		// nessun ruolo dell'utente abilitato: non richiesta
		assertFalse(this.isGruppoRichiesto(servizio.getIdServizio(), List.of(Ruolo.REFERENTE_TECNICO)));
		// lista vuota: non visibile a nessuno, quindi non richiesta
		assertFalse(this.isGruppoRichiesto(servizio.getIdServizio(), List.of()));
	}

	// ==================== check dati ====================

	private Servizio getServizioConApi() {
		Servizio servizio = this.getServizio();
		APICreate apiCreate = CommonUtils.getAPICreate();
		apiCreate.setIdServizio(servizio.getIdServizio());
		assertEquals(HttpStatus.OK, apiController.createApi(apiCreate).getStatusCode());
		this.entityManager.flush();
		this.entityManager.clear();
		return servizio;
	}

	/**
	 * Il check dati verso uno stato i cui dati obbligatori sono presenti da' esito OK.
	 */
	@Test
	void testCheckDatiServizioOk() {
		Servizio servizio = this.getServizioConApi();

		ResponseEntity<CheckDati> response = serviziController.checkDatiServizio(servizio.getIdServizio(), STATO_INIZIALE);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(OkKoEnum.OK, response.getBody().getEsito());
		assertNull(response.getBody().getErrori());

		this.entityManager.flush();
		this.entityManager.clear();
		assertEquals(STATO_INIZIALE, serviziController.getServizio(servizio.getIdServizio()).getBody().getStato());
	}

	/**
	 * Con dati obbligatori mancanti il check dati restituisce esito KO con gli errori
	 * (invece del 422 del cambio stato), senza modificare lo stato del servizio.
	 * Lo stato di arrivo richiede anche i dati di collaudo dell'API, qui assenti.
	 */
	@Test
	void testCheckDatiServizioKo() {
		Servizio servizio = this.getServizioConApi();

		ConfigurazioneCustomProprietaList gruppo = this.aggiungiGruppoRequired(null);
		ResponseEntity<CheckDati> response;
		try {
			response = serviziController.checkDatiServizio(servizio.getIdServizio(), "richiesto_collaudo");
		} finally {
			this.configurazione.getServizio().getApi().getProprietaCustom().remove(gruppo);
		}

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(OkKoEnum.KO, response.getBody().getEsito());
		assertTrue(response.getBody().getErrori().stream()
				.filter(err -> err.getCampi() != null)
				.flatMap(err -> err.getCampi().stream())
				.map(Campo::getNomeCampo)
				.anyMatch((GRUPPO_RUOLI_ABILITATI + "." + PROPRIETA_RUOLI_ABILITATI)::equals));

		this.entityManager.flush();
		this.entityManager.clear();
		assertEquals(STATO_INIZIALE, serviziController.getServizio(servizio.getIdServizio()).getBody().getStato());
	}

	@Test
	void testCheckDatiServizioNotFound() {
		UUID randomId = UUID.randomUUID();

		assertThrows(NotFoundException.class,
				() -> serviziController.checkDatiServizio(randomId, "richiesto_collaudo"));
	}

	private boolean isProprietaRichiestaCheckDati(UUID idServizio, String stato) {
		CheckDati checkDati = serviziController.checkDatiServizio(idServizio, stato).getBody();
		return checkDati.getErrori() != null && checkDati.getErrori().stream()
				.filter(err -> err.getCampi() != null)
				.flatMap(err -> err.getCampi().stream())
				.map(Campo::getNomeCampo)
				.anyMatch((GRUPPO_RUOLI_ABILITATI + "." + PROPRIETA_RUOLI_ABILITATI)::equals);
	}

	private void verificaGruppoClasseConfigurato(UUID idServizio, ConfigurazioneClasseDato classeDato, String stato) {
		ConfigurazioneCustomProprietaList gruppo = this.aggiungiGruppoRequired(null, classeDato);
		List<ConfigurazioneClasseDato> datiObbligatori = this.configurazione.getServizio().getWorkflow().getCambiStato().stream()
				.filter(cs -> cs.getStatoAttuale().equals(stato))
				.findAny().orElseThrow()
				.getDatiObbligatori();
		try {
			// lo stato non prevede la classe *_configurato: la proprieta' non e' richiesta
			assertFalse(this.isProprietaRichiestaCheckDati(idServizio, stato));

			datiObbligatori.add(classeDato);
			assertTrue(this.isProprietaRichiestaCheckDati(idServizio, stato));
		} finally {
			datiObbligatori.remove(classeDato);
			this.configurazione.getServizio().getApi().getProprietaCustom().remove(gruppo);
		}
	}

	/**
	 * Le proprieta' custom required dei gruppi con classe dato collaudo_configurato/produzione_configurato
	 * sono richieste solo negli stati che prevedono quella classe tra i dati obbligatori.
	 */
	@Test
	void testCheckDatiServizioProprietaClasseConfigurato() {
		Servizio servizio = this.getServizioConApi();

		this.verificaGruppoClasseConfigurato(servizio.getIdServizio(), ConfigurazioneClasseDato.COLLAUDO_CONFIGURATO, "richiesto_collaudo");
		this.verificaGruppoClasseConfigurato(servizio.getIdServizio(), ConfigurazioneClasseDato.PRODUZIONE_CONFIGURATO, "richiesto_produzione");
	}

    // ==================== Rate limiting (Issue 402) ====================

    private record ServizioRateLimiting(UUID idServizio, UUID idApi) {}

    private static RateLimitingApi rateLimiting(int quota, RateLimitingPeriodoEnum periodo) {
        RateLimitingApi rl = new RateLimitingApi();
        rl.setQuota(quota);
        rl.setPeriodo(periodo);
        return rl;
    }

    private static RateLimitingAdesione quoteFruitore(UUID idApi, int quotaGiorno, Integer quotaOra) {
        List<RateLimitingAdesioneApi> quote = new ArrayList<>();
        RateLimitingAdesioneApi giorno = new RateLimitingAdesioneApi();
        giorno.setIdApi(idApi);
        giorno.setPeriodo(RateLimitingPeriodoEnum.GIORNO);
        giorno.setQuota(quotaGiorno);
        quote.add(giorno);
        if(quotaOra != null) {
            RateLimitingAdesioneApi ora = new RateLimitingAdesioneApi();
            ora.setIdApi(idApi);
            ora.setPeriodo(RateLimitingPeriodoEnum.ORA);
            ora.setQuota(quotaOra);
            quote.add(ora);
        }
        RateLimitingAdesione rl = new RateLimitingAdesione();
        rl.setRateLimiting(quote);
        return rl;
    }

    private APIDatiAmbienteCreate getDatiAmbienteRateLimiting(List<RateLimitingApi> rateLimiting) {
        APIDatiAmbienteCreate datiAmbiente = new APIDatiAmbienteCreate();
        datiAmbiente.setProtocollo(ProtocolloEnum.REST);
        datiAmbiente.setRateLimiting(rateLimiting);
        return datiAmbiente;
    }

    /**
     * Servizio pubblicato in produzione con un'API erogata dal soggetto del dominio che dichiara
     * 100 richieste al giorno in collaudo, 300 al giorno e 20 all'ora in produzione, e un'API
     * erogata dall'aderente, che nel riepilogo non compare.
     */
    private ServizioRateLimiting creaServizioConRateLimiting() {
        this.getDominio();
        UUID idServizio = creaServizio("servizio_rate_limiting", false);

        APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setNome("API_RL");
        apiCreate.setIdServizio(idServizio);
        apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
        apiCreate.setConfigurazioneCollaudo(getDatiAmbienteRateLimiting(List.of(rateLimiting(100, RateLimitingPeriodoEnum.GIORNO))));
        apiCreate.setConfigurazioneProduzione(getDatiAmbienteRateLimiting(List.of(rateLimiting(300, RateLimitingPeriodoEnum.GIORNO), rateLimiting(20, RateLimitingPeriodoEnum.ORA))));
        AuthTypeApiResource authType = new AuthTypeApiResource();
        authType.setProfilo("MODI_P1");
        authType.setResources(List.of("risorsa1"));
        apiCreate.setGruppiAuthType(List.of(authType));
        UUID idApi = apiController.createApi(apiCreate).getBody().getIdApi();

        creaApi(idServizio, "API_ADERENTE", RuoloAPIEnum.ADERENTE);

        impostaServizio(idServizio, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.API);
        // Come in una nuova richiesta: il servizio ricaricato vede le API appena create
        this.entityManager.clear();
        return new ServizioRateLimiting(idServizio, idApi);
    }

    private UUID creaAdesione(UUID idServizio, String nomeSoggetto) {
        SoggettoCreate soggetto = new SoggettoCreate();
        soggetto.setNome(nomeSoggetto);
        soggetto.setIdOrganizzazione(this.idOrganizzazione);
        soggetto.setAderente(true);
        soggetto.setReferente(false);
        UUID idSoggettoAderente = soggettiController.createSoggetto(soggetto).getBody().getIdSoggetto();

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggettoAderente);
        return adesioniController.createAdesione(adesione).getBody().getIdAdesione();
    }

    /**
     * Issue 475: un servizio con API non e` eliminabile e l'errore dice di eliminare prima le API.
     */
    @Test
    void testDeleteServizioConApiNonEliminabile() {
        Servizio servizio = this.getServizioConApi();

        BadRequestException e = assertThrows(BadRequestException.class,
                () -> serviziController.deleteServizio(servizio.getIdServizio()));
        assertEquals(ErrorCode.SRV_400_NOT_DELETABLE_API, e.getErrorCode());
    }

    /**
     * Issue 475: un servizio con adesioni non e` eliminabile. Le adesioni prevalgono sulle API,
     * che il servizio ha comunque: eliminare le API non renderebbe il servizio eliminabile.
     */
    @Test
    void testDeleteServizioConAdesioniNonEliminabile() {
        ServizioRateLimiting ctx = creaServizioConRateLimiting();
        creaAdesione(ctx.idServizio(), "aderente_eliminazione");
        this.entityManager.flush();
        this.entityManager.clear();

        BadRequestException e = assertThrows(BadRequestException.class,
                () -> serviziController.deleteServizio(ctx.idServizio()));
        assertEquals(ErrorCode.SRV_400_NOT_DELETABLE_ADESIONI, e.getErrorCode());
    }

    /**
     * Issue 475: un servizio senza API ne' adesioni resta eliminabile.
     */
    @Test
    void testDeleteServizioSenzaApiEliminabile() {
        Servizio servizio = this.getServizio();

        assertEquals(HttpStatus.NO_CONTENT, serviziController.deleteServizio(servizio.getIdServizio()).getStatusCode());
    }

    @Test
    void testRateLimitingRiepilogoServizio() {
        ServizioRateLimiting ctx = creaServizioConRateLimiting();
        UUID idAdesione1 = creaAdesione(ctx.idServizio(), "aderente_1");
        UUID idAdesione2 = creaAdesione(ctx.idServizio(), "aderente_2");

        adesioniController.updateRateLimitingProduzioneAdesione(idAdesione1, quoteFruitore(ctx.idApi(), 200, 10));
        adesioniController.updateRateLimitingProduzioneAdesione(idAdesione2, quoteFruitore(ctx.idApi(), 150, null));
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione1, quoteFruitore(ctx.idApi(), 50, null));
        this.entityManager.flush();
        this.entityManager.clear();

        RateLimitingServizio riepilogo = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody();
        assertEquals(1, riepilogo.getApi().size());
        RateLimitingServizioApi api = riepilogo.getApi().get(0);
        assertEquals(ctx.idApi(), api.getIdApi());

        assertEquals(1, api.getCollaudo().size());
        assertRiepilogo(api.getCollaudo().get(0), RateLimitingPeriodoEnum.GIORNO, 100, 50, 1);

        // La somma delle quote giornaliere supera la quota complessiva: solo segnalata
        assertEquals(2, api.getProduzione().size());
        assertRiepilogo(api.getProduzione().get(0), RateLimitingPeriodoEnum.ORA, 20, 10, 1);
        assertRiepilogo(api.getProduzione().get(1), RateLimitingPeriodoEnum.GIORNO, 300, 350, 2);
        assertTrue(api.getProduzione().get(1).isSuperata());
        assertFalse(api.getProduzione().get(0).isSuperata());

        // Fruitori di produzione, paginati
        PagedModelItemRateLimitingFruitore fruitori = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 10).getBody();
        assertEquals(2, fruitori.getPage().getTotalElements());
        ItemRateLimitingFruitore fruitore1 = fruitori.getContent().stream().filter(f -> f.getIdAdesione().equals(idAdesione1)).findAny().orElseThrow();
        assertEquals("aderente_1", fruitore1.getSoggetto().getNome());
        assertEquals(2, fruitore1.getRateLimiting().size());

        fruitori = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 1).getBody();
        assertEquals(1, fruitori.getContent().size());
        assertEquals(2, fruitori.getPage().getTotalPages());

        // Le adesioni archiviate non contano
        this.entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = 'archiviato' WHERE a.idAdesione = :id")
            .setParameter("id", idAdesione2.toString())
            .executeUpdate();
        this.entityManager.clear();

        api = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getApi().get(0);
        assertRiepilogo(api.getProduzione().get(1), RateLimitingPeriodoEnum.GIORNO, 300, 200, 1);
        assertFalse(api.getProduzione().get(1).isSuperata());
        assertEquals(1, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 10).getBody().getPage().getTotalElements());
    }

    private void assertRiepilogo(RateLimitingRiepilogo riepilogo, RateLimitingPeriodoEnum periodo, int quota, long assegnata, int fruitori) {
        assertEquals(periodo, riepilogo.getPeriodo());
        assertEquals(quota, riepilogo.getQuota());
        assertEquals(assegnata, riepilogo.getQuotaAssegnata());
        assertEquals(quota - assegnata, riepilogo.getQuotaResidua());
        assertEquals(fruitori, riepilogo.getNumeroFruitori());
    }

    @Test
    void testRateLimitingRiepilogoServizioNonAutorizzato() {
        ServizioRateLimiting ctx = creaServizioConRateLimiting();

        creaUtenteSenzaRuoli();
        passaAUtenteSenzaRuoli();

        assertThrows(NotAuthorizedException.class, () -> serviziController.getRateLimitingServizio(ctx.idServizio()));
        assertThrows(NotAuthorizedException.class, () -> serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 10));
    }

    @Test
    void testRateLimitingRiepilogoConQuotaFruitore() {
        ConfigurazioneProfilo profilo = this.configurazione.getServizio().getApi().getProfili().stream()
                .filter(p -> p.getCodiceInterno().equals("MODI_P1")).findAny().orElseThrow();
        ConfigurazioneProfiloRateLimiting originale = profilo.getRateLimiting();
        ConfigurazioneProfiloRateLimiting regola = new ConfigurazioneProfiloRateLimiting();
        regola.setPeriodi(List.of(RateLimitingPeriodoEnum.ORA, RateLimitingPeriodoEnum.GIORNO));
        regola.setQuotaTotale(new ConfigurazioneRateLimitingQuota().required(false));
        regola.setQuotaFruitore(new ConfigurazioneRateLimitingQuota().required(false));
        profilo.setRateLimiting(regola);
        try {
            this.getDominio();
            UUID idServizio = creaServizio("servizio_rate_limiting", false);
            APICreate apiCreate = CommonUtils.getAPICreate();
            apiCreate.setNome("API_RL");
            apiCreate.setIdServizio(idServizio);
            apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
            // In produzione la sola quota fruitore
            RateLimitingApi soloFruitore = new RateLimitingApi();
            soloFruitore.setPeriodo(RateLimitingPeriodoEnum.GIORNO);
            soloFruitore.setQuotaFruitore(100);
            apiCreate.setConfigurazioneCollaudo(getDatiAmbienteRateLimiting(List.of(rateLimiting(100, RateLimitingPeriodoEnum.GIORNO))));
            apiCreate.setConfigurazioneProduzione(getDatiAmbienteRateLimiting(List.of(soloFruitore)));
            AuthTypeApiResource authType = new AuthTypeApiResource();
            authType.setProfilo("MODI_P1");
            authType.setResources(List.of("risorsa1"));
            apiCreate.setGruppiAuthType(List.of(authType));
            UUID idApi = apiController.createApi(apiCreate).getBody().getIdApi();
            impostaServizio(idServizio, "pubblicato_produzione", org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA.PUBBLICO, org.govway.catalogo.core.orm.entity.TipoServizio.API);
            this.entityManager.clear();

            UUID idAdesione = creaAdesione(idServizio, "aderente_1");
            adesioniController.updateRateLimitingProduzioneAdesione(idAdesione, quoteFruitore(idApi, 70, null));
            this.entityManager.flush();
            this.entityManager.clear();

            RateLimitingRiepilogo produzione = serviziController.getRateLimitingServizio(idServizio).getBody().getApi().get(0).getProduzione().get(0);
            assertNull(produzione.getQuota());
            assertEquals(100, produzione.getQuotaFruitore());
            assertEquals(70, produzione.getQuotaAssegnata());
            assertNull(produzione.getQuotaResidua());
            assertFalse(produzione.isSuperata());
        } finally {
            profilo.setRateLimiting(originale);
        }
    }

    private void impostaStatoAdesione(UUID idAdesione, String stato) {
        this.entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = :stato WHERE a.idAdesione = :id")
            .setParameter("stato", stato)
            .setParameter("id", idAdesione.toString())
            .executeUpdate();
    }

    @Test
    void testRateLimitingRiepilogoAdesioniAutorizzate() {
        ServizioRateLimiting ctx = creaServizioConRateLimiting();
        UUID inCollaudo = creaAdesione(ctx.idServizio(), "aderente_1");
        UUID inProduzione = creaAdesione(ctx.idServizio(), "aderente_2");
        UUID richiesta = creaAdesione(ctx.idServizio(), "aderente_3");

        adesioniController.updateRateLimitingCollaudoAdesione(inCollaudo, quoteFruitore(ctx.idApi(), 40, null));
        adesioniController.updateRateLimitingCollaudoAdesione(inProduzione, quoteFruitore(ctx.idApi(), 20, null));
        adesioniController.updateRateLimitingCollaudoAdesione(richiesta, quoteFruitore(ctx.idApi(), 10, null));
        adesioniController.updateRateLimitingProduzioneAdesione(inCollaudo, quoteFruitore(ctx.idApi(), 100, null));
        adesioniController.updateRateLimitingProduzioneAdesione(inProduzione, quoteFruitore(ctx.idApi(), 50, null));
        adesioniController.updateRateLimitingProduzioneAdesione(richiesta, quoteFruitore(ctx.idApi(), 30, null));
        this.entityManager.flush();

        // Collaudo pubblicato: autorizzate le sole quote di collaudo. Produzione richiesta: il
        // collaudo e` gia` autorizzato, la produzione no. Collaudo richiesto: nessuna quota autorizzata.
        impostaStatoAdesione(inCollaudo, "pubblicato_collaudo");
        impostaStatoAdesione(inProduzione, "autorizzato_produzione");
        impostaStatoAdesione(richiesta, "richiesto_collaudo");
        this.entityManager.clear();

        RateLimitingServizioApi api = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getApi().get(0);

        RateLimitingRiepilogo collaudo = api.getCollaudo().get(0);
        assertRiepilogo(collaudo, RateLimitingPeriodoEnum.GIORNO, 100, 70, 3);
        assertEquals(60, collaudo.getQuotaAutorizzata());
        assertEquals(2, collaudo.getNumeroFruitoriAutorizzati());
        assertEquals(40, collaudo.getQuotaResiduaAutorizzata());

        RateLimitingRiepilogo produzione = api.getProduzione().get(1);
        assertRiepilogo(produzione, RateLimitingPeriodoEnum.GIORNO, 300, 180, 3);
        assertEquals(50, produzione.getQuotaAutorizzata());
        assertEquals(1, produzione.getNumeroFruitoriAutorizzati());
        assertEquals(250, produzione.getQuotaResiduaAutorizzata());

        // Periodo senza quote assegnate
        RateLimitingRiepilogo ora = api.getProduzione().get(0);
        assertEquals(0, ora.getQuotaAutorizzata());
        assertEquals(0, ora.getNumeroFruitoriAutorizzati());
        assertEquals(20, ora.getQuotaResiduaAutorizzata());

        // Lista dei fruitori: flag e filtro per l'ambiente richiesto
        PagedModelItemRateLimitingFruitore tutte = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 10).getBody();
        assertEquals(3, tutte.getPage().getTotalElements());
        assertEquals(java.util.Set.of(inProduzione), tutte.getContent().stream().filter(ItemRateLimitingFruitore::isAutorizzata)
                .map(ItemRateLimitingFruitore::getIdAdesione).collect(java.util.stream.Collectors.toSet()));

        PagedModelItemRateLimitingFruitore autorizzate = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, true, null, 0, 10).getBody();
        assertEquals(1, autorizzate.getPage().getTotalElements());
        assertEquals(inProduzione, autorizzate.getContent().get(0).getIdAdesione());

        PagedModelItemRateLimitingFruitore nonAutorizzate = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, false, null, 0, 10).getBody();
        assertEquals(java.util.Set.of(inCollaudo, richiesta), nonAutorizzate.getContent().stream()
                .map(ItemRateLimitingFruitore::getIdAdesione).collect(java.util.stream.Collectors.toSet()));
        assertTrue(nonAutorizzate.getContent().stream().noneMatch(ItemRateLimitingFruitore::isAutorizzata));

        PagedModelItemRateLimitingFruitore autorizzateCollaudo = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.COLLAUDO, true, null, 0, 10).getBody();
        assertEquals(2, autorizzateCollaudo.getPage().getTotalElements());

        // Filtro libero sul fruitore: soggetto, organizzazione, id logico; senza distinzione di
        // maiuscole, combinabile con il filtro sulle autorizzate
        PagedModelItemRateLimitingFruitore filtrate = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, " ADERENTE_2 ", 0, 10).getBody();
        assertEquals(1, filtrate.getPage().getTotalElements());
        assertEquals(inProduzione, filtrate.getContent().get(0).getIdAdesione());
        assertEquals(3, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, "aderente", 0, 10).getBody().getPage().getTotalElements());
        assertEquals(3, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, CommonUtils.NOME_ORGANIZZAZIONE.toLowerCase(), 0, 10).getBody().getPage().getTotalElements());
        assertEquals(0, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, "inesistente", 0, 10).getBody().getPage().getTotalElements());
        assertEquals(1, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, true, "aderente", 0, 10).getBody().getPage().getTotalElements());
        assertEquals(0, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, true, "aderente_3", 0, 10).getBody().getPage().getTotalElements());
        filtrate = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, false, "aderente_3", 0, 10).getBody();
        assertEquals(1, filtrate.getPage().getTotalElements());
        assertEquals(richiesta, filtrate.getContent().get(0).getIdAdesione());

        // Override in configurazione: nessuno stato autorizzato per la produzione
        ConfigurazioneRateLimitingStatiAutorizzati statiAutorizzati = this.configurazione.getAdesione().getRateLimiting().getStatiAutorizzati();
        List<String> originale = statiAutorizzati.getProduzione();
        statiAutorizzati.setProduzione(List.of());
        try {
            produzione = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getApi().get(0).getProduzione().get(1);
            assertEquals(0, produzione.getQuotaAutorizzata());
            assertEquals(180, produzione.getQuotaAssegnata());
            assertEquals(0, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, true, null, 0, 10).getBody().getPage().getTotalElements());
            assertEquals(3, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, false, null, 0, 10).getBody().getPage().getTotalElements());
        } finally {
            statiAutorizzati.setProduzione(originale);
        }
    }

    @Test
    void testRateLimitingStatiAutorizzatiDefault() {
        // Workflow con il ramo senza collaudo, che nella lista segue quello di produzione
        ConfigurazioneWorkflow workflow = new ConfigurazioneWorkflow();
        workflow.setStati(List.of("bozza", "richiesto_collaudo", "autorizzato_collaudo", "in_configurazione_manuale_collaudo",
                "pubblicato_collaudo", "richiesto_produzione", "autorizzato_produzione", "in_configurazione_automatica_produzione",
                "pubblicato_produzione", "richiesto_produzione_senza_collaudo", "autorizzato_produzione_senza_collaudo",
                "pubblicato_produzione_senza_collaudo", "archiviato"));
        workflow.setStatoIniziale("bozza");
        workflow.setStatoArchiviato("archiviato");
        Configurazione conf = getConfigurazioneStatiAutorizzati(workflow, null);

        RateLimitingRegole.applicaDefault(conf);

        ConfigurazioneRateLimitingStatiAutorizzati sa = conf.getAdesione().getRateLimiting().getStatiAutorizzati();
        assertEquals(List.of("autorizzato_collaudo", "in_configurazione_manuale_collaudo", "pubblicato_collaudo",
                "richiesto_produzione", "autorizzato_produzione", "in_configurazione_automatica_produzione", "pubblicato_produzione"), sa.getCollaudo());
        assertEquals(List.of("autorizzato_produzione", "in_configurazione_automatica_produzione", "pubblicato_produzione",
                "autorizzato_produzione_senza_collaudo", "pubblicato_produzione_senza_collaudo"), sa.getProduzione());

        // Lista configurata: mantenuta, purche' composta da stati del workflow
        ConfigurazioneRateLimitingStatiAutorizzati override = new ConfigurazioneRateLimitingStatiAutorizzati();
        override.setProduzione(List.of("pubblicato_produzione"));
        conf = getConfigurazioneStatiAutorizzati(workflow, override);
        RateLimitingRegole.applicaDefault(conf);
        assertEquals(List.of("pubblicato_produzione"), conf.getAdesione().getRateLimiting().getStatiAutorizzati().getProduzione());
        assertEquals(7, conf.getAdesione().getRateLimiting().getStatiAutorizzati().getCollaudo().size());

        ConfigurazioneRateLimitingStatiAutorizzati nonValido = new ConfigurazioneRateLimitingStatiAutorizzati();
        nonValido.setCollaudo(List.of("inesistente"));
        Configurazione confNonValida = getConfigurazioneStatiAutorizzati(workflow, nonValido);
        assertThrows(IllegalStateException.class, () -> RateLimitingRegole.applicaDefault(confNonValida));
    }

    private static Configurazione getConfigurazioneStatiAutorizzati(ConfigurazioneWorkflow workflow, ConfigurazioneRateLimitingStatiAutorizzati statiAutorizzati) {
        Configurazione conf = new Configurazione();
        conf.setServizio(new ConfigurazioneServizio());
        conf.getServizio().setApi(new ConfigurazioneApi());
        conf.getServizio().getApi().setProfili(new ArrayList<>());
        conf.setAdesione(new ConfigurazioneAdesione());
        conf.getAdesione().setWorkflow(workflow);
        if(statiAutorizzati != null) {
            conf.getAdesione().setRateLimiting(new ConfigurazioneAdesioneRateLimiting().statiAutorizzati(statiAutorizzati));
        }
        return conf;
    }

    // ==================== Issue 446: finalita` PDND nel rate limiting ====================

    private static final String FINALITA_CONDIVISA = "3f2a1b4c-5d6e-7f80-9a1b-2c3d4e5f6071";

    @Autowired
    private RateLimitingFinalitaService rateLimitingFinalitaService;

    /**
     * Riepilogo e lista dei fruitori: la finalita` condivisa da due adesioni autorizzate in collaudo
     * somma le loro quote giornaliere e la supera; una terza adesione non ancora autorizzata non
     * conta. La produzione, senza proprieta` della finalita` configurata, non riporta finalita`.
     */
    @Test
    void testRateLimitingFinalitaRiepilogoEFruitori() {
        ServizioRateLimiting ctx = creaServizioConRateLimiting();
        UUID prima = creaAdesione(ctx.idServizio(), "aderente_1");
        UUID seconda = creaAdesione(ctx.idServizio(), "aderente_2");
        UUID richiesta = creaAdesione(ctx.idServizio(), "aderente_3");
        adesioniController.updateRateLimitingCollaudoAdesione(prima, quoteFruitore(ctx.idApi(), 40, null));
        adesioniController.updateRateLimitingCollaudoAdesione(seconda, quoteFruitore(ctx.idApi(), 30, null));
        adesioniController.updateRateLimitingCollaudoAdesione(richiesta, quoteFruitore(ctx.idApi(), 10, null));
        this.entityManager.flush();
        impostaStatoAdesione(prima, "pubblicato_collaudo");
        impostaStatoAdesione(seconda, "pubblicato_collaudo");
        impostaStatoAdesione(richiesta, "richiesto_collaudo");
        this.entityManager.clear();

        // Lo stesso identificativo, scritto diversamente, e` la stessa finalita`
        FinalitaPdndTestUtils.setFinalitaAdesione(this.entityManager, prima, org.govway.catalogo.core.orm.entity.AmbienteEnum.COLLAUDO, FINALITA_CONDIVISA);
        FinalitaPdndTestUtils.setFinalitaAdesione(this.entityManager, seconda, org.govway.catalogo.core.orm.entity.AmbienteEnum.COLLAUDO, " " + FINALITA_CONDIVISA.toUpperCase() + " ");
        FinalitaPdndTestUtils.setFinalitaAdesione(this.entityManager, richiesta, org.govway.catalogo.core.orm.entity.AmbienteEnum.COLLAUDO, FINALITA_CONDIVISA);
        this.entityManager.clear();

        // Senza proprieta` della finalita` in configurazione il riepilogo non cambia
        assertNull(serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getFinalita());
        assertNull(serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.COLLAUDO, null, null, 0, 10)
                .getBody().getContent().get(0).getFinalita());

        IPDNDClient pdnd = mock(IPDNDClient.class);
        FinalitaPdndTestUtils.Ripristino ripristino = FinalitaPdndTestUtils.configura(this.configurazione, this.rateLimitingFinalitaService, pdnd);
        try {
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA_CONDIVISA, "Finalita` condivisa", 60, null);

            RateLimitingServizio riepilogo = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody();
            assertNull(riepilogo.getFinalita().getProduzione());
            assertEquals(1, riepilogo.getFinalita().getCollaudo().size());
            RateLimitingFinalita finalita = riepilogo.getFinalita().getCollaudo().get(0);
            assertEquals(FINALITA_CONDIVISA, finalita.getPurposeId());
            assertNull(finalita.getErrore());
            assertEquals("Finalita` condivisa", finalita.getTitolo());
            assertEquals(60, finalita.getQuota());
            assertEquals("ACTIVE", finalita.getStato());
            assertNull(finalita.getQuotaInAttesa());
            assertEquals(70, finalita.getQuotaAssegnata());
            assertEquals(2, finalita.getNumeroAdesioni());
            assertTrue(finalita.isSuperata());
            // Il riepilogo della quota totale del servizio non cambia
            assertFalse(riepilogo.getApi().get(0).getCollaudo().get(0).isSuperata());

            // Fruitori: la finalita` solo per le adesioni autorizzate, con l'esito della singola quota
            List<ItemRateLimitingFruitore> fruitori = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.COLLAUDO, null, null, 0, 10)
                    .getBody().getContent();
            assertEquals(3, fruitori.size());
            RateLimitingAdesioneFinalita primaFinalita = fruitori.stream().filter(f -> f.getIdAdesione().equals(prima)).findAny().orElseThrow().getFinalita().get(0);
            assertNull(primaFinalita.getIdApi());
            assertEquals(40, primaFinalita.getQuotaRichiesta());
            assertEquals(RateLimitingFinalitaEsitoEnum.INFERIORE, primaFinalita.getEsito());
            assertEquals(2, primaFinalita.getFinalita().getNumeroAdesioni());
            assertTrue(primaFinalita.getFinalita().isSuperata());
            assertTrue(fruitori.stream().filter(f -> f.getIdAdesione().equals(richiesta)).findAny().orElseThrow().getFinalita().isEmpty());
            assertNull(serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.PRODUZIONE, null, null, 0, 10)
                    .getBody().getContent().get(0).getFinalita());

            // Finalita` di 30: la quota di 40 e` un errore, quella di 30 conforme; poi di 70, pari alla somma
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA_CONDIVISA, "Finalita` condivisa", 30, 100);
            finalita = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getFinalita().getCollaudo().get(0);
            assertTrue(finalita.isSuperata());
            assertEquals(100, finalita.getQuotaInAttesa());
            fruitori = serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.COLLAUDO, true, null, 0, 10).getBody().getContent();
            assertEquals(java.util.Set.of(RateLimitingFinalitaEsitoEnum.SUPERIORE, RateLimitingFinalitaEsitoEnum.CONFORME),
                    fruitori.stream().map(f -> f.getFinalita().get(0).getEsito()).collect(java.util.stream.Collectors.toSet()));

            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA_CONDIVISA, "Finalita` condivisa", 70, null);
            assertFalse(serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getFinalita().getCollaudo().get(0).isSuperata());

            // PDND non raggiungibile: la finalita` non e` verificabile, la richiesta non fallisce
            when(pdnd.getPurpose(UUID.fromString(FINALITA_CONDIVISA))).thenThrow(new IllegalStateException("connessione rifiutata"));
            finalita = serviziController.getRateLimitingServizio(ctx.idServizio()).getBody().getFinalita().getCollaudo().get(0);
            assertEquals(RateLimitingFinalitaErroreEnum.NON_DISPONIBILE, finalita.getErrore());
            assertNull(finalita.getQuota());
            assertEquals(70, finalita.getQuotaAssegnata());
            assertFalse(finalita.isSuperata());
            assertEquals(RateLimitingFinalitaEsitoEnum.NON_VERIFICABILE, serviziController.listRateLimitingFruitoriServizio(ctx.idServizio(), AmbienteEnum.COLLAUDO, true, null, 0, 1)
                    .getBody().getContent().get(0).getFinalita().get(0).getEsito());
        } finally {
            ripristino.esegui();
        }
    }

    /** La proprieta` della finalita` deve essere fra le proprieta_custom delle adesioni, con una classe dato dell'ambiente. */
    @Test
    void testRateLimitingFinalitaConfigurazioneNonValida() {
        ConfigurazioneWorkflow workflow = new ConfigurazioneWorkflow();
        workflow.setStati(List.of("bozza", "pubblicato_collaudo", "archiviato"));
        workflow.setStatoIniziale("bozza");
        workflow.setStatoArchiviato("archiviato");

        ConfigurazioneCustomProprieta proprieta = new ConfigurazioneCustomProprieta();
        proprieta.setNome("finalita");
        ConfigurazioneCustomAdesioneProprietaList gruppo = new ConfigurazioneCustomAdesioneProprietaList();
        gruppo.setNomeGruppo("PDNDCollaudo");
        gruppo.setClasseDato(ConfigurazioneClasseDato.COLLAUDO_PDND);
        gruppo.setProprieta(List.of(proprieta));

        // Valida in collaudo
        Configurazione conf = getConfigurazioneFinalita(workflow, gruppo, new ConfigurazioneRateLimitingFinalita()
                .collaudo(new ConfigurazioneRiferimentoProprietaCustom().nomeGruppo("PDNDCollaudo").nomeProprieta("finalita")));
        RateLimitingRegole.applicaDefault(conf);

        // Proprieta` inesistente
        Configurazione inesistente = getConfigurazioneFinalita(workflow, gruppo, new ConfigurazioneRateLimitingFinalita()
                .collaudo(new ConfigurazioneRiferimentoProprietaCustom().nomeGruppo("PDNDCollaudo").nomeProprieta("altra")));
        assertThrows(IllegalStateException.class, () -> RateLimitingRegole.applicaDefault(inesistente));

        // Gruppo di collaudo indicato per la produzione
        Configurazione altroAmbiente = getConfigurazioneFinalita(workflow, gruppo, new ConfigurazioneRateLimitingFinalita()
                .produzione(new ConfigurazioneRiferimentoProprietaCustom().nomeGruppo("PDNDCollaudo").nomeProprieta("finalita")));
        assertThrows(IllegalStateException.class, () -> RateLimitingRegole.applicaDefault(altroAmbiente));
    }

    private static Configurazione getConfigurazioneFinalita(ConfigurazioneWorkflow workflow, ConfigurazioneCustomAdesioneProprietaList gruppo,
            ConfigurazioneRateLimitingFinalita finalita) {
        Configurazione conf = getConfigurazioneStatiAutorizzati(workflow, null);
        conf.getAdesione().setProprietaCustom(List.of(gruppo));
        conf.getAdesione().setRateLimiting(new ConfigurazioneAdesioneRateLimiting().finalita(finalita));
        return conf;
    }

    @Test
    void testRateLimitingQuotaRequiredNeiDatiObbligatori() {
        ConfigurazioneProfilo profilo = this.configurazione.getServizio().getApi().getProfili().stream()
                .filter(p -> p.getCodiceInterno().equals("MODI_P1")).findAny().orElseThrow();
        ConfigurazioneProfiloRateLimiting originale = profilo.getRateLimiting();
        ConfigurazioneProfiloRateLimiting regola = new ConfigurazioneProfiloRateLimiting();
        regola.setPeriodi(List.of(RateLimitingPeriodoEnum.GIORNO));
        regola.setQuotaTotale(new ConfigurazioneRateLimitingQuota().required(true));
        profilo.setRateLimiting(regola);
        try {
            this.getDominio();
            UUID idServizio = creaServizio("servizio_rate_limiting", false);
            APICreate apiCreate = CommonUtils.getAPICreate();
            apiCreate.setNome("API_RL");
            apiCreate.setIdServizio(idServizio);
            apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
            apiCreate.setConfigurazioneCollaudo(getDatiAmbienteRateLimiting(null));
            AuthTypeApiResource authType = new AuthTypeApiResource();
            authType.setProfilo("MODI_P1");
            authType.setResources(List.of("risorsa1"));
            apiCreate.setGruppiAuthType(List.of(authType));
            UUID idApi = apiController.createApi(apiCreate).getBody().getIdApi();
            this.entityManager.flush();
            this.entityManager.clear();

            // Senza quota totale in collaudo il passaggio a richiesto_collaudo la segnala come mancante
            assertTrue(campiMancanti(idServizio).contains("rate_limiting.quota_totale"));

            APIDatiAmbienteUpdate collaudo = new APIDatiAmbienteUpdate();
            collaudo.setProtocollo(ProtocolloEnum.REST);
            collaudo.setRateLimiting(List.of(rateLimiting(300, RateLimitingPeriodoEnum.GIORNO)));
            ApiUpdate apiUpdate = new ApiUpdate();
            apiUpdate.setConfigurazioneCollaudo(collaudo);
            apiController.updateApi(idApi, apiUpdate, null);
            this.entityManager.flush();
            this.entityManager.clear();

            assertFalse(campiMancanti(idServizio).contains("rate_limiting.quota_totale"));
        } finally {
            profilo.setRateLimiting(originale);
        }
    }

    private List<String> campiMancanti(UUID idServizio) {
        CheckDati check = serviziController.checkDatiServizio(idServizio, "richiesto_collaudo").getBody();
        if(check.getErrori() == null) {
            return List.of();
        }
        return check.getErrori().stream()
                .filter(err -> err.getCampi() != null)
                .flatMap(err -> err.getCampi().stream())
                .map(Campo::getNomeCampo)
                .toList();
    }

    // =========================================================================
    // Issue 473: referente senza ruolo nell'organizzazione
    // =========================================================================

    private Utente creaOperatoreApi(String principal, UUID... idOrganizzazioni) {
        UtenteCreate uc = CommonUtils.getUtenteCreate();
        uc.setPrincipal(principal);
        uc.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        List<UtenteOrganizzazioneCreate> associazioni = new ArrayList<>();
        for (UUID idOrganizzazione : idOrganizzazioni) {
            UtenteOrganizzazioneCreate assoc = new UtenteOrganizzazioneCreate();
            assoc.setIdOrganizzazione(idOrganizzazione);
            assoc.setRuoloOrganizzazione(RuoloOrganizzazioneEnum.OPERATORE_API);
            associazioni.add(assoc);
        }
        uc.setOrganizzazioni(associazioni);
        return controllerUtenti.createUtente(uc).getBody();
    }

    /** Servizio sul dominio creato da getDominio(), con il gestore referente e l'utente referente tecnico. */
    private Servizio creaServizioConReferenteTecnico(Dominio dominio, Utente referenteTecnico) {
        ServizioCreate sc = CommonUtils.getServizioCreate();
        sc.setSkipCollaudo(true);
        sc.setIdSoggettoErogatore(idSoggetto);
        sc.setIdDominio(dominio.getIdDominio());
        ReferenteCreate referente = new ReferenteCreate();
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        referente.setIdUtente(ID_UTENTE_GESTORE);
        ReferenteCreate tecnico = new ReferenteCreate();
        tecnico.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        tecnico.setIdUtente(referenteTecnico.getIdUtente());
        sc.setReferenti(List.of(referente, tecnico));
        return serviziController.createServizio(sc).getBody();
    }

    private UUID creaOrganizzazione(String suffisso) {
        OrganizzazioneCreate oc = CommonUtils.getOrganizzazioneCreate();
        oc.setNome("org-" + suffisso);
        oc.setIntermediata(false);
        return organizzazioniController.createOrganizzazione(oc).getBody().getIdOrganizzazione();
    }

    /** Dominio (con soggetto referente) di una nuova organizzazione. */
    private Dominio creaDominioInNuovaOrganizzazione(String suffisso) {
        return creaDominioInOrganizzazione(creaOrganizzazione(suffisso), suffisso);
    }

    private Dominio creaDominioInOrganizzazione(UUID idOrg, String suffisso) {
        SoggettoCreate sc = new SoggettoCreate();
        sc.setSkipCollaudo(true);
        sc.setNome("sog-" + suffisso);
        sc.setIdOrganizzazione(idOrg);
        sc.setAderente(true);
        sc.setReferente(true);
        UUID idSog = soggettiController.createSoggetto(sc).getBody().getIdSoggetto();

        DominioCreate dc = CommonUtils.getDominioCreate();
        dc.setNome("dom-" + suffisso);
        dc.setSkipCollaudo(true);
        dc.setIdSoggettoReferente(idSog);
        return dominiController.createDominio(dc).getBody();
    }

    private ServizioUpdate toServizioUpdate(Servizio servizio, UUID idDominio) {
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome(servizio.getNome());
        identificativo.setVersione(servizio.getVersione());
        identificativo.setIdDominio(idDominio);
        identificativo.setIdSoggettoErogatore(idSoggetto);
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setMultiAdesione(true);
        identificativo.setTipo(TipoServizio.API);
        identificativo.setPackage(false);

        DatiGenericiServizioUpdate datiGenerici = new DatiGenericiServizioUpdate();
        datiGenerici.setDescrizione("descrizione aggiornata");
        datiGenerici.setDescrizioneSintetica("descrizione sintetica");

        ServizioUpdate servizioUpdate = new ServizioUpdate();
        servizioUpdate.setIdentificativo(identificativo);
        servizioUpdate.setDatiGenerici(datiGenerici);
        return servizioUpdate;
    }

    /** Toglie (con conferma) il ruolo nell'organizzazione all'utente, come gestore. */
    private void togliRuolo(UUID idOrganizzazione, Utente utente) {
        organizzazioniController.updateRuoloUtenteOrganizzazione(idOrganizzazione, utente.getIdUtente(),
                true, new UtenteOrganizzazioneUpdate());
    }

    private Referente getReferente(UUID idServizio, Utente utente) {
        return serviziController.listReferentiServizio(idServizio, null, null, 0, 10, null).getBody().getContent().stream()
                .filter(r -> utente.getIdUtente().equals(r.getUtente().getIdUtente()))
                .findFirst().orElseThrow();
    }

    @Test
    public void testUpdateServizioConReferenteSenzaRuoloConsentito() {
        Dominio dominio = this.getDominio();
        Utente tecnico = creaOperatoreApi("ref.473.srv.upd", idOrganizzazione);
        Servizio servizio = creaServizioConReferenteTecnico(dominio, tecnico);
        assertNull(getReferente(servizio.getIdServizio(), tecnico).isRuoloNonValido());

        togliRuolo(idOrganizzazione, tecnico);

        // La modifica non tocca i referenti: non e` bloccata dal referente rimasto senza ruolo
        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null,
                toServizioUpdate(servizio, dominio.getIdDominio()));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("descrizione aggiornata", response.getBody().getDescrizione());

        // Nella scheda il referente e` evidenziato come non piu` valido; il gestore resta valido
        assertEquals(Boolean.TRUE, getReferente(servizio.getIdServizio(), tecnico).isRuoloNonValido());
        Referente gestore = serviziController.listReferentiServizio(servizio.getIdServizio(), null, TipoReferenteEnum.REFERENTE, 0, 10, null)
                .getBody().getContent().iterator().next();
        assertNull(gestore.isRuoloNonValido());
    }

    @Test
    public void testUpdateServizioSpostamentoAltraOrganizzazioneReferentiNonValidi() {
        Dominio dominio = this.getDominio();
        Utente tecnico = creaOperatoreApi("ref.473.srv.sposta", idOrganizzazione);
        Servizio servizio = creaServizioConReferenteTecnico(dominio, tecnico);
        Dominio dominioAltraOrg = creaDominioInNuovaOrganizzazione("473-srv-sposta");

        RichiestaNonValidaSemanticamenteException ex = assertThrows(RichiestaNonValidaSemanticamenteException.class,
                () -> serviziController.updateServizio(servizio.getIdServizio(), null, toServizioUpdate(servizio, dominioAltraOrg.getIdDominio())));
        assertEquals(ErrorCode.VAL_422_REFERENTI_ORGANIZZAZIONE, ex.getErrorCode());
        assertEquals("org-473-srv-sposta", ex.getParameters().get("orgNome"));
        // Il gestore e` sempre un referente valido: e` elencato solo il referente tecnico
        assertEquals(tecnico.getNome() + " " + tecnico.getCognome(), ex.getParameters().get("referenti"));
    }

    @Test
    public void testUpdateServizioSpostamentoAltraOrganizzazioneConForce() {
        Dominio dominio = this.getDominio();
        Utente tecnico = creaOperatoreApi("ref.473.srv.force", idOrganizzazione);
        Servizio servizio = creaServizioConReferenteTecnico(dominio, tecnico);
        Dominio dominioAltraOrg = creaDominioInNuovaOrganizzazione("473-srv-force");

        // Con force il gestore sposta comunque il servizio; il referente resta evidenziato
        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), true,
                toServizioUpdate(servizio, dominioAltraOrg.getIdDominio()));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(Boolean.TRUE, getReferente(servizio.getIdServizio(), tecnico).isRuoloNonValido());
    }

    @Test
    public void testUpdateServizioSpostamentoAltraOrganizzazioneReferentiValidi() {
        Dominio dominio = this.getDominio();
        UUID idAltraOrg = creaOrganizzazione("473-srv-sposta-ok");
        Dominio dominioAltraOrg = creaDominioInOrganizzazione(idAltraOrg, "473-srv-sposta-ok");
        Utente tecnico = creaOperatoreApi("ref.473.srv.sposta.ok", idOrganizzazione, idAltraOrg);
        Servizio servizio = creaServizioConReferenteTecnico(dominio, tecnico);

        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null,
                toServizioUpdate(servizio, dominioAltraOrg.getIdDominio()));
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    public void testCreateServizioReferenteNonAssociatoOrgMissing() {
        Dominio dominio = this.getDominio();
        Utente esterno = creaUtente473NonAssociato("ref.473.srv.esterno");

        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> creaServizioConReferenteTecnico(dominio, esterno));
        assertEquals(ErrorCode.AUT_403_ORG_MISSING, ex.getErrorCode());
        assertEquals(esterno.getNome(), ex.getParameters().get("nomeUtente"));
        assertEquals(esterno.getCognome(), ex.getParameters().get("cognomeUtente"));
    }

    @Test
    public void testCreateServizioReferenteSenzaRuoloNoRole() {
        Dominio dominio = this.getDominio();
        Utente tecnico = creaOperatoreApi("ref.473.srv.norole", idOrganizzazione);
        togliRuolo(idOrganizzazione, tecnico);

        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> creaServizioConReferenteTecnico(dominio, tecnico));
        assertEquals(ErrorCode.AUT_403_REFERENT_NO_ROLE, ex.getErrorCode());
        assertEquals(tecnico.getNome(), ex.getParameters().get("nomeUtente"));
    }

    private Utente creaUtente473NonAssociato(String principal) {
        UtenteCreate uc = CommonUtils.getUtenteCreate();
        uc.setPrincipal(principal);
        uc.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        return controllerUtenti.createUtente(uc).getBody();
    }

    // ==================== Issue 478: skip collaudo del servizio e delle adesioni ====================

    /**
     * Servizio con il flag skip_collaudo indicato, in un dominio che consente lo skip, con un'adesione
     * per ciascun flag skip_collaudo indicato. Le adesioni sono create a servizio pubblicato in collaudo,
     * poi il servizio torna in bozza, dove il flag e` modificabile senza i dati obbligatori del collaudo.
     */
    private Servizio getServizioSkipCollaudoConAdesioni(boolean skipServizio, boolean... skipAdesioni) {
        Servizio servizio = this.getServizio();
        ServizioEntity entity = servizioService.find(servizio.getIdServizio()).orElseThrow();
        entity.setStato("pubblicato_collaudo");
        entity.setSkipCollaudo(skipServizio);
        this.entityManager.flush();
        this.entityManager.clear();

        for(int i = 0; i < skipAdesioni.length; i++) {
            creaAdesioneSkipCollaudo(servizio.getIdServizio(), "aderente_" + i, skipAdesioni[i]);
        }
        this.entityManager.flush();
        this.entityManager.clear();

        servizioService.find(servizio.getIdServizio()).orElseThrow().setStato("bozza");
        this.entityManager.flush();
        this.entityManager.clear();
        return servizio;
    }

    private UUID creaAdesioneSkipCollaudo(UUID idServizio, String nomeSoggetto, boolean skipCollaudo) {
        SoggettoCreate soggetto = new SoggettoCreate();
        soggetto.setNome(nomeSoggetto);
        soggetto.setIdOrganizzazione(this.idOrganizzazione);
        soggetto.setAderente(true);
        soggetto.setReferente(false);
        UUID idSoggettoAderente = soggettiController.createSoggetto(soggetto).getBody().getIdSoggetto();

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggettoAderente);
        adesione.setSkipCollaudo(skipCollaudo);
        return adesioniController.createAdesione(adesione).getBody().getIdAdesione();
    }

    private ServizioUpdate servizioUpdateSkipCollaudo(Servizio servizio, UUID idDominio, boolean skipCollaudo) {
        IdentificativoServizioUpdate identificativo = identificativoServizioUpdate(servizio, idDominio);
        identificativo.setSkipCollaudo(skipCollaudo);
        ServizioUpdate servizioUpdate = new ServizioUpdate();
        servizioUpdate.setIdentificativo(identificativo);
        return servizioUpdate;
    }

    @Test
    void testUpdateServizioAttivaSkipCollaudoConAdesioniSenzaSkip() {
        // Un servizio senza collaudo impone lo skip alle adesioni: non si attiva se qualcuna passa dal collaudo
        Servizio servizio = getServizioSkipCollaudoConAdesioni(false, true, false);
        assertTrue(serviziController.getServizio(servizio.getIdServizio()).getBody().isVincolaSkipCollaudo());

        BadRequestException e = assertThrows(BadRequestException.class, () ->
                serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdateSkipCollaudo(servizio, idDominio, true)));
        assertEquals(ErrorCode.GEN_400_SKIP_COLLAUDO, e.getErrorCode());
    }

    @Test
    void testUpdateServizioAttivaSkipCollaudoConAdesioniSkip() {
        Servizio servizio = getServizioSkipCollaudoConAdesioni(false, true);
        assertFalse(serviziController.getServizio(servizio.getIdServizio()).getBody().isVincolaSkipCollaudo());

        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdateSkipCollaudo(servizio, idDominio, true));

        assertTrue(response.getBody().isSkipCollaudo());
    }

    @Test
    void testUpdateServizioDisattivaSkipCollaudoConAdesioniSkip() {
        // Le adesioni con skip lo ricevono dal dominio: il servizio puo` tornare a prevedere il collaudo
        Servizio servizio = getServizioSkipCollaudoConAdesioni(true, true);
        assertFalse(serviziController.getServizio(servizio.getIdServizio()).getBody().isVincolaSkipCollaudo());

        ResponseEntity<Servizio> response = serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdateSkipCollaudo(servizio, idDominio, false));

        assertFalse(response.getBody().isSkipCollaudo());
    }

    @Test
    void testUpdateServizioCambioDominioSenzaSkipConAdesioniSkip() {
        Servizio servizio = getServizioSkipCollaudoConAdesioni(false, true);

        DominioCreate dominioCreate = CommonUtils.getDominioCreate();
        dominioCreate.setNome("dominio_senza_skip");
        dominioCreate.setSkipCollaudo(false);
        dominioCreate.setIdSoggettoReferente(idSoggetto);
        UUID idDominioSenzaSkip = dominiController.createDominio(dominioCreate).getBody().getIdDominio();

        BadRequestException e = assertThrows(BadRequestException.class, () ->
                serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdateSkipCollaudo(servizio, idDominioSenzaSkip, false)));
        assertEquals(ErrorCode.GEN_400_SKIP_COLLAUDO, e.getErrorCode());
    }

}
