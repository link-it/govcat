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
 * comprese le scritture verso la PDND) e` rifiutata con 403 {@link ErrorCode#AUT_403_SOLA_LETTURA},
 * salvo che per il gestore.
 *
 * Sono scritture tutte le richieste con un metodo diverso da GET, HEAD e OPTIONS, eccetto:
 * - le operazioni in {@link #OPERAZIONI_LETTURA}: esposte in POST ma di sola consultazione;
 * - le operazioni personali in {@link #OPERAZIONI_PERSONALI} (profilo, notifiche, registrazione),
 *   necessarie anche per entrare in consultazione;
 * - le impostazioni in {@link #OPERAZIONI_IMPOSTAZIONI_UTENTE}, solo sulle proprie: chi oggi puo`
 *   modificare quelle di altri utenti non lo puo` fare in sola lettura.
 * Sulle operazioni consentite restano valide le autorizzazioni dei controller.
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

	/**
	 * Operazioni dell'utente su se stesso, consentite in sola lettura: senza la registrazione un
	 * nuovo utente non potrebbe entrare nemmeno in consultazione.
	 */
	static final List<String> OPERAZIONI_PERSONALI = List.of(
			"PUT /api/v1/profilo",
			// richiesta e annullamento dell'associazione a un'organizzazione
			"PUT /api/v1/profilo/organizzazione",
			"DELETE /api/v1/profilo/organizzazione",
			"POST /api/v1/profilo/email/invia-codice",
			"POST /api/v1/profilo/email/verifica-codice",
			// notifica segnata come letta
			"PUT /api/v1/notifiche/*",
			"POST /api/v1/registrazione/**",
			"DELETE /api/v1/registrazione/**"
	);

	/**
	 * Impostazioni di un utente, consentite in sola lettura solo se {id_utente} e` l'utente della
	 * richiesta.
	 */
	static final List<String> OPERAZIONI_IMPOSTAZIONI_UTENTE = List.of(
			"PUT /api/v1/utenti/*/settings",
			"PUT /api/v1/utenti/*/settings/notifiche"
	);

	/** Posizione di {id_utente} nei path di {@link #OPERAZIONI_IMPOSTAZIONI_UTENTE}, divisi per "/". */
	private static final int SEGMENTO_ID_UTENTE = 4;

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
		if(path.startsWith(PREFISSO_MOCK_PDND)
				|| corrisponde(OPERAZIONI_LETTURA, method, path)
				|| corrisponde(OPERAZIONI_PERSONALI, method, path)) {
			return true;
		}

		InfoProfilo infoProfilo = this.requestUtils.getPrincipal(false);
		if(infoProfilo != null && this.coreAuthorization.isAdmin(infoProfilo.utente)) {
			return true;
		}

		if(corrisponde(OPERAZIONI_IMPOSTAZIONI_UTENTE, method, path) && isUtenteRichiesta(infoProfilo, path)) {
			return true;
		}

		log.info("Operazione {} {} bloccata: catalogo in modalita` sola lettura, consentita al solo gestore", method, path);
		throw new NotAuthorizedException(ErrorCode.AUT_403_SOLA_LETTURA);
	}

	private boolean isSolaLettura() {
		return this.configurazione.getGenerale() != null
				&& Boolean.TRUE.equals(this.configurazione.getGenerale().isSolaLettura());
	}

	private static boolean corrisponde(List<String> operazioni, String method, String path) {
		return operazioni.stream()
				.anyMatch(operazione -> OperazionePatternMatcher.matchesOperationPattern(method, path, operazione));
	}

	private static boolean isUtenteRichiesta(InfoProfilo infoProfilo, String path) {
		if(infoProfilo == null || infoProfilo.utente == null || infoProfilo.utente.getIdUtente() == null) {
			return false;
		}
		String[] segmenti = path.split("/");
		return segmenti.length > SEGMENTO_ID_UTENTE
				&& infoProfilo.utente.getIdUtente().equalsIgnoreCase(segmenti[SEGMENTO_ID_UTENTE]);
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
