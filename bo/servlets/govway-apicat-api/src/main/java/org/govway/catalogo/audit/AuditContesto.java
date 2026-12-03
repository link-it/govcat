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
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.services.AuditOperazioneUtils;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.EntitaComplessaError;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.Sottotipo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * Informazioni di audit raccolte durante l'elaborazione di una richiesta (Issue 411) e usate da
 * {@link AuditInterceptor} per completare la riga del registro: servizio o adesione coinvolti con i
 * ruoli dell'utente, cambi di stato, valori prima/dopo, operazioni PDND invocate.
 *
 * Lo stato e` un attributo della richiesta HTTP corrente: fuori da una richiesta tracciata (thread
 * asincroni, test che invocano direttamente i controller) i metodi non fanno nulla. Nessun metodo
 * propaga eccezioni: la raccolta di informazioni di audit non deve mai far fallire l'operazione.
 */
@Component
public class AuditContesto {

	static final String ATTRIBUTO = AuditContesto.class.getName() + ".raccolta";

	private static final Logger logger = LoggerFactory.getLogger(AuditContesto.class);

	/** Informazioni raccolte per una richiesta. */
	static class Raccolta {
		private final long inizio = System.currentTimeMillis();
		private final AuditOperazioneEntity risorsa = new AuditOperazioneEntity();
		private String chiaveRisorsa;
		private boolean risorseMultiple;
		private String ruoliRisorsa;
		private final List<Map<String, String>> cambiStato = new ArrayList<>();
		private final Set<String> operazioniPdnd = new LinkedHashSet<>();
		private final Map<String, Object> dettaglio = new LinkedHashMap<>();
		private boolean tracciamentoRichiesto;
		private String codiceErrore;
		private Map<String, Object> errore;

		long getInizio() { return this.inizio; }
		String getCodiceErrore() { return this.codiceErrore; }
		boolean isTracciamentoRichiesto() { return this.tracciamentoRichiesto; }
		Set<String> getOperazioniPdnd() { return this.operazioniPdnd; }

		/** Servizio o adesione coinvolti, nulli se nessuno o se la richiesta ne coinvolge piu` d'uno. */
		void applicaRisorsa(AuditOperazioneEntity operazione) {
			if(this.chiaveRisorsa == null || this.risorseMultiple) {
				return;
			}
			operazione.setIdServizio(this.risorsa.getIdServizio());
			operazione.setIdAdesione(this.risorsa.getIdAdesione());
			operazione.setDescrizioneRisorsa(this.risorsa.getDescrizioneRisorsa());
			operazione.setIdOrganizzazioneErogatrice(this.risorsa.getIdOrganizzazioneErogatrice());
			operazione.setIdOrganizzazioneAderente(this.risorsa.getIdOrganizzazioneAderente());
			operazione.setRuoliRisorsa(this.ruoliRisorsa);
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

	/** Avvia la raccolta per la richiesta corrente. */
	void inizia() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if(attributes != null) {
			attributes.setAttribute(ATTRIBUTO, new Raccolta(), RequestAttributes.SCOPE_REQUEST);
		}
	}

	Optional<Raccolta> getRaccolta() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if(attributes == null) {
			return Optional.empty();
		}
		return Optional.ofNullable((Raccolta) attributes.getAttribute(ATTRIBUTO, RequestAttributes.SCOPE_REQUEST));
	}

	/**
	 * Servizio modificato o consultato dalla richiesta, con i ruoli dell'utente in sessione sul servizio.
	 *
	 * @param ruoli calcolati solo alla prima registrazione del servizio e solo se e` gia` persistito
	 */
	public void registraServizio(ServizioEntity servizio, Supplier<List<Ruolo>> ruoli) {
		registra("servizio:" + servizio.getIdServizio(), servizio.getId() != null, ruoli,
				r -> AuditOperazioneUtils.setServizio(r, servizio));
	}

	/**
	 * Adesione modificata dalla richiesta, con i ruoli dell'utente in sessione sull'adesione.
	 *
	 * @param ruoli calcolati solo alla prima registrazione dell'adesione e solo se e` gia` persistita
	 */
	public void registraAdesione(AdesioneEntity adesione, Supplier<List<Ruolo>> ruoli) {
		registra("adesione:" + adesione.getIdAdesione(), adesione.getId() != null, ruoli,
				r -> AuditOperazioneUtils.setAdesione(r, adesione));
	}

	private void registra(String chiave, boolean persistita, Supplier<List<Ruolo>> ruoli,
			Consumer<AuditOperazioneEntity> valorizza) {
		getRaccolta().ifPresent(r -> {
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
		});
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
