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

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.govway.catalogo.InfoProfilo;
import org.govway.catalogo.OrganizationContext;
import org.govway.catalogo.RequestUtils;
import org.govway.catalogo.audit.AuditContesto.Raccolta;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.AdesioneService;
import org.govway.catalogo.core.services.ApiService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.exception.AbstractGovCatException;
import org.govway.catalogo.security.OidcClaimsExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.HandlerMapping;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Costruisce la riga del registro di audit di una richiesta HTTP (Issue 411) e decide se la
 * richiesta va tracciata.
 *
 * Perimetro: le scritture sulle API del catalogo, tutte le richieste verso la PDND e il monitoraggio
 * GovWay (letture ed export compresi), le letture del catalogo che invocano la PDND e quelle di dati
 * riservati segnalate con {@link AuditContesto#richiediTracciamento()}. Non sono tracciate le altre
 * letture e le verifiche senza modifiche (check_only).
 */
@Component
public class AuditOperazioneFactory {

	private static final Logger logger = LoggerFactory.getLogger(AuditOperazioneFactory.class);

	static final String PREFISSO_CATALOGO = "/api/v1";
	static final String PREFISSO_PDND = "/pdnd/v1";
	static final String PREFISSO_MONITORAGGIO = "/monitor/v1";

	static final String MODALITA_ANONIMO = "ANONIMO";

	/**
	 * Operazioni esposte in POST che non modificano nulla: ricerca PDND con i filtri nel body e
	 * strumenti del catalogo che analizzano la specifica di un'API.
	 */
	private static final Set<String> OPERAZIONI_POST_LETTURA = Set.of("getOrganizationEServices",
			"listaRisorseApi", "listaOperazioniWsdl");

	private static final Set<String> METODI_LETTURA = Set.of("GET", "HEAD", "OPTIONS");

	private static final String PARAMETRO_CHECK_ONLY = "check_only";

	/** Lunghezza massima della query string salvata (colonna query). */
	static final int MAX_LUNGHEZZA_QUERY = 4000;
	private static final String TRONCATO = "... [troncato]";
	private static final String VARIABILE_AMBIENTE = "ambiente";
	private static final String VARIABILE_SOGGETTO = "soggetto";
	private static final String VARIABILE_NOME = "name";
	private static final String VARIABILE_VERSIONE = "version";

	/** Parametro (del path o della query) delle API PDND con l'identificativo dell'e-service. */
	static final String PARAMETRO_ESERVICE = "eserviceId";
	/** Proprieta` custom dell'API con l'identificativo dell'e-service PDND. */
	static final String PROPRIETA_ESERVICE = "identificativo_eservice_pdnd";

	private static final ObjectMapper JSON = new ObjectMapper()
			.registerModule(new JavaTimeModule())
			.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

	@Autowired
	private RequestUtils requestUtils;

	@Autowired
	private OrganizationContext organizationContext;

	@Autowired
	private OrganizzazioneService organizzazioneService;

	@Autowired
	private ObjectProvider<OidcClaimsExtractor> oidcClaimsExtractor;

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private ServizioService servizioService;

	@Autowired
	private AdesioneService adesioneService;

	@Autowired
	private ApiService apiService;

	@Autowired
	private ServizioAuthorization servizioAuthorization;

	@Autowired
	private AdesioneAuthorization adesioneAuthorization;

	@Autowired
	private AuditContenuti auditContenuti;

	@Value("${authentication.mode:HEADER}")
	private String authenticationMode;

	/**
	 * @return la riga da registrare, null se la richiesta e` fuori dal perimetro del registro
	 */
	public AuditOperazioneEntity crea(HttpServletRequest request, HttpServletResponse response, Object handler,
			Exception ex, Raccolta raccolta) {

		String path = getPathApplicativo(request);
		AMBITO ambito = getAmbito(path);
		if(ambito == null || !(handler instanceof HandlerMethod handlerMethod)) {
			return null;
		}
		if(Boolean.parseBoolean(request.getParameter(PARAMETRO_CHECK_ONLY))) {
			return null;
		}

		String operazione = handlerMethod.getMethod().getName();
		TIPO_OPERAZIONE tipo = getTipoOperazione(ambito, request.getMethod(), operazione);
		boolean letturaTracciata = ambito != AMBITO.CATALOGO
				|| raccolta.isTracciamentoRichiesto() || !raccolta.getOperazioniPdnd().isEmpty();
		if(tipo == TIPO_OPERAZIONE.LETTURA && !letturaTracciata) {
			return null;
		}
		if(ambito == AMBITO.CATALOGO && tipo == TIPO_OPERAZIONE.LETTURA && !raccolta.getOperazioniPdnd().isEmpty()) {
			// lettura del catalogo tracciata perche' ha interrogato la PDND
			ambito = AMBITO.PDND;
		}

		AuditOperazioneEntity o = new AuditOperazioneEntity();
		o.setIdOperazione(UUID.randomUUID().toString());
		o.setData(new Date(raccolta.getInizio()));
		o.setDurata(System.currentTimeMillis() - raccolta.getInizio());
		o.setOrigine(OrigineOperazione.UTENTE);
		o.setAmbito(ambito);
		o.setTipoOperazione(tipo);
		o.setOperazione(operazione);
		o.setMetodoHttp(request.getMethod());
		o.setPath(path);
		o.setQuery(getQuery(request));

		setRisorsa(o, request);
		completaRisorsa(o, request, raccolta);
		raccolta.applicaRisorsa(o);
		if(o.getDescrizioneRisorsa() == null && ambito == AMBITO.MONITORAGGIO) {
			o.setDescrizioneRisorsa(getDescrizioneMonitoraggio(request));
		}
		setUtente(o);
		setOrganizzazione(o);
		setAutenticazione(o);
		setEsito(o, request, response, ex, raccolta.getCodiceErrore());
		setDettaglio(o, raccolta);
		o.setContenuti(this.auditContenuti.crea(raccolta, request, o.getEsito()));
		return o;
	}

	/** Path della richiesta senza context path, senza query string. */
	static String getPathApplicativo(HttpServletRequest request) {
		String path = request.getRequestURI();
		String contextPath = request.getContextPath();
		if(contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
			path = path.substring(contextPath.length());
		}
		return path;
	}

	/**
	 * Query string della richiesta cosi` come ricevuta (codificata), nulla se assente: i valori dei
	 * parametri con un nome riservato (password, secret, ...) sono mascherati, oltre la lunghezza
	 * della colonna e` troncata.
	 */
	static String getQuery(HttpServletRequest request) {
		String query = request.getQueryString();
		if(query == null || query.isBlank()) {
			return null;
		}
		String mascherata = Arrays.stream(query.split("&", -1)).map(AuditOperazioneFactory::mascheraParametro)
				.collect(Collectors.joining("&"));
		return mascherata.length() <= MAX_LUNGHEZZA_QUERY ? mascherata
				: mascherata.substring(0, MAX_LUNGHEZZA_QUERY - TRONCATO.length()) + TRONCATO;
	}

	private static String mascheraParametro(String parametro) {
		int uguale = parametro.indexOf('=');
		if(uguale < 0) {
			return parametro;
		}
		String nome;
		try {
			nome = URLDecoder.decode(parametro.substring(0, uguale), StandardCharsets.UTF_8);
		} catch(IllegalArgumentException e) {
			nome = parametro.substring(0, uguale);
		}
		return AuditModifiche.RISERVATO.matcher(nome).matches()
				? parametro.substring(0, uguale + 1) + AuditModifiche.MASCHERATO : parametro;
	}

	static AMBITO getAmbito(String path) {
		if(isSottoPath(path, PREFISSO_CATALOGO)) {
			return AMBITO.CATALOGO;
		}
		if(isSottoPath(path, PREFISSO_PDND)) {
			return AMBITO.PDND;
		}
		if(isSottoPath(path, PREFISSO_MONITORAGGIO)) {
			return AMBITO.MONITORAGGIO;
		}
		return null;
	}

	private static boolean isSottoPath(String path, String prefisso) {
		return path.equals(prefisso) || path.startsWith(prefisso + "/");
	}

	/** Il monitoraggio e` sempre in lettura, anche nelle ricerche in POST. */
	static TIPO_OPERAZIONE getTipoOperazione(AMBITO ambito, String metodo, String operazione) {
		if(ambito == AMBITO.MONITORAGGIO || METODI_LETTURA.contains(metodo.toUpperCase())
				|| OPERAZIONI_POST_LETTURA.contains(operazione)) {
			return TIPO_OPERAZIONE.LETTURA;
		}
		return TIPO_OPERAZIONE.SCRITTURA;
	}

	/**
	 * Risorsa indicata dal path: il primo segmento dopo il prefisso dell'API (e dopo l'ambiente) e
	 * l'eventuale variabile che lo segue. Es. /api/v1/adesioni/{id_adesione}/stato -> adesioni, id;
	 * /pdnd/v1/{ambiente}/agreements/{agreementId}/approve -> agreements, id.
	 */
	@SuppressWarnings("unchecked")
	static void setRisorsa(AuditOperazioneEntity o, HttpServletRequest request) {
		Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
		Object attr = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		Map<String, String> variabili = attr instanceof Map ? (Map<String, String>) attr : Map.of();

		o.setAmbiente(variabili.get(VARIABILE_AMBIENTE));
		if(pattern == null) {
			return;
		}

		String[] segmenti = pattern.toString().split("/");
		// segmenti[0] vuoto, [1] e [2] prefisso dell'API (es. api, v1)
		int i = 3;
		if(i < segmenti.length && ("{" + VARIABILE_AMBIENTE + "}").equals(segmenti[i])) {
			i++;
		}
		if(i < segmenti.length && !isVariabile(segmenti[i])) {
			o.setTipoRisorsa(segmenti[i]);
			if(i + 1 < segmenti.length && isVariabile(segmenti[i + 1])) {
				String nome = segmenti[i + 1].substring(1, segmenti[i + 1].length() - 1);
				o.setIdRisorsa(variabili.get(nome));
			}
		}
	}

	private static boolean isVariabile(String segmento) {
		return segmento.startsWith("{") && segmento.endsWith("}");
	}

	/**
	 * Registra la risorsa che l'operazione non ha segnalato: il servizio, l'adesione o l'API indicati
	 * dal path (es. le scritture sugli allegati di un servizio), con i ruoli dell'utente, e per le
	 * operazioni PDND l'API del catalogo collegata all'e-service. Le informazioni sono lette a
	 * operazione conclusa: una risorsa cancellata dalla richiesta va registrata prima della cancellazione.
	 */
	private void completaRisorsa(AuditOperazioneEntity o, HttpServletRequest request, Raccolta raccolta) {
		String tipo = o.getTipoRisorsa();
		Optional<UUID> id = toUuid(o.getIdRisorsa());
		boolean registrati = raccolta.isServizioOAdesioneRegistrati();
		boolean api = id.isPresent() && AuditContesto.TIPO_API.equals(tipo) && !raccolta.isApiRegistrata();
		boolean servizio = id.isPresent() && AuditContesto.TIPO_SERVIZI.equals(tipo) && !registrati;
		boolean adesione = id.isPresent() && AuditContesto.TIPO_ADESIONI.equals(tipo) && !registrati;
		Set<String> eservice = o.getAmbito() == AMBITO.PDND && !registrati && !raccolta.isApiRegistrata()
				? getEservicePdnd(request, raccolta) : Set.of();
		if(!api && !servizio && !adesione && eservice.size() != 1) {
			return;
		}
		try {
			this.servizioService.runTransactionSenzaModifiche(() -> {
				if(api) {
					this.apiService.find(id.get()).ifPresent(a -> registraApi(raccolta, a));
				} else if(servizio) {
					this.servizioService.find(id.get()).ifPresent(s -> this.auditContesto.registraServizio(raccolta, s,
							() -> this.servizioAuthorization.getRuoliUtenteSessione(s)));
				} else if(adesione) {
					this.adesioneService.findByIdAdesione(id.get().toString()).ifPresent(a -> this.auditContesto.registraAdesione(raccolta,
							a, () -> this.adesioneAuthorization.getRuoliUtenteSessione(a)));
				}
				if(eservice.size() == 1) {
					// l'e-service va collegato a una sola API: con piu` API la risorsa resta indeterminata
					List<ApiEntity> collegate = this.apiService.findByEstensione(PROPRIETA_ESERVICE, eservice.iterator().next(), 2);
					if(collegate.size() == 1) {
						registraApi(raccolta, collegate.get(0));
					}
				}
				return null;
			});
		} catch(RuntimeException e) {
			logger.warn("Informazioni di audit sulla risorsa [{} {}] incomplete: {}", tipo, o.getIdRisorsa(), e.getMessage());
			logger.debug(e.getMessage(), e);
		}
	}

	/** Registra l'API e, se la richiesta non ne ha gia` registrato uno, il suo servizio. */
	private void registraApi(Raccolta raccolta, ApiEntity api) {
		AuditContesto.registraApi(raccolta, api);
		if(!raccolta.isServizioOAdesioneRegistrati() && api.getServizi() != null && !api.getServizi().isEmpty()) {
			this.auditContesto.registraServizio(raccolta, api.getServizio(),
					() -> this.servizioAuthorization.getRuoliUtenteSessione(api.getServizio()));
		}
	}

	/** E-service PDND dell'operazione: dal path, dalla query o segnalati dalle risposte della PDND. */
	@SuppressWarnings("unchecked")
	private static Set<String> getEservicePdnd(HttpServletRequest request, Raccolta raccolta) {
		Set<String> eservice = new LinkedHashSet<>(raccolta.getEservicePdnd());
		Object attr = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		if(attr instanceof Map<?, ?> variabili && variabili.get(PARAMETRO_ESERVICE) != null) {
			eservice.add(((Map<String, String>) variabili).get(PARAMETRO_ESERVICE));
		}
		if(request.getParameter(PARAMETRO_ESERVICE) != null) {
			eservice.add(request.getParameter(PARAMETRO_ESERVICE));
		}
		return eservice;
	}

	/**
	 * Nome della risorsa del monitoraggio senza un'API del catalogo collegata, dalle variabili del
	 * path: nome e versione dell'erogazione o nome dell'applicativo, con il soggetto GovWay
	 * (es. "PetStore v1 - Ente"), o il solo soggetto.
	 */
	@SuppressWarnings("unchecked")
	static String getDescrizioneMonitoraggio(HttpServletRequest request) {
		Object attr = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
		Map<String, String> variabili = attr instanceof Map ? (Map<String, String>) attr : Map.of();
		String soggetto = variabili.get(VARIABILE_SOGGETTO);
		String nome = variabili.get(VARIABILE_NOME);
		if(nome == null) {
			return soggetto;
		}
		String versione = variabili.get(VARIABILE_VERSIONE);
		return nome + (versione != null ? " v" + versione : "") + (soggetto != null ? " - " + soggetto : "");
	}

	private static Optional<UUID> toUuid(String valore) {
		try {
			return valore != null ? Optional.of(UUID.fromString(valore)) : Optional.empty();
		} catch(IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	private void setUtente(AuditOperazioneEntity o) {
		InfoProfilo profilo = this.requestUtils.getPrincipal(false);
		if(profilo == null) {
			return;
		}
		UtenteEntity utente = profilo.utente;
		if(utente != null) {
			o.setIdUtente(utente.getIdUtente());
			o.setPrincipal(utente.getPrincipal());
			o.setRuolo(utente.getRuolo() != null ? utente.getRuolo().name() : null);
			o.setRuoloPdnd(utente.getRuoloPdnd() != null ? utente.getRuoloPdnd().name() : null);
		} else {
			// autenticato ma non registrato: InfoProfilo.idUtente contiene il principal
			o.setPrincipal(profilo.idUtente);
		}
	}

	private void setOrganizzazione(AuditOperazioneEntity o) {
		if(!this.organizationContext.hasOrganizzazione()) {
			return;
		}
		o.setRuoloOrganizzazione(this.organizationContext.getRuoloOrganizzazione() != null
				? this.organizationContext.getRuoloOrganizzazione().name() : null);
		this.organizzazioneService.findById(this.organizationContext.getIdOrganizzazione()).ifPresent(org -> {
			o.setIdOrganizzazione(org.getIdOrganizzazione());
			o.setNomeOrganizzazione(org.getNome());
		});
	}

	/** Modalita` di autenticazione e riferimenti al token OIDC: il token non viene salvato. */
	private void setAutenticazione(AuditOperazioneEntity o) {
		if(o.getPrincipal() == null) {
			o.setModalitaAutenticazione(MODALITA_ANONIMO);
			return;
		}
		o.setModalitaAutenticazione(this.authenticationMode);
		OidcClaimsExtractor claims = this.oidcClaimsExtractor.getIfAvailable();
		if(claims != null && claims.hasJwtClaims()) {
			o.setTokenIssuer(claims.getClaimAsString("iss"));
			o.setTokenSubject(claims.getClaimAsString("sub"));
			o.setTokenId(claims.getClaimAsString("jti"));
			o.setTokenClient(claims.getClaimAsString("azp"));
		}
	}

	/**
	 * @param codiceRisposta ErrorCode riportato nella risposta di errore, nullo se la risposta non ne ha
	 *        uno: in quel caso il codice e` quello dell'eccezione o, in mancanza, il nome della sua classe
	 */
	static void setEsito(AuditOperazioneEntity o, HttpServletRequest request, HttpServletResponse response, Exception ex,
			String codiceRisposta) {
		Throwable errore = ex != null ? ex : (Throwable) request.getAttribute(DispatcherServlet.EXCEPTION_ATTRIBUTE);
		int stato = response.getStatus();
		if(errore != null && stato < 400) {
			// eccezione non gestita: la risposta non e` ancora stata impostata dal container
			stato = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
		}
		o.setStatoHttp(stato);
		o.setEsito(stato < 400 ? ESITO.OK : ESITO.KO);
		if(codiceRisposta != null && o.getEsito() == ESITO.KO) {
			o.setCodiceErrore(codiceRisposta);
		} else if(errore instanceof AbstractGovCatException gce && gce.getErrorCode() != null) {
			o.setCodiceErrore(gce.getErrorCode().getCode());
		} else if(errore != null) {
			o.setCodiceErrore(errore.getClass().getSimpleName());
		}
	}

	private static void setDettaglio(AuditOperazioneEntity o, Raccolta raccolta) {
		Map<String, Object> dettaglio = raccolta.getDettaglio();
		if(dettaglio.isEmpty()) {
			return;
		}
		try {
			o.setDettaglio(JSON.writeValueAsString(dettaglio));
		} catch(Exception e) {
			logger.warn("Dettaglio di audit non serializzabile: {}", e.getMessage());
		}
	}
}
