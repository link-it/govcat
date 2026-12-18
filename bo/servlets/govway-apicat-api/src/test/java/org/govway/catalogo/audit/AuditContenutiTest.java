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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.govway.catalogo.audit.AuditContesto.Raccolta;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.GruppoEntity;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneAudit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Analisi dei contenuti delle operazioni del registro di audit (Issue 411).
 */
class AuditContenutiTest {

	private static final ObjectMapper JSON = new ObjectMapper();

	private AuditContenuti contenuti;
	private Configurazione configurazione;

	@SuppressWarnings("unchecked")
	@BeforeEach
	void setUp() {
		this.configurazione = new Configurazione();
		ObjectProvider<Configurazione> provider = mock(ObjectProvider.class);
		when(provider.getIfUnique()).thenAnswer(inv -> this.configurazione);
		this.contenuti = new AuditContenuti();
		ReflectionTestUtils.setField(this.contenuti, "configurazione", provider);
	}

	@Test
	void senzaConfigurazioneLAnalisiEDisabilitata() {
		assertEquals(AnalisiContenutiAuditEnum.DISABLED, this.contenuti.getModalita());
		this.configurazione.setAudit(new ConfigurazioneAudit().analisiContenuti(AnalisiContenutiAuditEnum.DIFF));
		assertEquals(AnalisiContenutiAuditEnum.DIFF, this.contenuti.getModalita());
	}

	@Test
	void payloadRipulito() throws Exception {
		JsonNode body = JSON.readTree("""
				{"nome":"client","dati_specifici":{"username":"u","password":"p","client_secret":"s"},
				 "documento":{"filename":"spec.yaml","content":"QUJDRA=="},
				 "proprieta_custom":[{"nome":"private_key","valore":"k"},{"nome":"url","valore":"http://x"}],
				 "descrizione":"%s","vuoto":null}
				""".formatted("x".repeat(AuditModifiche.MAX_LUNGHEZZA_TESTO + 10)));

		JsonNode p = this.contenuti.ripulisci(body, null);

		assertEquals("client", p.get("nome").asText());
		assertEquals("u", p.at("/dati_specifici/username").asText());
		assertEquals(AuditModifiche.MASCHERATO, p.at("/dati_specifici/password").asText());
		assertEquals(AuditModifiche.MASCHERATO, p.at("/dati_specifici/client_secret").asText());
		assertEquals("spec.yaml", p.at("/documento/filename").asText());
		assertEquals(4, p.at("/documento/content/dimensione").asLong());
		assertEquals("SHA-256", p.at("/documento/content/algoritmo").asText());
		assertEquals("e12e115acf4552b2568b55e93cbd39394c4ef81c82447fafc997882a02d23677", p.at("/documento/content/digest").asText());
		assertEquals(AuditModifiche.MASCHERATO, p.at("/proprieta_custom/0/valore").asText());
		assertEquals("http://x", p.at("/proprieta_custom/1/valore").asText());
		assertTrue(p.get("descrizione").asText().endsWith("... [troncato]"));
		assertTrue(p.get("vuoto").isNull(), "i null inviati restano");
	}

	/** Il body e` quello ricevuto: anche i campi che il modello dell'API non prevede e i numeri come inviati. */
	/** Un campo file che non e` base64 valido riporta la sola dimensione stimata. */
	@Test
	void campoFileNonBase64SenzaDigest() {
		JsonNode p = this.contenuti.ripulisci(new com.fasterxml.jackson.databind.node.TextNode("non base64!"), "content");

		assertEquals("[contenuto di 8 byte omesso]", p.asText());
	}

	@Test
	void payloadCosiComeRicevuto() {
		JsonNode p = this.contenuti.toPayload("""
				{"dati_specifica":{"protocollo":"rest","gruppi_auth_type":[]},"descrizione":null,"importo":0.10}
				""".getBytes(StandardCharsets.UTF_8));

		assertEquals("rest", p.at("/dati_specifica/protocollo").asText());
		assertTrue(p.get("descrizione").isNull());
		assertEquals("0.10", p.get("importo").decimalValue().toPlainString());
	}

	/** Un body che non e` JSON resta come testo, uno binario con dimensione e digest, uno vuoto non c'e`. */
	@Test
	void payloadNonJson() {
		assertEquals("{\"stato\": ", this.contenuti.toPayload("{\"stato\": ".getBytes(StandardCharsets.UTF_8)).asText());
		assertEquals("{\"a\":1} x", this.contenuti.toPayload("{\"a\":1} x".getBytes(StandardCharsets.UTF_8)).asText());
		JsonNode binario = this.contenuti.toPayload(new byte[] { (byte) 0xFF, 0, 1 });
		assertEquals(3, binario.get("dimensione").asLong());
		assertEquals("942e1e2a66a427b6551732f758bc314f22b9cdec9365a3425c9184de299392b5", binario.get("digest").asText());
		assertNull(this.contenuti.toPayload(new byte[0]));
	}

	/** Il digest dei file nel payload usa l'algoritmo configurato. */
	@Test
	void payloadConAlgoritmoConfigurato() {
		ReflectionTestUtils.setField(this.contenuti, "digest", new AuditDigest("SHA3-256"));

		JsonNode p = this.contenuti.toPayload("{\"content\":\"QUJDRA==\"}".getBytes(StandardCharsets.UTF_8));

		assertEquals("SHA3-256", p.at("/content/algoritmo").asText());
		assertEquals("34bbdf1adad011d1feeb7c17864589b07af0cbc2759b0d402e248f55abc5bad9", p.at("/content/digest").asText());
	}

	/** Nel JSON salvato il file e` un oggetto con dimensione e digest. */
	@Test
	void fileNelJsonSalvatoComeOggetto() throws Exception {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.PAYLOAD);
		ReflectionTestUtils.setField(raccolta, "payload",
				this.contenuti.toPayload("{\"documento\":{\"filename\":\"a.txt\",\"content\":\"QUJDRA==\"}}".getBytes(StandardCharsets.UTF_8)));

		Map<?, ?> c = JSON.readValue(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK), Map.class);

		assertEquals(Map.of("filename", "a.txt", "content",
				Map.of("dimensione", 4, "algoritmo", "SHA-256", "digest", "e12e115acf4552b2568b55e93cbd39394c4ef81c82447fafc997882a02d23677")),
				((Map<?, ?>) c.get("payload")).get("documento"));
	}

	/** I null inviati arrivano nel JSON salvato. */
	@Test
	void nullInviatiNelJsonSalvato() throws Exception {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.PAYLOAD);
		ReflectionTestUtils.setField(raccolta, "payload", this.contenuti.toPayload("{\"commento\":null}".getBytes(StandardCharsets.UTF_8)));

		String json = this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK);

		assertTrue(json.contains("\"payload\":{\"commento\":null}"), json);
	}

	@Test
	void payloadConParametriDellaQuery() throws Exception {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.PAYLOAD);
		ReflectionTestUtils.setField(raccolta, "payload", JSON.readTree("{\"stato\":\"pubblicato\"}"));
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/servizi/1/stato");
		request.setQueryString("check_only=false&tipo=a&tipo=b&password=x");
		request.setParameter("check_only", "false");
		request.setParameter("tipo", "a", "b");
		request.setParameter("password", "x");

		Map<?, ?> c = JSON.readValue(this.contenuti.crea(raccolta, request, ESITO.KO), Map.class);

		assertEquals("payload", c.get("modalita"));
		assertEquals(Map.of("check_only", "false", "tipo", List.of("a", "b"), "password", AuditModifiche.MASCHERATO), c.get("parametri"));
		assertEquals(Map.of("stato", "pubblicato"), c.get("payload"));
	}

	@Test
	void payloadOltreLaDimensioneMassimaSostituitoDallaDimensione() throws Exception {
		StringBuilder sb = new StringBuilder("[");
		for(int i = 0; i < 400; i++) {
			sb.append(i > 0 ? "," : "").append('"').append("x".repeat(1000)).append('"');
		}
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.PAYLOAD);
		ReflectionTestUtils.setField(raccolta, "payload", JSON.readTree(sb.append("]").toString()));

		Map<?, ?> c = JSON.readValue(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK), Map.class);

		assertEquals(Boolean.TRUE, c.get("troncato"));
		assertTrue(c.get("payload").toString().startsWith("[payload di "), c.get("payload").toString());
	}

	@Test
	void senzaPayloadNeParametriNessunContenuto() {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.PAYLOAD);
		assertNull(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK));
	}

	@Test
	void diffSoloPerLeOperazioniRiuscite() throws Exception {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.DIFF);
		GruppoEntity g = new GruppoEntity();
		g.setId(1L);
		g.setNome("Tributi");
		raccolta.getModifiche().orElseThrow().creazione(g, 1L, new Object[] { "Tributi" }, new String[] { "nome" },
				new AuditModifiche.Tipi() {
					@Override public boolean isCollezione(int i) { return false; }
					@Override public boolean isEntita(int i) { return false; }
				});

		assertNull(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.KO));
		Map<?, ?> c = JSON.readValue(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK), Map.class);
		assertEquals("diff", c.get("modalita"));
		assertEquals(List.of(Map.of("entita", "gruppo", "id", "1", "descrizione", "Tributi", "azione", "creazione",
				"campi", List.of(Map.of("campo", "nome", "dopo", "Tributi")))), c.get("modifiche"));
	}

	@Test
	void disabilitataNessunContenuto() {
		Raccolta raccolta = new Raccolta(AnalisiContenutiAuditEnum.DISABLED);
		assertNull(this.contenuti.crea(raccolta, new MockHttpServletRequest(), ESITO.OK));
	}
}
