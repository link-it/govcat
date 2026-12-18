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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.services.AuditOperazioneUtils;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.EntitaComplessaError;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.Sottotipo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Informazioni di audit raccolte durante l'elaborazione di una richiesta (Issue 411) e usate da
 * {@link AuditInterceptor} per completare la riga del registro: servizio o adesione coinvolti con i
 * ruoli dell'utente, API e nome della risorsa, cambi di stato, valori prima/dopo, operazioni ed
 * e-service PDND e, secondo la modalita` di analisi dei contenuti, le modifiche applicate al
 * database o il payload della richiesta.
 *
 * Lo stato e` un attributo della richiesta HTTP corrente: fuori da una richiesta tracciata (thread
 * asincroni, test che invocano direttamente i controller) i metodi non fanno nulla. Nessun metodo
 * propaga eccezioni: la raccolta di informazioni di audit non deve mai far fallire l'operazione.
 */
@Component
public class AuditContesto {

	static final String ATTRIBUTO = AuditContesto.class.getName() + ".raccolta";

	/** Tipi di risorsa (primo segmento del path) di servizi, adesioni e API. */
	static final String TIPO_SERVIZI = "servizi";
	static final String TIPO_ADESIONI = "adesioni";
	static final String TIPO_API = "api";

	private static final Logger logger = LoggerFactory.getLogger(AuditContesto.class);

	/** Digest dei contenuti binari e dei file nella modalita` diff; il predefinito fuori da Spring. */
	@Autowired
	private AuditDigest digest = AuditDigest.PREDEFINITO;

	/** Informazioni raccolte per una richiesta. */
	static class Raccolta {
		private final long inizio = System.currentTimeMillis();
		private final AuditOperazioneEntity risorsa = new AuditOperazioneEntity();
		private String chiaveRisorsa;
		private boolean risorseMultiple;
		private String ruoliRisorsa;
		private String idRisorsa;
		private String descrizione;
		private String idApi;
		private String descrizioneApi;
		private boolean apiMultiple;
		private AuditOperazioneEntity adesioneConsultata;
		private final Set<String> eservicePdnd = new LinkedHashSet<>();
		private final List<Map<String, String>> cambiStato = new ArrayList<>();
		private final Set<String> operazioniPdnd = new LinkedHashSet<>();
		private final Map<String, Object> dettaglio = new LinkedHashMap<>();
		private boolean tracciamentoRichiesto;
		private String codiceErrore;
		private Map<String, Object> errore;
		private final AnalisiContenutiAuditEnum modalita;
		private final AuditModifiche modifiche;
		private JsonNode payload;
		private String descrizioneRipiego;

		Raccolta() {
			this(AnalisiContenutiAuditEnum.DISABLED);
		}

		Raccolta(AnalisiContenutiAuditEnum modalita) {
			this(modalita, AuditDigest.PREDEFINITO);
		}

		Raccolta(AnalisiContenutiAuditEnum modalita, AuditDigest digest) {
			this.modalita = modalita != null ? modalita : AnalisiContenutiAuditEnum.DISABLED;
			this.modifiche = this.modalita == AnalisiContenutiAuditEnum.DIFF ? new AuditModifiche(digest) : null;
		}

		long getInizio() { return this.inizio; }
		String getCodiceErrore() { return this.codiceErrore; }
		boolean isTracciamentoRichiesto() { return this.tracciamentoRichiesto; }
		Set<String> getOperazioniPdnd() { return this.operazioniPdnd; }
		Set<String> getEservicePdnd() { return this.eservicePdnd; }
		boolean isServizioOAdesioneRegistrati() { return this.chiaveRisorsa != null; }
		boolean isApiRegistrata() { return this.idApi != null; }
		AnalisiContenutiAuditEnum getModalita() { return this.modalita; }
		/** Modifiche al database raccolte, presenti solo in modalita` diff. */
		Optional<AuditModifiche> getModifiche() { return Optional.ofNullable(this.modifiche); }
		JsonNode getPayload() { return this.payload; }

		/**
		 * Risorsa coinvolta: servizio o adesione (nulli se nessuno o se la richiesta ne coinvolge piu`
		 * d'uno), API, adesione consultata e nome della risorsa. Il nome e` quello registrato per la
		 * risorsa del path o, in mancanza, quello dell'API, dell'adesione o del servizio. Se il path
		 * non indica l'identificativo della risorsa (creazione), si usa quello registrato.
		 */
		void applicaRisorsa(AuditOperazioneEntity operazione) {
			if(this.chiaveRisorsa != null && !this.risorseMultiple) {
				operazione.setIdServizio(this.risorsa.getIdServizio());
				operazione.setIdAdesione(this.risorsa.getIdAdesione());
				operazione.setDescrizioneRisorsa(this.risorsa.getDescrizioneRisorsa());
				operazione.setIdOrganizzazioneErogatrice(this.risorsa.getIdOrganizzazioneErogatrice());
				operazione.setIdOrganizzazioneAderente(this.risorsa.getIdOrganizzazioneAderente());
				operazione.setRuoliRisorsa(this.ruoliRisorsa);
			}
			if(this.adesioneConsultata != null && operazione.getIdAdesione() == null) {
				operazione.setIdAdesione(this.adesioneConsultata.getIdAdesione());
				operazione.setIdOrganizzazioneAderente(this.adesioneConsultata.getIdOrganizzazioneAderente());
			}
			if(this.idApi != null && !this.apiMultiple) {
				operazione.setIdApi(this.idApi);
				operazione.setDescrizioneRisorsa(this.descrizioneApi);
			}
			if(this.descrizione != null) {
				operazione.setDescrizioneRisorsa(this.descrizione);
			}
			if(operazione.getIdRisorsa() == null) {
				operazione.setIdRisorsa(getIdRisorsa(operazione));
			}
			if(operazione.getDescrizioneRisorsa() == null) {
				operazione.setDescrizioneRisorsa(this.descrizioneRipiego);
			}
		}

		private String getIdRisorsa(AuditOperazioneEntity operazione) {
			if(this.idRisorsa != null) {
				return this.idRisorsa;
			}
			String tipo = operazione.getTipoRisorsa();
			if(TIPO_SERVIZI.equals(tipo)) {
				return operazione.getIdServizio();
			}
			if(TIPO_ADESIONI.equals(tipo)) {
				return operazione.getIdAdesione();
			}
			return TIPO_API.equals(tipo) ? operazione.getIdApi() : null;
		}

		/** Dettaglio sintetico da serializzare in JSON, vuoto se non c'e` nulla da riportare. */
		Map<String, Object> getDettaglio() {
			Map<String, Object> d = new LinkedHashMap<>(this.dettaglio);
			if(!this.cambiStato.isEmpty()) {
				d.put("cambi_stato", this.cambiStato);
			}
			if(!this.operazioniPdnd.isEmpty()) {
				d.put("operazioni_pdnd", this.operazioniPdnd);
			}
			if(this.errore != null && !this.errore.isEmpty()) {
				d.put("errore", this.errore);
			}
			return d;
		}
	}

	/** Avvia la raccolta per la richiesta corrente, senza analisi dei contenuti. */
	void inizia() {
		inizia(AnalisiContenutiAuditEnum.DISABLED);
	}

	/**
	 * Avvia la raccolta per la richiesta corrente.
	 *
	 * @param modalita modalita` di analisi dei contenuti in vigore (audit.analisi_contenuti)
	 */
	void inizia(AnalisiContenutiAuditEnum modalita) {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if(attributes != null) {
			attributes.setAttribute(ATTRIBUTO, new Raccolta(modalita, this.digest), RequestAttributes.SCOPE_REQUEST);
		}
	}

	Optional<Raccolta> getRaccolta() {
		return getRaccoltaCorrente();
	}

	private static Optional<Raccolta> getRaccoltaCorrente() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if(attributes == null) {
			return Optional.empty();
		}
		return Optional.ofNullable((Raccolta) attributes.getAttribute(ATTRIBUTO, RequestAttributes.SCOPE_REQUEST));
	}

	/**
	 * Modifiche al database della richiesta del thread corrente, per {@link AuditModificheInterceptor}:
	 * vuoto fuori da una richiesta tracciata o se la modalita` di analisi non e` diff.
	 */
	static Optional<AuditModifiche> getModificheCorrenti() {
		return getRaccoltaCorrente().flatMap(Raccolta::getModifiche);
	}

	/** Payload della richiesta gia` ripulito (modalita` payload), vedi {@link AuditPayloadAdvice}. */
	void registraPayload(JsonNode payload) {
		getRaccolta().filter(r -> r.modalita == AnalisiContenutiAuditEnum.PAYLOAD).ifPresent(r -> r.payload = payload);
	}

	/**
	 * Nome della risorsa da usare solo se l'operazione non ne indica un altro (es. il nome di un
	 * attributo o di un ente letto dalla PDND): conta solo la prima registrazione.
	 */
	public void registraDescrizioneRipiego(String descrizione) {
		getRaccolta().filter(r -> r.descrizioneRipiego == null).ifPresent(r -> r.descrizioneRipiego = descrizione);
	}

	/**
	 * Servizio modificato o consultato dalla richiesta, con i ruoli dell'utente in sessione sul servizio.
	 *
	 * @param ruoli calcolati solo alla prima registrazione del servizio e solo se e` gia` persistito
	 */
	public void registraServizio(ServizioEntity servizio, Supplier<List<Ruolo>> ruoli) {
		getRaccolta().ifPresent(r -> registraServizio(r, servizio, ruoli));
	}

	void registraServizio(Raccolta raccolta, ServizioEntity servizio, Supplier<List<Ruolo>> ruoli) {
		registra(raccolta, "servizio:" + servizio.getIdServizio(), servizio.getId() != null, ruoli,
				r -> AuditOperazioneUtils.setServizio(r, servizio));
	}

	/**
	 * Adesione modificata dalla richiesta, con i ruoli dell'utente in sessione sull'adesione.
	 *
	 * @param ruoli calcolati solo alla prima registrazione dell'adesione e solo se e` gia` persistita
	 */
	public void registraAdesione(AdesioneEntity adesione, Supplier<List<Ruolo>> ruoli) {
		getRaccolta().ifPresent(r -> registraAdesione(r, adesione, ruoli));
	}

	void registraAdesione(Raccolta raccolta, AdesioneEntity adesione, Supplier<List<Ruolo>> ruoli) {
		registra(raccolta, "adesione:" + adesione.getIdAdesione(), adesione.getId() != null, ruoli,
				r -> AuditOperazioneUtils.setAdesione(r, adesione));
	}

	private static void registra(Raccolta r, String chiave, boolean persistita, Supplier<List<Ruolo>> ruoli,
			Consumer<AuditOperazioneEntity> valorizza) {
		if(r.chiaveRisorsa != null) {
			// stessa risorsa registrata piu` volte nella richiesta: niente da aggiungere
			r.risorseMultiple |= !r.chiaveRisorsa.equals(chiave);
			return;
		}
		try {
			r.chiaveRisorsa = chiave;
			valorizza.accept(r.risorsa);
			if(persistita) {
				r.ruoliRisorsa = ruoli.get().stream().map(Ruolo::getValue).distinct().collect(Collectors.joining(","));
			}
		} catch(RuntimeException e) {
			logger.warn("Informazioni di audit sulla risorsa [{}] incomplete: {}", chiave, e.getMessage());
			logger.debug(e.getMessage(), e);
		}
	}

	/**
	 * API modificata o consultata dalla richiesta: il suo nome e versione diventano il nome della
	 * risorsa, se non ne e` stato registrato uno con {@link #registraRisorsa(String, String)}. Il
	 * servizio dell'API va registrato a parte, con i ruoli dell'utente.
	 */
	public void registraApi(ApiEntity api) {
		getRaccolta().ifPresent(r -> registraApi(r, api));
	}

	static void registraApi(Raccolta r, ApiEntity api) {
		try {
			if(r.idApi != null) {
				r.apiMultiple |= !r.idApi.equals(api.getIdApi());
				return;
			}
			r.idApi = api.getIdApi();
			r.descrizioneApi = AuditOperazioneUtils.getDescrizione(api);
		} catch(RuntimeException e) {
			logger.warn("Informazioni di audit sull'API incomplete: {}", e.getMessage());
			logger.debug(e.getMessage(), e);
		}
	}

	/**
	 * Risorsa indicata dal path della richiesta (es. il dominio di /domini/{id_dominio}), per le
	 * risorse diverse da servizi, adesioni e API: conta solo la prima registrazione.
	 *
	 * @param idRisorsa identificativo della risorsa, usato quando il path non lo indica (creazione)
	 * @param descrizione nome della risorsa al momento dell'operazione
	 */
	public void registraRisorsa(String idRisorsa, String descrizione) {
		getRaccolta().ifPresent(r -> {
			if(r.descrizione == null && r.idRisorsa == null) {
				r.idRisorsa = idRisorsa;
				r.descrizione = descrizione;
			}
		});
	}

	/**
	 * Adesione indicata nei filtri di una consultazione (es. monitoraggio di un servizio limitato a
	 * un'adesione): ne riporta identificativo e organizzazione aderente senza cambiare la risorsa.
	 */
	public void registraAdesioneConsultata(AdesioneEntity adesione) {
		getRaccolta().ifPresent(r -> {
			try {
				AuditOperazioneEntity a = new AuditOperazioneEntity();
				AuditOperazioneUtils.setAdesione(a, adesione);
				r.adesioneConsultata = a;
			} catch(RuntimeException e) {
				logger.warn("Informazioni di audit sull'adesione consultata incomplete: {}", e.getMessage());
				logger.debug(e.getMessage(), e);
			}
		});
	}

	/** E-service PDND a cui si riferisce l'operazione, per risalire all'API del catalogo. */
	public void registraEservicePdnd(String eserviceId) {
		if(eserviceId != null) {
			getRaccolta().ifPresent(r -> r.eservicePdnd.add(eserviceId));
		}
	}

	/** Cambio di stato applicato a un servizio o a un'adesione. */
	public void registraCambioStato(String idRisorsa, String statoPrecedente, String stato) {
		getRaccolta().ifPresent(r -> {
			Map<String, String> cambio = new LinkedHashMap<>();
			cambio.put("id", idRisorsa);
			cambio.put("stato_precedente", statoPrecedente);
			cambio.put("stato", stato);
			r.cambiStato.add(cambio);
		});
	}

	/**
	 * Informazione sintetica da riportare nel dettaglio (es. quote prima e dopo la modifica).
	 *
	 * @param coppie nomi e valori alternati (nome1, valore1, nome2, valore2, ...); i valori possono essere nulli
	 */
	public void registraDettaglio(String chiave, Object... coppie) {
		getRaccolta().ifPresent(r -> {
			Map<Object, Object> valore = new LinkedHashMap<>();
			for(int i = 0; i + 1 < coppie.length; i += 2) {
				valore.put(coppie[i], coppie[i + 1]);
			}
			r.dettaglio.put(chiave, valore);
		});
	}

	/** Operazione invocata sulla PDND: rende tracciata anche una richiesta in lettura. */
	public void registraOperazionePdnd(String ambiente, String operazione) {
		getRaccolta().ifPresent(r -> r.operazioniPdnd.add(ambiente + ":" + operazione));
	}

	/**
	 * Errore restituito al client, come riportato nella risposta (Problem): il codice e i dati che
	 * alimentano i placeholder del messaggio tradotto.
	 *
	 * @param codice ErrorCode della risposta, nullo se la risposta non ne riporta uno
	 * @param idErrore identificativo dell'errore scritto nel log (errori interni), altrimenti nullo
	 * @param errori voci errori della risposta (params, campi, sottotipo, dato), anche nulle
	 */
	public void registraErrore(String codice, String idErrore, List<EntitaComplessaError> errori) {
		getRaccolta().ifPresent(r -> {
			try {
				r.codiceErrore = codice;
				Map<String, Object> errore = new LinkedHashMap<>();
				putSeValorizzato(errore, "id_errore", idErrore);
				if(errori != null) {
					putSeValorizzato(errore, "errori", errori.stream().map(AuditContesto::toMappa).toList());
				}
				r.errore = errore;
			} catch(RuntimeException e) {
				logger.warn("Informazioni di audit sull'errore [{}] incomplete: {}", codice, e.getMessage());
				logger.debug(e.getMessage(), e);
			}
		});
	}

	/** Voce errori della risposta con i soli dati valorizzati, con i nomi JSON della risposta. */
	private static Map<String, Object> toMappa(EntitaComplessaError e) {
		Map<String, Object> voce = new LinkedHashMap<>();
		putSeValorizzato(voce, "params", e.getParams());
		if(e.getCampi() != null) {
			putSeValorizzato(voce, "campi", e.getCampi().stream().map(AuditContesto::toMappa).toList());
		}
		if(e.getSottotipo() != null) {
			putSeValorizzato(voce, "sottotipo", e.getSottotipo().stream().map(AuditContesto::toMappa).toList());
		}
		putSeValorizzato(voce, "dato", e.getDato() != null ? e.getDato().getValue() : null);
		return voce;
	}

	private static Map<String, Object> toMappa(Campo c) {
		Map<String, Object> campo = new LinkedHashMap<>();
		putSeValorizzato(campo, "nome_campo", c.getNomeCampo());
		putSeValorizzato(campo, "custom", c.isCustom());
		return campo;
	}

	private static Map<String, Object> toMappa(Sottotipo s) {
		Map<String, Object> sottotipo = new LinkedHashMap<>();
		putSeValorizzato(sottotipo, "tipo", s.getTipo() != null ? s.getTipo().getValue() : null);
		putSeValorizzato(sottotipo, "identificativo", s.getIdentificativo());
		return sottotipo;
	}

	private static void putSeValorizzato(Map<String, Object> mappa, String chiave, Object valore) {
		if(valore == null || (valore instanceof Map<?, ?> m && m.isEmpty()) || (valore instanceof List<?> l && l.isEmpty())) {
			return;
		}
		mappa.put(chiave, valore);
	}

	/** Lettura di un dato riservato (es. un secret): la richiesta va tracciata anche se in lettura. */
	public void richiediTracciamento() {
		getRaccolta().ifPresent(r -> r.tracciamentoRichiesto = true);
	}
}
