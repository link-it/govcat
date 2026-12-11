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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.services.AuditService;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Registra nel registro di audit le richieste del perimetro (Issue 411), vedi {@link AuditOperazioneFactory}.
 *
 * E` il primo interceptor della catena: {@code afterCompletion} viene invocato anche quando un
 * interceptor successivo blocca la richiesta (es. modalita` vetrina), che viene cosi` tracciata con
 * il suo esito. La riga si scrive a richiesta conclusa, in una transazione separata: un errore del
 * registro finisce nel log e non cambia mai l'esito dell'operazione.
 */
@Component
public class AuditInterceptor implements HandlerInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(AuditInterceptor.class);

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private AuditOperazioneFactory factory;

	@Autowired
	private AuditService auditService;

	@Autowired
	private AuditContenuti auditContenuti;

	@Value("${audit.abilitato:true}")
	private boolean abilitato;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if(this.abilitato) {
			this.auditContesto.inizia(getModalita());
		}
		return true;
	}

	/** Modalita` di analisi dei contenuti: un errore la disabilita, senza mai bloccare la richiesta. */
	private AnalisiContenutiAuditEnum getModalita() {
		try {
			return this.auditContenuti.getModalita();
		} catch(RuntimeException e) {
			logger.warn("Modalita` di analisi dei contenuti di audit non determinata, analisi disabilitata: {}", e.getMessage());
			return AnalisiContenutiAuditEnum.DISABLED;
		}
	}

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
		try {
			this.auditContesto.getRaccolta().ifPresent(raccolta -> {
				AuditOperazioneEntity operazione = this.factory.crea(request, response, handler, ex, raccolta);
				if(operazione != null) {
					this.auditService.registra(operazione);
				}
			});
		} catch(Exception e) {
			logger.error("Tracciamento di audit della richiesta " + request.getMethod() + " " + request.getRequestURI()
					+ " non riuscito: " + e.getMessage(), e);
		}
	}
}
