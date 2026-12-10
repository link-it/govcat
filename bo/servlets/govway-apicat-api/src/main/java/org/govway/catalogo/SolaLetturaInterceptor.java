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
package org.govway.catalogo;

import java.util.List;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.servlets.model.Configurazione;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Modalita` sola lettura del catalogo (Issue 477), attivata dal flag {@code generale.sola_lettura}
 * di configurazione.json (default false).
 *
 * Con il flag attivo le operazioni di lettura restano invariate, con le regole di visibilita` di
 * sempre, mentre ogni operazione di scrittura (creazione, modifica, cancellazione, cambio di stato,
 * comprese le operazioni sul proprio profilo, la registrazione e le scritture verso la PDND) e`
 * rifiutata con 403 {@link ErrorCode#AUT_403_SOLA_LETTURA}, salvo che per il gestore.
 *
 * Sono scritture tutte le richieste con un metodo diverso da GET, HEAD e OPTIONS, eccetto:
 * - le operazioni in {@link #OPERAZIONI_LETTURA}: esposte in POST ma di sola consultazione;
 * - le richieste ai mock della PDND ({@link #PREFISSO_MOCK_PDND}), che simulano il sistema esterno
 *   e sono invocate dal client PDND del catalogo, anche per conto del gestore.
 */
@Component
public class SolaLetturaInterceptor implements HandlerInterceptor {

	private static final Logger log = LoggerFactory.getLogger(SolaLetturaInterceptor.class);

	private static final Set<String> METODI_LETTURA = Set.of("GET", "HEAD", "OPTIONS");

	static final String PREFISSO_MOCK_PDND = "/pdnd/mock/";

	/**
	 * Operazioni esposte con un metodo di scrittura ma di sola consultazione, nel formato
	 * "METHOD PATH" di {@link OperazionePatternMatcher}, con il path completo del prefisso dell'API.
	 */
	static final List<String> OPERAZIONI_LETTURA = List.of(
			// analisi di una specifica caricata dall'utente, senza salvataggio
			"POST /api/v1/tools/lista-risorse-api",
			"POST /api/v1/tools/lista-operazioni-wsdl",
			// statistiche e transazioni del monitoraggio
			"POST /monitor/v1/*/erogazioni/*/report/*",
			"POST /monitor/v1/*/fruizioni/*/report/*",
			"POST /monitor/v1/*/erogazioni/*/diagnostica/lista-transazioni",
			"POST /monitor/v1/*/fruizioni/*/diagnostica/lista-transazioni",
			"POST /monitor/v1/*/diagnostica/lista-transazioni-id",
			// login e logout
			"POST /oidc/v1/token",
			"POST /oidc/v1/revoke",
			// ricerca degli e-service di un ente sulla PDND
			"POST /pdnd/v1/*/organizations/origin/*/externalId/*/eservices"
	);

	@Autowired
	private Configurazione configurazione;

	@Autowired
	private RequestUtils requestUtils;

	@Autowired
	private CoreAuthorization coreAuthorization;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if(!isSolaLettura()) {
			return true;
		}

		String method = request.getMethod();
		if(METODI_LETTURA.contains(method.toUpperCase())) {
			return true;
		}

		String path = getPathSenzaContext(request);
		if(path.startsWith(PREFISSO_MOCK_PDND) || isOperazioneLettura(method, path)) {
			return true;
		}

		InfoProfilo infoProfilo = this.requestUtils.getPrincipal(false);
		if(infoProfilo != null && this.coreAuthorization.isAdmin(infoProfilo.utente)) {
			return true;
		}

		log.info("Operazione {} {} bloccata: catalogo in modalita` sola lettura, consentita al solo gestore", method, path);
		throw new NotAuthorizedException(ErrorCode.AUT_403_SOLA_LETTURA);
	}

	private boolean isSolaLettura() {
		return this.configurazione.getGenerale() != null
				&& Boolean.TRUE.equals(this.configurazione.getGenerale().isSolaLettura());
	}

	private static boolean isOperazioneLettura(String method, String path) {
		return OPERAZIONI_LETTURA.stream()
				.anyMatch(operazione -> OperazionePatternMatcher.matchesOperationPattern(method, path, operazione));
	}

	private static String getPathSenzaContext(HttpServletRequest request) {
		String path = request.getRequestURI();
		String contextPath = request.getContextPath();
		if(contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
			path = path.substring(contextPath.length());
		}
		return path;
	}
}
