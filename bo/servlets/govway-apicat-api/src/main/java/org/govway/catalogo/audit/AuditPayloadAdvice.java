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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;

import org.govway.catalogo.audit.AuditContesto.Raccolta;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/**
 * Raccoglie il body delle richieste per la modalita` payload dell'analisi dei contenuti del
 * registro di audit (Issue 411): il body e` letto cosi` come ricevuto, prima della conversione nel
 * modello dell'API, cosi` riporta anche i campi che il modello non prevede e viene registrato anche
 * se la conversione fallisce. Il controller riceve una copia identica del body. Con le altre
 * modalita` non fa nulla.
 */
@ControllerAdvice
public class AuditPayloadAdvice extends RequestBodyAdviceAdapter {

	private static final Logger logger = LoggerFactory.getLogger(AuditPayloadAdvice.class);

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private AuditContenuti auditContenuti;

	@Override
	public boolean supports(MethodParameter methodParameter, Type targetType,
			Class<? extends HttpMessageConverter<?>> converterType) {
		return this.auditContesto.getRaccolta().map(Raccolta::getModalita)
				.filter(AnalisiContenutiAuditEnum.PAYLOAD::equals).isPresent();
	}

	@Override
	public HttpInputMessage beforeBodyRead(HttpInputMessage inputMessage, MethodParameter parameter, Type targetType,
			Class<? extends HttpMessageConverter<?>> converterType) throws IOException {
		byte[] body;
		try(InputStream is = inputMessage.getBody()) {
			body = is.readAllBytes();
		}
		try {
			this.auditContesto.registraPayload(this.auditContenuti.toPayload(body));
		} catch(RuntimeException e) {
			logger.warn("Payload della richiesta non registrato per l'audit: {}", e.getMessage());
			logger.debug(e.getMessage(), e);
		}
		HttpHeaders headers = inputMessage.getHeaders();
		return new HttpInputMessage() {
			@Override
			public InputStream getBody() {
				return new ByteArrayInputStream(body);
			}

			@Override
			public HttpHeaders getHeaders() {
				return headers;
			}
		};
	}
}
