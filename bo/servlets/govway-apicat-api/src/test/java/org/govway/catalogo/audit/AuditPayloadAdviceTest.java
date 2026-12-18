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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.test.util.ReflectionTestUtils;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Body delle richieste per la modalita` payload del registro di audit (Issue 411).
 */
class AuditPayloadAdviceTest {

	private static final byte[] BODY = "{\"dati_specifica\":{\"protocollo\":\"rest\"}}".getBytes(StandardCharsets.UTF_8);

	private AuditPayloadAdvice advice;
	private AuditContesto contesto;

	@BeforeEach
	void setUp() {
		this.advice = new AuditPayloadAdvice();
		this.contesto = mock(AuditContesto.class);
		ReflectionTestUtils.setField(this.advice, "auditContesto", this.contesto);
		ReflectionTestUtils.setField(this.advice, "auditContenuti", new AuditContenuti());
	}

	/** Il payload e` registrato com'e` stato ricevuto e il controller riceve lo stesso body. */
	@Test
	void payloadRegistratoEBodyInvariato() throws Exception {
		MockHttpInputMessage richiesta = new MockHttpInputMessage(BODY);
		richiesta.getHeaders().setContentType(MediaType.APPLICATION_JSON);

		HttpInputMessage letto = this.advice.beforeBodyRead(richiesta, null, Object.class, null);

		assertArrayEquals(BODY, letto.getBody().readAllBytes());
		assertSame(richiesta.getHeaders(), letto.getHeaders());
		ArgumentCaptor<JsonNode> payload = ArgumentCaptor.forClass(JsonNode.class);
		verify(this.contesto).registraPayload(payload.capture());
		assertEquals("rest", payload.getValue().at("/dati_specifica/protocollo").asText());
	}

	/** Un errore dell'audit non blocca la richiesta. */
	@Test
	void erroreDellAuditNonBloccaLaRichiesta() throws Exception {
		doThrow(new IllegalStateException("errore")).when(this.contesto).registraPayload(any());

		HttpInputMessage letto = this.advice.beforeBodyRead(new MockHttpInputMessage(BODY), null, Object.class, null);

		assertArrayEquals(BODY, letto.getBody().readAllBytes());
	}
}
