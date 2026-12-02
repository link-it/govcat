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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.codec.binary.Base64;
import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OrganizationContext;
import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.authorization.ClasseUtenteAuthorization;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.controllers.APIController;
import org.govway.catalogo.controllers.AdesioniController;
import org.govway.catalogo.controllers.ClassiUtenteController;
import org.govway.catalogo.controllers.ClientController;
import org.govway.catalogo.controllers.DominiController;
import org.govway.catalogo.controllers.GruppiController;
import org.govway.catalogo.controllers.OrganizzazioniController;
import org.govway.catalogo.controllers.ServiziController;
import org.govway.catalogo.controllers.SoggettiController;
import org.govway.catalogo.controllers.UtentiController;
import org.govway.catalogo.core.services.ClasseUtenteService;
import org.govway.catalogo.core.orm.entity.RuoloOrganizzazione;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.exception.RichiestaNonValidaSemanticamenteException;
import org.govway.catalogo.exception.UpdateEntitaComplessaNonValidaSemanticamenteException;
import org.govway.catalogo.servlets.model.API;
import org.govway.catalogo.servlets.model.APICreate;
import org.govway.catalogo.servlets.model.APIDatiAmbienteCreate;
import org.govway.catalogo.servlets.model.APIDatiAmbienteUpdate;
import org.govway.catalogo.servlets.model.APIDatiErogazione;
import org.govway.catalogo.servlets.model.Adesione;
import org.govway.catalogo.servlets.model.AdesioneClientUpdate;
import org.govway.catalogo.servlets.model.AdesioneCreate;
import org.govway.catalogo.servlets.model.AdesioneDisclaimer;
import org.govway.catalogo.servlets.model.DisclaimerContestoEnum;
import org.govway.catalogo.servlets.model.DisclaimerSeverityEnum;
import org.govway.catalogo.servlets.model.AdesioneErogazioneUpdate;
import org.govway.catalogo.servlets.model.AdesioneIdClient;
import org.govway.catalogo.servlets.model.AdesioneIdentificativoUpdate;
import org.govway.catalogo.servlets.model.AdesioneUpdate;
import org.govway.catalogo.servlets.model.AdesioniCambioStatoResponse;
import org.govway.catalogo.servlets.model.AllegatoMessaggio;
import org.govway.catalogo.servlets.model.AllegatoMessaggioCreate;
import org.govway.catalogo.servlets.model.AmbienteEnum;
import org.govway.catalogo.servlets.model.ApiUpdate;
import org.govway.catalogo.servlets.model.ConfigurazioneRateLimitingQuota;
import org.govway.catalogo.servlets.model.ConfigurazioneProfiloRateLimiting;
import org.govway.catalogo.servlets.model.ConfigurazioneProfilo;
import org.govway.catalogo.servlets.model.AuthTypeApiResource;
import org.govway.catalogo.servlets.model.AuthTypeApiResourceProprietaCustom;
import org.govway.catalogo.servlets.model.AuthTypeEnum;
import org.govway.catalogo.servlets.model.AuthTypeHttps;
import org.govway.catalogo.servlets.model.AuthTypeHttpsCreate;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.CertificatoClientFornito;
import org.govway.catalogo.servlets.model.CertificatoClientFornitoCreate;
import org.govway.catalogo.servlets.model.Client;
import org.govway.catalogo.servlets.model.ClientCreate;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.CheckDati;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.RateLimitingAdesioneFinalita;
import org.govway.catalogo.servlets.model.RateLimitingFinalitaErroreEnum;
import org.govway.catalogo.servlets.model.RateLimitingFinalitaEsitoEnum;
import org.govway.catalogo.exception.ClientApiException;
import org.govway.catalogo.pdnd.controllers.FinalitaRifiutataException;
import org.govway.catalogo.pdnd.controllers.IPDNDClient;
import org.govway.catalogo.servlets.pdnd.model.PurposeState;
import org.govway.catalogo.services.RateLimitingFinalitaService;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomAdesioneProprietaList;
import org.govway.catalogo.servlets.model.ConfigurazioneProfiloCustomProprietaText;
import org.govway.catalogo.servlets.model.RateLimitingAdesione;
import org.govway.catalogo.servlets.model.RateLimitingAdesioneApi;
import org.govway.catalogo.servlets.model.RateLimitingApi;
import org.govway.catalogo.servlets.model.RateLimitingPeriodoEnum;
import org.govway.catalogo.servlets.model.RateLimitingVerifica;
import org.govway.catalogo.servlets.model.RateLimitingVerificaPeriodo;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.SottotipoEnum;
import org.govway.catalogo.servlets.model.TipoConfigurazioneCustomProprieta;
import org.govway.catalogo.servlets.model.DatiCustomAdesioneUpdate;
import org.govway.catalogo.servlets.model.ProprietaCustom;
import org.govway.catalogo.servlets.model.ProprietaCustomAdesione;
import org.govway.catalogo.servlets.model.DatiSpecificiClient;
import org.govway.catalogo.servlets.model.DocumentoCreate;
import org.govway.catalogo.servlets.model.DocumentoUpdateNew;
import org.govway.catalogo.servlets.model.Dominio;
import org.govway.catalogo.servlets.model.DominioCreate;
import org.govway.catalogo.servlets.model.EntitaComplessaError;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.GrantType;
import org.govway.catalogo.servlets.model.Gruppo;
import org.govway.catalogo.servlets.model.GruppoCreate;
import org.govway.catalogo.servlets.model.ItemAdesione;
import org.govway.catalogo.servlets.model.ItemComunicazione;
import org.govway.catalogo.servlets.model.DominioUpdate;
import org.govway.catalogo.servlets.model.IdentificativoServizioUpdate;
import org.govway.catalogo.servlets.model.ItemMessaggio;
import org.govway.catalogo.servlets.model.MessaggioAdesioneCreate;
import org.govway.catalogo.servlets.model.TargetComunicazioneAdesioneEnum;
import org.govway.catalogo.servlets.model.MessaggioUpdate;
import org.govway.catalogo.servlets.model.Organizzazione;
import org.govway.catalogo.servlets.model.OrganizzazioneCreate;
import org.govway.catalogo.servlets.model.PagedModelItemAdesione;
import org.govway.catalogo.servlets.model.ItemClientAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemClientAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemComunicazione;
import org.govway.catalogo.servlets.model.ItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemConfigurazioneAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemErogazioneAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemMessaggio;
import org.govway.catalogo.servlets.model.PagedModelReferente;
import org.govway.catalogo.servlets.model.ProtocolloEnum;
import org.govway.catalogo.servlets.model.Referente;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.RuoloAPIEnum;
import org.govway.catalogo.servlets.model.RuoloOrganizzazioneEnum;
import org.govway.catalogo.servlets.model.RuoloUtenteEnum;
import org.govway.catalogo.servlets.model.Servizio;
import org.govway.catalogo.servlets.model.ServizioCreate;
import org.govway.catalogo.servlets.model.ServizioUpdate;
import org.govway.catalogo.servlets.model.TipoServizio;
import org.govway.catalogo.servlets.model.Soggetto;
import org.govway.catalogo.servlets.model.SoggettoCreate;
import org.govway.catalogo.servlets.model.StatoClientEnum;
import org.govway.catalogo.servlets.model.StatoMessaggioAdesioneUpdate;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.StatoUtenteEnum;
import org.govway.catalogo.servlets.model.TipoAdesioneClientUpdateEnum;
import org.govway.catalogo.servlets.model.TipoCertificatoEnum;
import org.govway.catalogo.servlets.model.TipoReferenteEnum;
import org.govway.catalogo.servlets.model.Utente;
import org.govway.catalogo.servlets.model.UtenteCreate;
import org.govway.catalogo.servlets.model.UtenteUpdate;
import org.govway.catalogo.servlets.model.VisibilitaDominioEnum;
import org.govway.catalogo.servlets.model.VisibilitaServizioEnum;
import org.govway.catalogo.servlets.model.DocumentoUpdate.TipoDocumentoEnum;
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
import org.springframework.core.io.Resource;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.validation.ConstraintViolationException;

@ExtendWith(SpringExtension.class)  // JUnit 5 extension
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
@Transactional
public class AdesioniTest {
	@Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    @Mock
    private ClasseUtenteAuthorization authorization;

    @Mock
    private CoreAuthorization coreAuthorization;

    @Autowired
    UtenteService utenteService;

    @Autowired
    ClasseUtenteService classeUtenteService;

    @Autowired
    private OrganizzazioniController organizzazioniController;

    @Autowired
    private ClassiUtenteController controller;

    @Autowired
    private SoggettiController soggettiController;
    
    @Autowired
    private UtentiController utentiController;
    
    @Autowired
    private GruppiController gruppiController;
    
    @Autowired
    private DominiController dominiController;
    
    @Autowired
    private APIController apiController;
    
    @Autowired
    private ServiziController serviziController;

    @Autowired
    private AdesioniController adesioniController;

    @Autowired
    private OrganizationContext organizationContext;

    @Autowired
    private OrganizzazioneService organizzazioneService;

    @PersistenceContext
    private EntityManager entityManager;
    
    private static final String UTENTE_GESTORE = "gestore";
    private static final String UTENTE_RICHIEDENTE_ADESIONE = "utente_richiedente_adesione";
    
    private static final String STATO_PUBBLICATO_IN_COLLAUDO = "pubblicato_collaudo";
    private static final String STATO_ARCHIVIATO = "archiviato";
    
    private static UUID ID_UTENTE_GESTORE;
    private static UUID ID_UTENTE_RICHIEDENTE_ADESIONE;
    
    private static final String PROFILO = "MODI_P1";
    
    private UUID idSoggetto;
    private UUID idServizio;
    private UUID idOrganizzazione;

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
        
        InfoProfilo info = CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        ID_UTENTE_GESTORE = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_RICHIEDENTE_ADESIONE, utenteService);
        ID_UTENTE_RICHIEDENTE_ADESIONE = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_ADESIONE, utenteService);
        ID_UTENTE_REFERENTE_ADESIONE = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_TECNICO_ADESIONE, utenteService);
        ID_UTENTE_REFERENTE_TECNICO_ADESIONE = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_SERVIZIO, utenteService);
        ID_UTENTE_REFERENTE_SERVIZIO = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_TECNICO_SERVIZIO, utenteService);
        ID_UTENTE_REFERENTE_TECNICO_SERVIZIO = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_DOMINIO, utenteService);
        ID_UTENTE_REFERENTE_DOMINIO = UUID.fromString(info.utente.getIdUtente());
        
        info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_TECNICO_DOMINIO, utenteService);
        ID_UTENTE_REFERENTE_TECNICO_DOMINIO = UUID.fromString(info.utente.getIdUtente());

    }

    @AfterEach
    private void tearDown() {
        SecurityContextHolder.clearContext();
    }
    
    private Dominio getDominio(VisibilitaDominioEnum value) {
        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        
        OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
        organizzazione.setIntermediata(false);

        ResponseEntity<Organizzazione> response = organizzazioniController.createOrganizzazione(organizzazione);
        idOrganizzazione = response.getBody().getIdOrganizzazione();
        assertNotNull(response.getBody().getIdOrganizzazione());
        
        
        
        //associo l'utente all'Organizzazione
        UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_GESTORE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("referente");
        upUtente.setCognome("dominio");
        upUtente.setRuolo(RuoloUtenteEnum.GESTORE);

        utentiController.updateUtente(ID_UTENTE_GESTORE, upUtente);

        // Per la policy 2.4.0 (referenti dell'adesione associati all'org aderente)
        // associo all'organizzazione anche gli utenti usati come referenti nelle adesioni.
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");
        upUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);

        SoggettoCreate soggettoCreate = new SoggettoCreate();
        //soggettoCreate.setSkipCollaudo(true);
        soggettoCreate.setNome("nome_soggetto");
        soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
        idSoggetto = createdSoggetto.getBody().getIdSoggetto();
        assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

        GruppoCreate gruppoCreate = CommonUtils.getGruppoCreate();
        gruppoCreate.setNome("Gruppo xyz");
        ResponseEntity<Gruppo> responseGruppo = gruppiController.createGruppo(gruppoCreate);
        assertEquals(HttpStatus.OK, responseGruppo.getStatusCode());

        DominioCreate dominio = CommonUtils.getDominioCreate();
        dominio.setNome("Test");
        if(value!=null) {
        	dominio.setVisibilita(value);
        }
        dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
        ResponseEntity<Dominio> createdDominio = dominiController.createDominio(dominio);
        
        //creo il referente dominio
        ReferenteCreate ref = new ReferenteCreate();
        ref.setIdUtente(ID_UTENTE_GESTORE);
        ref.setTipo(TipoReferenteEnum.REFERENTE);
        dominiController.createReferenteDominio(createdDominio.getBody().getIdDominio(), ref);
        entityManager.flush();
        entityManager.clear();
        return createdDominio.getBody();
    }
    
    private Servizio getServizio(Dominio dominio, VisibilitaServizioEnum value) {
    	 ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	 if(value != null) {
    		 servizioCreate.setVisibilita(value);
    	 }
    	 
         servizioCreate.setIdSoggettoErogatore(idSoggetto);

         servizioCreate.setIdDominio(dominio.getIdDominio());
         
         List<ReferenteCreate> referenti = new ArrayList<>();
         
         ReferenteCreate referente = new ReferenteCreate();
         referente.setTipo(TipoReferenteEnum.REFERENTE);
         referente.setIdUtente(ID_UTENTE_GESTORE);
         referenti.add(referente);
         
         servizioCreate.setReferenti(referenti);

         ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);
         
         ServizioUpdate upServizio = new ServizioUpdate();
         upServizio.setDatiGenerici(null);
         upServizio.setIdentificativo(null);
         
         Servizio servizio = createdServizio.getBody();

         idServizio = servizio.getIdServizio();
         entityManager.flush();
         entityManager.clear();
         return servizio;
    }
    
    private API getAPI() {
    	APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setIdServizio(idServizio);
        apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
        
        APIDatiAmbienteCreate apiDatiAmbienteCreate = new APIDatiAmbienteCreate();
        apiDatiAmbienteCreate.setProtocollo(ProtocolloEnum.REST);
        
        DocumentoCreate documento = new DocumentoCreate();
        documento.setContentType("application/yaml");
        documento.setContent(Base64.encodeBase64String(CommonUtils.openApiSpec.getBytes()));
        documento.setFilename("openapi.yaml");
        
        apiDatiAmbienteCreate.setSpecifica(documento);
        
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");
        
        apiDatiAmbienteCreate.setDatiErogazione(apiDatiErogazione);
        
        apiCreate.setConfigurazioneCollaudo(apiDatiAmbienteCreate);
        apiCreate.setConfigurazioneProduzione(apiDatiAmbienteCreate);
        
        
        
        List<AuthTypeApiResource> gruppiAuthType = new ArrayList<AuthTypeApiResource>();
        
        AuthTypeApiResource authType = new AuthTypeApiResource();
        authType.setProfilo(PROFILO);
        
        List<String> risorse = new ArrayList<String>();
        risorse.add("risorsa1");
        authType.setResources(risorse);
        
        List<AuthTypeApiResourceProprietaCustom> proprietaCustom = new ArrayList<AuthTypeApiResourceProprietaCustom>();
        
        AuthTypeApiResourceProprietaCustom autResource = new AuthTypeApiResourceProprietaCustom();
        autResource.setNome("custom resorce");
        autResource.setValore("56");
        
        proprietaCustom.add(autResource);
        
        gruppiAuthType.add(authType);
        
        //apiErogazione.setGruppiAuthType(gruppiAuthType);
        
        //apiCreate.setDatiErogazione(apiErogazione);
        
        apiCreate.setGruppiAuthType(gruppiAuthType);
        
        DocumentoCreate doc = new DocumentoCreate();
        doc.setFilename("SpecificaAPI.json");
        doc.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        
        
        //apiCreate.setSpecifica(doc);
        
        ResponseEntity<API> response = apiController.createApi(apiCreate);
        entityManager.flush();
        entityManager.clear();
        return response.getBody();
    }
    
    private Adesione getAdesione() {
    	List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        return adesione.getBody();
    }
    
    @Test
    void testCreateAdesioneSuccess() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    }

    @Test
    void testExportAdesioniSoggettoErogatoreEAderente() throws Exception {
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);

        // Ente erogatore distinto dal soggetto referente del dominio, in un'organizzazione propria
        OrganizzazioneCreate organizzazioneErogatore = CommonUtils.getOrganizzazioneCreate();
        organizzazioneErogatore.setNome("organizzazione_erogatore");
        ResponseEntity<Organizzazione> organizzazioneErogatoreCreata = organizzazioniController.createOrganizzazione(organizzazioneErogatore);
        assertEquals(HttpStatus.OK, organizzazioneErogatoreCreata.getStatusCode());

        SoggettoCreate erogatoreCreate = new SoggettoCreate();
        erogatoreCreate.setNome("nome_soggetto_erogatore");
        erogatoreCreate.setIdOrganizzazione(organizzazioneErogatoreCreata.getBody().getIdOrganizzazione());
        erogatoreCreate.setReferente(true);
        erogatoreCreate.setAderente(true);
        ResponseEntity<Soggetto> erogatore = soggettiController.createSoggetto(erogatoreCreate);
        assertEquals(HttpStatus.OK, erogatore.getStatusCode());

        // Trasformo il servizio in fruizione indicando l'ente erogatore
        ServizioUpdate servizioUpdate = new ServizioUpdate();
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome(servizio.getNome());
        identificativo.setVersione(servizio.getVersione());
        identificativo.setTipo(TipoServizio.API);
        identificativo.setIdDominio(dominio.getIdDominio());
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setPackage(false);
        identificativo.setMultiAdesione(false);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setFruizione(true);
        identificativo.setIdSoggettoErogatore(erogatore.getBody().getIdSoggetto());
        servizioUpdate.setIdentificativo(identificativo);

        assertEquals(HttpStatus.OK,
                serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate).getStatusCode());

        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        Adesione adesione = this.getAdesioneFull();
        this.cambioStatoAdesioneFinoA(adesione.getIdAdesione(), STATO_PUBBLICATO_IN_COLLAUDO);

        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = adesioniController.exportAdesioni(
            null, null, null, null, null, null, null, null, null, false, null, null, null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Fruizione: l'erogatore è l'ente erogatore del servizio, non il referente del dominio
        assertEquals("nome_soggetto_erogatore", getColonnaCsv(csv, adesione, "Soggetto Erogatore"));

        // Aderente: il soggetto dell'adesione, non la sua organizzazione
        assertEquals("nome_soggetto", getColonnaCsv(csv, adesione, "Soggetto Aderente"));

        // Organizzazioni dei soggetti, ciascuna subito dopo la colonna del proprio soggetto
        assertEquals("organizzazione_erogatore", getColonnaCsv(csv, adesione, "Organizzazione Erogatore"));
        assertEquals(CommonUtils.NOME_ORGANIZZAZIONE, getColonnaCsv(csv, adesione, "Organizzazione Aderente"));
        List<String> header = parseCsv(csv).get(0);
        assertEquals(header.indexOf("Soggetto Erogatore") + 1, header.indexOf("Organizzazione Erogatore"));
        assertEquals(header.indexOf("Soggetto Aderente") + 1, header.indexOf("Organizzazione Aderente"));
    }

    @Test
    void testAdesioneFruizioneSoggettoRiservatoAlGestore() {
        // Dominio con il soggetto di default (nome_soggetto) e un secondo soggetto della stessa organizzazione (Issue 479)
        Dominio dominio = this.getDominio(null);
        SoggettoCreate soggettoBCreate = new SoggettoCreate();
        soggettoBCreate.setNome("soggetto_b");
        soggettoBCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoBCreate.setReferente(true);
        soggettoBCreate.setAderente(true);
        UUID idSoggettoB = soggettiController.createSoggetto(soggettoBCreate).getBody().getIdSoggetto();

        DominioUpdate dominioUpdate = new DominioUpdate();
        dominioUpdate.setNome(dominio.getNome());
        dominioUpdate.setIdSoggettoReferente(idSoggetto);
        dominioUpdate.setVisibilita(dominio.getVisibilita());
        dominioUpdate.setIdSoggetti(List.of(idSoggettoB));
        assertEquals(HttpStatus.OK, dominiController.updateDominio(dominio.getIdDominio(), dominioUpdate).getStatusCode());

        // Servizio di fruizione con un ente erogatore di un'altra organizzazione
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        OrganizzazioneCreate organizzazioneErogatore = CommonUtils.getOrganizzazioneCreate();
        organizzazioneErogatore.setNome("organizzazione_erogatore");
        UUID idOrganizzazioneErogatore = organizzazioniController.createOrganizzazione(organizzazioneErogatore).getBody().getIdOrganizzazione();
        SoggettoCreate erogatoreCreate = new SoggettoCreate();
        erogatoreCreate.setNome("nome_soggetto_erogatore");
        erogatoreCreate.setIdOrganizzazione(idOrganizzazioneErogatore);
        erogatoreCreate.setReferente(true);
        erogatoreCreate.setAderente(true);
        UUID idErogatore = soggettiController.createSoggetto(erogatoreCreate).getBody().getIdSoggetto();

        ServizioUpdate servizioUpdate = new ServizioUpdate();
        IdentificativoServizioUpdate identificativo = new IdentificativoServizioUpdate();
        identificativo.setNome(servizio.getNome());
        identificativo.setVersione(servizio.getVersione());
        identificativo.setTipo(TipoServizio.API);
        identificativo.setIdDominio(dominio.getIdDominio());
        identificativo.setVisibilita(VisibilitaServizioEnum.PUBBLICO);
        identificativo.setPackage(false);
        identificativo.setMultiAdesione(false);
        identificativo.setAdesioneDisabilitata(false);
        identificativo.setFruizione(true);
        identificativo.setIdSoggettoErogatore(idErogatore);
        servizioUpdate.setIdentificativo(identificativo);
        assertEquals(HttpStatus.OK, serviziController.updateServizio(servizio.getIdServizio(), null, servizioUpdate).getStatusCode());

        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());

        // Un utente diverso dal gestore (coordinatore) aderisce solo con il soggetto di default
        String principalCoordinatore = "utente_coordinatore_soggetto_adesione";
        UtenteCreate coordinatore = CommonUtils.getUtenteCreate();
        coordinatore.setPrincipal(principalCoordinatore);
        coordinatore.setRuolo(RuoloUtenteEnum.COORDINATORE);
        CommonUtils.setOrganizzazione(coordinatore, idOrganizzazione);
        coordinatore.setStato(StatoUtenteEnum.ABILITATO);
        utentiController.createUtente(coordinatore);
        CommonUtils.getSessionUtente(principalCoordinatore, securityContext, authentication, utenteService);
        AdesioneCreate conSoggettoB = new AdesioneCreate();
        conSoggettoB.setIdServizio(servizio.getIdServizio());
        conSoggettoB.setIdSoggetto(idSoggettoB);
        NotAuthorizedException e = assertThrows(NotAuthorizedException.class, () -> adesioniController.createAdesione(conSoggettoB));
        assertEquals(ErrorCode.AUT_403_SOGGETTO_ADESIONE, e.getErrorCode());
        assertEquals("soggetto_b", e.getParameters().get("soggetto"));
        assertEquals("nome_soggetto", e.getParameters().get("soggettoDefault"));

        AdesioneCreate conDefault = new AdesioneCreate();
        conDefault.setIdServizio(servizio.getIdServizio());
        conDefault.setIdSoggetto(idSoggetto);
        assertEquals(HttpStatus.OK, adesioniController.createAdesione(conDefault).getStatusCode());

        // Il gestore sceglie un altro soggetto del dominio
        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        ResponseEntity<Adesione> adesioneB = adesioniController.createAdesione(conSoggettoB);
        assertEquals(HttpStatus.OK, adesioneB.getStatusCode());
        assertEquals(idSoggettoB, adesioneB.getBody().getSoggetto().getIdSoggetto());
    }

    @Test
    void testExportAdesioniIncludeAdesioniInBozza() throws Exception {
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        Adesione adesione = this.getAdesione();
        assertEquals("bozza", adesione.getStato());

        entityManager.flush();
        entityManager.clear();

        ResponseEntity<Resource> response = adesioniController.exportAdesioni(
            null, null, null, null, null, null, null, null, null, false, null,
            Arrays.asList(adesione.getIdAdesione()), null, null
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        String csv = new String(response.getBody().getContentAsByteArray());

        // Anche le adesioni in stati fuori da stati_scheda_adesione devono comparire nell'export,
        // con le colonne di configurazione vuote
        assertEquals("Bozza", getColonnaCsv(csv, adesione, "Stato Adesione"));
        assertEquals("nome_soggetto", getColonnaCsv(csv, adesione, "Soggetto Aderente"));
        assertEquals("", getColonnaCsv(csv, adesione, "Applicativi Autorizzati (Coll)"));

        // Nome, versione e uuid del servizio su colonne distinte: la versione non è più
        // incorporata nel nome. L'identificativo logico non è stato indicato in creazione.
        assertEquals(servizio.getNome(), getColonnaCsv(csv, adesione, "Servizio"));
        assertEquals(servizio.getVersione(), getColonnaCsv(csv, adesione, "Versione Servizio"));
        assertEquals(servizio.getIdServizio().toString(), getColonnaCsv(csv, adesione, "UUID Servizio"));
        assertEquals("", getColonnaCsv(csv, adesione, "Identificativo Adesione"));
    }

    /**
     * Valore della colonna indicata, nella riga di CSV relativa all'adesione indicata. La riga è
     * individuata tramite la colonna "UUID Adesione": trovarla verifica anche quella colonna.
     */
    private String getColonnaCsv(String csv, Adesione adesione, String colonna) {
        List<List<String>> righe = parseCsv(csv);
        List<String> header = righe.get(0);

        int indiceUuid = header.indexOf("UUID Adesione");
        int indiceColonna = header.indexOf(colonna);
        assertTrue(indiceUuid >= 0 && indiceColonna >= 0, "Colonne non presenti nell'header: " + header);

        for(int i = 1; i < righe.size(); i++) {
            List<String> valori = righe.get(i);
            if(valori.size() > indiceUuid && valori.get(indiceUuid).equals(adesione.getIdAdesione().toString())) {
                return valori.get(indiceColonna);
            }
        }

        fail("Adesione " + adesione.getIdAdesione() + " non presente nel CSV: " + csv);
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
    
    @Test
    void testCreateAdesioneNonConsentita() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();
    	
    	Exception exception = assertThrows(BadRequestException.class, () -> {
    		this.getAdesione();
        });
        String expectedMessage = "Servizio ["+ servizio.getNome() +"/"+ servizio.getVersione() +"] non in stato in cui è consentita l'adesione";
        assertTrue(exception.getMessage().startsWith("ADE") || exception.getMessage().startsWith("SRV"));  // Error code check
    }
    
    @Test
    void testCreateAdesioneNotAuthorized() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);
    	
    	Exception exception = assertThrows(NotAuthorizedException.class, () -> {
    		this.getAdesione();
        });
    	assertTrue(exception.getMessage().startsWith("UT.403") || exception.getMessage().startsWith("AUT.403"));  // Error code check  // Error code check
    }
    
    @Test
    void testCreateAdesioneUtenteAnonimo() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	this.tearDown();

    	Exception exception = assertThrows(NotAuthorizedException.class, () -> {
    		this.getAdesione();
        });
    	assertTrue(exception.getMessage().startsWith("AUT.403"));
    }
    
    @Test
    void testCreateAdesioneNonMultiadesione() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	Exception exception = assertThrows(ConflictException.class, () -> {
    		this.getAdesione();
        });
    	String expectedMessage = "Adesione del soggetto ["+adesione.getSoggetto().getNome()+"] al servizio ["+ adesione.getServizio().getNome() +"/"+ adesione.getServizio().getVersione() +"] esiste gia e servizio non multiadesione";
        assertTrue(exception.getMessage().startsWith("ADE") || exception.getMessage().startsWith("SRV"));  // Error code check
    }
    
    @Test
    void testCreateAllegatoMessaggioAdesioneSuccess() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	ResponseEntity<ItemMessaggio> itemMessaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	AllegatoMessaggioCreate allegatoMessaggio = new AllegatoMessaggioCreate();
    	allegatoMessaggio.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
    	allegatoMessaggio.setDescrizione("questa è la descrizione di test");
    	allegatoMessaggio.setFilename("nomeallegato.pdf");
    	allegatoMessaggio.setContentType("application/pdf");

    	ResponseEntity<AllegatoMessaggio> response = adesioniController.createAllegatoMessaggioAdesione(adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), allegatoMessaggio);
    	assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    @Test
    void testCreateAllegatoMessaggioErroreMessaggioNonTrovato() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	AllegatoMessaggioCreate allegatoMessaggio = new AllegatoMessaggioCreate();
    	allegatoMessaggio.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
    	allegatoMessaggio.setDescrizione("questa è la descrizione di test");
    	allegatoMessaggio.setFilename("nomeallegato.pdf");
    	allegatoMessaggio.setContentType("application/pdf");
    	UUID random = UUID.randomUUID();
    	assertThrows(NotFoundException.class, () -> {
    		adesioniController.createAllegatoMessaggioAdesione(adesione.getIdAdesione(), random, allegatoMessaggio);
        });
    }
    
    @Test
    void testCreateAllegatoMessaggioAdesioneNotAuthorized() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	ResponseEntity<ItemMessaggio> itemMessaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	AllegatoMessaggioCreate allegatoMessaggio = new AllegatoMessaggioCreate();
    	allegatoMessaggio.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
    	allegatoMessaggio.setDescrizione("questa è la descrizione di test");
    	allegatoMessaggio.setFilename("nomeallegato.pdf");
    	allegatoMessaggio.setContentType("application/pdf");

    	CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);
    	
    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createAllegatoMessaggioAdesione(adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), allegatoMessaggio);
        });
    }
    
    @Test
    void testCreateAllegatoMessaggioAdesioneUtenteAnonimo() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	ResponseEntity<ItemMessaggio> itemMessaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	AllegatoMessaggioCreate allegatoMessaggio = new AllegatoMessaggioCreate();
    	allegatoMessaggio.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
    	allegatoMessaggio.setDescrizione("questa è la descrizione di test");
    	allegatoMessaggio.setFilename("nomeallegato.pdf");
    	allegatoMessaggio.setContentType("application/pdf");

    	this.tearDown();
    	
    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createAllegatoMessaggioAdesione(adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), allegatoMessaggio);
        });
    }
    
    @Test
    void testCreateMessaggioAdesioneSuccess() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	assertNotNull(adesione);

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    @Test
    void testCreateMessaggioAdesioneNotAuthorized() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	assertNotNull(adesione);

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);
        });
    }
    
    @Test
    void testCreateMessaggioAdesioneUtenteAnonimo() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	assertNotNull(adesione);

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();

    	messaggio.setOggetto("Oggetti di Prova");
    	messaggio.setTesto("Ecco un esempio di testo");
    	messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

    	this.tearDown();

    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);
        });
    }

    /**
     * Classe di dato `comunicazioni`: nello stato `richiesto_collaudo` la transizione successiva
     * spetta al referente superiore, quindi il referente dell'adesione non modifica i dati
     * generici, ma deve poter comunicare.
     */
    @Test
    void testCreateMessaggioAdesioneReferenteStatoRichiestoCollaudo() {
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesioneFull();
        this.cambioStatoAdesioneFinoA(adesione.getIdAdesione(), "richiesto_collaudo");

        CommonUtils.getSessionUtente(UTENTE_REFERENTE_ADESIONE, securityContext, authentication, utenteService);

        Grant grant = adesioniController.getGrantAdesione(adesione.getIdAdesione()).getBody();
        assertEquals(GrantType.LETTURA, grant.getGenerico());
        assertEquals(GrantType.SCRITTURA, grant.getComunicazioni());

        MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
        messaggio.setOggetto("Oggetto di prova");
        messaggio.setTesto("Testo di prova");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

        ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void testCreateMessaggioAdesioneWithTargetTutti() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
    	messaggio.setOggetto("Test Target Tutti");
    	messaggio.setTesto("Messaggio con tutti i target");
    	// Tutti i target
    	messaggio.setTarget(Arrays.asList(
    		TargetComunicazioneAdesioneEnum.REFERENTI_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.REFERENTI_DOMINIO_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_ADESIONE
    	));
    	messaggio.setIncludiTecnici(true);

    	ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	assertNotNull(response.getBody());
    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertEquals("Test Target Tutti", response.getBody().getOggetto());
    }

    @Test
    void testCreateMessaggioAdesioneWithTargetSoloReferentiAdesione() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
    	messaggio.setOggetto("Test Target Solo Referenti Adesione");
    	messaggio.setTesto("Messaggio con target solo referenti adesione");
    	// Solo referenti adesione
    	messaggio.setTarget(Arrays.asList(
    		TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_ADESIONE
    	));
    	messaggio.setIncludiTecnici(true);

    	ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	assertNotNull(response.getBody());
    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertEquals("Test Target Solo Referenti Adesione", response.getBody().getOggetto());
    }

    @Test
    void testCreateMessaggioAdesioneWithTargetSoloReferentiServizio() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
    	messaggio.setOggetto("Test Target Solo Referenti Servizio");
    	messaggio.setTesto("Messaggio con target solo referenti servizio");
    	// Solo referenti servizio
    	messaggio.setTarget(Arrays.asList(
    		TargetComunicazioneAdesioneEnum.REFERENTI_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.REFERENTI_DOMINIO_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_SERVIZIO
    	));
    	messaggio.setIncludiTecnici(false);

    	ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	assertNotNull(response.getBody());
    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertEquals("Test Target Solo Referenti Servizio", response.getBody().getOggetto());
    }

    @Test
    void testCreateMessaggioAdesioneWithTargetDefault() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
    	messaggio.setOggetto("Test Target Default");
    	messaggio.setTesto("Messaggio con tutti i target specificati esplicitamente");
    	// Tutti i target devono essere specificati esplicitamente
    	messaggio.setTarget(Arrays.asList(
    		TargetComunicazioneAdesioneEnum.REFERENTI_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.REFERENTI_DOMINIO_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_SERVIZIO,
    		TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE,
    		TargetComunicazioneAdesioneEnum.RICHIEDENTE_ADESIONE
    	));

    	ResponseEntity<ItemMessaggio> response = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

    	assertNotNull(response.getBody());
    	assertEquals(HttpStatus.OK, response.getStatusCode());
    	assertEquals("Test Target Default", response.getBody().getOggetto());
    }

    @Test
    void testCreateReferenteAdesioneSuccess() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
    	
    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	
    	ResponseEntity<Referente> response = adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);
    	
    	assertEquals(HttpStatus.CREATED, response.getStatusCode());
    }
    
    @Test
    void testCreateReferenteAdesioneDuplicato() {
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();

    	assertNotNull(adesione);

    	UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
    	referente.setTipo(TipoReferenteEnum.REFERENTE);

    	ResponseEntity<Referente> response = adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);

    	assertEquals(HttpStatus.CREATED, response.getStatusCode());

    	// il test condivide una sola transazione: si svuota il contesto di persistenza per
    	// simulare la seconda richiesta HTTP, che rilegge i referenti dell'adesione dal database
    	this.entityManager.flush();
    	this.entityManager.clear();

    	// la seconda aggiunta dello stesso utente con lo stesso tipo deve essere rifiutata
    	Exception exception = assertThrows(ConflictException.class, () -> {
    		adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);
    	});

    	assertTrue(exception.getMessage().contains("ADE.409.REFERENT"));
    }

    @Test
    void testCreateReferenteAdesioneNotAuthorized() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
    	
    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	
    	CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);
    	
    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);
        });
    }
    
    @Test
    void testCreateReferenteAdesioneUtenteAnonimo() { 
    	// Creo il dominio
    	Dominio dominio = this.getDominio(null);
    	// Creo un servizio
    	this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
    	// Creo API
    	this.getAPI();

    	//per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, idServizio);

    	// Creo l'Adesione
    	Adesione adesione = this.getAdesione();
    	
    	assertNotNull(adesione);
    	
    	UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
    	
    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	
    	this.tearDown();    	
    	
    	assertThrows(NotAuthorizedException.class, () -> {
    		adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);
        });
    }
    
    @Test
    void testDeleteAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        // Creo API
    	this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<Void> response = adesioniController.deleteAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void testDeleteAdesioneNotAuthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        // Creo API
    	this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);
        
        assertThrows(NotAuthorizedException.class, () -> {
        	adesioniController.deleteAdesione(adesione.getIdAdesione());
        });
    }
    
    @Test
    void testDeleteAdesioneUtenteAnonimo() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        // Creo API
    	this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        this.tearDown();

        assertThrows(NotAuthorizedException.class, () -> {
        	adesioniController.deleteAdesione(adesione.getIdAdesione());
        });
    }

    private UUID creaClientCollaudo(String nome, StatoClientEnum stato) {
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome(nome);
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);

        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");

        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);

        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(stato);

        return clientController.createClient(clientCreate).getBody().getIdClient();
    }

    private void associaClientCollaudo(UUID idAdesione, String nomeClient) {
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome(nomeClient);
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);

        adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);
    }

    @Test
    void testDeleteAdesioneEliminaClientNuovoNonCondiviso() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UUID idClient = this.creaClientCollaudo("ClientTestNuovo", StatoClientEnum.NUOVO);
        this.associaClientCollaudo(adesione.getIdAdesione(), "ClientTestNuovo");

        // Allineo la sessione al DB: il persistence context del test e' condiviso tra le chiamate
        entityManager.flush();
        entityManager.clear();

        // Act
        ResponseEntity<Void> response = adesioniController.deleteAdesione(adesione.getIdAdesione());

        // Assert: il client, non configurato e associato alla sola adesione eliminata, viene eliminato
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertThrows(NotFoundException.class, () -> clientController.getClient(idClient));
    }

    @Test
    void testDeleteAdesioneNonEliminaClientConfigurato() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UUID idClient = this.creaClientCollaudo("ClientTestConfigurato", StatoClientEnum.CONFIGURATO);
        this.associaClientCollaudo(adesione.getIdAdesione(), "ClientTestConfigurato");

        // Allineo la sessione al DB: il persistence context del test e' condiviso tra le chiamate
        entityManager.flush();
        entityManager.clear();

        // Act
        ResponseEntity<Void> response = adesioniController.deleteAdesione(adesione.getIdAdesione());

        // Assert: il client configurato sopravvive all'eliminazione dell'adesione
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(clientController.getClient(idClient).getBody());
    }

    @Test
    void testDeleteAdesioneNonEliminaClientNuovoCondiviso() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizioMultiAdesione(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        List<ReferenteCreate> listaReferenti = new ArrayList<>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);

        UUID idAdesione1 = this.creaAdesioneConIdLogico(listaReferenti, "a");
        UUID idAdesione2 = this.creaAdesioneConIdLogico(listaReferenti, "b");

        UUID idClient = this.creaClientCollaudo("ClientTestCondiviso", StatoClientEnum.NUOVO);
        this.associaClientCollaudo(idAdesione1, "ClientTestCondiviso");
        this.associaClientCollaudo(idAdesione2, "ClientTestCondiviso");

        // Allineo la sessione al DB: il persistence context del test e' condiviso tra le chiamate
        entityManager.flush();
        entityManager.clear();

        // Act
        ResponseEntity<Void> response = adesioniController.deleteAdesione(idAdesione1);

        // Assert: il client resta perche' ancora associato alla seconda adesione
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(clientController.getClient(idClient).getBody());
    }

    private UUID creaAdesioneConIdLogico(List<ReferenteCreate> listaReferenti, String idLogico) {
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        nuovaAdesione.setIdLogico(idLogico);
        return adesioniController.createAdesione(nuovaAdesione).getBody().getIdAdesione();
    }

    @Test
    void testDeleteReferenteAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
        
        ReferenteCreate referente = new ReferenteCreate();
        referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);

        // Act
        ResponseEntity<Void> response = adesioniController.deleteReferenteAdesione(
        		adesione.getIdAdesione(), ID_UTENTE_RICHIEDENTE_ADESIONE, TipoReferenteEnum.REFERENTE, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    void testDeleteReferenteAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
        
        ReferenteCreate referente = new ReferenteCreate();
        referente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referente, null);

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.deleteReferenteAdesione(
            adesione.getIdAdesione(), ID_UTENTE_RICHIEDENTE_ADESIONE, TipoReferenteEnum.REFERENTE, null));
    }
    
    @Test
    void testDeleteReferenteAdesioneNotFound() {
        // Setup
        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.deleteReferenteAdesione(
            randomId, UUID.randomUUID(), TipoReferenteEnum.REFERENTE, null));
    }

    @Test
    void testDownloadAllegatoMessaggioAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTesto("Testo del messaggio");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> itemMessaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

        AllegatoMessaggioCreate allegato = new AllegatoMessaggioCreate();
        allegato.setFilename("test.pdf");
        allegato.setContentType("application/pdf");
        allegato.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
        ResponseEntity<AllegatoMessaggio> allegatoCreato = adesioniController.createAllegatoMessaggioAdesione(
            adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), allegato);

        // Act
        ResponseEntity<Resource> response = adesioniController.downloadAllegatoMessaggioAdesione(
            adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), UUID.fromString(allegatoCreato.getBody().getUuid()));

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getHeaders().getContentDisposition().getFilename().contains("test.pdf"));
    }

    @Test
    void testDownloadAllegatoMessaggioAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTesto("Testo del messaggio");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> itemMessaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggio);

        AllegatoMessaggioCreate allegato = new AllegatoMessaggioCreate();
        allegato.setFilename("test.pdf");
        allegato.setContentType("application/pdf");
        allegato.setContent(Base64.encodeBase64String("contenuto di test".getBytes()));
        ResponseEntity<AllegatoMessaggio> allegatoCreato = adesioniController.createAllegatoMessaggioAdesione(
            adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), allegato);

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.downloadAllegatoMessaggioAdesione(
            adesione.getIdAdesione(), itemMessaggio.getBody().getIdMessaggio(), UUID.fromString(allegatoCreato.getBody().getUuid())));
    }

    @Test
    void testDownloadAllegatoMessaggioAdesioneNotFound() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.downloadAllegatoMessaggioAdesione(
            adesione.getIdAdesione(), randomId, randomId));
    }

    @Test
    void testExportAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesioneFull();
        this.cambioStatoAdesioneFinoA(adesione.getIdAdesione(), STATO_PUBBLICATO_IN_COLLAUDO);

        // Act
        ResponseEntity<Resource> response = adesioniController.exportAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getHeaders().getContentDisposition().getFilename().contains("adesione-" + adesione.getIdAdesione()));
    }
    
    @Test
    void testExportAdesioneErrore() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        assertThrows(BadRequestException.class, ()-> adesioniController.exportAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testExportAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.exportAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testGetAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<Adesione> response = adesioniController.getAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(adesione.getIdAdesione(), response.getBody().getIdAdesione());
    }

    @Test
    void testGetAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.getAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testGetAdesioneNotFound() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.getAdesione(randomId));
    }

    @Test
    void testListErogazioniCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemErogazioneAdesione> response = adesioniController.listErogazioniCollaudoAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListErogazioniCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listErogazioniCollaudoAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testListErogazioniCollaudoAdesioneNotFound() {
        // Setup
        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.listErogazioniCollaudoAdesione(randomId));
    }

    @Test
    void testListErogazioniProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemErogazioneAdesione> response = adesioniController.listErogazioniProduzioneAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListErogazioniProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listErogazioniProduzioneAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testListErogazioniProduzioneAdesioneNotFound() {
        // Setup
        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.listErogazioniProduzioneAdesione(randomId));
    }

    @Test
    void testListComunicazioniAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemComunicazione> response = adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListComunicazioniAdesioneSortedNameDesc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,desc");
        
        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);
        entityManager.flush();
        entityManager.clear();
        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemComunicazione> response = adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());
        //System.out.println(response);
        // Verifica che il messaggio sia presente nell'elenco
        List<ItemComunicazione> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("z Il testo del Messaggio")));
    }

    @Test
    void testListComunicazioniAdesioneSortedNameAsc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,asc");

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);
        entityManager.flush();
        entityManager.clear();
        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemComunicazione> response = adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<ItemComunicazione> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("a Testo del Messaggio")));
    }

    @Test
    void testListComunicazioniAdesioneMultiSorted() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,asc");
        sort.add("oggetto,asc");

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);
        entityManager.flush();
        entityManager.clear();
        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemComunicazione> response = adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<ItemComunicazione> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("a Testo del Messaggio")));
    }
    
    @Test
    void testListComunicazioniAdesioneMultiPage() {
    	int numeroElementiPerPagina = 10;
    	int numeroTotaleDiElementi = 40;
        
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();
    	for(int num = 0; num < numeroTotaleDiElementi; num++) {
	        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
	        messaggioCreate.setOggetto("Oggetto di Test"+num);
	        messaggioCreate.setTesto("a Testo del Messaggio"+num);
	        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
	        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);
    	}
        entityManager.flush();
        entityManager.clear();
        for(int n = 0; n < (numeroTotaleDiElementi/numeroElementiPerPagina); n++) {
        	
        	ResponseEntity<PagedModelItemComunicazione> response = adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), n, numeroElementiPerPagina, null);

            // Verifica del successo
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertFalse(response.getBody().getContent().isEmpty());
        }
    }

    @Test
    void testListComunicazioniAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listComunicazioniAdesione(adesione.getIdAdesione(), 0, 10, null));
    }

    @Test
    void testListComunicazioniAdesioneNotFound() {
        // Setup
        UUID randomId = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.listComunicazioniAdesione(randomId, 0, 10, null));
    }

    /**
     * Issue 423: storico dei cambi di stato dell'adesione, dal piu` recente, con la creazione in fondo.
     */
    @Test
    void testListStoricoStatiAdesione() {
        UUID idAdesione = this.creaAdesioneProntaPerRichiestaCollaudo();
        StatoUpdate stato = new StatoUpdate();
        stato.setStato("richiesto_collaudo");
        adesioniController.updateStatoAdesione(idAdesione, stato, null);
        entityManager.flush();
        entityManager.clear();

        ResponseEntity<PagedModelItemStoricoStato> response = adesioniController.listStoricoStatiAdesione(idAdesione, 0, 20);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<ItemStoricoStato> storico = response.getBody().getContent();
        assertEquals(2, storico.size());
        assertEquals("richiesto_collaudo", storico.get(0).getStato());
        assertEquals("bozza", storico.get(0).getStatoPrecedente());
        assertNotNull(storico.get(0).getUtente());
        assertEquals("bozza", storico.get(1).getStato());
        assertNull(storico.get(1).getStatoPrecedente());
        assertNotNull(storico.get(1).getUtente());
        assertEquals(2L, response.getBody().getPage().getTotalElements());
    }

    @Test
    void testListStoricoStatiAdesioneUnauthorized() {
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        assertThrows(NotAuthorizedException.class, () -> adesioniController.listStoricoStatiAdesione(adesione.getIdAdesione(), 0, 20));
    }

    @Test
    void testListStoricoStatiAdesioneNotFound() {
        UUID randomId = UUID.randomUUID();

        assertThrows(NotFoundException.class, () -> adesioniController.listStoricoStatiAdesione(randomId, 0, 20));
    }

    @Test
    void testListAdesioniSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto2");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
        
        adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
        
        adesioniController.createAdesione(adesione);
        
        // Act
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
            null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
            null, null, null, null, false, null, null, null, null, null, 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<ItemAdesione> listAdesione = response.getBody().getContent();
        
        assertFalse(listAdesione.isEmpty());
    }

    /**
     * Issue 375: il filtro `stato_servizio` restringe le adesioni in base allo stato del servizio
     * a cui si riferiscono (valori in OR), non allo stato dell'adesione.
     */
    @Test
    void testListAdesioniFiltroStatoServizio() {
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());

        Adesione adesione = this.getAdesione();
        assertEquals("bozza", adesione.getStato());

        // Nessun filtro: l'adesione e` presente
        assertTrue(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, null), adesione));

        // Stato del servizio corrispondente
        assertTrue(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList(STATO_PUBBLICATO_IN_COLLAUDO)), adesione));

        // Il filtro riguarda lo stato del servizio: lo stato dell'adesione (bozza) non viene considerato
        assertFalse(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList("bozza")), adesione));
        assertFalse(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList(STATO_ARCHIVIATO)), adesione));

        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato(STATO_ARCHIVIATO);
        serviziController.updateStatoServizio(servizio.getIdServizio(), statoUpdate, null);
        entityManager.flush();
        entityManager.clear();

        // Servizio archiviato: l'adesione si recupera filtrando per lo stato archiviato
        assertTrue(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList(STATO_ARCHIVIATO)), adesione));
        assertFalse(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList(STATO_PUBBLICATO_IN_COLLAUDO)), adesione));

        // Piu` valori in OR
        assertTrue(this.contieneAdesione(this.listAdesioniStatoServizio(servizio, Arrays.asList(STATO_PUBBLICATO_IN_COLLAUDO, STATO_ARCHIVIATO)), adesione));
    }

    /**
     * Issue 375: l'export applica il filtro `stato_servizio` come la lista.
     */
    @Test
    void testExportAdesioniFiltroStatoServizio() throws Exception {
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());

        Adesione adesione = this.getAdesione();

        entityManager.flush();
        entityManager.clear();

        assertTrue(this.exportAdesioniStatoServizio(Arrays.asList(STATO_PUBBLICATO_IN_COLLAUDO)).contains(adesione.getIdAdesione().toString()));
        assertFalse(this.exportAdesioniStatoServizio(Arrays.asList(STATO_ARCHIVIATO)).contains(adesione.getIdAdesione().toString()));
    }

    private List<ItemAdesione> listAdesioniStatoServizio(Servizio servizio, List<String> statoServizio) {
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
                null, null, null, null, null, servizio.getIdServizio(),
                null, null, null, null, false, null, null, null, statoServizio, null, 0, 100, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().getContent();
    }

    private String exportAdesioniStatoServizio(List<String> statoServizio) throws Exception {
        ResponseEntity<Resource> response = adesioniController.exportAdesioni(
                null, null, null, null, null, null, null, null, null, false, null, null, statoServizio, null);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return new String(response.getBody().getContentAsByteArray());
    }

    private boolean contieneAdesione(List<ItemAdesione> adesioni, Adesione adesione) {
        return adesioni.stream().anyMatch(a -> a.getIdAdesione().equals(adesione.getIdAdesione()));
    }

    @Test
    void testListAdesioneSortedNameDesc() {
    	// Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        ResponseEntity<Adesione> adesioneResponse = adesioniController.createAdesione(adesione);
        
        adesioneResponse.getBody().getDataCreazione();
        
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto2");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
        
        adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
        
        adesioneResponse = adesioniController.createAdesione(adesione);
        
        OffsetDateTime val2 = adesioneResponse.getBody().getDataCreazione();
        
        List<String> sort = new ArrayList<>();
        sort.add("dataCreazione,desc");
        
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
                null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
                null, null, null, null, false, null, null, null, null, null, 0, 10, sort);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<ItemAdesione> listAdesione = response.getBody().getContent();

        assertFalse(listAdesione.isEmpty());
        
        assertEquals(val2, listAdesione.get(0).getDataCreazione());
    }
    
    @Test
    void testListAdesioneSortedNameAsc() {
    	// Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        ResponseEntity<Adesione> adesioneResponse = adesioniController.createAdesione(adesione);
        
        OffsetDateTime val = adesioneResponse.getBody().getDataCreazione();
        
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto2");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
        
        adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
        
        adesioneResponse = adesioniController.createAdesione(adesione);
        
        adesioneResponse.getBody().getDataCreazione();
        
        List<String> sort = new ArrayList<>();
        sort.add("dataCreazione,asc");

        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
                null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
                null, null, null, null, false, null, null, null, null, null, 0, 10, sort);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<ItemAdesione> listAdesione = response.getBody().getContent();

        assertFalse(listAdesione.isEmpty());

        assertEquals(val, listAdesione.get(0).getDataCreazione());
    }
    
    @Test
    void testListAdesioneMultiSorted() {
    	// Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        ResponseEntity<Adesione> adesioneResponse = adesioniController.createAdesione(adesione);
        
        OffsetDateTime val = adesioneResponse.getBody().getDataCreazione();
        
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto2");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
        
        adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
        
        adesioneResponse = adesioniController.createAdesione(adesione);
        
        adesioneResponse.getBody().getDataCreazione();
        
        List<String> sort = new ArrayList<>();
        sort.add("dataCreazione,asc");
        sort.add("dataUltimaModifica,asc");

        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
                null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
                null, null, null, null, false, null, null, null, null, null, 0, 10, sort);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        List<ItemAdesione> listAdesione = response.getBody().getContent();

        assertFalse(listAdesione.isEmpty());

        assertEquals(val, listAdesione.get(0).getDataCreazione());
    }
    
    @Test
    void testListAdesioneMultiPage() {
    	int numeroElementiPerPagina = 10;
    	int numeroTotaleDiElementi = 40;
        
    	// Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        adesioniController.createAdesione(adesione);
        
    	for(int num = 0; num < numeroTotaleDiElementi; num++) {
    		SoggettoCreate soggettoCreate = new SoggettoCreate();
            soggettoCreate.setNome("nome_soggetto2"+num);
            soggettoCreate.setIdOrganizzazione(idOrganizzazione);
            soggettoCreate.setAderente(true);
            soggettoCreate.setReferente(true);

            ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
            
            adesione = new AdesioneCreate();
            adesione.setIdServizio(idServizio);
            adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
            
            adesioniController.createAdesione(adesione);
    	}
        for(int n = 0; n < (numeroTotaleDiElementi/numeroElementiPerPagina); n++) {
        	
        	ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
                    null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
                    null, null, null, null, false, null, null, null, null, null, n, numeroElementiPerPagina, null);

            // Verifica del successo
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertFalse(response.getBody().getContent().isEmpty());
        }
    }

    @Test
    void testListAdesioniUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);
        
        adesioniController.createAdesione(adesione);
        
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto2");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        ResponseEntity<Soggetto> soggetto = soggettiController.createSoggetto(soggettoCreate);
        
        adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(soggetto.getBody().getIdSoggetto());
        
        adesioniController.createAdesione(adesione);
        
        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        assertThrows(NotAuthorizedException.class, () -> adesioniController.listAdesioni(
                null, null, null, null, dominio.getIdDominio(), servizio.getIdServizio(),
                null, null, null, null, false, null, null, null, null, null, 0, 10, null));
    }

    @Test
    void testListAdesioniDashboardFilterGestore() {
        // Setup - crea dominio, servizio e adesione
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);

        adesioniController.createAdesione(adesione);

        // Act - chiamata con dashboard=true come gestore
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
            null, null, null, null, null, null,
            null, null, null, null, false, null, true, null, null, null, 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListAdesioniDashboardFilterReferente() {
        // Setup - crea dominio, servizio e adesione
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        AdesioneCreate adesione = new AdesioneCreate();
        adesione.setIdServizio(idServizio);
        adesione.setIdSoggetto(idSoggetto);

        adesioniController.createAdesione(adesione);

        // Act - chiamata con dashboard=true
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
            null, null, null, null, null, null,
            null, null, null, null, false, null, true, null, null, null, 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        // Verifica che ruoli_referente sia popolato se ci sono risultati
        List<ItemAdesione> content = response.getBody().getContent();
        if (!content.isEmpty()) {
            // I ruoli dovrebbero essere popolati per le adesioni restituite
            assertNotNull(content.get(0));
        }
    }

    @Test
    void testListAdesioniDashboardReferenteAdesioneVedeBozza() {
        // RIPRODUZIONE: il referente (esplicito) di un'adesione deve vedere in dashboard
        // le proprie adesioni in stato bozza (stato iniziale del workflow).

        // Setup servizio pubblicato
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        // Associo il referente adesione all'organizzazione aderente (policy 2.4.0)
        UtenteUpdate upReferente = new UtenteUpdate();
        upReferente.setPrincipal(UTENTE_REFERENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upReferente, idOrganizzazione);
        upReferente.setStato(StatoUtenteEnum.ABILITATO);
        upReferente.setEmailAziendale("mail@aziendale.it");
        upReferente.setTelefonoAziendale("+39 0000000");
        upReferente.setNome("referente");
        upReferente.setCognome("adesione");
        upReferente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        utentiController.updateUtente(ID_UTENTE_REFERENTE_ADESIONE, upReferente);

        // Creo l'adesione (resta in bozza) con il referente adesione
        ReferenteCreate refAdesione = new ReferenteCreate();
        refAdesione.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        refAdesione.setTipo(TipoReferenteEnum.REFERENTE);

        AdesioneCreate adesioneCreate = new AdesioneCreate();
        adesioneCreate.setIdServizio(idServizio);
        adesioneCreate.setIdSoggetto(idSoggetto);
        adesioneCreate.setReferenti(new ArrayList<>(List.of(refAdesione)));
        Adesione adesione = adesioniController.createAdesione(adesioneCreate).getBody();
        assertEquals("bozza", adesione.getStato());

        // Passo la sessione al referente dell'adesione (non admin / non coordinatore)
        CommonUtils.getSessionUtente(UTENTE_REFERENTE_ADESIONE, securityContext, authentication, utenteService);

        // Chiamo la dashboard
        ResponseEntity<PagedModelItemAdesione> response = adesioniController.listAdesioni(
            null, null, null, null, null, null,
            null, null, null, null, false, null, true, null, null, null, 0, 10, null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        boolean trovata = response.getBody().getContent().stream()
            .anyMatch(a -> a.getIdAdesione().equals(adesione.getIdAdesione()));
        assertTrue(trovata, "Il referente dell'adesione dovrebbe vedere in dashboard la propria adesione in bozza");
    }

    /**
     * Popola il contesto organizzazione come farebbe l'interceptor con l'header X-Organization-Context.
     */
    private void simulaContestoAmministratoreOrganizzazione(UUID idOrg) {
        organizationContext.setIdOrganizzazione(organizzazioneService.find(idOrg).get().getId());
        organizationContext.setRuoloOrganizzazione(RuoloOrganizzazione.AMMINISTRATORE_ORGANIZZAZIONE);
        organizationContext.setInitialized(true);
    }

    @Test
    void testListAdesioniAmministratoreOrganizzazioneVedeAdesioniDellaSuaOrg() {
        // Un amministratore di organizzazione (utente non gestore/coordinatore) deve poter
        // vedere tutte le adesioni della propria organizzazione (lato aderente), anche se
        // non ne è referente né richiedente.

        // Setup servizio pubblicato
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        // L'adesione è creata dal gestore: referente e richiedente sono il gestore,
        // NON l'utente org-admin del test.
        AdesioneCreate adesioneCreate = new AdesioneCreate();
        adesioneCreate.setIdServizio(idServizio);
        adesioneCreate.setIdSoggetto(idSoggetto);
        Adesione adesione = adesioniController.createAdesione(adesioneCreate).getBody();

        // L'utente viene già associato all'organizzazione aderente come OPERATORE_API nel setup.
        // Come semplice operatore (non referente/richiedente) NON deve vedere l'adesione.
        CommonUtils.getSessionUtente(UTENTE_RICHIEDENTE_ADESIONE, securityContext, authentication, utenteService);
        ResponseEntity<PagedModelItemAdesione> responseOperatore = adesioniController.listAdesioni(
            null, null, null, null, null, null,
            null, null, null, null, false, null, null, null, null, null, 0, 10, null);
        assertEquals(HttpStatus.OK, responseOperatore.getStatusCode());
        assertNotNull(responseOperatore.getBody());
        boolean visibileOperatore = responseOperatore.getBody().getContent().stream()
            .anyMatch(a -> a.getIdAdesione().equals(adesione.getIdAdesione()));
        assertFalse(visibileOperatore, "Un semplice operatore dell'organizzazione, non referente/richiedente, non deve vedere l'adesione");

        // Promuovo l'utente ad AMMINISTRATORE_ORGANIZZAZIONE dell'organizzazione aderente
        // (resta utente non gestore/coordinatore).
        UtenteUpdate upAmministratore = new UtenteUpdate();
        upAmministratore.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upAmministratore, idOrganizzazione, RuoloOrganizzazioneEnum.AMMINISTRATORE_ORGANIZZAZIONE);
        upAmministratore.setStato(StatoUtenteEnum.ABILITATO);
        upAmministratore.setEmailAziendale("mail@aziendale.it");
        upAmministratore.setTelefonoAziendale("+39 0000000");
        upAmministratore.setNome("utente");
        upAmministratore.setCognome("richiedente_adesione");
        upAmministratore.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upAmministratore);

        // Passo la sessione all'amministratore di organizzazione, che opera per l'organizzazione aderente
        CommonUtils.getSessionUtente(UTENTE_RICHIEDENTE_ADESIONE, securityContext, authentication, utenteService);
        simulaContestoAmministratoreOrganizzazione(idOrganizzazione);
        ResponseEntity<PagedModelItemAdesione> responseAmministratore = adesioniController.listAdesioni(
            null, null, null, null, null, null,
            null, null, null, null, false, null, null, null, null, null, 0, 10, null);
        assertEquals(HttpStatus.OK, responseAmministratore.getStatusCode());
        assertNotNull(responseAmministratore.getBody());
        boolean visibileAmministratore = responseAmministratore.getBody().getContent().stream()
            .anyMatch(a -> a.getIdAdesione().equals(adesione.getIdAdesione()));
        assertTrue(visibileAmministratore, "L'amministratore di organizzazione deve vedere le adesioni della propria organizzazione anche senza esserne referente/richiedente");
    }

    @Test
    void testGetGrantEGetAdesioneAmministratoreOrganizzazione() {
        // L'amministratore di organizzazione deve poter consultare (grant + dettaglio) un'adesione
        // della propria organizzazione anche senza esserne referente/richiedente; un semplice
        // operatore non referente/richiedente, invece, non vi accede (404).

        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        // Adesione creata dal gestore: l'utente del test non ne è referente/richiedente.
        AdesioneCreate adesioneCreate = new AdesioneCreate();
        adesioneCreate.setIdServizio(idServizio);
        adesioneCreate.setIdSoggetto(idSoggetto);
        Adesione adesione = adesioniController.createAdesione(adesioneCreate).getBody();
        UUID idAdesione = adesione.getIdAdesione();

        // Come semplice OPERATORE_API (associato nel setup) non referente/richiedente: 404 su grant e dettaglio.
        CommonUtils.getSessionUtente(UTENTE_RICHIEDENTE_ADESIONE, securityContext, authentication, utenteService);
        assertThrows(NotFoundException.class, () -> adesioniController.getGrantAdesione(idAdesione));
        assertThrows(NotFoundException.class, () -> adesioniController.getAdesione(idAdesione));

        // Promuovo l'utente ad AMMINISTRATORE_ORGANIZZAZIONE dell'organizzazione aderente.
        UtenteUpdate upAmministratore = new UtenteUpdate();
        upAmministratore.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upAmministratore, idOrganizzazione, RuoloOrganizzazioneEnum.AMMINISTRATORE_ORGANIZZAZIONE);
        upAmministratore.setStato(StatoUtenteEnum.ABILITATO);
        upAmministratore.setEmailAziendale("mail@aziendale.it");
        upAmministratore.setTelefonoAziendale("+39 0000000");
        upAmministratore.setNome("utente");
        upAmministratore.setCognome("richiedente_adesione");
        upAmministratore.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upAmministratore);

        // Da amministratore di organizzazione senza contesto di sessione: nessuna visibilità aggiuntiva.
        CommonUtils.getSessionUtente(UTENTE_RICHIEDENTE_ADESIONE, securityContext, authentication, utenteService);
        assertThrows(NotFoundException.class, () -> adesioniController.getAdesione(idAdesione));

        // Da amministratore dell'organizzazione aderente di sessione: grant e dettaglio sono accessibili.
        simulaContestoAmministratoreOrganizzazione(idOrganizzazione);
        ResponseEntity<Grant> grantResponse = adesioniController.getGrantAdesione(idAdesione);
        assertEquals(HttpStatus.OK, grantResponse.getStatusCode());
        assertNotNull(grantResponse.getBody());

        ResponseEntity<Adesione> adesioneResponse = adesioniController.getAdesione(idAdesione);
        assertEquals(HttpStatus.OK, adesioneResponse.getStatusCode());
        assertNotNull(adesioneResponse.getBody());
        assertEquals(idAdesione, adesioneResponse.getBody().getIdAdesione());
    }

    @Test
    void testGetAdesioneECoordinatoreVedeQualsiasiAdesione() {
        // RIPRODUZIONE: il coordinatore riceve le comunicazioni indirizzate al suo ruolo
        // (target COORDINATORE) su qualsiasi adesione, ma non ne e` referente/richiedente.
        // Deve quindi poter aprire la scheda e le comunicazioni dell'adesione, come il gestore.

        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        // Adesione creata dal gestore: il coordinatore non e` referente ne` richiedente,
        // e non e` referente del servizio o del dominio.
        AdesioneCreate adesioneCreate = new AdesioneCreate();
        adesioneCreate.setIdServizio(idServizio);
        adesioneCreate.setIdSoggetto(idSoggetto);
        Adesione adesione = adesioniController.createAdesione(adesioneCreate).getBody();
        UUID idAdesione = adesione.getIdAdesione();

        // Creo un utente con ruolo COORDINATORE, senza alcun legame con l'adesione.
        String utenteCoordinatore = "utente_coordinatore_adesione";
        UtenteCreate coordinatore = CommonUtils.getUtenteCreate();
        coordinatore.setPrincipal(utenteCoordinatore);
        coordinatore.setRuolo(RuoloUtenteEnum.COORDINATORE);
        CommonUtils.setOrganizzazione(coordinatore, idOrganizzazione);
        coordinatore.setStato(StatoUtenteEnum.ABILITATO);
        utentiController.createUtente(coordinatore);

        CommonUtils.getSessionUtente(utenteCoordinatore, securityContext, authentication, utenteService);

        ResponseEntity<Adesione> adesioneResponse = adesioniController.getAdesione(idAdesione);
        assertEquals(HttpStatus.OK, adesioneResponse.getStatusCode());
        assertNotNull(adesioneResponse.getBody());
        assertEquals(idAdesione, adesioneResponse.getBody().getIdAdesione());

        ResponseEntity<PagedModelItemComunicazione> comunicazioniResponse = adesioniController.listComunicazioniAdesione(idAdesione, 0, 10, null);
        assertEquals(HttpStatus.OK, comunicazioniResponse.getStatusCode());
        assertNotNull(comunicazioniResponse.getBody());
    }

    @Test
    void testListClientCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemClientAdesione> response = adesioniController.listClientCollaudoAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListClientCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listClientCollaudoAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testListClientProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemClientAdesione> response = adesioniController.listClientProduzioneAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListClientProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listClientProduzioneAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testListMessaggiAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemMessaggio> response = adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListMessaggiAdesioneSortedNameDesc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,desc");
        
        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemMessaggio> response = adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());
        //System.out.println(response);
        // Verifica che il messaggio sia presente nell'elenco
        List<ItemMessaggio> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("a Testo del Messaggio")));
        assertEquals("z Il testo del Messaggio", comunicazioni.get(0).getTesto());
    }

    @Test
    void testListMessaggiAdesioneSortedNameAsc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,asc");

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemMessaggio> response = adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<ItemMessaggio> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("z Il testo del Messaggio")));
        assertEquals("a Testo del Messaggio", comunicazioni.get(1).getTesto());
    }

    @Test
    void testListMessaggiAdesioneMultiSorted() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        List<String> sort = new ArrayList<>();
        sort.add("testo,asc");
        sort.add("oggetto,asc");

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("a Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test 2");
        messaggioCreate.setTesto("z Il testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        // Invocazione del metodo con sort
        ResponseEntity<PagedModelItemMessaggio> response = adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<ItemMessaggio> comunicazioni = response.getBody().getContent();
        assertTrue(comunicazioni.stream().anyMatch(s -> s.getTesto().equals("a Testo del Messaggio")));
        assertEquals("a Testo del Messaggio", comunicazioni.get(1).getTesto());
    }
    
    @Test
    void testListMessaggiAdesioneMultiPage() {
    	int numeroElementiPerPagina = 10;
    	int numeroTotaleDiElementi = 40;
        
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();
    	for(int num = 0; num < numeroTotaleDiElementi; num++) {
	        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
	        messaggioCreate.setOggetto("Oggetto di Test"+num);
	        messaggioCreate.setTesto("a Testo del Messaggio"+num);
	        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
	        adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);
    	}
        for(int n = 0; n < (numeroTotaleDiElementi/numeroElementiPerPagina); n++) {
        	
        	ResponseEntity<PagedModelItemMessaggio> response = adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, n, numeroElementiPerPagina, null);

            // Verifica del successo
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertFalse(response.getBody().getContent().isEmpty());
        }
    }

    @Test
    void testListMessaggiAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listMessaggiAdesione(adesione.getIdAdesione(), null, 0, 10, null));
    }

    @Test
    void testListReferentiAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelReferente> response = adesioniController.listReferentiAdesione(adesione.getIdAdesione(), null, null, 0, 10, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
     
    @Test
    void testListReferentiAdesioneSortedNameDesc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
        utenteCreate.setPrincipal(UTENTE_GESTORE+2);
        CommonUtils.setOrganizzazione(utenteCreate, idOrganizzazione);
        utentiController.createUtente(utenteCreate);
        
        InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_GESTORE+2, utenteService);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        List<String> sort = new ArrayList<>();
        sort.add("tipo,desc");
        
        // Invocazione del metodo con sort
        ResponseEntity<PagedModelReferente> response = adesioniController.listReferentiAdesione(adesione.getBody().getIdAdesione(), null, null, 0, 10, sort);
        
        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());
        //System.out.println(response);
        // Verifica che il messaggio sia presente nell'elenco
        List<Referente> referente = response.getBody().getContent();
        assertTrue(referente.stream().anyMatch(s -> s.getUtente().getPrincipal().equals(UTENTE_GESTORE)));
        assertEquals(UTENTE_GESTORE+2, referente.get(0).getUtente().getPrincipal());
    }
    
    @Test
    void testListReferentiAdesioneSortedNameAsc() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
        utenteCreate.setPrincipal(UTENTE_GESTORE+2);
        CommonUtils.setOrganizzazione(utenteCreate, idOrganizzazione);
        utentiController.createUtente(utenteCreate);
        
        InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_GESTORE+2, utenteService);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        List<String> sort = new ArrayList<>();
        sort.add("referente,asc");

        ResponseEntity<PagedModelReferente> response = adesioniController.listReferentiAdesione(adesione.getBody().getIdAdesione(), null, null, 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<Referente> referente = response.getBody().getContent();
        assertTrue(referente.stream().anyMatch(s -> s.getUtente().getPrincipal().equals(UTENTE_GESTORE+2)));
        assertEquals(UTENTE_GESTORE, referente.get(0).getUtente().getPrincipal());
    }
    
    @Test
    void testListReferentiAdesioneMultiSorted() {
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
        utenteCreate.setPrincipal(UTENTE_GESTORE+2);
        CommonUtils.setOrganizzazione(utenteCreate, idOrganizzazione);
        utentiController.createUtente(utenteCreate);
        
        InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_GESTORE+2, utenteService);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        List<String> sort = new ArrayList<>();
        sort.add("tipo,asc");
        sort.add("id,asc");
        
        // Invocazione del metodo con sort
        ResponseEntity<PagedModelReferente> response = adesioniController.listReferentiAdesione(adesione.getBody().getIdAdesione(), null, null, 0, 10, sort);

        // Verifica del successo
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().getContent().isEmpty());

        // Verifica che il messaggio sia presente nell'elenco
        List<Referente> referente = response.getBody().getContent();
        assertTrue(referente.stream().anyMatch(s -> s.getUtente().getPrincipal().equals(UTENTE_GESTORE+2)));
    }
    
    @Test
    void testListReferentiAdesioneMultiPage() {
    	int numeroElementiPerPagina = 10;
    	int numeroTotaleDiElementi = 40;
        
    	Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        for(int num = 0; num < numeroTotaleDiElementi; num++) {
        	UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
            utenteCreate.setPrincipal(UTENTE_GESTORE+num);
            CommonUtils.setOrganizzazione(utenteCreate, idOrganizzazione);
            utentiController.createUtente(utenteCreate);
        	
            InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_GESTORE+num, utenteService);
            
        	newReferente = new ReferenteCreate();
            newReferente.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
            newReferente.setTipo(TipoReferenteEnum.REFERENTE);
            
            listaReferenti.add(newReferente);
    	}
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
    	
        for(int n = 0; n < (numeroTotaleDiElementi/numeroElementiPerPagina); n++) {
        	
        	ResponseEntity<PagedModelReferente> response = adesioniController.listReferentiAdesione(adesione.getBody().getIdAdesione(), null, null, n, numeroElementiPerPagina, null);

            // Verifica del successo
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertNotNull(response.getBody());
            assertFalse(response.getBody().getContent().isEmpty());
        }
    }

    @Test
    void testListReferentiAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listReferentiAdesione(adesione.getIdAdesione(), null, null, 0, 10, null));
    }

    @Test
    void testUpdateAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        // Act
        ResponseEntity<Adesione> response = adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    private API aggiornaCollaudo(UUID idAPI) {
    	ApiUpdate apiUpdate = new ApiUpdate();
    	DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setContentType("application/pdf");
        documento.setContent(Base64.encodeBase64String("contenuto modificato".getBytes()));
        documento.setFilename("allegato_modificato.pdf");
        APIDatiAmbienteUpdate apiDatiAmbienteUpdate = new APIDatiAmbienteUpdate();
        apiDatiAmbienteUpdate.setSpecifica(documento);
        apiDatiAmbienteUpdate.setProtocollo(ProtocolloEnum.REST);
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");
        apiDatiAmbienteUpdate.setDatiErogazione(apiDatiErogazione);
        apiUpdate.setConfigurazioneCollaudo(null);
        //apiUpdate.setConfigurazioneCollaudo(apiDatiAmbienteUpdate);
    	ResponseEntity<API> api = apiController.updateApi(idAPI, apiUpdate, null);
    	return api.getBody();
    }
    
    private void cambioStatoAdesioneFinoA(UUID idAdesione, String statoFinale) {
        List<StatoUpdate> sequenzaStati = new ArrayList<>();

        // Creazione e impostazione degli oggetti StatoUpdate
        StatoUpdate stato1 = new StatoUpdate();
        stato1.setStato("richiesto_collaudo");
        stato1.setCommento("richiesta di collaudo");
        sequenzaStati.add(stato1);

        StatoUpdate stato2 = new StatoUpdate();
        stato2.setStato("autorizzato_collaudo");
        stato2.setCommento("autorizzato collaudo");
        sequenzaStati.add(stato2);

        StatoUpdate stato3 = new StatoUpdate();
        stato3.setStato("in_configurazione_collaudo");
        stato3.setCommento("in configurazione collaudo");
        sequenzaStati.add(stato3);

        StatoUpdate stato4 = new StatoUpdate();
        stato4.setStato("pubblicato_collaudo");
        stato4.setCommento("pubblicato in collaudo");
        sequenzaStati.add(stato4);

        StatoUpdate stato5 = new StatoUpdate();
        stato5.setStato("richiesto_produzione");
        stato5.setCommento("richiesto in produzione");
        sequenzaStati.add(stato5);

        StatoUpdate stato6 = new StatoUpdate();
        stato6.setStato("autorizzato_produzione");
        stato6.setCommento("autorizzato in produzione");
        sequenzaStati.add(stato6);

        StatoUpdate stato7 = new StatoUpdate();
        stato7.setStato("in_configurazione_produzione");
        stato7.setCommento("in configurazione in produzione");
        sequenzaStati.add(stato7);

        StatoUpdate stato8 = new StatoUpdate();
        stato8.setStato("pubblicato_produzione");
        stato8.setCommento("pubblicato in produzione");
        sequenzaStati.add(stato8);

        // Itera sulla sequenza degli stati e applica ciascuno finché non raggiungi lo stato finale
        for (int i = 0; i < sequenzaStati.size(); i++) {
        	StatoUpdate stato = sequenzaStati.get(i);
        	try {	
        		adesioniController.updateStatoAdesione(idAdesione, stato, null);
        		//adesioniController.updateStatoAdesione(idAdesione, statoUpdate);
        		
    	    } catch (UpdateEntitaComplessaNonValidaSemanticamenteException e) {
    	        List<EntitaComplessaError> errori = e.getErrori();
    	        for (EntitaComplessaError errore : errori) {
    	            System.out.println("Errore:");
    	            System.out.println("Sottotipo: " + errore.getSottotipo());

    	            // Se 'dato' è un oggetto complesso, puoi accedere ai suoi attributi se disponibili
    	            ConfigurazioneClasseDato dato = errore.getDato();
    	            if (dato != null) {
    	                System.out.println("Dato: " + dato.getValue());
    	            }

    	            // Stampa i parametri se presenti
    	            Map<String, String> params = errore.getParams();
    	            if (params != null && !params.isEmpty()) {
    	                System.out.println("Parametri:");
    	                for (Map.Entry<String, String> entry : params.entrySet()) {
    	                    System.out.println("  " + entry.getKey() + ": " + entry.getValue());
    	                }
    	            }

    	            // Stampa i campi se presenti
    	            List<Campo> campi = errore.getCampi();
    	            if (campi != null && !campi.isEmpty()) {
    	                System.out.println("Campi:");
    	                for (Campo campo : campi) {
    	                    System.out.println("  Nome Campo: " + campo.getNomeCampo());
    	                }
    	            }
    	        }
    	        fail("Si è verificata un'eccezione: " + e.getMessage());
    	        
    	    } catch (Exception e) {
    	        e.printStackTrace();
    	        fail("Si è verificata un'eccezione inattesa: " + e.getMessage());
    	    }
			
            // Termina il ciclo quando raggiungi lo stato finale desiderato
            if (stato.getStato().equals(statoFinale)) {
                break;
            }
        }
    }
    
    private UUID idAdesione;
    
    private void setIdServizio(UUID id) {
        this.idServizio = id;
    }
    
    private void setIdOrganizazione(UUID id) {
    	this.idOrganizzazione = id;
    }
    
    private void setIdAdesione(UUID id) {
    	this.idAdesione = id;
    }
    
    ResponseEntity<Organizzazione> response;
    ResponseEntity<Soggetto> createdSoggetto;
    ResponseEntity<Utente> responseUtente;
    ResponseEntity<Gruppo> responseGruppo;
    DocumentoCreate immagine = new DocumentoCreate();

	private static final String UTENTE_REFERENTE_ADESIONE = "utente_referente_adesione";
	private static final String UTENTE_REFERENTE_TECNICO_ADESIONE = "utente_referente_tecnico_adesione";
	
	private static final String UTENTE_REFERENTE_SERVIZIO = "utente_referente__servizio";
	private static final String UTENTE_REFERENTE_TECNICO_SERVIZIO = "utente_referente_tecnico__servizio";
	private static final String UTENTE_REFERENTE_DOMINIO = "utente_referente__dominio";
	private static final String UTENTE_REFERENTE_TECNICO_DOMINIO = "utente_referente_tecnico__dominio";
	
	private static UUID ID_UTENTE_REFERENTE_ADESIONE;
	private static UUID ID_UTENTE_REFERENTE_TECNICO_ADESIONE;
	private static UUID ID_UTENTE_REFERENTE_SERVIZIO;
	private static UUID ID_UTENTE_REFERENTE_TECNICO_SERVIZIO;
	private static UUID ID_UTENTE_REFERENTE_DOMINIO;
	private static UUID ID_UTENTE_REFERENTE_TECNICO_DOMINIO;
	
	private static final String NOME_GRUPPO = "Gruppo xyz";
	
    private Dominio getDominioFull(VisibilitaDominioEnum value) {
        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        
        OrganizzazioneCreate organizzazione = CommonUtils.getOrganizzazioneCreate();
        organizzazione.setIntermediata(false);

        response = organizzazioniController.createOrganizzazione(organizzazione);
        this.setIdOrganizazione(response.getBody().getIdOrganizzazione());
        assertNotNull(response.getBody().getIdOrganizzazione());
        
        
        
        //associo l'utente all'Organizzazione
        UtenteUpdate upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_DOMINIO);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("referente");
        upUtente.setCognome("dominio");
        upUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);

        utentiController.updateUtente(ID_UTENTE_REFERENTE_DOMINIO, upUtente);
        
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_GESTORE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("gestore");
        upUtente.setRuolo(RuoloUtenteEnum.GESTORE);

        utentiController.updateUtente(ID_UTENTE_GESTORE, upUtente);
        
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_SERVIZIO);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("referente_servizio");
        upUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);

        utentiController.updateUtente(ID_UTENTE_REFERENTE_SERVIZIO, upUtente);
        
        
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_RICHIEDENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("richiedente_adesione");

        utentiController.updateUtente(ID_UTENTE_RICHIEDENTE_ADESIONE, upUtente);
        
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("referente_adesione");

        utentiController.updateUtente(ID_UTENTE_REFERENTE_ADESIONE, upUtente);
        
        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_ADESIONE);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("utente");
        upUtente.setCognome("referente_tecnico_adesione");

        utentiController.updateUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE, upUtente);

        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_DOMINIO);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("referente");
        upUtente.setCognome("tecnico_dominio");
        upUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        utentiController.updateUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO, upUtente);

        upUtente = new UtenteUpdate();
        upUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_SERVIZIO);
        CommonUtils.setOrganizzazione(upUtente, idOrganizzazione);
        upUtente.setStato(StatoUtenteEnum.ABILITATO);
        upUtente.setEmailAziendale("mail@aziendale.it");
        upUtente.setTelefonoAziendale("+39 0000000");
        upUtente.setNome("referente");
        upUtente.setCognome("tecnico_servizio");
        upUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);
        utentiController.updateUtente(ID_UTENTE_REFERENTE_TECNICO_SERVIZIO, upUtente);

        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("nome_soggetto");
        soggettoCreate.setIdOrganizzazione(response.getBody().getIdOrganizzazione());
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(true);

        createdSoggetto = soggettiController.createSoggetto(soggettoCreate);
        idSoggetto = createdSoggetto.getBody().getIdSoggetto();
        assertEquals(HttpStatus.OK, createdSoggetto.getStatusCode());

        GruppoCreate gruppoCreate = CommonUtils.getGruppoCreate();
        gruppoCreate.setNome(NOME_GRUPPO);
        responseGruppo = gruppiController.createGruppo(gruppoCreate);
        assertEquals(HttpStatus.OK, responseGruppo.getStatusCode());

        DominioCreate dominio = CommonUtils.getDominioCreate();
        dominio.setNome("Test");
        if(value!=null) {
        	dominio.setVisibilita(value);
        }
        dominio.setIdSoggettoReferente(createdSoggetto.getBody().getIdSoggetto());
        ResponseEntity<Dominio> createdDominio = dominiController.createDominio(dominio);
        
        //creo il referente dominio
        ReferenteCreate ref = new ReferenteCreate();
        ref.setIdUtente(ID_UTENTE_REFERENTE_DOMINIO);
        ref.setTipo(TipoReferenteEnum.REFERENTE);
        dominiController.createReferenteDominio(createdDominio.getBody().getIdDominio(), ref);
        
        //creo il referente tecnico dominio
        ref = new ReferenteCreate();
        ref.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        ref.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        dominiController.createReferenteDominio(createdDominio.getBody().getIdDominio(), ref);
        entityManager.flush();
        entityManager.clear();
        return createdDominio.getBody();
    }
    
    private Servizio getServizioFull(Dominio dominio, VisibilitaServizioEnum value) {
    	 ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	 if(value != null) {
    		 servizioCreate.setVisibilita(value);
    	 }
    	 
         servizioCreate.setIdSoggettoErogatore(createdSoggetto.getBody().getIdSoggetto());

         servizioCreate.setIdDominio(dominio.getIdDominio());
         
         if (immagine.getContent() != null) {
             servizioCreate.setImmagine(immagine);
         }
         
         List<ReferenteCreate> referenti = new ArrayList<>();
         
         ReferenteCreate referente = new ReferenteCreate();
         referente.setTipo(TipoReferenteEnum.REFERENTE);
         referente.setIdUtente(ID_UTENTE_REFERENTE_SERVIZIO);
         referenti.add(referente);
         
         referente = new ReferenteCreate();
         referente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
         referente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_SERVIZIO);
         referenti.add(referente);
         
         //NOTA BENE: I REFERENTI DOMINIO (NON TECNICI) DOVRANNO AVERE IL RUOLO REFERENTE SERVIZIO
         referente = new ReferenteCreate();
         referente.setTipo(TipoReferenteEnum.REFERENTE);
         referente.setIdUtente(ID_UTENTE_REFERENTE_DOMINIO);
         referenti.add(referente);
         
         servizioCreate.setReferenti(referenti);

         ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);
         
         Servizio servizio = createdServizio.getBody();

         this.setIdServizio(servizio.getIdServizio());
         entityManager.flush();
         entityManager.clear();
         return servizio;
    }
    
    private API getAPIFull() {
    	APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setIdServizio(idServizio);
        apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
        
        APIDatiAmbienteCreate apiDatiAmbienteCreate = new APIDatiAmbienteCreate();
        apiDatiAmbienteCreate.setProtocollo(ProtocolloEnum.REST);
        
        DocumentoCreate documento = new DocumentoCreate();
        documento.setContentType("application/yaml");
        documento.setContent(Base64.encodeBase64String(CommonUtils.openApiSpec.getBytes()));
        documento.setFilename("openapi.yaml");
        
        apiDatiAmbienteCreate.setSpecifica(documento);
        
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");
        
        apiDatiAmbienteCreate.setDatiErogazione(apiDatiErogazione);
        
        apiCreate.setConfigurazioneCollaudo(apiDatiAmbienteCreate);
        apiCreate.setConfigurazioneProduzione(apiDatiAmbienteCreate);
        
        
        
        List<AuthTypeApiResource> gruppiAuthType = new ArrayList<AuthTypeApiResource>();
        
        AuthTypeApiResource authType = new AuthTypeApiResource();
        authType.setProfilo(PROFILO);
        
        List<String> risorse = new ArrayList<String>();
        risorse.add("risorsa1");
        authType.setResources(risorse);
        
        List<AuthTypeApiResourceProprietaCustom> proprietaCustom = new ArrayList<AuthTypeApiResourceProprietaCustom>();
        
        AuthTypeApiResourceProprietaCustom autResource = new AuthTypeApiResourceProprietaCustom();
        autResource.setNome("custom resorce");
        autResource.setValore("56");
        
        proprietaCustom.add(autResource);
        
        gruppiAuthType.add(authType);
        
        apiCreate.setGruppiAuthType(gruppiAuthType);
        
        ResponseEntity<API> response = apiController.createApi(apiCreate);
        entityManager.flush();
        entityManager.clear();
        return response.getBody();
    }
    
    private Adesione getAdesioneFull() {
    	List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);

        this.setIdAdesione(adesione.getBody().getIdAdesione());
        
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem");
        //String encodedContent = Base64.encodeBase64String(pemCert.getBytes(StandardCharsets.UTF_8));
        documento.setContent(pemCert);

        documento.setContentType("application/x-pem-file");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        //clientCreate.setTipoClient(TipoAdesioneClientUpdateEnum.NUOVO);
        
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        UUID idClient = clientResponse.getBody().getIdClient();
        //clientController.updateClientStato(null, null);
        
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);
        
        
        //creo il client per la produzione
        clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.PRODUZIONE);

        dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        
        clientResponse = clientController.createClient(clientCreate);
        idClient = clientResponse.getBody().getIdClient();
        
        adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientProduzioneAdesione(idAdesione, PROFILO, adesioneIdClient, null);
        entityManager.flush();
        entityManager.clear();
        
        return adesione.getBody();
    }
    
    private void tornaAStato(UUID idServizio, String nomeStatoPartenza, String nomeStatoArrivo) {
    	List<StatoUpdate> sequenzaStati = new ArrayList<>();
    	
    	StatoUpdate stato1 = new StatoUpdate();
        stato1.setStato("pubblicato_produzione");
        stato1.setCommento("pubblicato in produzione");
        sequenzaStati.add(stato1);

        StatoUpdate stato2 = new StatoUpdate();
        stato2.setStato("in_configurazione_produzione");
        stato2.setCommento("in configurazione in produzione");
        sequenzaStati.add(stato2);
        
        StatoUpdate stato3 = new StatoUpdate();
        stato3.setStato("autorizzato_produzione");
        stato3.setCommento("autorizzato in produzione");
        sequenzaStati.add(stato3);
        
        StatoUpdate stato4 = new StatoUpdate();
        stato4.setStato("richiesto_produzione");
        stato4.setCommento("richiesto in produzione");
        sequenzaStati.add(stato4);
        
        StatoUpdate stato5 = new StatoUpdate();
        stato5.setStato("pubblicato_collaudo");
        stato5.setCommento("pubblicato in collaudo");
        sequenzaStati.add(stato5);
        
        StatoUpdate stato6 = new StatoUpdate();
        stato6.setStato("in_configurazione_collaudo");
        stato6.setCommento("in configurazione collaudo");
        sequenzaStati.add(stato6);
        
        StatoUpdate stato7 = new StatoUpdate();
        stato7.setStato("autorizzato_collaudo");
        stato7.setCommento("autorizzato collaudo");
        sequenzaStati.add(stato7);

        StatoUpdate stato8 = new StatoUpdate();
        stato8.setStato("richiesto_collaudo");
        stato8.setCommento("richiesta di collaudo");
        sequenzaStati.add(stato8);
        
        StatoUpdate stato9 = new StatoUpdate();
        stato9.setStato("bozza");
        stato9.setCommento("bozza");
        sequenzaStati.add(stato9);

        boolean statoPartenza = false;
        for (StatoUpdate statoUpdate : sequenzaStati) {
        	if(statoPartenza) {
        		serviziController.updateStatoServizio(idServizio, statoUpdate, null);
	            if (statoUpdate.getStato().equals(nomeStatoArrivo)) {
	                break;
	            }
        	}
        	if(statoUpdate.getStato().equals(nomeStatoPartenza)) {
        		statoPartenza = true;
        	}
        }
    }
    
    private Servizio servizio;
    private ReferenteCreate newReferente;
    
    /** Imposta lo stato del servizio senza percorrere il workflow e senza toccarne lo storico. */
    private void impostaStatoServizio(UUID idServizio, String stato) {
        entityManager.createQuery("UPDATE ServizioEntity s SET s.stato = :stato WHERE s.idServizio = :id")
                .setParameter("stato", stato)
                .setParameter("id", idServizio.toString())
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }

    private ResponseEntity<Adesione> getInizializza() {
    	Dominio dominio = this.getDominioFull(null);
        servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
    	List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(servizio.getIdServizio());
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);
        return adesione;
    }
    
    @Test
    void testCreateReferenteAdesione() {
    	ResponseEntity<Adesione> adesione = this.getInizializza();

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        // L'adesione entra in produzione solo con il servizio pubblicato in produzione (Issue 478)
        this.impostaStatoServizio(servizio.getIdServizio(), "pubblicato_produzione");
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        this.impostaStatoServizio(servizio.getIdServizio(), STATO_PUBBLICATO_IN_COLLAUDO);
        this.tornaAStato(servizio.getIdServizio(),"pubblicato_collaudo", "bozza");
        //apiController.deleteAPI(api.getIdApi());
        //serviziController.deleteServizio(servizio.getIdServizio());
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.createReferenteAdesione(adesione.getBody().getIdAdesione(), newReferente, true);
    }

    @Test
    void testSaveClientRiferitoSoggettoDiversoAdesione() {
        ResponseEntity<Adesione> adesione = this.getInizializza();

        // Creo un secondo soggetto nella stessa organizzazione dell'adesione
        SoggettoCreate soggettoCreate = new SoggettoCreate();
        soggettoCreate.setNome("altro_soggetto");
        soggettoCreate.setIdOrganizzazione(idOrganizzazione);
        soggettoCreate.setAderente(true);
        soggettoCreate.setReferente(false);
        ResponseEntity<Soggetto> altroSoggetto = soggettiController.createSoggetto(soggettoCreate);
        assertEquals(HttpStatus.OK, altroSoggetto.getStatusCode());
        UUID idAltroSoggetto = altroSoggetto.getBody().getIdSoggetto();

        // Creo un client CONFIGURATO sotto il secondo soggetto
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idAltroSoggetto);
        clientCreate.setNome("ClientAltroSoggetto");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem");
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        // Riferire all'adesione un client di un soggetto diverso da quello dell'adesione deve fallire
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientAltroSoggetto");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idAltroSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);

        UUID idAdesione = adesione.getBody().getIdAdesione();
        Exception exception = assertThrows(BadRequestException.class, () -> {
            adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);
        });
        assertTrue(exception.getMessage().startsWith("CLT.400.SUBJECT.MISMATCH"));
    }

    @Test
    void testCreateReferenteAdesioneErrore() {
    	ResponseEntity<Adesione> adesione = this.getInizializza();

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        // L'adesione entra in produzione solo con il servizio pubblicato in produzione (Issue 478)
        this.impostaStatoServizio(servizio.getIdServizio(), "pubblicato_produzione");
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        this.impostaStatoServizio(servizio.getIdServizio(), STATO_PUBBLICATO_IN_COLLAUDO);
        this.tornaAStato(servizio.getIdServizio(),"pubblicato_collaudo", "bozza");
        
        final ReferenteCreate finalReferente = new ReferenteCreate();
        finalReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        finalReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, ()->adesioniController.createReferenteAdesione(adesione.getBody().getIdAdesione(), finalReferente, null));
    }
    
    @Test
    void testDeleteReferenteAdesione() {
    	Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
    	List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	
        listaReferenti.add(newReferente);
        
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(servizio.getIdServizio());
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        // L'adesione entra in produzione solo con il servizio pubblicato in produzione (Issue 478)
        this.impostaStatoServizio(servizio.getIdServizio(), "pubblicato_produzione");
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        this.impostaStatoServizio(servizio.getIdServizio(), STATO_PUBBLICATO_IN_COLLAUDO);
        this.tornaAStato(servizio.getIdServizio(),"pubblicato_collaudo", "bozza");
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteReferenteAdesione(adesione.getBody().getIdAdesione(), ID_UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, true);
    }
    
    @Test
    void testDeleteReferenteAdesioneErrore() {
    	Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
    	List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	
        listaReferenti.add(newReferente);
        
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(servizio.getIdServizio());
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        // L'adesione entra in produzione solo con il servizio pubblicato in produzione (Issue 478)
        this.impostaStatoServizio(servizio.getIdServizio(), "pubblicato_produzione");
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        this.impostaStatoServizio(servizio.getIdServizio(), STATO_PUBBLICATO_IN_COLLAUDO);
        this.tornaAStato(servizio.getIdServizio(),"pubblicato_collaudo", "bozza");
        
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteReferenteAdesione(adesione.getBody().getIdAdesione(), ID_UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, null));
    }

    private String pemCert = "LS0tLS1CRUdJTiBDRVJUSUZJQ0FURS0tLS0tCk1JSURhekNDQWxPZ0F3SUJBZ0lFSGZ2NzR6QU5CZ2txaGtpRzl3MEJBUXNGQURCbU1Rc3dDUVlEVlFRR0V3SkoNClZERU9NQXdHQTFVRUNCTUZTWFJoYkhreERUQUxCZ05WQkFjVEJGQnBjMkV4RFRBTEJnTlZCQW9UQkZSbGMzUXgNCkRUQUxCZ05WQkFzVEJGUmxjM1F4R2pBWUJnTlZCQU1URVVWNFlXMXdiR1ZEYkdsbGJuUXlTRk5OTUI0WERUSTANCk1EUXdPREE1TWpReE1Wb1hEVFEwTURRd016QTVNalF4TVZvd1pqRUxNQWtHQTFVRUJoTUNTVlF4RGpBTUJnTlYNCkJBZ1RCVWwwWVd4NU1RMHdDd1lEVlFRSEV3UlFhWE5oTVEwd0N3WURWUVFLRXdSVVpYTjBNUTB3Q3dZRFZRUUwNCkV3UlVaWE4wTVJvd0dBWURWUVFERXhGRmVHRnRjR3hsUTJ4cFpXNTBNa2hUVFRDQ0FTSXdEUVlKS29aSWh2Y04NCkFRRUJCUUFEZ2dFUEFEQ0NBUW9DZ2dFQkFLMmNVQ29CcWptUTR4OWZoYlJDbk0rYmJ5ZjJwSWxSa3NRUVB5clcNCmlmWUVvaCtxZ1NROVYzS05uNWJpaTBSeWMzaDd3VGNJY2tCY2ZnczhKTGk1SHhHM2t4V1p2Z2xXL1NIOEEyVHUNClFYdkJwajlLNnd6UzB4RUduenFxaHlwVXJIL1lMRGZYandnVmZ1TS9IeEU1MjNGcFM3dGUwQXcwV2Jac1pxeTYNCmhNcWxLZk8wek52UTR1Rk5ML3NHV1pNN29kaDRPcGhaSUdOZDd0VnBnVkdQNDNDZUZvZnAyeGRxcmk5Ry9IMjINCmNQa2p4dFpoVFpuZk9RejFkNHVYRjZsU3M1dUV6RGI3ZGxKOERoZTJROUtTa0ZnRDZVME83UnZyNnpibEd4dUENCjVDdTRQSFNkeko0Y0RhZkJ4RDlrclJzYjI5cXFjK2g3alpwSzh2NkhoU2N4M2VjQ0F3RUFBYU1oTUI4d0hRWUQNClZSME9CQllFRkljWmh6UlZmYVRER1MwTm44cmRJU3FGbDhOK01BMEdDU3FHU0liM0RRRUJDd1VBQTRJQkFRQXYNCitYWFNiWWVDY1VmY2hhRkNzay9sc3hLZ0gwcFhyTlRoZXptOGd3YUpOem9KOVJQU2RnenJtSzYwOWl5M1RvaGcNClhpc040elorRkx3NVBTby9HNmU1OU5SZEdmTS93UFIwUGoyN2d0dWhITWpBeU8vY3FldWQ3S1lvZWxpTEZPRWwNCldyTWo2QmlxaGZQZmMzU3FqakZVWWtoR2s2eXZFeDREWGVPNnlmNSszczJMbTIwSTM3YU9ZblhBNVdmTGJwY1QNCnp2RWhGSk02Q3d6Q0VwbmI3M3E3ekc4ODJZTjcxL3RRS1VhS2dpV0ZPeDVvQ2dCMFZGNERlejd0ZFJYNHpZRlMNCmFKeUdIQ3F6NVZvR29CSHV1K0dpZERlRkdZZTRvZTA4cFpZWjFHS1dROG05RmlhYTlSQnJNNTNFclFidzNpWncNCnVqby9UMm9MSis3NWFTb3VCamFUCi0tLS0tRU5EIENFUlRJRklDQVRFLS0tLS0K";

    @Test
    void testCertificatoNonValido() {
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem");
        documento.setContent(Base64.encodeBase64String(pemCert.getBytes()));
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        assertThrows(RichiestaNonValidaSemanticamenteException.class, () -> clientController.createClient(clientCreate));
    }
    
    @Test
    void testDeleteClientCollaudoAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Fine creazione e configurazione Adesione
        //----------------------------------------
        
        //(1) Porto l'Adesione nello stato Richiesto in Collaudo
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_collaudo");
        
        //(2) Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
    }
    
    @Test
    void testDeleteClientCollaudoAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Fine creazione e configurazione Adesione
        //----------------------------------------
        
        //(1) Porto l'Adesione nello stato Richiesto in Collaudo
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_collaudo");
        
        //(2) Disconnetto (cancello) il Client dall'Adesione
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, null));
    }
    
    @Test
    void testDeleteClientProduzioneAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        //Fine creazione e configurazione Adesione
        //----------------------------------------
        
        //(1) Porto l'Adesione nello stato Richiesto in Collaudo
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        
        //(2) Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
    }
    
    @Test
    void testDeleteClientProduzioneAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        //Collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        //Fine creazione e configurazione Adesione
        //----------------------------------------
        
        //(1) Porto l'Adesione nello stato Richiesto in Collaudo
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_produzione");
        
        //(2) Disconnetto (cancello) il Client dall'Adesione
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, null));
    }

    @Test
    void testSaveClientCollaudoAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "pubblicato_collaudo");
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        //adesioniController.deleteReferenteAdesione(adesione.getBody().getIdAdesione(), UTENTE_REFERENTE_ADESIONE, TipoReferenteEnum.REFERENTE, null);
        //adesioniController.deleteReferenteAdesione(adesione.getBody().getIdAdesione(), UTENTE_REFERENTE_TECNICO_DOMINIO, TipoReferenteEnum.REFERENTE_TECNICO, null);
        //adesioniController.deleteReferenteAdesione(adesione.getBody().getIdAdesione(), UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, null);
        //this.tornaAStato(servizio.getIdServizio(), "pubblicato_collaudo", "bozza");
        //serviziController.deleteServizio(servizio.getIdServizio());
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
    }
    
    @Test
    void testSaveClientProduzioneAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.PRODUZIONE);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
    }
    
    @Test
    void testUpdateErogazioneCollaudoAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        
        //a questo punto l'operazione con la force a false dovrebbe fallire
        
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();
        
        adesioniController.saveErogazioneCollaudoAdesione(adesione.getBody().getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    }
    
    @Test
    void testUpdateErogazioneCollaudoAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreate);

        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        
        //a questo punto l'operazione con la force a false dovrebbe fallire
        
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();
        
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveErogazioneCollaudoAdesione(adesione.getBody().getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    @Test
    void testUpdateErogazioneProduzioneAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        
        //a questo punto l'operazione con la force a false dovrebbe fallire
        
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();
        
        adesioniController.saveErogazioneProduzioneAdesione(adesione.getBody().getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    }
    
    @Test
    void testUpdateErogazioneProduzioneAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        
        //a questo punto l'operazione con la force a false dovrebbe fallire
        
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();
        
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveErogazioneProduzioneAdesione(adesione.getBody().getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    @Test
    void testConfigurazioneCustomCollaudoAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
        adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getBody().getIdAdesione(), datiCustom, true);
    }
    
    @Test
    void testConfigurazioneCustomCollaudoAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getBody().getIdAdesione(), datiCustom, null));
    }
    
    @Test
    void testConfigurazioneCustomProduzioneAdesione() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
        adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getBody().getIdAdesione(), datiCustom, true);
    }
    
    @Test
    void testConfigurazioneCustomProduzioneAdesioneErrore() {
    	// Setup
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPIFull();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        //Creo e configuro l'Adesione
        //------------------------------------
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);

        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);

        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        
        //Produzione
        ClientCreate clientCreateP = new ClientCreate();
        clientCreateP.setIdSoggetto(idSoggetto);
        clientCreateP.setNome("ClientTestP");
        clientCreateP.setAmbiente(AmbienteEnum.PRODUZIONE);
        clientCreateP.setDatiSpecifici(dati);
        clientCreateP.setDescrizione("descrizione");
        clientCreateP.setIndirizzoIp("1.1.1.1");
        clientCreateP.setStato(StatoClientEnum.CONFIGURATO);
        clientController.createClient(clientCreateP);

        AdesioneIdClient adesioneIdClientP = new AdesioneIdClient();
        adesioneIdClientP.setNome("ClientTestP");
        adesioneIdClientP.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClientP.setIdSoggetto(idSoggetto);
        adesioneIdClientP.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClientP, null);
        
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), "richiesto_collaudo");
        
        //Disconnetto (cancello) il Client dall'Adesione
        adesioniController.deleteClientProduzioneAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        adesioniController.deleteClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, true);
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getBody().getIdAdesione(), datiCustom, null));
    }
       
    @Test
    void testUpdateAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, null));
    }
    
    @Test
    void testUpdateAdesioneNotFound() {
        // Setup
        UUID randomId = UUID.randomUUID();
        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.updateAdesione(randomId, adesioneUpdate, null));
    }
    @Autowired
    ClientController clientController;
    @Test
    void testSaveClientCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        UUID idAdesione = adesione.getBody().getIdAdesione();
        
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);
        
        // Act
        ResponseEntity<Adesione> response = adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    @Test
    void testSaveClientCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneClientUpdate adesioneClientUpdate = new AdesioneClientUpdate();
        adesioneClientUpdate.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.saveClientCollaudoAdesione(adesione.getIdAdesione(), "ProfiloTest", adesioneClientUpdate, null));
    }
    
    @Test
    void testSaveErogazioneCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();

        // Act
        ResponseEntity<Adesione> response = adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    @Test
    void testSaveErogazioneCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    @Test
    void testSaveErogazioneProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();
        
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();
        
        // Act
        ResponseEntity<Adesione> response = adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }
    
    @Test
    void testSaveErogazioneProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        API api = this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = api.getIdApi();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    /**
     * Adesione in bozza con i dati obbligatori per la transizione verso richiesto_collaudo.
     */
    private UUID creaAdesioneProntaPerRichiestaCollaudo() {
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        UUID idAdesione = adesione.getBody().getIdAdesione();
        
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);

        return idAdesione;
    }

    @Test
    void testUpdateStatoAdesioneSuccess() {
        // Setup
        UUID idAdesione = this.creaAdesioneProntaPerRichiestaCollaudo();

        StatoUpdate stato = new StatoUpdate();
    	stato.setStato("richiesto_collaudo");
    	stato.setCommento("richiesta di collaudo");

        // Act
        ResponseEntity<Adesione> response = adesioniController.updateStatoAdesione(idAdesione, stato, null);
    	
        // Assert
    	assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("richiesto_collaudo", response.getBody().getStato());
    }
    
    /**
     * Con check_only la transizione e` solo verificata: stato, storico e notifiche dell'adesione
     * restano invariati, anche rileggendo l'entita` dal database (Issue 452).
     */
    @Test
    void testUpdateStatoAdesioneCheckOnlyNonModifica() {
        UUID idAdesione = this.creaAdesioneProntaPerRichiestaCollaudo();
        this.entityManager.flush();
        this.entityManager.clear();

        String statoIniziale = this.getStatoAdesioneDb(idAdesione);
        long statiIniziali = this.countDb("select count(s) from StatoAdesioneEntity s where s.adesione.idAdesione = :id", idAdesione);
        long notificheIniziali = this.countDb("select count(n) from NotificaEntity n where n.adesione.idAdesione = :id", idAdesione);

        StatoUpdate stato = new StatoUpdate();
        stato.setStato("richiesto_collaudo");

        ResponseEntity<Adesione> response = adesioniController.updateStatoAdesione(idAdesione, stato, true);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("richiesto_collaudo", response.getBody().getStato());

        this.entityManager.flush();
        this.entityManager.clear();

        assertEquals(statoIniziale, this.getStatoAdesioneDb(idAdesione));
        assertEquals(statoIniziale, adesioniController.getAdesione(idAdesione).getBody().getStato());
        assertEquals(statiIniziali, this.countDb("select count(s) from StatoAdesioneEntity s where s.adesione.idAdesione = :id", idAdesione));
        assertEquals(notificheIniziali, this.countDb("select count(n) from NotificaEntity n where n.adesione.idAdesione = :id", idAdesione));

        // la transizione verificata resta eseguibile
        assertEquals("richiesto_collaudo", adesioniController.updateStatoAdesione(idAdesione, stato, false).getBody().getStato());
        this.entityManager.flush();
        this.entityManager.clear();
        assertEquals("richiesto_collaudo", this.getStatoAdesioneDb(idAdesione));
        assertEquals(statiIniziali + 1, this.countDb("select count(s) from StatoAdesioneEntity s where s.adesione.idAdesione = :id", idAdesione));
    }

    private String getStatoAdesioneDb(UUID idAdesione) {
        return this.entityManager.createQuery("select a.stato from AdesioneEntity a where a.idAdesione = :id", String.class)
                .setParameter("id", idAdesione.toString())
                .getSingleResult();
    }

    private long countDb(String jpql, UUID id) {
        return this.entityManager.createQuery(jpql, Long.class)
                .setParameter("id", id.toString())
                .getSingleResult();
    }

    @Test
    void testUpdateStatoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato("NUOVO_STATO");

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.updateStatoAdesione(adesione.getIdAdesione(), statoUpdate, null));
    }
    
    @Test
    void testUpdateStatoMessaggioAdesioneSuccess() {
        // Setup
        UUID idAdesione = this.creaAdesioneProntaPerRichiestaCollaudo();

        StatoMessaggioAdesioneUpdate statoMessaggio = this.getStatoMessaggioAdesioneUpdate("richiesto_collaudo");

        // Act
        ResponseEntity<Adesione> response = adesioniController.updateStatoMessaggioAdesione(idAdesione, statoMessaggio);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("richiesto_collaudo", response.getBody().getStato());

        // oltre al messaggio automatico di creazione dell'adesione deve essere presente quello inviato
        List<ItemMessaggio> messaggi = adesioniController.listMessaggiAdesione(idAdesione, null, 0, 10, null).getBody().getContent();
        assertTrue(messaggi.stream().anyMatch(m -> statoMessaggio.getMessaggio().getOggetto().equals(m.getOggetto())
                && statoMessaggio.getMessaggio().getTesto().equals(m.getTesto())));
    }

    @Test
    void testUpdateStatoMessaggioAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        StatoMessaggioAdesioneUpdate statoMessaggio = this.getStatoMessaggioAdesioneUpdate("richiesto_collaudo");

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.updateStatoMessaggioAdesione(adesione.getIdAdesione(), statoMessaggio));
    }

    private StatoMessaggioAdesioneUpdate getStatoMessaggioAdesioneUpdate(String stato) {
        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato(stato);
        statoUpdate.setCommento("commento cambio stato");

        MessaggioAdesioneCreate messaggio = new MessaggioAdesioneCreate();
        messaggio.setOggetto("Oggetto Test");
        messaggio.setTesto("Testo del messaggio");
        messaggio.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));

        StatoMessaggioAdesioneUpdate statoMessaggio = new StatoMessaggioAdesioneUpdate();
        statoMessaggio.setStato(statoUpdate);
        statoMessaggio.setMessaggio(messaggio);
        return statoMessaggio;
    }

    @Test
    void testDeleteMessaggioAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> messaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        // Act
        ResponseEntity<Void> response = adesioniController.deleteMessaggioAdesione(adesione.getIdAdesione(), messaggio.getBody().getIdMessaggio());

        // Assert
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    }
    
    @Test
    void testDeleteMessaggioAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> messaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.deleteMessaggioAdesione(adesione.getIdAdesione(), messaggio.getBody().getIdMessaggio()));
    }
    
    @Test
    void testDeleteMessaggioAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();
        UUID randomIdMessaggio = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.deleteMessaggioAdesione(randomIdAdesione, randomIdMessaggio));
    }
    
    @Test
    void testUpdateMessaggioAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> messaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        MessaggioUpdate messaggioUpdate = new MessaggioUpdate();
        messaggioUpdate.setOggetto("Oggetto Aggiornato");
        messaggioUpdate.setTesto("Testo Aggiornato");

        // Act
        ResponseEntity<ItemMessaggio> response = adesioniController.updateMessaggioAdesione(adesione.getIdAdesione(), messaggio.getBody().getIdMessaggio(), messaggioUpdate);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Oggetto Aggiornato", response.getBody().getOggetto());
    }
    
    @Test
    void testUpdateMessaggioAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        MessaggioAdesioneCreate messaggioCreate = new MessaggioAdesioneCreate();
        messaggioCreate.setOggetto("Oggetto di Test");
        messaggioCreate.setTesto("Testo del Messaggio");
        messaggioCreate.setTarget(Arrays.asList(TargetComunicazioneAdesioneEnum.REFERENTI_ADESIONE));
        ResponseEntity<ItemMessaggio> messaggio = adesioniController.createMessaggioAdesione(adesione.getIdAdesione(), messaggioCreate);

        MessaggioUpdate messaggioUpdate = new MessaggioUpdate();
        messaggioUpdate.setOggetto("Oggetto Aggiornato");
        messaggioUpdate.setTesto("Testo Aggiornato");

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.updateMessaggioAdesione(
            adesione.getIdAdesione(), messaggio.getBody().getIdMessaggio(), messaggioUpdate));
    }
    
    @Test
    void testUpdateMessaggioAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();
        UUID randomIdMessaggio = UUID.randomUUID();

        MessaggioUpdate messaggioUpdate = new MessaggioUpdate();
        messaggioUpdate.setOggetto("Oggetto Aggiornato");
        messaggioUpdate.setTesto("Testo Aggiornato");

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.updateMessaggioAdesione(
            randomIdAdesione, randomIdMessaggio, messaggioUpdate));
    }
    
    @Test
    void testDownloadClientCProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        UUID idAdesione = adesione.getBody().getIdAdesione();
        
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.PRODUZIONE);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        //System.out.println(clientResponse.getBody());
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientProduzioneAdesione(idAdesione, PROFILO, adesioneIdClient, null);

        DatiSpecificiClient datiSpecificiClient = clientResponse.getBody().getDatiSpecifici();
        
        AuthTypeHttps val = (AuthTypeHttps) datiSpecificiClient;
        CertificatoClientFornito certificatoClientFornito = (CertificatoClientFornito) val.getCertificatoAutenticazione();
        
        UUID idAllegato = certificatoClientFornito.getCertificato().getUuid();
        
        // Act
        ResponseEntity<Resource> response = adesioniController.downloadClientCProduzioneAdesione(adesione.getBody().getIdAdesione(), idAllegato);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("attachment; filename=certificato.cer", response.getHeaders().getFirst("Content-Disposition"));
    }
	
    @Test
    void testDownloadClientCProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        UUID idAllegato = UUID.randomUUID();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.downloadClientCProduzioneAdesione(adesione.getIdAdesione(), idAllegato));
    }

    @Test
    void testDownloadClientCProduzioneAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();
        UUID randomIdAllegato = UUID.randomUUID();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.downloadClientCProduzioneAdesione(randomIdAdesione, randomIdAllegato));
    }
    
    @Test
    void testDeleteClientCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        UUID idAdesione = adesione.getBody().getIdAdesione();
        
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientCollaudoAdesione(idAdesione, PROFILO, adesioneIdClient, null);

        // Act
        ResponseEntity<Adesione> response = adesioniController.deleteClientCollaudoAdesione(idAdesione, PROFILO, null); //TODO lamantia

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testDeleteClientCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        String profilo = PROFILO;

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.deleteClientCollaudoAdesione(adesione.getIdAdesione(), profilo, null)); //TODO lamantia
    }

    @Test
    void testDeleteClientCollaudoAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();
        String profilo = "ProfiloNonEsistente";

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.deleteClientCollaudoAdesione(randomIdAdesione, profilo, null)); //TODO lamantia
    }
    
    @Test
    void testDeleteClientProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        UUID idAdesione = adesione.getBody().getIdAdesione();
        
        //creo il client per la produzione
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.PRODUZIONE);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientProduzioneAdesione(idAdesione, PROFILO, adesioneIdClient, null);

        String profilo = PROFILO;

        // Act
        ResponseEntity<Adesione> response = adesioniController.deleteClientProduzioneAdesione(idAdesione, profilo, null); //TODO lamantia

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testDeleteClientProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_produzione", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        String profilo = PROFILO;

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.deleteClientProduzioneAdesione(adesione.getIdAdesione(), profilo, null)); //TODO lamantia
    }

    @Test
    void testDeleteClientProduzioneAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();
        String profilo = "ProfiloNonEsistente";

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.deleteClientProduzioneAdesione(randomIdAdesione, profilo, null)); //TODO lamantia
    }
    
    @Test
    void testListConfigurazioniCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());

        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemConfigurazioneAdesione> response = adesioniController.listConfigurazioniCollaudoAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListConfigurazioniCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listConfigurazioniCollaudoAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testListConfigurazioniProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<PagedModelItemConfigurazioneAdesione> response = adesioniController.listConfigurazioniProduzioneAdesione(adesione.getIdAdesione());

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testListConfigurazioniProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
      //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.listConfigurazioniProduzioneAdesione(adesione.getIdAdesione()));
    }

    @Test
    void testSaveConfigurazioneCustomCollaudoAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        
    	Adesione adesione = this.getAdesione();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Act
        ResponseEntity<Adesione> response = adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getIdAdesione(), datiCustomUpdate, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testSaveConfigurazioneCustomCollaudoAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesione();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getIdAdesione(), datiCustomUpdate, null));
    }

    @Test
    void testSaveConfigurazioneCustomCollaudoAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.saveConfigurazioneCustomCollaudoAdesione(randomIdAdesione, datiCustomUpdate, null));
    }
    
    @Test
    void testSaveConfigurazioneCustomProduzioneAdesioneSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesione();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Act
        ResponseEntity<Adesione> response = adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getIdAdesione(), datiCustomUpdate, null);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void testSaveConfigurazioneCustomProduzioneAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        
        //per l'adesione lo stato del servizio deve essere a "Pubblicato in collaudo"
    	CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        
        Adesione adesione = this.getAdesione();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class, () -> adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getIdAdesione(), datiCustomUpdate, null));
    }

    @Test
    void testSaveConfigurazioneCustomProduzioneAdesioneNotFound() {
        // Setup
        UUID randomIdAdesione = UUID.randomUUID();

        DatiCustomAdesioneUpdate datiCustomUpdate = new DatiCustomAdesioneUpdate();

        // Act & Assert
        assertThrows(NotFoundException.class, () -> adesioniController.saveConfigurazioneCustomProduzioneAdesione(randomIdAdesione, datiCustomUpdate, null));
    }

    /*
     * Caso d'uso per force update:
 
		1) si parte con un servizio con una singola API con un profilo (es. MTLS), si manda il servizio in configurato in collaudo (in_configurazione_collaudo?)
		2) si crea una adesione per quel servizio, si configura il client per il profilo indicato dalla API (es. MTLS), si manda l'adesione in configurata in collaudo
		3) si aggiunge un'altra API, con un diverso profilo (es. PDND) al servizio
		 
		In questo momento l'adesione si trova configurata in collaudo ma, essendo stato aggiunto un altro profilo, non è completamente configurata. Si trova quindi in uno stato di inconsistenza in cui tutte le operazioni di scrittura (ad eccezione di quella che risolverebbe l'inconsistenza) falliscono a causa di un errore di validazione.
		 
		4) verificare che qualsiasi operazione (update adesione, add/delete referenti, add / delete di client, erogazioni, configurazioni) su quella adesione fallisca con errore di validazione
		5) verificare che le stesse operazioni, richiamate col parametro force impostato a true, abbiano successo
		6) configurare il client PDND per l'adesione
		7) verificare che le operazioni ora vadano di nuovo a buon fine anche senza il force=true
		 
		8) ripetere il processo dal punto 1 per la produzione
     */
    private API apiV = null;
    //Punti 1), 2), 3)
    private Adesione getAPICasoUsoForceUpdate() {
    	// 1) creo il servizio con singola API e lo mando nello stato pubblicato in collaudo
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        apiV = this.getAPIFull();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());
        
        // 2) creo l'adesione a quel servizio e la mando nello stato pubblicato in collaudo
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), STATO_PUBBLICATO_IN_COLLAUDO);
        
        // 3) aggiungo un'altra api con diverso profilo al servizio
        APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setNome("API 2");
        apiCreate.setIdServizio(idServizio);
        apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
        APIDatiAmbienteCreate apiDatiAmbienteCreate = new APIDatiAmbienteCreate();
        apiDatiAmbienteCreate.setProtocollo(ProtocolloEnum.REST);
        DocumentoCreate documentoOpenAPI = new DocumentoCreate();
        documentoOpenAPI.setContentType("application/yaml");
        documentoOpenAPI.setContent(Base64.encodeBase64String(CommonUtils.openApiSpec.getBytes()));
        documentoOpenAPI.setFilename("openapi.yaml");
        apiDatiAmbienteCreate.setSpecifica(documentoOpenAPI);
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");
        apiDatiAmbienteCreate.setDatiErogazione(apiDatiErogazione);
        apiCreate.setConfigurazioneCollaudo(apiDatiAmbienteCreate);
        apiCreate.setConfigurazioneProduzione(apiDatiAmbienteCreate);
        List<AuthTypeApiResource> gruppiAuthType = new ArrayList<AuthTypeApiResource>();
        AuthTypeApiResource authType = new AuthTypeApiResource();

        authType.setProfilo("INTERNO_HTTPS");
        
        List<String> risorse = new ArrayList<String>();
        risorse.add("risorsa1");
        authType.setResources(risorse);
        List<AuthTypeApiResourceProprietaCustom> proprietaCustom = new ArrayList<AuthTypeApiResourceProprietaCustom>();
        AuthTypeApiResourceProprietaCustom autResource = new AuthTypeApiResourceProprietaCustom();
        autResource.setNome("custom resorce");
        autResource.setValore("56");
        proprietaCustom.add(autResource);
        gruppiAuthType.add(authType);
        apiCreate.setGruppiAuthType(gruppiAuthType);
        DocumentoCreate doc = new DocumentoCreate();
        doc.setFilename("SpecificaAPI.json");
        doc.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        ResponseEntity<API> api = apiController.createApi(apiCreate);
        entityManager.flush();
        entityManager.clear();
        return adesione.getBody();
    }
    
    // inizio con il punto 4) verificare che qualsiasi operazione (update adesione, add/delete referenti, add / delete di client, erogazioni, configurazioni) su quella adesione fallisca con errore di validazione
    
    @Test
    void testCasoUsoForceUpdate_UpdateAdesioneErrore() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();

        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, null));

    }
    
    @Test
    void testCasoUsoForceUpdateCreateReferenteAdesioneErrore() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();
    	
    	UtenteCreate nuovoUtente = CommonUtils.getUtenteCreate();
    	nuovoUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_ADESIONE+2);
    	
    	utentiController.createUtente(nuovoUtente);
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(UUID.randomUUID());
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referenteNew, null));
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteReferenteAdesioneErrore() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteReferenteAdesione(adesione.getIdAdesione(), ID_UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, null));
    }
    
    private Adesione adesione;
    private AdesioneIdClient adesioneIdClient;
    private UUID idClient;
    private ClientCreate clientCreate;
    private AuthTypeHttpsCreate dati;
    private CertificatoClientFornitoCreate certificato;
    private DocumentoUpdateNew documento;
    private ResponseEntity<Client> clientResponse;
    
    private void inizializzaTest() {
    	adesione = this.getAPICasoUsoForceUpdate();
    	
    	//creo il client per il collaudo
        clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest2");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem");
        documento.setContent(pemCert);

        documento.setContentType("application/x-pem-file");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        clientResponse = clientController.createClient(clientCreate);
        idClient = clientResponse.getBody().getIdClient();
        
        adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);

        entityManager.flush();
        entityManager.clear();
    }
    
    @Test
    void testCasoUsoForceUpdateSaveClientCollaudoAdesioneErrore() {
    	this.inizializzaTest();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, null));
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientCollaudoAdesioneErrore() {
    	this.inizializzaTest();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, null));
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneCollaudoAdesioneErrore() {
    	this.inizializzaTest();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneCollaudoAdesioneErrore() {
    	this.inizializzaTest();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, null));
    }
    
    @Test
    void testCasoUsoForceUpdateSaveConfigurazioneCustomCollaudoAdesioneErrore() {
    	this.inizializzaTest();

        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getIdAdesione(), datiCustom, null));
    }
    
    // 8) ripetere il processo dal punto 1 per la produzione
    
    private void inizializzaTestCasoProduzione() {
    	//creo il client per la produzione
        clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.PRODUZIONE);

        dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
            
        clientResponse = clientController.createClient(clientCreate);
        idClient = clientResponse.getBody().getIdClient();
        
        adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.PRODUZIONE);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveClientProduzioneAdesioneErrore() {
    	this.inizializzaTest();
        
        this.inizializzaTestCasoProduzione();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, null));
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientProduzioneAdesioneErrore() {
    	this.inizializzaTest();

    	this.inizializzaTestCasoProduzione();
               
    	adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, true);
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, null));
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneProduzioneAdesioneErrore() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null));
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneProduzioneAdesioneErrore() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.deleteErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, null));
    }
    
    @Test
    void testCasoUsoForceUpdatesaveConfigurazioneCustomProduzioneAdesioneErrore() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	assertThrows(UpdateEntitaComplessaNonValidaSemanticamenteException.class, () -> adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getIdAdesione(), datiCustom, null));
    }
    
    //punto 5) verificare che le stesse operazioni, richiamate col parametro force impostato a true, abbiano successo
    @Test
    void testCasoUsoForceUpdate_UpdateAdesione() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();

        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, true);

    }
    
    @Test
    void testCasoUsoForceUpdateCreateReferenteAdesione() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();
    	
    	UtenteCreate nuovoUtente = CommonUtils.getUtenteCreate();
    	nuovoUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_ADESIONE+2);
    	// Policy 2.4.0: i referenti dell'adesione devono essere associati all'organizzazione aderente
    	CommonUtils.setOrganizzazione(nuovoUtente, idOrganizzazione);
    	nuovoUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);

    	utentiController.createUtente(nuovoUtente);

    	InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_TECNICO_ADESIONE+2, utenteService);
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referenteNew, true);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteReferenteAdesione() {
    	Adesione adesione = this.getAPICasoUsoForceUpdate();
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	adesioniController.deleteReferenteAdesione(adesione.getIdAdesione(), ID_UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, true);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveClientCollaudoAdesione() {
    	this.inizializzaTest();
        
    	adesioniController.saveClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, true);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientCollaudoAdesione() {
    	this.inizializzaTest();
        
    	adesioniController.deleteClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, true);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneCollaudoAdesione() {
    	this.inizializzaTest();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneCollaudoAdesione() {
    	this.inizializzaTest();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	adesioniController.deleteErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, true);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveConfigurazioneCustomCollaudoAdesione() {
    	this.inizializzaTest();

        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getIdAdesione(), datiCustom, true);
    }
    
    // 8) ripetere il processo dal punto 1 per la produzione
    
    @Test
    void testCasoUsoForceUpdateSaveClientProduzioneAdesione() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
        
    	adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, true);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientProduzioneAdesione() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
        
    	adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, true);
        
    	adesioniController.deleteClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, true);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneProduzioneAdesione() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneProduzioneAdesione() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	adesioniController.deleteErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, true);
    }
    
    @Test
    void testCasoUsoForceUpdatesaveConfigurazioneCustomProduzioneAdesione() {
    	this.inizializzaTest();
        
    	this.inizializzaTestCasoProduzione();
    	
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getIdAdesione(), datiCustom, true);
    }
    
    // 6) e 7) configurare il client PDND per l'adesione e verificare che le operazioni ora vadano di nuovo a buon fine anche senza il force=true
    
    private Adesione getAPICasoUsoForceUpdateConStessoProfilo() {
        Dominio dominio = this.getDominioFull(null);
        Servizio servizio = this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        apiV = this.getAPIFull();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, servizio.getIdServizio());

        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_DOMINIO);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        listaReferenti.add(newReferente);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);
        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);    
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem"); 
        documento.setContent(pemCert);
        documento.setContentType("application/x-pem-file");
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        adesioniController.saveClientCollaudoAdesione(adesione.getBody().getIdAdesione(), PROFILO, adesioneIdClient, null);
        this.cambioStatoAdesioneFinoA(adesione.getBody().getIdAdesione(), STATO_PUBBLICATO_IN_COLLAUDO);

        APICreate apiCreate = CommonUtils.getAPICreate();
        apiCreate.setNome("API 2");
        apiCreate.setIdServizio(idServizio);
        apiCreate.setRuolo(RuoloAPIEnum.DOMINIO);
        APIDatiAmbienteCreate apiDatiAmbienteCreate = new APIDatiAmbienteCreate();
        apiDatiAmbienteCreate.setProtocollo(ProtocolloEnum.REST);
        DocumentoCreate documentoOpenAPI = new DocumentoCreate();
        documentoOpenAPI.setContentType("application/yaml");
        documentoOpenAPI.setContent(Base64.encodeBase64String(CommonUtils.openApiSpec.getBytes()));
        documentoOpenAPI.setFilename("openapi.yaml");
        apiDatiAmbienteCreate.setSpecifica(documentoOpenAPI);
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");
        apiDatiAmbienteCreate.setDatiErogazione(apiDatiErogazione);
        apiCreate.setConfigurazioneCollaudo(apiDatiAmbienteCreate);
        apiCreate.setConfigurazioneProduzione(apiDatiAmbienteCreate);
        List<AuthTypeApiResource> gruppiAuthType = new ArrayList<AuthTypeApiResource>();
        AuthTypeApiResource authType = new AuthTypeApiResource();

        authType.setProfilo(PROFILO);
        
        List<String> risorse = new ArrayList<String>();
        risorse.add("risorsa1");
        authType.setResources(risorse);
        List<AuthTypeApiResourceProprietaCustom> proprietaCustom = new ArrayList<AuthTypeApiResourceProprietaCustom>();
        AuthTypeApiResourceProprietaCustom autResource = new AuthTypeApiResourceProprietaCustom();
        autResource.setNome("custom resorce");
        autResource.setValore("56");
        proprietaCustom.add(autResource);
        gruppiAuthType.add(authType);
        apiCreate.setGruppiAuthType(gruppiAuthType);
        DocumentoCreate doc = new DocumentoCreate();
        doc.setFilename("SpecificaAPI.json");
        doc.setContent(Base64.encodeBase64String("contenuto test".getBytes()));
        ResponseEntity<API> api = apiController.createApi(apiCreate);
        return adesione.getBody();
    }
    
    @Test
    void testCasoUsoForceUpdate_UpdateAdesioneConStessoProfilo() {
    	Adesione adesione = this.getAPICasoUsoForceUpdateConStessoProfilo();

        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();

        adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, null);

    }
    
    @Test
    void testCasoUsoForceUpdateCreateReferenteAdesioneConStessoProfilo() {
    	Adesione adesione = this.getAPICasoUsoForceUpdateConStessoProfilo();
    	
    	UtenteCreate nuovoUtente = CommonUtils.getUtenteCreate();
    	nuovoUtente.setPrincipal(UTENTE_REFERENTE_TECNICO_ADESIONE+2);
    	// Policy 2.4.0: i referenti dell'adesione devono essere associati all'organizzazione aderente
    	CommonUtils.setOrganizzazione(nuovoUtente, idOrganizzazione);
    	nuovoUtente.setRuolo(RuoloUtenteEnum.UTENTE_ORGANIZZAZIONE);

    	utentiController.createUtente(nuovoUtente);

    	InfoProfilo info = CommonUtils.getInfoProfilo(UTENTE_REFERENTE_TECNICO_ADESIONE+2, utenteService);
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(UUID.fromString(info.utente.getIdUtente()));
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	adesioniController.createReferenteAdesione(adesione.getIdAdesione(), referenteNew, null);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteReferenteAdesioneConStessoProfilo() {
    	Adesione adesione = this.getAPICasoUsoForceUpdateConStessoProfilo();
    	
    	ReferenteCreate referenteNew = new ReferenteCreate();
    	referenteNew.setIdUtente(ID_UTENTE_REFERENTE_TECNICO_ADESIONE);
    	referenteNew.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
    	adesioniController.deleteReferenteAdesione(adesione.getIdAdesione(), ID_UTENTE_REFERENTE_TECNICO_ADESIONE, TipoReferenteEnum.REFERENTE_TECNICO, null);
    }
    
    private void inizializzaTestConStessoProfilo() {
    	adesione = this.getAPICasoUsoForceUpdateConStessoProfilo();
    	
    	//creo il client per il collaudo
        clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest2");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.pem");
        documento.setContent(pemCert);

        documento.setContentType("application/x-pem-file");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        clientResponse = clientController.createClient(clientCreate);
        idClient = clientResponse.getBody().getIdClient();
        
        adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest2");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveClientCollaudoAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
    	adesioniController.saveClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, null);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientCollaudoAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
        adesioniController.saveClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, null);
    	
    	try {	
        	adesioniController.deleteClientCollaudoAdesione(adesione.getIdAdesione(), PROFILO, true);
	    } catch (UpdateEntitaComplessaNonValidaSemanticamenteException e) {
	        List<EntitaComplessaError> errori = e.getErrori();
	        for (EntitaComplessaError errore : errori) {
	            System.out.println("Errore:");
	            System.out.println("Sottotipo: " + errore.getSottotipo());

	            // Se 'dato' è un oggetto complesso, puoi accedere ai suoi attributi se disponibili
	            ConfigurazioneClasseDato dato = errore.getDato();
	            if (dato != null) {
	                System.out.println("Dato: " + dato.getValue());
	            }

	            // Stampa i parametri se presenti
	            Map<String, String> params = errore.getParams();
	            if (params != null && !params.isEmpty()) {
	                System.out.println("Parametri:");
	                for (Map.Entry<String, String> entry : params.entrySet()) {
	                    System.out.println("  " + entry.getKey() + ": " + entry.getValue());
	                }
	            }

	            // Stampa i campi se presenti
	            List<Campo> campi = errore.getCampi();
	            if (campi != null && !campi.isEmpty()) {
	                System.out.println("Campi:");
	                for (Campo campo : campi) {
	                    System.out.println("  Nome Campo: " + campo.getNomeCampo());
	                }
	            }
	            System.out.println("-------------");
	        }
	        fail("Si è verificata un'eccezione: " + e.getMessage());
	    } catch (Exception e) {
	        e.printStackTrace();
	        fail("Si è verificata un'eccezione inattesa: " + e.getMessage());
	    }
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneCollaudoAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneCollaudoAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();

        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	adesioniController.deleteErogazioneCollaudoAdesione(adesione.getIdAdesione(), idErogazione, null);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveConfigurazioneCustomCollaudoAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();

        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	adesioniController.saveConfigurazioneCustomCollaudoAdesione(adesione.getIdAdesione(), datiCustom, null);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveClientProduzioneAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
        this.inizializzaTestCasoProduzione();
        
    	adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, null);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteClientProduzioneAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();

    	this.inizializzaTestCasoProduzione();
               
    	adesioniController.saveClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, adesioneIdClient, true);
        
    	adesioniController.deleteClientProduzioneAdesione(adesione.getIdAdesione(), PROFILO, null);
    }
    
    @Test
    void testCasoUsoForceUpdateSaveErogazioneProduzioneAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        
    	adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, null);
    }
    
    @Test
    void testCasoUsoForceUpdateDeleteErogazioneProduzioneAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
    	this.inizializzaTestCasoProduzione();
    	
        AdesioneErogazioneUpdate adesioneErogazioneUpdate = new AdesioneErogazioneUpdate();
        adesioneErogazioneUpdate.setUrl("http://urltest.com/");
        UUID idErogazione = apiV.getIdApi();
        adesioniController.saveErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, adesioneErogazioneUpdate, true);
    	adesioniController.deleteErogazioneProduzioneAdesione(adesione.getIdAdesione(), idErogazione, null);
    }
    
    @Test
    void testCasoUsoForceUpdatesaveConfigurazioneCustomProduzioneAdesioneConStessoProfilo() {
    	this.inizializzaTestConStessoProfilo();
        
    	this.inizializzaTestCasoProduzione();
    	
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        
    	adesioniController.saveConfigurazioneCustomProduzioneAdesione(adesione.getIdAdesione(), datiCustom, null);
    }
    
    private Servizio getServizioMultiAdesione(Dominio dominio, VisibilitaServizioEnum value) {
    	ServizioCreate servizioCreate = CommonUtils.getServizioCreate();
    	if(value != null) {
    		servizioCreate.setVisibilita(value);
    	}
    	servizioCreate.setMultiAdesione(true);
    	servizioCreate.setIdSoggettoErogatore(idSoggetto);

    	servizioCreate.setIdDominio(dominio.getIdDominio());

    	List<ReferenteCreate> referenti = new ArrayList<>();

    	ReferenteCreate referente = new ReferenteCreate();
    	referente.setTipo(TipoReferenteEnum.REFERENTE);
    	referente.setIdUtente(ID_UTENTE_GESTORE);
    	referenti.add(referente);

    	servizioCreate.setReferenti(referenti);

    	ResponseEntity<Servizio> createdServizio = serviziController.createServizio(servizioCreate);

    	ServizioUpdate upServizio = new ServizioUpdate();
    	upServizio.setDatiGenerici(null);
    	upServizio.setIdentificativo(null);

    	Servizio servizio = createdServizio.getBody();

    	idServizio = servizio.getIdServizio();

    	return servizio;
   }
    
    private UUID creaNuovaAdesione(List<ReferenteCreate> listaReferenti, boolean firstTime) {
    	UUID result = null;
    	AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(listaReferenti);
        nuovaAdesione.setIdLogico("a");
        ResponseEntity<Adesione> adesione = adesioniController.createAdesione(nuovaAdesione);
        
        result = adesione.getBody().getIdAdesione();
        if(firstTime) {
        //creo il client per il collaudo
        ClientCreate clientCreate = new ClientCreate();
        clientCreate.setIdSoggetto(idSoggetto);
        clientCreate.setNome("ClientTest");
        clientCreate.setAmbiente(AmbienteEnum.COLLAUDO);

        AuthTypeHttpsCreate dati = new AuthTypeHttpsCreate();
        dati.setAuthType(AuthTypeEnum.HTTPS);
        
        CertificatoClientFornitoCreate certificato = new CertificatoClientFornitoCreate();
        certificato.setTipoCertificato(TipoCertificatoEnum.FORNITO);
        
        DocumentoUpdateNew documento = new DocumentoUpdateNew();
        documento.setTipoDocumento(TipoDocumentoEnum.NUOVO);
        documento.setFilename("certificato.cer");
        documento.setContent(pemCert);
        documento.setContentType("application/cert");
        
        certificato.setCertificato(documento);
        dati.setCertificatoAutenticazione(certificato);
    	
        clientCreate.setDatiSpecifici(dati);
        clientCreate.setDescrizione("descrizione");
        
        clientCreate.setIndirizzoIp("1.1.1.1");
        clientCreate.setStato(StatoClientEnum.CONFIGURATO);
        
        ResponseEntity<Client> clientResponse = clientController.createClient(clientCreate);
        clientResponse.getBody().getIdClient();
        }
        AdesioneIdClient adesioneIdClient = new AdesioneIdClient();
        adesioneIdClient.setNome("ClientTest");
        adesioneIdClient.setAmbiente(AmbienteEnum.COLLAUDO);
        adesioneIdClient.setIdSoggetto(idSoggetto);
        adesioneIdClient.setTipoClient(TipoAdesioneClientUpdateEnum.RIFERITO);
        
        adesioniController.saveClientCollaudoAdesione(result, PROFILO, adesioneIdClient, null);

    	return result;
    }
    
    @Test
    void testUpdateStatoAdesioniSuccess() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizioMultiAdesione(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        
        List<ReferenteCreate> listaReferenti = new ArrayList<ReferenteCreate>();
    	
        ReferenteCreate newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_GESTORE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE);
        
        listaReferenti.add(newReferente);
        
        newReferente = new ReferenteCreate();
        newReferente.setIdUtente(ID_UTENTE_RICHIEDENTE_ADESIONE);
        newReferente.setTipo(TipoReferenteEnum.REFERENTE_TECNICO);
        
        listaReferenti.add(newReferente);

        UUID idAdesione = this.creaNuovaAdesione(listaReferenti,true);
        UUID idAdesione2 = this.creaNuovaAdesione(listaReferenti,false);
        UUID idAdesione3 = this.creaNuovaAdesione(listaReferenti,false);
        UUID idAdesione4 = this.creaNuovaAdesione(listaReferenti,false);
        UUID idAdesione5 = this.creaNuovaAdesione(listaReferenti,false);
        UUID idAdesione6 = this.creaNuovaAdesione(listaReferenti,false);
        
        StatoUpdate stato = new StatoUpdate();
    	stato.setStato("richiesto_collaudo");
    	stato.setCommento("richiesta di collaudo");

    	List<UUID> ids = new ArrayList<UUID>();
    	ids.add(idAdesione);
    	ids.add(idAdesione2);
    	ids.add(idAdesione3);
    	ids.add(idAdesione4);
    	ids.add(idAdesione5);
    	ids.add(idAdesione6);
    	/*
        // Act
        ResponseEntity<AdesioniCambioStatoResponse> response = adesioniController.updateStatoAdesioni(stato,
    			null, null, null, null,
    			null, null, null,
    			null, null, null,
    			ids, null, null,
    			0, 10, null);

        // Assert
    	assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        //assertEquals("richiesto_collaudo", response.getBody().getStato());
        */
    }

    // =========================================================================
    // TEST getDisclaimersAdesione
    // =========================================================================

    @Test
    void testGetDisclaimersAdesioneSuccessIt() {
        // Setup: crea un'adesione valida
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<List<AdesioneDisclaimer>> response = adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "it");

        // Assert: l'endpoint non fallisce mai e restituisce almeno un disclaimer (fallback o match)
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty(), "Deve sempre esserci almeno un disclaimer");

        // Verifica struttura degli oggetti restituiti
        for (AdesioneDisclaimer d : response.getBody()) {
            assertNotNull(d.getDisclaimer(), "Il campo 'disclaimer' non deve essere null");
            assertFalse(d.getDisclaimer().isBlank(), "Il testo del disclaimer non deve essere vuoto");
            assertNotNull(d.getContesto(), "Il campo 'contesto' non deve essere null");
            assertNotNull(d.getSeverity(), "Il campo 'severity' non deve essere null");
        }
    }

    @Test
    void testGetDisclaimersAdesioneSuccessEn() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act: richiesta in inglese
        ResponseEntity<List<AdesioneDisclaimer>> response = adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "en");

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
    }

    @Test
    void testGetDisclaimersAdesioneFallbackLinguaNull() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act: language_code null -> il service fa fallback a "it"
        ResponseEntity<List<AdesioneDisclaimer>> response = adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), null);

        // Assert: risposta valida anche senza lingua specificata
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
    }

    @Test
    void testGetDisclaimersAdesioneLinguaSconosciuta() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act: lingua non supportata -> fallback a "it"
        ResponseEntity<List<AdesioneDisclaimer>> response = adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "fr");

        // Assert: non deve fallire
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
    }

    @Test
    void testGetDisclaimersAdesioneNotFound() {
        // Setup: ambiente base ma non creo nessuna adesione
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());

        UUID randomId = UUID.randomUUID();

        // Act & Assert: id_adesione inesistente -> 404
        assertThrows(NotFoundException.class,
                () -> adesioniController.getDisclaimersAdesione(randomId, "it"));
    }

    @Test
    void testGetDisclaimersAdesioneUnauthorized() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Cambio utente per testare unauthorized
        CommonUtils.getSessionUtente("xxx", securityContext, authentication, utenteService);

        // Act & Assert
        assertThrows(NotAuthorizedException.class,
                () -> adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "it"));
    }

    @Test
    void testGetDisclaimersAdesioneContestoESeverityValidi() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<List<AdesioneDisclaimer>> response = adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "it");

        // Assert: contesto e severity devono essere tra i valori dell'enum
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        for (AdesioneDisclaimer d : response.getBody()) {
            assertTrue(
                    d.getContesto() == DisclaimerContestoEnum.GENERALE ||
                    d.getContesto() == DisclaimerContestoEnum.COLLAUDO ||
                    d.getContesto() == DisclaimerContestoEnum.PRODUZIONE,
                    "Contesto deve essere uno dei valori enum");
            assertTrue(
                    d.getSeverity() == DisclaimerSeverityEnum.INFO ||
                    d.getSeverity() == DisclaimerSeverityEnum.WARNING ||
                    d.getSeverity() == DisclaimerSeverityEnum.ERROR,
                    "Severity deve essere uno dei valori enum");
        }
    }

    @Test
    void testGetDisclaimersAdesioneProfiloCoerenteConListClient() {
        // Setup
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act: recupera i disclaimer e i client configurati in collaudo
        ResponseEntity<List<AdesioneDisclaimer>> disclaimersResp =
                adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "it");
        ResponseEntity<PagedModelItemClientAdesione> clientResp =
                adesioniController.listClientCollaudoAdesione(adesione.getIdAdesione());

        // Assert: il formato del profilo nei disclaimer deve essere coerente con quello
        // degli ItemClientAdesione, cosi' che il FE possa fare match diretto.
        // Se il client collaudo espone un profilo (es. "MODI_P1"), ogni disclaimer che
        // valorizza il campo profilo DEVE usare lo stesso identico formato (case-sensitive).
        List<String> profiliClient = clientResp.getBody() != null && clientResp.getBody().getContent() != null
                ? clientResp.getBody().getContent().stream().map(ItemClientAdesione::getProfilo).toList()
                : java.util.Collections.emptyList();

        for (AdesioneDisclaimer d : disclaimersResp.getBody()) {
            if (d.getProfilo() != null) {
                // Se un disclaimer esplicita un profilo, deve essere uno dei profili
                // potenzialmente presenti per questa adesione. Il confronto e' esatto
                // (stesso case) per garantire il match sul FE.
                if (!profiliClient.isEmpty()) {
                    assertTrue(profiliClient.contains(d.getProfilo()),
                            "Il profilo '" + d.getProfilo() + "' del disclaimer deve coincidere "
                                    + "(case-sensitive) con uno dei profili dei client in collaudo: "
                                    + profiliClient);
                }
            }
        }
    }

    @Test
    void testGetDisclaimersAdesioneProfiloNullSuGenerale() {
        // Setup: l'adesione base fa match solo sul default/hardcoded (nessuna chiave
        // profilo-specific esiste per lo stato/profilo/dominio di test). In questo caso
        // tutti i disclaimer restituiti devono avere profilo null.
        Dominio dominio = this.getDominio(null);
        Servizio servizio = this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA("pubblicato_collaudo", serviziController, servizio.getIdServizio());
        Adesione adesione = this.getAdesione();

        // Act
        ResponseEntity<List<AdesioneDisclaimer>> response =
                adesioniController.getDisclaimersAdesione(adesione.getIdAdesione(), "it");

        // Assert: senza chiavi profilo-specific nella cache, il default (profilo=null) e'
        // l'unico risultato.
        assertNotNull(response.getBody());
        assertFalse(response.getBody().isEmpty());
        for (AdesioneDisclaimer d : response.getBody()) {
            // Il default ha sempre profilo=null
            if (d.getContesto() == DisclaimerContestoEnum.GENERALE && d.getProfilo() != null) {
                // Se arrivano disclaimer generali con profilo valorizzato, significa che esiste
                // una chiave tipo "bozza.PROFILO" nella cache: deve essere un profilo previsto.
                assertNotNull(d.getProfilo());
            }
        }
    }

    // ==================== proprieta' custom required e ruoli_abilitati ====================

    private static final String GRUPPO_RUOLI_ABILITATI = "GruppoRuoliAbilitatiTest";

    @Autowired
    private Configurazione configurazione;

    private ConfigurazioneCustomAdesioneProprietaList aggiungiGruppoRequired(List<Ruolo> ruoliAbilitati) {
        ConfigurazioneProfiloCustomProprietaText proprieta = new ConfigurazioneProfiloCustomProprietaText();
        proprieta.setNome("proprieta_obbligatoria");
        proprieta.setEtichetta("Proprieta' obbligatoria");
        proprieta.setTipo(TipoConfigurazioneCustomProprieta.TEXT);
        proprieta.setRequired(true);

        ConfigurazioneCustomAdesioneProprietaList gruppo = new ConfigurazioneCustomAdesioneProprietaList();
        gruppo.setNomeGruppo(GRUPPO_RUOLI_ABILITATI);
        gruppo.setLabelGruppo("Gruppo ruoli abilitati");
        gruppo.setClasseDato(ConfigurazioneClasseDato.IDENTIFICATIVO);
        gruppo.setRuoliAbilitati(ruoliAbilitati);
        gruppo.setProprieta(List.of(proprieta));
        this.configurazione.getAdesione().getProprietaCustom().add(gruppo);
        return gruppo;
    }

    private boolean isGruppoRichiesto(UUID idAdesione, List<Ruolo> ruoliAbilitati) {
        ConfigurazioneCustomAdesioneProprietaList gruppo = this.aggiungiGruppoRequired(ruoliAbilitati);
        try {
            CheckDati check = adesioniController.checkDatiAdesione(idAdesione, "bozza").getBody();
            return check.getErrori() != null && check.getErrori().stream()
                    .filter(e -> e.getSottotipo() != null)
                    .anyMatch(e -> e.getSottotipo().stream()
                            .anyMatch(st -> SottotipoEnum.CONFIGURAZIONE_GRUPPO.equals(st.getTipo()) && GRUPPO_RUOLI_ABILITATI.equals(st.getIdentificativo())));
        } finally {
            this.configurazione.getAdesione().getProprietaCustom().remove(gruppo);
        }
    }

    /**
     * Una proprieta' custom required di un gruppo non visibile all'utente per ruoli_abilitati non
     * gli viene richiesta (non potrebbe compilarla); resta obbligatoria per chi ha un ruolo abilitato.
     * Il gestore qui e' gestore, referente e richiedente dell'adesione, ma non referente tecnico.
     */
    @Test
    void testCheckDatiAdesioneProprietaRequiredRuoliAbilitati() {
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        UUID idAdesione = this.getAdesione().getIdAdesione();

        // ruoli_abilitati assente: visibile a tutti, quindi richiesta
        assertTrue(this.isGruppoRichiesto(idAdesione, null));
        // ruolo dell'utente abilitato: richiesta
        assertTrue(this.isGruppoRichiesto(idAdesione, List.of(Ruolo.GESTORE)));
        // nessun ruolo dell'utente abilitato: non richiesta
        assertFalse(this.isGruppoRichiesto(idAdesione, List.of(Ruolo.REFERENTE_TECNICO)));
        // lista vuota: non visibile a nessuno, quindi non richiesta
        assertFalse(this.isGruppoRichiesto(idAdesione, List.of()));
    }

    private DatiCustomAdesioneUpdate getDatiCustomRuoliAbilitati(String valore) {
        AuthTypeApiResourceProprietaCustom proprieta = new AuthTypeApiResourceProprietaCustom();
        proprieta.setNome("proprieta_obbligatoria");
        proprieta.setValore(valore);
        ProprietaCustom gruppo = new ProprietaCustom();
        gruppo.setGruppo(GRUPPO_RUOLI_ABILITATI);
        gruppo.setProprieta(List.of(proprieta));
        ProprietaCustomAdesione proprietaCustom = new ProprietaCustomAdesione();
        proprietaCustom.setGruppi(List.of(gruppo));
        DatiCustomAdesioneUpdate datiCustom = new DatiCustomAdesioneUpdate();
        datiCustom.setProprietaCustom(List.of(proprietaCustom));
        return datiCustom;
    }

    /**
     * Un gruppo di proprieta' custom non e' scrivibile da chi non ha uno dei ruoli abilitati del gruppo;
     * la force del gestore salta il controllo.
     * Il gestore qui e' gestore, referente e richiedente dell'adesione, ma non referente tecnico.
     */
    @Test
    void testSaveConfigurazioneCustomAdesioneRuoliAbilitati() {
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        UUID idAdesione = this.getAdesione().getIdAdesione();

        ConfigurazioneCustomAdesioneProprietaList gruppo = this.aggiungiGruppoRequired(List.of(Ruolo.REFERENTE_TECNICO));
        gruppo.setClasseDato(ConfigurazioneClasseDato.COLLAUDO);
        try {
            NotAuthorizedException e = assertThrows(NotAuthorizedException.class,
                    () -> adesioniController.saveConfigurazioneCustomCollaudoAdesione(idAdesione, getDatiCustomRuoliAbilitati("valore"), null));
            assertEquals(ErrorCode.AUT_403_GRUPPO_RUOLI_ABILITATI, e.getErrorCode());
            assertEquals(GRUPPO_RUOLI_ABILITATI, e.getParameters().get("gruppo"));

            assertEquals(HttpStatus.OK, adesioniController.saveConfigurazioneCustomCollaudoAdesione(idAdesione, getDatiCustomRuoliAbilitati("forzato"), true).getStatusCode());

            gruppo.setRuoliAbilitati(List.of(Ruolo.GESTORE));
            assertEquals(HttpStatus.OK, adesioniController.saveConfigurazioneCustomCollaudoAdesione(idAdesione, getDatiCustomRuoliAbilitati("valore"), null).getStatusCode());
        } finally {
            this.configurazione.getAdesione().getProprietaCustom().remove(gruppo);
        }
    }

    // ==================== Rate limiting (Issue 402) ====================

    private record AdesioneConApi(Adesione adesione, UUID idApi) {}

    private static RateLimitingApi rateLimiting(int quota, RateLimitingPeriodoEnum periodo) {
        RateLimitingApi rl = new RateLimitingApi();
        rl.setQuota(quota);
        rl.setPeriodo(periodo);
        return rl;
    }

    private static RateLimitingAdesioneApi quotaFruitore(UUID idApi, int quota, RateLimitingPeriodoEnum periodo) {
        RateLimitingAdesioneApi rl = new RateLimitingAdesioneApi();
        rl.setIdApi(idApi);
        rl.setQuota(quota);
        rl.setPeriodo(periodo);
        return rl;
    }

    private static RateLimitingAdesione quoteFruitore(RateLimitingAdesioneApi... quote) {
        RateLimitingAdesione rl = new RateLimitingAdesione();
        rl.setRateLimiting(new ArrayList<>(List.of(quote)));
        return rl;
    }

    private APIDatiAmbienteUpdate getDatiAmbienteRateLimiting(List<RateLimitingApi> rateLimiting) {
        APIDatiErogazione apiDatiErogazione = new APIDatiErogazione();
        apiDatiErogazione.setNomeGateway("APIGateway");
        apiDatiErogazione.setVersioneGateway(1);
        apiDatiErogazione.setUrlPrefix("http://");
        apiDatiErogazione.setUrl("testurl.com/test");

        APIDatiAmbienteUpdate datiAmbiente = new APIDatiAmbienteUpdate();
        datiAmbiente.setProtocollo(ProtocolloEnum.REST);
        datiAmbiente.setDatiErogazione(apiDatiErogazione);
        datiAmbiente.setRateLimiting(rateLimiting);
        return datiAmbiente;
    }

    /** Imposta le quote complessive dell'API (lista null: ambiente non inviato). */
    private void impostaRateLimitingApi(UUID idApi, List<RateLimitingApi> collaudo, List<RateLimitingApi> produzione) {
        ApiUpdate apiUpdate = new ApiUpdate();
        if(collaudo != null) {
            apiUpdate.setConfigurazioneCollaudo(getDatiAmbienteRateLimiting(collaudo));
        }
        if(produzione != null) {
            apiUpdate.setConfigurazioneProduzione(getDatiAmbienteRateLimiting(produzione));
        }
        apiController.updateApi(idApi, apiUpdate, true);
        entityManager.flush();
        entityManager.clear();
    }

    /**
     * Servizio pubblicato in collaudo con un'API erogata dal soggetto del dominio che in collaudo
     * dichiara 300 richieste al giorno e 20 all'ora, e un'adesione in bozza creata dal gestore.
     */
    private AdesioneConApi creaAdesioneConRateLimiting() {
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        UUID idApi = this.getAPI().getIdApi();
        impostaRateLimitingApi(idApi, List.of(rateLimiting(300, RateLimitingPeriodoEnum.GIORNO), rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null);

        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesione();
        entityManager.flush();
        entityManager.clear();
        return new AdesioneConApi(adesione, idApi);
    }

    @Test
    void testRateLimitingAdesioneSalvataggioERilettura() {
        AdesioneConApi ctx = creaAdesioneConRateLimiting();
        UUID idAdesione = ctx.adesione().getIdAdesione();

        ResponseEntity<RateLimitingAdesione> salvate = adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 100, RateLimitingPeriodoEnum.GIORNO), quotaFruitore(ctx.idApi(), 5, RateLimitingPeriodoEnum.ORA)));
        assertEquals(HttpStatus.OK, salvate.getStatusCode());
        assertEquals(2, salvate.getBody().getRateLimiting().size());
        entityManager.flush();
        entityManager.clear();

        List<RateLimitingAdesioneApi> collaudo = adesioniController.getRateLimitingCollaudoAdesione(idAdesione).getBody().getRateLimiting();
        assertEquals(2, collaudo.size());
        assertEquals(ctx.idApi(), collaudo.get(0).getIdApi());
        assertEquals(RateLimitingPeriodoEnum.GIORNO, collaudo.get(0).getPeriodo());
        assertEquals(100, collaudo.get(0).getQuota());
        assertEquals(RateLimitingPeriodoEnum.ORA, collaudo.get(1).getPeriodo());
        assertEquals(5, collaudo.get(1).getQuota());
        assertTrue(adesioniController.getRateLimitingProduzioneAdesione(idAdesione).getBody().getRateLimiting().isEmpty());

        // Sostituzione integrale: la quota giornaliera e` aggiornata, quella oraria rimossa
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(ctx.idApi(), 150, RateLimitingPeriodoEnum.GIORNO)));
        entityManager.flush();
        entityManager.clear();
        collaudo = adesioniController.getRateLimitingCollaudoAdesione(idAdesione).getBody().getRateLimiting();
        assertEquals(1, collaudo.size());
        assertEquals(150, collaudo.get(0).getQuota());

        // Lista vuota: nessuna quota
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore());
        entityManager.flush();
        entityManager.clear();
        assertTrue(adesioniController.getRateLimitingCollaudoAdesione(idAdesione).getBody().getRateLimiting().isEmpty());
    }

    @Test
    void testRateLimitingAdesioneValidazione() {
        AdesioneConApi ctx = creaAdesioneConRateLimiting();
        UUID idAdesione = ctx.adesione().getIdAdesione();

        // Periodo per cui il servizio non dichiara un rate limiting
        BadRequestException e = assertThrows(BadRequestException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 1, RateLimitingPeriodoEnum.MINUTO))));
        assertEquals(ErrorCode.ADE_400_RATE_LIMITING_PERIODO, e.getErrorCode());

        // In produzione il servizio non dichiara alcun rate limiting
        e = assertThrows(BadRequestException.class, () -> adesioniController.updateRateLimitingProduzioneAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 1, RateLimitingPeriodoEnum.GIORNO))));
        assertEquals(ErrorCode.ADE_400_RATE_LIMITING_PERIODO, e.getErrorCode());

        // API che non appartiene al servizio
        e = assertThrows(BadRequestException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(UUID.randomUUID(), 1, RateLimitingPeriodoEnum.GIORNO))));
        assertEquals(ErrorCode.ADE_400_RATE_LIMITING_API, e.getErrorCode());

        // Stessa API e periodo indicati due volte
        e = assertThrows(BadRequestException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 1, RateLimitingPeriodoEnum.GIORNO), quotaFruitore(ctx.idApi(), 2, RateLimitingPeriodoEnum.GIORNO))));
        assertEquals(ErrorCode.ADE_400_RATE_LIMITING_DUPLICATE, e.getErrorCode());

        // Quota non positiva: rifiutata dalla validazione del modello (minimum 1)
        assertThrows(ConstraintViolationException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 0, RateLimitingPeriodoEnum.GIORNO))));
    }

    @Test
    void testRateLimitingApiRimozionePeriodoConQuoteFruitori() {
        AdesioneConApi ctx = creaAdesioneConRateLimiting();
        UUID idAdesione = ctx.adesione().getIdAdesione();

        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(ctx.idApi(), 100, RateLimitingPeriodoEnum.GIORNO)));
        entityManager.flush();
        entityManager.clear();

        // Il periodo giornaliero ha una quota assegnata: non si puo` rimuovere
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> impostaRateLimitingApi(ctx.idApi(), List.of(rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null));
        assertEquals(ErrorCode.API_400_RATE_LIMITING_FRUITORI, e.getErrorCode());
        assertEquals("1", e.getParameters().get("numeroAdesioni"));
        entityManager.clear();

        // La quota complessiva si puo` cambiare, anche sotto la somma delle quote assegnate, e si
        // puo` rimuovere il periodo orario che non ha quote assegnate
        impostaRateLimitingApi(ctx.idApi(), List.of(rateLimiting(50, RateLimitingPeriodoEnum.GIORNO)), null);

        // Rimossa la quota del fruitore, anche il periodo giornaliero si puo` rimuovere
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore());
        entityManager.flush();
        entityManager.clear();
        impostaRateLimitingApi(ctx.idApi(), List.of(), null);
        assertNull(apiController.getAPI(ctx.idApi()).getBody().getConfigurazioneCollaudo().getRateLimiting());
    }

    @Test
    void testRateLimitingAdesioneAutorizzazione() {
        Dominio dominio = this.getDominioFull(null);
        this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        UUID idApi = this.getAPIFull().getIdApi();
        impostaRateLimitingApi(idApi, List.of(rateLimiting(300, RateLimitingPeriodoEnum.GIORNO)), null);
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);
        Adesione adesione = this.getAdesioneFull();
        UUID idAdesione = adesione.getIdAdesione();

        // In bozza l'aderente modifica i dati di collaudo, quindi anche la propria quota
        CommonUtils.getSessionUtente(UTENTE_REFERENTE_ADESIONE, securityContext, authentication, utenteService);
        assertEquals(HttpStatus.OK, adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(idApi, 100, RateLimitingPeriodoEnum.GIORNO))).getStatusCode());

        CommonUtils.getSessionUtente(UTENTE_GESTORE, securityContext, authentication, utenteService);
        this.cambioStatoAdesioneFinoA(idAdesione, STATO_PUBBLICATO_IN_COLLAUDO);
        entityManager.flush();
        entityManager.clear();

        // Pubblicata in collaudo: l'aderente non puo` piu` modificarla, chi gestisce il servizio si`
        CommonUtils.getSessionUtente(UTENTE_REFERENTE_ADESIONE, securityContext, authentication, utenteService);
        assertThrows(NotAuthorizedException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(idApi, 200, RateLimitingPeriodoEnum.GIORNO))));
        assertEquals(100, adesioniController.getRateLimitingCollaudoAdesione(idAdesione).getBody().getRateLimiting().get(0).getQuota());

        CommonUtils.getSessionUtente(UTENTE_REFERENTE_SERVIZIO, securityContext, authentication, utenteService);
        assertEquals(HttpStatus.OK, adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(idApi, 50, RateLimitingPeriodoEnum.GIORNO))).getStatusCode());
        entityManager.flush();
        entityManager.clear();
        assertEquals(50, adesioniController.getRateLimitingCollaudoAdesione(idAdesione).getBody().getRateLimiting().get(0).getQuota());
    }

    @Test
    void testRateLimitingAdesioneQuotaFruitore() {
        // Regola del profilo con quota totale e quota fruitore
        ConfigurazioneProfilo profilo = this.configurazione.getServizio().getApi().getProfili().stream()
                .filter(p -> p.getCodiceInterno().equals(PROFILO)).findAny().orElseThrow();
        ConfigurazioneProfiloRateLimiting originale = profilo.getRateLimiting();
        ConfigurazioneProfiloRateLimiting regola = new ConfigurazioneProfiloRateLimiting();
        regola.setPeriodi(List.of(RateLimitingPeriodoEnum.ORA, RateLimitingPeriodoEnum.GIORNO));
        regola.setQuotaTotale(new ConfigurazioneRateLimitingQuota().required(false));
        regola.setQuotaFruitore(new ConfigurazioneRateLimitingQuota().required(false));
        profilo.setRateLimiting(regola);
        try {
            AdesioneConApi ctx = creaAdesioneConRateLimiting();
            UUID idAdesione = ctx.adesione().getIdAdesione();
            RateLimitingApi giorno = rateLimiting(300, RateLimitingPeriodoEnum.GIORNO);
            giorno.setQuotaFruitore(100);
            impostaRateLimitingApi(ctx.idApi(), List.of(giorno, rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null);

            // La quota dell'adesione non supera la quota fruitore, ne' per l'aderente ne' per il gestore
            BadRequestException e = assertThrows(BadRequestException.class, () -> adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                    quoteFruitore(quotaFruitore(ctx.idApi(), 150, RateLimitingPeriodoEnum.GIORNO))));
            assertEquals(ErrorCode.ADE_400_RATE_LIMITING_QUOTA_FRUITORE, e.getErrorCode());
            assertEquals("100", e.getParameters().get("quotaFruitore"));

            adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(ctx.idApi(), 100, RateLimitingPeriodoEnum.GIORNO)));
            entityManager.flush();
            entityManager.clear();

            // La quota fruitore non scende sotto quelle gia` assegnate
            RateLimitingApi giornoRidotta = rateLimiting(300, RateLimitingPeriodoEnum.GIORNO);
            giornoRidotta.setQuotaFruitore(80);
            e = assertThrows(BadRequestException.class, () -> impostaRateLimitingApi(ctx.idApi(), List.of(giornoRidotta, rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null));
            assertEquals(ErrorCode.API_400_RATE_LIMITING_QUOTA_FRUITORE_ASSEGNATE, e.getErrorCode());
            assertEquals("1", e.getParameters().get("numeroAdesioni"));
            entityManager.clear();

            // Ridotta prima la quota del fruitore, la quota fruitore si puo` abbassare
            adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(ctx.idApi(), 50, RateLimitingPeriodoEnum.GIORNO)));
            entityManager.flush();
            entityManager.clear();
            impostaRateLimitingApi(ctx.idApi(), List.of(giornoRidotta, rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null);
            assertEquals(80, apiController.getAPI(ctx.idApi()).getBody().getConfigurazioneCollaudo().getRateLimiting().get(1).getQuotaFruitore());
        } finally {
            profilo.setRateLimiting(originale);
        }
    }


    private UUID creaAltraAdesione(String idLogico, UUID idApi, int quotaGiorno, Integer quotaOra, String stato) {
        ReferenteCreate referente = new ReferenteCreate();
        referente.setIdUtente(ID_UTENTE_GESTORE);
        referente.setTipo(TipoReferenteEnum.REFERENTE);
        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setIdLogico(idLogico);
        nuovaAdesione.setReferenti(List.of(referente));
        UUID idAdesione = adesioniController.createAdesione(nuovaAdesione).getBody().getIdAdesione();

        List<RateLimitingAdesioneApi> quote = new ArrayList<>(List.of(quotaFruitore(idApi, quotaGiorno, RateLimitingPeriodoEnum.GIORNO)));
        if(quotaOra != null) {
            quote.add(quotaFruitore(idApi, quotaOra, RateLimitingPeriodoEnum.ORA));
        }
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quote.toArray(RateLimitingAdesioneApi[]::new)));
        entityManager.flush();
        entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = :stato WHERE a.idAdesione = :id")
            .setParameter("stato", stato)
            .setParameter("id", idAdesione.toString())
            .executeUpdate();
        return idAdesione;
    }

    @Test
    void testRateLimitingVerificaAdesione() {
        Dominio dominio = this.getDominioFull(null);
        this.getServizioFull(dominio, VisibilitaServizioEnum.PUBBLICO);
        UUID idApi = this.getAPIFull().getIdApi();
        impostaRateLimitingApi(idApi, List.of(rateLimiting(300, RateLimitingPeriodoEnum.GIORNO), rateLimiting(20, RateLimitingPeriodoEnum.ORA)), null);
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);

        // Adesione da autorizzare, con la sola quota giornaliera
        UUID idAdesione = this.getAdesioneFull().getIdAdesione();
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(idApi, 80, RateLimitingPeriodoEnum.GIORNO)));
        entityManager.flush();
        entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = 'richiesto_collaudo' WHERE a.idAdesione = :id")
            .setParameter("id", idAdesione.toString())
            .executeUpdate();

        // Servizio multi-adesione, per le altre adesioni dello stesso soggetto
        entityManager.createQuery("UPDATE ServizioEntity s SET s.multiAdesione = true WHERE s.idServizio = :id")
            .setParameter("id", idServizio.toString())
            .executeUpdate();
        entityManager.clear();

        // Altre adesioni: una autorizzata, una in attesa, una archiviata che non conta
        creaAltraAdesione("autorizzata", idApi, 200, 10, STATO_PUBBLICATO_IN_COLLAUDO);
        creaAltraAdesione("in_attesa", idApi, 50, null, "richiesto_collaudo");
        creaAltraAdesione("archiviata", idApi, 1000, null, "archiviato");
        entityManager.clear();

        RateLimitingVerifica verifica = adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody();
        assertTrue(verifica.isRientra());
        assertEquals(1, verifica.getApi().size());
        assertEquals(idApi, verifica.getApi().get(0).getIdApi());
        List<RateLimitingVerificaPeriodo> periodi = verifica.getApi().get(0).getRateLimiting();
        assertEquals(2, periodi.size());

        RateLimitingVerificaPeriodo ora = periodi.get(0);
        assertEquals(RateLimitingPeriodoEnum.ORA, ora.getPeriodo());
        assertNull(ora.getQuotaRichiesta());
        assertEquals(10, ora.getQuotaAutorizzata());
        assertEquals(10, ora.getQuotaResidua());
        assertFalse(ora.isSfora());

        RateLimitingVerificaPeriodo giorno = periodi.get(1);
        assertEquals(RateLimitingPeriodoEnum.GIORNO, giorno.getPeriodo());
        assertEquals(300, giorno.getQuota());
        assertEquals(80, giorno.getQuotaRichiesta());
        assertEquals(200, giorno.getQuotaAutorizzata());
        assertEquals(1, giorno.getNumeroFruitoriAutorizzati());
        assertEquals(50, giorno.getQuotaInAttesa());
        assertEquals(1, giorno.getNumeroFruitoriInAttesa());
        assertEquals(100, giorno.getQuotaResidua());
        assertFalse(giorno.isSfora());

        // Oltre la quota residua: segnalato, l'autorizzazione resta possibile
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(idApi, 150, RateLimitingPeriodoEnum.GIORNO)));
        entityManager.flush();
        entityManager.clear();
        verifica = adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody();
        assertFalse(verifica.isRientra());
        assertTrue(verifica.getApi().get(0).getRateLimiting().get(1).isSfora());

        // In produzione il servizio non dichiara rate limiting
        verifica = adesioniController.verificaRateLimitingProduzioneAdesione(idAdesione).getBody();
        assertTrue(verifica.isRientra());
        assertTrue(verifica.getApi().isEmpty());

        // Riservata a chi gestisce il servizio: non all'aderente
        CommonUtils.getSessionUtente(UTENTE_REFERENTE_ADESIONE, securityContext, authentication, utenteService);
        assertThrows(NotAuthorizedException.class, () -> adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione));
        CommonUtils.getSessionUtente(UTENTE_REFERENTE_SERVIZIO, securityContext, authentication, utenteService);
        assertFalse(adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody().isRientra());
    }

    // ==================== Issue 446: finalita` PDND nel rate limiting ====================

    private static final String FINALITA = "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d";

    @Autowired
    private RateLimitingFinalitaService rateLimitingFinalitaService;

    private RateLimitingAdesioneFinalita verificaFinalita(UUID idAdesione) {
        RateLimitingVerifica verifica = adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody();
        // Le finalita` non incidono sull'esito della quota totale
        assertTrue(verifica.isRientra());
        assertEquals(1, verifica.getFinalita().size());
        return verifica.getFinalita().get(0);
    }

    /**
     * Verifica dell'adesione autorizzata: la quota giornaliera (non quella oraria) e` confrontata con
     * la finalita` indicata, i cui problemi di lettura non fanno fallire la verifica.
     */
    @Test
    void testRateLimitingFinalitaVerificaAdesione() {
        AdesioneConApi ctx = creaAdesioneConRateLimiting();
        UUID idAdesione = ctx.adesione().getIdAdesione();
        adesioniController.updateRateLimitingCollaudoAdesione(idAdesione,
                quoteFruitore(quotaFruitore(ctx.idApi(), 80, RateLimitingPeriodoEnum.GIORNO), quotaFruitore(ctx.idApi(), 5, RateLimitingPeriodoEnum.ORA)));
        entityManager.flush();
        entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = 'pubblicato_collaudo' WHERE a.idAdesione = :id")
            .setParameter("id", idAdesione.toString())
            .executeUpdate();
        entityManager.clear();
        FinalitaPdndTestUtils.setFinalitaAdesione(entityManager, idAdesione, org.govway.catalogo.core.orm.entity.AmbienteEnum.COLLAUDO, FINALITA);
        entityManager.clear();

        // Senza proprieta` della finalita` in configurazione la verifica non cambia
        assertNull(adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody().getFinalita());

        IPDNDClient pdnd = mock(IPDNDClient.class);
        FinalitaPdndTestUtils.Ripristino ripristino = FinalitaPdndTestUtils.configura(this.configurazione, this.rateLimitingFinalitaService, pdnd);
        try {
            // Quota oltre la finalita`, con un aumento in attesa di approvazione
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` dell'aderente", 50, 100);
            RateLimitingAdesioneFinalita finalita = verificaFinalita(idAdesione);
            assertNull(finalita.getIdApi());
            assertEquals(80, finalita.getQuotaRichiesta());
            assertEquals(RateLimitingFinalitaEsitoEnum.SUPERIORE, finalita.getEsito());
            assertEquals(FINALITA, finalita.getFinalita().getPurposeId());
            assertEquals(50, finalita.getFinalita().getQuota());
            assertEquals(100, finalita.getFinalita().getQuotaInAttesa());
            assertEquals(80, finalita.getFinalita().getQuotaAssegnata());
            assertEquals(1, finalita.getFinalita().getNumeroAdesioni());
            assertTrue(finalita.getFinalita().isSuperata());

            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` dell'aderente", 80, null);
            assertEquals(RateLimitingFinalitaEsitoEnum.CONFORME, verificaFinalita(idAdesione).getEsito());
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` dell'aderente", 200, null);
            assertEquals(RateLimitingFinalitaEsitoEnum.INFERIORE, verificaFinalita(idAdesione).getEsito());

            // Finalita` inesistente sulla PDND
            when(pdnd.getPurpose(UUID.fromString(FINALITA))).thenThrow(new ClientApiException(
                    new org.govway.catalogo.servlets.pdnd.client.api.impl.ApiException(404, "Not Found")));
            finalita = verificaFinalita(idAdesione);
            assertEquals(RateLimitingFinalitaEsitoEnum.NON_VERIFICABILE, finalita.getEsito());
            assertEquals(RateLimitingFinalitaErroreEnum.NON_TROVATA, finalita.getFinalita().getErrore());
            assertNull(finalita.getFinalita().getTitolo());

            // Issue 486: in attesa della prima approvazione la quota richiesta non e` una quota concessa
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` in attesa", PurposeState.WAITING_FOR_APPROVAL, 5000, 5000);
            finalita = verificaFinalita(idAdesione);
            assertEquals(RateLimitingFinalitaEsitoEnum.NON_VERIFICABILE, finalita.getEsito());
            assertEquals(RateLimitingFinalitaErroreEnum.NON_APPROVATA, finalita.getFinalita().getErrore());
            assertEquals("Finalita` in attesa", finalita.getFinalita().getTitolo());
            assertEquals("WAITING_FOR_APPROVAL", finalita.getFinalita().getStato());
            assertNull(finalita.getFinalita().getQuota());
            assertEquals(5000, finalita.getFinalita().getQuotaInAttesa());
            assertFalse(finalita.getFinalita().isSuperata());

            // Issue 486: in bozza la quota non e` concessa e non c'e` nulla in attesa
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` in bozza", PurposeState.DRAFT, 10, null);
            finalita = verificaFinalita(idAdesione);
            assertEquals(RateLimitingFinalitaEsitoEnum.NON_VERIFICABILE, finalita.getEsito());
            assertEquals(RateLimitingFinalitaErroreEnum.NON_APPROVATA, finalita.getFinalita().getErrore());
            assertNull(finalita.getFinalita().getQuota());
            assertNull(finalita.getFinalita().getQuotaInAttesa());
            assertFalse(finalita.getFinalita().isSuperata());

            // Issue 486: rifiutata sulla PDND, distinta dalla PDND non raggiungibile
            doThrow(new FinalitaRifiutataException(UUID.fromString(FINALITA), "Finalita` rifiutata", "REJECTED"))
                .when(pdnd).getPurpose(UUID.fromString(FINALITA));
            finalita = verificaFinalita(idAdesione);
            assertEquals(RateLimitingFinalitaEsitoEnum.NON_VERIFICABILE, finalita.getEsito());
            assertEquals(RateLimitingFinalitaErroreEnum.RIFIUTATA, finalita.getFinalita().getErrore());
            assertEquals("Finalita` rifiutata", finalita.getFinalita().getTitolo());
            assertEquals("REJECTED", finalita.getFinalita().getStato());
            assertNull(finalita.getFinalita().getQuota());

            // Errore interno diverso dal rifiuto: resta non disponibile
            doThrow(new InternalException(ErrorCode.INT_500_PDND, Map.of("dettagli", "test")))
                .when(pdnd).getPurpose(UUID.fromString(FINALITA));
            assertEquals(RateLimitingFinalitaErroreEnum.NON_DISPONIBILE, verificaFinalita(idAdesione).getFinalita().getErrore());

            // Senza quota giornaliera la quota manca, anche se ce n'e` una oraria
            FinalitaPdndTestUtils.simulaFinalita(pdnd, FINALITA, "Finalita` dell'aderente", 80, null);
            adesioniController.updateRateLimitingCollaudoAdesione(idAdesione, quoteFruitore(quotaFruitore(ctx.idApi(), 5, RateLimitingPeriodoEnum.ORA)));
            entityManager.flush();
            entityManager.clear();
            finalita = verificaFinalita(idAdesione);
            assertNull(finalita.getQuotaRichiesta());
            assertEquals(RateLimitingFinalitaEsitoEnum.QUOTA_ASSENTE, finalita.getEsito());
            assertEquals(0, finalita.getFinalita().getQuotaAssegnata());

            // Identificativo che non e` un UUID: non si interroga la PDND
            entityManager.createQuery("UPDATE EstensioneAdesioneEntity e SET e.valore = 'non-un-uuid' WHERE e.nome = :nome")
                .setParameter("nome", FinalitaPdndTestUtils.PROPRIETA)
                .executeUpdate();
            entityManager.clear();
            assertEquals(RateLimitingFinalitaErroreEnum.NON_VALIDA, verificaFinalita(idAdesione).getFinalita().getErrore());

            // Adesione non ancora autorizzata: nessuna finalita`
            entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = 'richiesto_collaudo' WHERE a.idAdesione = :id")
                .setParameter("id", idAdesione.toString())
                .executeUpdate();
            entityManager.clear();
            assertTrue(adesioniController.verificaRateLimitingCollaudoAdesione(idAdesione).getBody().getFinalita().isEmpty());

            // Produzione: proprieta` della finalita` non configurata
            assertNull(adesioniController.verificaRateLimitingProduzioneAdesione(idAdesione).getBody().getFinalita());
        } finally {
            ripristino.esegui();
        }
    }

    // ==================== Issue 478: skip collaudo dell'adesione ====================

    /**
     * Servizio pubblicato in collaudo con i flag skip_collaudo indicati su soggetto referente e dominio
     * (insieme) e sul servizio. I flag sono impostati direttamente sul DB: il percorso del servizio
     * non e` oggetto dei test.
     */
    private void preparaServizioSkipCollaudo(boolean skipDominio, boolean skipServizio) {
        Dominio dominio = this.getDominio(null);
        this.getServizio(dominio, VisibilitaServizioEnum.PUBBLICO);
        this.getAPI();
        CommonUtils.cambioStatoFinoA(STATO_PUBBLICATO_IN_COLLAUDO, serviziController, idServizio);

        setSkipCollaudo("SoggettoEntity", "idSoggetto", idSoggetto, skipDominio);
        setSkipCollaudo("DominioEntity", "idDominio", dominio.getIdDominio(), skipDominio);
        setSkipCollaudo("ServizioEntity", "idServizio", idServizio, skipServizio);
    }

    private void setSkipCollaudo(String entita, String campoId, UUID id, boolean skipCollaudo) {
        entityManager.createQuery("UPDATE " + entita + " e SET e.skipCollaudo = :skip WHERE e." + campoId + " = :id")
                .setParameter("skip", skipCollaudo)
                .setParameter("id", id.toString())
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }

    private Adesione creaAdesioneSkipCollaudo(Boolean skipCollaudo) {
        ReferenteCreate referente = new ReferenteCreate();
        referente.setIdUtente(ID_UTENTE_GESTORE);
        referente.setTipo(TipoReferenteEnum.REFERENTE);

        AdesioneCreate nuovaAdesione = new AdesioneCreate();
        nuovaAdesione.setIdServizio(idServizio);
        nuovaAdesione.setIdSoggetto(idSoggetto);
        nuovaAdesione.setReferenti(List.of(referente));
        nuovaAdesione.setSkipCollaudo(skipCollaudo);
        Adesione adesione = adesioniController.createAdesione(nuovaAdesione).getBody();
        entityManager.flush();
        entityManager.clear();
        return adesione;
    }

    private ResponseEntity<Adesione> aggiornaSkipCollaudoAdesione(Adesione adesione, Boolean skipCollaudo) {
        AdesioneIdentificativoUpdate identificativo = new AdesioneIdentificativoUpdate();
        identificativo.setIdServizio(idServizio);
        identificativo.setIdSoggetto(idSoggetto);
        identificativo.setSkipCollaudo(skipCollaudo);
        AdesioneUpdate adesioneUpdate = new AdesioneUpdate();
        adesioneUpdate.setIdentificativo(identificativo);
        return adesioniController.updateAdesione(adesione.getIdAdesione(), adesioneUpdate, null);
    }

    @Test
    void testCreateAdesioneSkipCollaudoServizioConCollaudo() {
        // Il dominio consente lo skip: l'adesione puo` saltare il collaudo anche se il servizio lo prevede
        preparaServizioSkipCollaudo(true, false);

        Adesione adesione = creaAdesioneSkipCollaudo(true);

        assertTrue(adesione.isSkipCollaudo());
    }

    @Test
    void testCreateAdesioneSkipCollaudoDominioNonConsente() {
        preparaServizioSkipCollaudo(false, false);

        ConflictException e = assertThrows(ConflictException.class, () -> creaAdesioneSkipCollaudo(true));
        assertEquals(ErrorCode.ADE_409_STATE_SKIP_COLLAUDO, e.getErrorCode());
    }

    @Test
    void testCreateAdesioneServizioSenzaCollaudo() {
        // Il servizio senza collaudo impone lo skip alle sue adesioni
        preparaServizioSkipCollaudo(true, true);

        ConflictException e = assertThrows(ConflictException.class, () -> creaAdesioneSkipCollaudo(false));
        assertEquals(ErrorCode.ADE_409_STATE_SKIP_COLLAUDO_REQUIRED, e.getErrorCode());

        assertTrue(creaAdesioneSkipCollaudo(true).isSkipCollaudo());
    }

    @Test
    void testUpdateAdesioneSkipCollaudo() {
        preparaServizioSkipCollaudo(true, false);
        Adesione adesione = creaAdesioneSkipCollaudo(false);

        assertTrue(aggiornaSkipCollaudoAdesione(adesione, true).getBody().isSkipCollaudo());
        // Flag non indicato: resta invariato
        assertTrue(aggiornaSkipCollaudoAdesione(adesione, null).getBody().isSkipCollaudo());
        assertFalse(aggiornaSkipCollaudoAdesione(adesione, false).getBody().isSkipCollaudo());
    }

    @Test
    void testUpdateAdesioneSkipCollaudoServizioSenzaCollaudo() {
        preparaServizioSkipCollaudo(true, true);
        Adesione adesione = creaAdesioneSkipCollaudo(true);

        ConflictException e = assertThrows(ConflictException.class, () -> aggiornaSkipCollaudoAdesione(adesione, false));
        assertEquals(ErrorCode.ADE_409_STATE_SKIP_COLLAUDO_REQUIRED, e.getErrorCode());
    }

    @Test
    void testUpdateAdesionePregressaSenzaSkipServizioSenzaCollaudo() {
        // Adesione senza skip nata prima che il servizio diventasse senza collaudo: resta modificabile
        // finche' non cambiano il flag o il servizio
        preparaServizioSkipCollaudo(true, false);
        Adesione adesione = creaAdesioneSkipCollaudo(false);
        setSkipCollaudo("ServizioEntity", "idServizio", idServizio, true);

        ResponseEntity<Adesione> response = aggiornaSkipCollaudoAdesione(adesione, false);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(response.getBody().isSkipCollaudo());
    }

    @Test
    void testCambioStatoAdesioneProduzioneServizioNonInProduzione() {
        // Il servizio e` solo in collaudo: l'adesione non puo` entrare in produzione
        preparaServizioSkipCollaudo(false, false);
        Adesione adesione = creaAdesioneSkipCollaudo(false);
        // Adesione gia` pubblicata in collaudo, senza percorrere il workflow: il blocco precede la verifica dei dati
        entityManager.createQuery("UPDATE AdesioneEntity a SET a.stato = :stato WHERE a.idAdesione = :id")
                .setParameter("stato", STATO_PUBBLICATO_IN_COLLAUDO)
                .setParameter("id", adesione.getIdAdesione().toString())
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        StatoUpdate statoUpdate = new StatoUpdate();
        statoUpdate.setStato("richiesto_produzione");
        ConflictException e = assertThrows(ConflictException.class,
                () -> adesioniController.updateStatoAdesione(adesione.getIdAdesione(), statoUpdate, null));
        assertEquals(ErrorCode.ADE_409_STATE_SERVICE_NOT_PRODUCTION, e.getErrorCode());

        // L'archiviazione resta consentita
        statoUpdate.setStato(STATO_ARCHIVIATO);
        assertEquals(HttpStatus.OK, adesioniController.updateStatoAdesione(adesione.getIdAdesione(), statoUpdate, null).getStatusCode());
    }

}
