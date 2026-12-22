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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.govway.catalogo.OpenAPI2SpringBoot;
import org.govway.catalogo.pdnd.controllers.PDNDClientV3;
import org.govway.catalogo.pdnd.controllers.PDNDControllerMockV3Collaudo;
import org.govway.catalogo.pdnd.controllers.PDNDMockServerV3;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.pdnd.v3.client.api.GatewayApi;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Agreement;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Document;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Purpose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.JsonParser;

import okhttp3.Call;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Verifica che le risposte del mock PDND v3, serializzate come lo sono in risposta HTTP,
 * siano accettate dal client v3 generato: quest'ultimo valida i campi obbligatori della
 * specifica e scarterebbe altrimenti la risposta.
 *
 * Regression test: risposte simulate prive dei campi data obbligatori (`createdAt`)
 * facevano fallire ogni invocazione verso il mock con un errore di deserializzazione.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = OpenAPI2SpringBoot.class)
@EnableAutoConfiguration
@AutoConfigureTestDatabase(replace = Replace.ANY)
@ActiveProfiles("test")
public class PdndMockV3ConformitaTest {

    private static final UUID TENANT = UUID.fromString("7e570000-0000-4000-8000-000000000002");
    private static final UUID ESERVICE = UUID.fromString("e5e70000-0000-4000-8000-000000000001");
    private static final UUID ESERVICE_SOAP = UUID.fromString("e5e70000-0000-4000-8000-000000000002");
    private static final UUID DESCRITTORE = UUID.fromString("de5c0000-0000-4000-8000-000000000001");
    private static final UUID ACCORDO_ATTIVO = UUID.fromString("a9e70000-0000-4000-8000-000000000001");
    private static final UUID ACCORDO_IN_ATTESA = UUID.fromString("a9e70000-0000-4000-8000-000000000002");
    private static final UUID FINALITA_ATTIVA = UUID.fromString("90e70000-0000-4000-8000-000000000001");
    private static final UUID FINALITA_IN_ATTESA = UUID.fromString("90e70000-0000-4000-8000-000000000003");
    private static final UUID FINALITA_PRIMA_APPROVAZIONE = UUID.fromString("90e70000-0000-4000-8000-000000000005");
    private static final UUID CLIENT = UUID.fromString("c1e70000-0000-4000-8000-000000000001");
    private static final String KID = "kid-esempio-01";
    private static final String MOCK_COLLAUDO = "/pdnd/mock/v3/collaudo";
    private static final String MODEL_CLIENT_V3 = "org.govway.catalogo.servlets.pdnd.v3.model.";

    @Autowired
    private RequestMappingHandlerAdapter adapter;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private Configurazione configurazione;

    @Autowired
    private PDNDControllerMockV3Collaudo collaudo;

    @ParameterizedTest
    @ValueSource(strings = {"collaudo", "produzione"})
    public void leRisposteSimulateSonoAccettateDalClientV3(String ambiente) {
        ObjectMapper mapper = getObjectMapperRisposte();
        PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

        List<ResponseEntity<?>> risposte = new ArrayList<>();
        risposte.add(server.getStatus());
        risposte.add(server.getTenant(TENANT));
        risposte.add(server.getTenants(0, 50, "c_esempio", null));
        risposte.add(server.getTenants(50, 50, null, null));
        risposte.add(server.getEService(ESERVICE));
        risposte.add(server.getEService(ESERVICE_SOAP));
        risposte.add(server.getEServices(0, 50, null, null, null, null, null, null, null, null));
        risposte.add(server.getEServiceDescriptor(ESERVICE, DESCRITTORE));
        risposte.add(server.getEServiceDescriptors(ESERVICE, 0, 50, null));
        risposte.add(server.getEServiceDescriptorDocuments(ESERVICE, DESCRITTORE, 0, 50));
        risposte.add(server.getEServiceDescriptorCertifiedAttributes(ESERVICE, DESCRITTORE, 0, 50));
        risposte.add(server.getEServiceDescriptorDeclaredAttributes(ESERVICE, DESCRITTORE, 0, 50));
        risposte.add(server.getEServiceDescriptorVerifiedAttributes(ESERVICE, DESCRITTORE, 0, 50));
        risposte.add(server.getAgreements(0, 50, null, null, null, null, null));
        // pagina vuota oltre la fine della collezione
        risposte.add(server.getAgreements(50, 50, null, null, null, null, null));
        risposte.add(server.getAgreementPurposes(ACCORDO_ATTIVO, 50, 0));
        risposte.add(server.getClient(CLIENT));
        risposte.add(server.getJWKByKid(KID));
        risposte.add(server.getCertifiedAttribute(server.getCertifiedAttributes(0, 50).getBody().getResults().get(0).getId()));
        risposte.add(server.getDeclaredAttribute(server.getEServiceDescriptorDeclaredAttributes(ESERVICE, DESCRITTORE, 0, 50)
                .getBody().getResults().get(0).getAttribute().getId()));
        risposte.add(server.getVerifiedAttribute(server.getEServiceDescriptorVerifiedAttributes(ESERVICE, DESCRITTORE, 0, 50)
                .getBody().getResults().get(0).getAttribute().getId()));

        // tutti gli accordi e tutte le finalita', in ogni stato simulato
        for (Agreement accordo : server.getAgreements(0, 50, null, null, null, null, null).getBody().getResults()) {
            risposte.add(server.getAgreement(accordo.getId()));
        }
        for (Agreement accordo : server.getAgreements(0, 50, List.of(AgreementState.ACTIVE), null, null, null, null)
                .getBody().getResults()) {
            for (Purpose finalita : server.getAgreementPurposes(accordo.getId(), 50, 0).getBody().getResults()) {
                risposte.add(server.getPurpose(finalita.getId()));
                risposte.add(server.getPurposeAgreement(finalita.getId()));
            }
        }

        // operazioni del ciclo di vita, ognuna dallo stato che la consente
        risposte.add(server.approveAgreement(ACCORDO_IN_ATTESA));
        server.reset();
        risposte.add(server.rejectAgreement(ACCORDO_IN_ATTESA, rifiuto()));
        risposte.add(server.suspendAgreement(ACCORDO_ATTIVO));
        risposte.add(server.unsuspendAgreement(ACCORDO_ATTIVO));
        risposte.add(server.approvePurpose(FINALITA_IN_ATTESA));
        risposte.add(server.rejectPurpose(FINALITA_PRIMA_APPROVAZIONE, rifiutoFinalita()));
        risposte.add(server.suspendPurpose(FINALITA_ATTIVA));
        risposte.add(server.unsuspendPurpose(FINALITA_ATTIVA));
        server.reset();

        // attributi assegnati al fruitore e registro degli attributi certificati
        risposte.add(server.getTenantCertifiedAttributes(TENANT, 0, 50));
        risposte.add(server.getTenantDeclaredAttributes(TENANT, 0, 50, null));
        risposte.add(server.getTenantVerifiedAttributes(TENANT, 0, 50));
        risposte.add(server.getTenantVerifiedAttributeVerifiers(TENANT, TENANT, 0, 50));
        risposte.add(server.getCertifiedAttributes(0, 50));
        risposte.add(server.assignTenantCertifiedAttribute(TENANT, null));
        risposte.add(server.revokeTenantCertifiedAttribute(TENANT, TENANT));

        // flussi di eventi
        risposte.add(server.getEServicesEvents(50, null, null));
        risposte.add(server.getKeyEvents(50, null));
        risposte.add(server.getAgreementsEvents(50, null, null));
        risposte.add(server.getPurposeEvents(50, null, null));

        for (ResponseEntity<?> risposta : risposte) {
            Object body = risposta.getBody();
            assertNotNull(body, "risposta simulata senza corpo");
            validaConIlClientV3(mapper, body);
        }
    }

    /**
     * Il download non restituisce un modello json ma un multipart: la conformita' si verifica
     * sottoponendo la risposta simulata al client, che e' quanto accade in esecuzione.
     */
    @ParameterizedTest
    @ValueSource(strings = {"collaudo", "produzione"})
    public void ilDocumentoSimulatoELeggibileDalClientV3(String ambiente) throws Exception {
        PDNDMockServerV3 server = new PDNDMockServerV3(ambiente);

        Document documento = server.getEServiceDescriptorDocuments(ESERVICE, DESCRITTORE, 0, 50).getBody()
                .getResults().get(0);
        ResponseEntity<Resource> simulata =
                server.downloadEServiceDescriptorDocument(ESERVICE, DESCRITTORE, documento.getId());

        GatewayApi api = mock(GatewayApi.class);
        Call chiamata = mock(Call.class);
        when(chiamata.execute()).thenReturn(toResponse(simulata));
        when(api.downloadEServiceDescriptorDocumentCall(ESERVICE, DESCRITTORE, documento.getId(), null))
                .thenReturn(chiamata);

        ResponseEntity<Resource> scaricato =
                new PDNDClientV3(api).downloadEServiceDescriptorDocument(ESERVICE, DESCRITTORE, documento.getId());

        assertEquals(documento.getName(), scaricato.getHeaders().getContentDisposition().getFilename());
        assertEquals(MediaType.parseMediaType(documento.getContentType()),
                scaricato.getHeaders().getContentType());
        assertTrue(new String(scaricato.getBody().getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .contains("openapi: 3.0.3"));
    }

    /**
     * Via HTTP lo stato modificato si rilegge fino al reset del mock, e un identificativo
     * sconosciuto ottiene un 404 con il dettaglio del problema.
     *
     * Il client PDND invoca il mock senza utente: senza un utente autenticato le operazioni sono
     * consentite solo se presenti nella whitelist della vetrina, che qui include il mock.
     */
    @Test
    public void loStatoDelMockSiRileggeViaHttpFinoAlReset() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
        String accordo = MOCK_COLLAUDO + "/agreements/" + ACCORDO_IN_ATTESA;

        List<String> whitelist = this.configurazione.getGenerale().getWhitelistVetrina();
        this.configurazione.getGenerale().setWhitelistVetrina(List.of("GET /pdnd/mock/**", "POST /pdnd/mock/**"));
        try {
            mvc.perform(post(accordo + "/approve"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("ACTIVE"));
            mvc.perform(get(accordo))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("ACTIVE"));
            // una seconda approvazione non e' ammessa dallo stato
            mvc.perform(post(accordo + "/approve"))
                    .andExpect(status().isConflict());

            mvc.perform(post(MOCK_COLLAUDO + "/_reset"))
                    .andExpect(status().isNoContent());
            mvc.perform(get(accordo))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.state").value("PENDING"));

            mvc.perform(get(MOCK_COLLAUDO + "/agreements/" + UUID.randomUUID()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));

            mvc.perform(get(MOCK_COLLAUDO + "/agreements").param("offset", "0").param("limit", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.results.length()").value(2))
                    .andExpect(jsonPath("$.pagination.limit").value(2));
        } finally {
            this.collaudo.reset();
            this.configurazione.getGenerale().setWhitelistVetrina(whitelist);
        }
    }

    /** Traduce la risposta simulata nella risposta http che il client riceverebbe dalla PDND. */
    private Response toResponse(ResponseEntity<Resource> simulata) throws IOException {
        return new Response.Builder()
                .request(new Request.Builder().url("https://pdnd.example.gov.it/v3/download").build())
                .protocol(Protocol.HTTP_1_1)
                .code(simulata.getStatusCode().value())
                .message("OK")
                .body(ResponseBody.create(simulata.getBody().getInputStream().readAllBytes(),
                        okhttp3.MediaType.parse(simulata.getHeaders().getContentType().toString())))
                .build();
    }

    /** Motivazione del rifiuto conforme al contratto: almeno venti caratteri. */
    private PurposeRejection rifiutoFinalita() {
        PurposeRejection rifiuto = new PurposeRejection();
        rifiuto.setRejectionReason("Il carico richiesto non e' sostenibile");
        return rifiuto;
    }

    private AgreementRejection rifiuto() {
        AgreementRejection rifiuto = new AgreementRejection();
        rifiuto.setReason("La richiesta non riporta la finalita' del trattamento dei dati");
        return rifiuto;
    }

    /**
     * Serializza il corpo della risposta con l'ObjectMapper utilizzato per le risposte HTTP e
     * lo sottopone alla validazione della classe corrispondente del client v3.
     */
    private void validaConIlClientV3(ObjectMapper mapper, Object body) {
        String nome = body.getClass().getSimpleName();
        try {
            String json = mapper.writeValueAsString(body);

            Class<?> modelClient = Class.forName(MODEL_CLIENT_V3 + nome);
            Method validate = modelClient.getMethod("validateJsonElement", com.google.gson.JsonElement.class);
            validate.invoke(null, JsonParser.parseString(json));
        } catch (Exception e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            fail("La risposta simulata [" + nome + "] non e' accettata dal client v3: " + causa.getMessage());
        }
    }

    private ObjectMapper getObjectMapperRisposte() {
        for (HttpMessageConverter<?> c : this.adapter.getMessageConverters()) {
            if (c instanceof MappingJackson2HttpMessageConverter converter
                    && converter.getSupportedMediaTypes().stream()
                            .anyMatch(mt -> mt.includes(MediaType.APPLICATION_JSON))) {
                return converter.getObjectMapper();
            }
        }

        return fail("Converter Jackson 2 per application/json non presente");
    }
}
