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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.govway.catalogo.servlets.model.Configurazione;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Interceptor che blocca le operazioni quando l'applicazione è configurata in modalità vetrina.
 *
 * La modalità può essere configurata tramite la property api.mode:
 * - full: tutte le operazioni sono permesse (default)
 * - vetrina: solo le operazioni nella whitelist sono permesse (configurate in generale.operazioni_lettura_consentite)
 *
 * Compatibile con Java 21 e Tomcat 11 (Jakarta EE 10+).
 */
@Component
public class ReadOnlyModeInterceptor implements HandlerInterceptor {

	private static final Logger log = LoggerFactory.getLogger(ReadOnlyModeInterceptor.class);

	@Autowired
	RequestUtils requestUtils;

	@Autowired
	Configurazione configurazione;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {


		InfoProfilo infoProfilo = this.requestUtils.getPrincipal(false);

		// Utente completamente autenticato (JWT valido + presente nel DB)
		boolean accessoAutenticato = infoProfilo != null && infoProfilo.utente != null;
		// Utente autenticato via JWT ma non ancora registrato nel DB
		boolean accessoJwtNonRegistrato = infoProfilo != null && infoProfilo.idUtente != null && infoProfilo.utente == null;

		String idUtente = accessoAutenticato ? infoProfilo.utente.getIdUtente() :
						  (accessoJwtNonRegistrato ? infoProfilo.idUtente + " (non registrato)" : "anonimo");

		String method = request.getMethod();
		String path = request.getRequestURI();

		log.info("Operazione {} {} invocata dall'utente {}", method, path, idUtente);

		// Rimuovi il context path e il prefisso API per il matching dei pattern
		String pathSenzaContext = path;
		String contextPath = request.getContextPath();

		// Prima rimuovi il context path dell'applicazione (es. /govcat-api)
		if (contextPath != null && !contextPath.isEmpty() && pathSenzaContext.startsWith(contextPath)) {
			pathSenzaContext = pathSenzaContext.substring(contextPath.length());
		}

		// Poi rimuovi il prefisso /api/v1 se presente
		if (pathSenzaContext.startsWith("/api/v1")) {
			pathSenzaContext = pathSenzaContext.substring("/api/v1".length());
		}

		log.debug("Path originale: {}, contextPath: {}, pathSenzaContext: {}", path, contextPath, pathSenzaContext);

		// Endpoint di sistema sempre accessibili (anche in modalità anonima/vetrina): viene
		// invocato dal modulo web in fase di render dell'index.jsp, prima dell'autenticazione,
		// per costruire dinamicamente la direttiva connect-src della Content-Security-Policy.
		if ("/tools/csp-allowed-hosts".equals(pathSenzaContext)) {
			log.debug("Operazione {} {} consentita: endpoint di sistema CSP", method, pathSenzaContext);
			return true;
		}

		// Utenti JWT-autenticati ma non registrati possono accedere solo agli endpoint di registrazione
		if (accessoJwtNonRegistrato) {
			if (pathSenzaContext.startsWith("/registrazione") || pathSenzaContext.equals("/profilo")) {
				log.debug("Operazione {} {} consentita per utente JWT non registrato", method, pathSenzaContext);
				return true;
			} else {
				log.warn("Operazione {} {} bloccata - utente JWT non registrato può accedere solo a /registrazione e /profilo", method, pathSenzaContext);
				response.setStatus(HttpServletResponse.SC_FORBIDDEN);
				response.setContentType("application/json");
				response.getWriter().write(
						String.format("{\"type\":\"about:blank\",\"title\":\"Forbidden\"," +
								"\"status\":403,\"detail\":\"Accesso negato. L'utente non è ancora registrato. Completare prima la registrazione.\"}")
						);
				return false;
			}
		}

		if (!accessoAutenticato) {
			// Con accesso anonimo (nessun JWT), verifica la whitelist "METHOD PATH"
			List<String> operazioniConsentite = configurazione.getGenerale().getWhitelistVetrina();

			if (operazioniConsentite != null && !operazioniConsentite.isEmpty()) {
				boolean isAllowed = false;
				for (String whitelistEntry : operazioniConsentite) {
					if (OperazionePatternMatcher.matchesOperationPattern(method, pathSenzaContext, whitelistEntry)) {
						isAllowed = true;
						log.debug("Operazione {} {} consentita dalla whitelist: {}  (accesso anonimo)", method, pathSenzaContext, whitelistEntry);
						break;
					}
				}

				if (!isAllowed) {
					log.warn("Operazione {} {} bloccata - non presente nella whitelist", method, pathSenzaContext);
					response.setStatus(HttpServletResponse.SC_FORBIDDEN);
					response.setContentType("application/json");
					response.getWriter().write(
							String.format("{\"type\":\"about:blank\",\"title\":\"Forbidden\"," +
									"\"status\":403,\"detail\":\"Accesso negato. L'operazione %s %s non è disponibile in modalità anonima.\"}", method, pathSenzaContext)
							);
					return false;
				}
			} else {
				// Se non c'è whitelist configurata, blocca tutto
				log.warn("Operazione {} {} bloccata - nessuna whitelist configurata (accesso anonimo)", method, pathSenzaContext);
				response.setStatus(HttpServletResponse.SC_FORBIDDEN);
				response.setContentType("application/json");
				response.getWriter().write(
						String.format("{\"type\":\"about:blank\",\"title\":\"Forbidden\"," +
								"\"status\":403,\"detail\":\"Accesso negato. L'operazione %s %s non è disponibile in modalità vetrina.\"}", method, pathSenzaContext)
						);
				return false;
			}
		}

		// In modalità full, tutte le operazioni sono permesse
		return true;
	}
}
