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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.controllers.OrganizzazioniController;
import org.govway.catalogo.controllers.UtentiController;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.NotImplementedException;
import org.govway.catalogo.pdnd.controllers.IPDNDClient;
import org.govway.catalogo.pdnd.controllers.PDNDClientFactory;
import org.govway.catalogo.pdnd.controllers.PDNDController;
import org.govway.catalogo.servlets.model.Organizzazione;
import org.govway.catalogo.servlets.model.RuoloPdndEnum;
import org.govway.catalogo.servlets.model.UtenteCreate;
import org.govway.catalogo.servlets.pdnd.model.Agreement;
import org.govway.catalogo.servlets.pdnd.model.AgreementRejection;
import org.govway.catalogo.servlets.pdnd.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.model.AmbienteEnum;
import org.govway.catalogo.servlets.pdnd.model.Attribute;
import org.govway.catalogo.servlets.pdnd.model.AttributeSeed;
import org.govway.catalogo.servlets.pdnd.model.Purpose;
import org.govway.catalogo.servlets.pdnd.model.PurposeRejection;
import org.govway.catalogo.servlets.pdnd.model.PurposeState;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifica le operazioni di scrittura verso la PDND esposte da GovCat: sono consentite ai
 * soli utenti con ruolo PDND amministratore.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
@DirtiesContext(classMode = ClassMode.BEFORE_CLASS)
@TestInstance(TestInstance.Lifecycle.PER_METHOD)
@Transactional
public class PdndApprovazioniTest {

    private static final String UTENTE_GESTORE = "gestore";
    private static final UUID AGREEMENT_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID PURPOSE_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final String ORIGIN = "IPA";
    private static final String EXTERNAL_ID = "c_x000";
    private static final String CODICE_ATTRIBUTO = "attr-certificato";

    @Mock
    private SecurityContext securityContext;

    @Mock
    private Authentication authentication;

    /** Il client verso la PDND e' simulato: i test verificano l'autorizzazione, non l'integrazione. */
    @MockitoBean
    private PDNDClientFactory clientFactory;

    @Autowired
    private PDNDController controller;

    @Autowired
    private UtentiController utentiController;

    @Autowired
    private OrganizzazioniController organizzazioniController;

    @Autowired
    private UtenteService utenteService;

    private IPDNDClient client;

    @BeforeEach
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        SecurityContextHolder.setContext(this.securityContext);
        CommonUtils.getSessionUtente(UTENTE_GESTORE, this.securityContext, this.authentication, this.utenteService);

        this.client = mock(IPDNDClient.class);
        when(this.clientFactory.getClientCollaudo()).thenReturn(this.client);
        when(this.clientFactory.getClientProduzione()).thenReturn(this.client);
    }

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void approveAgreementSenzaRuoloPdndNonConsentito() {
        // l'utente gestore dei test non ha ruolo PDND
        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> this.controller.approveAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID));

        assertEquals("AUT.403.RUOLO.PDND", ex.getMessage());
        verify(this.client, never()).approveAgreement(AGREEMENT_ID);
    }

    @Test
    public void approvePurposeSenzaRuoloPdndNonConsentito() {
        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> this.controller.approvePurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID));

        assertEquals("AUT.403.RUOLO.PDND", ex.getMessage());
        verify(this.client, never()).approvePurpose(PURPOSE_ID);
    }

    @Test
    public void approveAgreementConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.agreement");

        Agreement approvato = new Agreement();
        approvato.setId(AGREEMENT_ID);
        approvato.setState(AgreementState.ACTIVE);
        when(this.client.approveAgreement(AGREEMENT_ID)).thenReturn(ResponseEntity.ok(approvato));

        ResponseEntity<Agreement> response = this.controller.approveAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID);

        assertEquals(AgreementState.ACTIVE, response.getBody().getState());
        verify(this.client).approveAgreement(AGREEMENT_ID);
    }

    @Test
    public void approvePurposeConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.purpose");

        Purpose approvata = new Purpose();
        approvata.setId(PURPOSE_ID);
        approvata.setState(PurposeState.ACTIVE);
        when(this.client.approvePurpose(PURPOSE_ID)).thenReturn(ResponseEntity.ok(approvata));

        ResponseEntity<Purpose> response = this.controller.approvePurpose(AmbienteEnum.PRODUZIONE, PURPOSE_ID);

        assertEquals(PurposeState.ACTIVE, response.getBody().getState());
        verify(this.client).approvePurpose(PURPOSE_ID);
    }

    @Test
    public void rejectAgreementSenzaRuoloPdndNonConsentito() {
        AgreementRejection rifiuto = rifiuto();

        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> this.controller.rejectAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID, rifiuto));

        assertEquals("AUT.403.RUOLO.PDND", ex.getMessage());
        verify(this.client, never()).rejectAgreement(AGREEMENT_ID, rifiuto);
    }

    @Test
    public void rejectAgreementConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.reject");

        AgreementRejection rifiuto = rifiuto();

        Agreement rifiutato = new Agreement();
        rifiutato.setId(AGREEMENT_ID);
        rifiutato.setState(AgreementState.REJECTED);
        rifiutato.setRejectionReason(rifiuto.getReason());
        when(this.client.rejectAgreement(AGREEMENT_ID, rifiuto)).thenReturn(ResponseEntity.ok(rifiutato));

        ResponseEntity<Agreement> response = this.controller.rejectAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID, rifiuto);

        assertEquals(AgreementState.REJECTED, response.getBody().getState());
        assertEquals(rifiuto.getReason(), response.getBody().getRejectionReason());
        verify(this.client).rejectAgreement(AGREEMENT_ID, rifiuto);
    }

    @Test
    public void rejectPurposeSenzaRuoloPdndNonConsentito() {
        PurposeRejection rifiuto = rifiutoFinalita();

        NotAuthorizedException ex = assertThrows(NotAuthorizedException.class,
                () -> this.controller.rejectPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID, rifiuto));

        assertEquals("AUT.403.RUOLO.PDND", ex.getMessage());
        verify(this.client, never()).rejectPurpose(PURPOSE_ID, rifiuto);
    }

    @Test
    public void rejectPurposeConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.reject.purpose");

        PurposeRejection rifiuto = rifiutoFinalita();

        Purpose rifiutata = new Purpose();
        rifiutata.setId(PURPOSE_ID);
        rifiutata.setState(PurposeState.REJECTED);
        rifiutata.setRejectionReason(rifiuto.getRejectionReason());
        when(this.client.rejectPurpose(PURPOSE_ID, rifiuto)).thenReturn(ResponseEntity.ok(rifiutata));

        ResponseEntity<Purpose> response = this.controller.rejectPurpose(AmbienteEnum.PRODUZIONE, PURPOSE_ID, rifiuto);

        assertEquals(PurposeState.REJECTED, response.getBody().getState());
        assertEquals(rifiuto.getRejectionReason(), response.getBody().getRejectionReason());
        verify(this.client).rejectPurpose(PURPOSE_ID, rifiuto);
    }

    @Test
    public void sospensioniSenzaRuoloPdndNonConsentite() {
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.suspendAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID)).getMessage());
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.unsuspendAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID)).getMessage());
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.suspendPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID)).getMessage());
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.unsuspendPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID)).getMessage());

        verify(this.client, never()).suspendAgreement(AGREEMENT_ID);
        verify(this.client, never()).unsuspendAgreement(AGREEMENT_ID);
        verify(this.client, never()).suspendPurpose(PURPOSE_ID);
        verify(this.client, never()).unsuspendPurpose(PURPOSE_ID);
    }

    @Test
    public void sospensioneDellAccordoConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.suspend.agreement");

        Agreement sospeso = new Agreement();
        sospeso.setId(AGREEMENT_ID);
        sospeso.setState(AgreementState.SUSPENDED);
        sospeso.setSuspendedByProducer(true);
        when(this.client.suspendAgreement(AGREEMENT_ID)).thenReturn(ResponseEntity.ok(sospeso));

        Agreement riattivato = new Agreement();
        riattivato.setId(AGREEMENT_ID);
        riattivato.setState(AgreementState.ACTIVE);
        riattivato.setSuspendedByProducer(false);
        when(this.client.unsuspendAgreement(AGREEMENT_ID)).thenReturn(ResponseEntity.ok(riattivato));

        assertEquals(AgreementState.SUSPENDED,
                this.controller.suspendAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID).getBody().getState());
        assertEquals(AgreementState.ACTIVE,
                this.controller.unsuspendAgreement(AmbienteEnum.PRODUZIONE, AGREEMENT_ID).getBody().getState());

        verify(this.client).suspendAgreement(AGREEMENT_ID);
        verify(this.client).unsuspendAgreement(AGREEMENT_ID);
    }

    @Test
    public void sospensioneDellaFinalitaConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.suspend.purpose");

        Purpose sospesa = new Purpose();
        sospesa.setId(PURPOSE_ID);
        sospesa.setState(PurposeState.SUSPENDED);
        sospesa.setSuspendedByProducer(true);
        when(this.client.suspendPurpose(PURPOSE_ID)).thenReturn(ResponseEntity.ok(sospesa));

        Purpose riattivata = new Purpose();
        riattivata.setId(PURPOSE_ID);
        riattivata.setState(PurposeState.ACTIVE);
        riattivata.setSuspendedByProducer(false);
        when(this.client.unsuspendPurpose(PURPOSE_ID)).thenReturn(ResponseEntity.ok(riattivata));

        assertEquals(PurposeState.SUSPENDED,
                this.controller.suspendPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID).getBody().getState());
        assertEquals(PurposeState.ACTIVE,
                this.controller.unsuspendPurpose(AmbienteEnum.PRODUZIONE, PURPOSE_ID).getBody().getState());

        verify(this.client).suspendPurpose(PURPOSE_ID);
        verify(this.client).unsuspendPurpose(PURPOSE_ID);
    }

    @Test
    public void rifiutoESospensioniNonDisponibiliConApiPdndV1() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.ciclo.v1");

        when(this.clientFactory.isVersioneV1()).thenReturn(true);

        AgreementRejection rifiuto = rifiuto();
        PurposeRejection rifiutoFinalita = rifiutoFinalita();

        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.rejectAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID, rifiuto)).getMessage());
        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.rejectPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID, rifiutoFinalita)).getMessage());
        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.suspendAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID)).getMessage());
        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.unsuspendAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID)).getMessage());
        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.suspendPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID)).getMessage());
        assertEquals("SYS.501", assertThrows(NotImplementedException.class,
                () -> this.controller.unsuspendPurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID)).getMessage());

        verify(this.client, never()).rejectAgreement(AGREEMENT_ID, rifiuto);
        verify(this.client, never()).rejectPurpose(PURPOSE_ID, rifiutoFinalita);
        verify(this.client, never()).suspendAgreement(AGREEMENT_ID);
        verify(this.client, never()).unsuspendAgreement(AGREEMENT_ID);
        verify(this.client, never()).suspendPurpose(PURPOSE_ID);
        verify(this.client, never()).unsuspendPurpose(PURPOSE_ID);
    }

    /** Motivazione del rifiuto della finalita' conforme al contratto: da dieci a 250 caratteri. */
    private PurposeRejection rifiutoFinalita() {
        PurposeRejection rifiuto = new PurposeRejection();
        rifiuto.setRejectionReason("Il carico richiesto non e' sostenibile");
        return rifiuto;
    }

    /** Motivazione del rifiuto conforme al contratto: almeno venti caratteri. */
    private AgreementRejection rifiuto() {
        AgreementRejection rifiuto = new AgreementRejection();
        rifiuto.setReason("La richiesta non riporta la finalita' del trattamento dei dati");
        return rifiuto;
    }

    @Test
    public void approvazioniNonDisponibiliConApiPdndV1() {
        // l'utente viene creato con la configurazione v3, dove il ruolo PDND e' assegnabile
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.v1");

        // con l'API v1 l'operazione non esiste: la segnalazione precede il controllo del ruolo
        when(this.clientFactory.isVersioneV1()).thenReturn(true);

        NotImplementedException agreement = assertThrows(NotImplementedException.class,
                () -> this.controller.approveAgreement(AmbienteEnum.COLLAUDO, AGREEMENT_ID));
        assertEquals("SYS.501", agreement.getMessage());

        NotImplementedException purpose = assertThrows(NotImplementedException.class,
                () -> this.controller.approvePurpose(AmbienteEnum.COLLAUDO, PURPOSE_ID));
        assertEquals("SYS.501", purpose.getMessage());

        verify(this.client, never()).approveAgreement(AGREEMENT_ID);
        verify(this.client, never()).approvePurpose(PURPOSE_ID);
    }

    @Test
    public void attributiCertificatiSenzaRuoloPdndNonConsentiti() {
        // l'utente gestore dei test non ha ruolo PDND: anche il gestore e' escluso
        AttributeSeed seed = attributoCertificato();

        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.createCertifiedAttribute(AmbienteEnum.COLLAUDO, seed)).getMessage());
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.upsertTenant(AmbienteEnum.COLLAUDO, ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)).getMessage());
        assertEquals("AUT.403.RUOLO.PDND", assertThrows(NotAuthorizedException.class,
                () -> this.controller.revokeTenantAttribute(AmbienteEnum.PRODUZIONE, ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)).getMessage());

        verify(this.client, never()).createCertifiedAttribute(any());
        verify(this.client, never()).upsertTenant(any(), any(), any());
        verify(this.client, never()).revokeTenantAttribute(any(), any(), any());
    }

    @Test
    public void attributiCertificatiConRuoloPdndAdmin() {
        autenticaUtenteConRuoloPdndAdmin("pdnd.admin.attributi");

        AttributeSeed seed = attributoCertificato();
        Attribute creato = new Attribute();
        creato.setName(seed.getName());
        when(this.client.createCertifiedAttribute(seed)).thenReturn(ResponseEntity.ok(creato));
        when(this.client.upsertTenant(ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)).thenReturn(ResponseEntity.ok().build());
        when(this.client.revokeTenantAttribute(ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)).thenReturn(ResponseEntity.ok().build());

        assertEquals(seed.getName(),
                this.controller.createCertifiedAttribute(AmbienteEnum.COLLAUDO, seed).getBody().getName());
        assertEquals(200, this.controller.upsertTenant(AmbienteEnum.COLLAUDO, ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)
                .getStatusCode().value());
        assertEquals(200, this.controller.revokeTenantAttribute(AmbienteEnum.PRODUZIONE, ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO)
                .getStatusCode().value());

        verify(this.client).createCertifiedAttribute(seed);
        verify(this.client).upsertTenant(ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO);
        verify(this.client).revokeTenantAttribute(ORIGIN, EXTERNAL_ID, CODICE_ATTRIBUTO);
    }

    private AttributeSeed attributoCertificato() {
        AttributeSeed seed = new AttributeSeed();
        seed.setCode(CODICE_ATTRIBUTO);
        seed.setName("Attributo di prova");
        seed.setDescription("Attributo certificato usato nei test di autorizzazione");
        return seed;
    }

    /**
     * Crea un utente con ruolo PDND amministratore e lo imposta come utente di sessione.
     */
    private void autenticaUtenteConRuoloPdndAdmin(String principal) {
        Organizzazione org = this.organizzazioniController
                .createOrganizzazione(CommonUtils.getOrganizzazioneCreate()).getBody();

        UtenteCreate utenteCreate = CommonUtils.getUtenteCreate();
        CommonUtils.setOrganizzazione(utenteCreate, org.getIdOrganizzazione());
        utenteCreate.setPrincipal(principal);
        utenteCreate.setRuoloPdnd(RuoloPdndEnum.ADMIN);
        this.utentiController.createUtente(utenteCreate);

        CommonUtils.getSessionUtente(principal, this.securityContext, this.authentication, this.utenteService);
    }
}
