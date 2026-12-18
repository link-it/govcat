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
package org.govway.catalogo.core.dao.specifications;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity_;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.springframework.data.jpa.domain.Specification;

/**
 * Ricerca nel registro di audit (Issue 411).
 *
 * Oltre ai filtri richiesti, applica la visibilita` dell'utente in sessione: se e` indicato almeno
 * uno dei campi visibilita*, una riga e` visibile se soddisfa almeno una delle condizioni indicate:
 * eseguita dall'utente, riguardante l'organizzazione (organizzazione di sessione, erogatrice o
 * aderente), riguardante il servizio (con o senza le sue adesioni) o l'adesione su cui l'utente ha
 * un ruolo. Senza nessuno la visibilita` non e` ristretta.
 */
public class AuditOperazioneSpecification implements Specification<AuditOperazioneEntity> {

	private static final long serialVersionUID = 1L;

	private Optional<Date> dataDa = Optional.empty();
	private Optional<Date> dataA = Optional.empty();
	private Optional<String> idUtente = Optional.empty();
	private Optional<String> principal = Optional.empty();
	private Optional<OrigineOperazione> origine = Optional.empty();
	private Optional<AMBITO> ambito = Optional.empty();
	private Optional<TIPO_OPERAZIONE> tipoOperazione = Optional.empty();
	private Optional<String> operazione = Optional.empty();
	private Optional<String> tipoRisorsa = Optional.empty();
	private Optional<String> idRisorsa = Optional.empty();
	private Optional<String> idServizio = Optional.empty();
	private Optional<String> idAdesione = Optional.empty();
	private Optional<String> idApi = Optional.empty();
	private Optional<String> idOrganizzazione = Optional.empty();
	private Optional<ESITO> esito = Optional.empty();
	private Optional<String> ambiente = Optional.empty();
	private Optional<String> idOperazione = Optional.empty();

	private Optional<String> visibilitaIdUtente = Optional.empty();
	private Optional<String> visibilitaIdOrganizzazione = Optional.empty();
	private Optional<String> visibilitaIdServizio = Optional.empty();
	/** Con {@link #visibilitaIdServizio}: visibili anche le operazioni sulle adesioni del servizio. */
	private boolean visibilitaServizioConAdesioni;
	private Optional<String> visibilitaIdAdesione = Optional.empty();

	@Override
	public Predicate toPredicate(Root<AuditOperazioneEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
		List<Predicate> predLst = new ArrayList<>();

		dataDa.ifPresent(d -> predLst.add(cb.greaterThanOrEqualTo(root.get(AuditOperazioneEntity_.data), d)));
		dataA.ifPresent(d -> predLst.add(cb.lessThanOrEqualTo(root.get(AuditOperazioneEntity_.data), d)));
		idUtente.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idUtente), v)));
		principal.ifPresent(v -> predLst.add(cb.like(cb.upper(root.get(AuditOperazioneEntity_.principal)), "%" + v.toUpperCase() + "%")));
		origine.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.origine), v)));
		ambito.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.ambito), v)));
		tipoOperazione.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.tipoOperazione), v)));
		operazione.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.operazione), v)));
		tipoRisorsa.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.tipoRisorsa), v)));
		idRisorsa.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idRisorsa), v)));
		idServizio.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idServizio), v)));
		idAdesione.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idAdesione), v)));
		idApi.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idApi), v)));
		idOrganizzazione.ifPresent(v -> predLst.add(perOrganizzazione(root, cb, v)));
		esito.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.esito), v)));
		ambiente.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.ambiente), v)));
		idOperazione.ifPresent(v -> predLst.add(cb.equal(root.get(AuditOperazioneEntity_.idOperazione), v)));

		List<Predicate> visibilita = new ArrayList<>();
		visibilitaIdUtente.ifPresent(v -> visibilita.add(cb.equal(root.get(AuditOperazioneEntity_.idUtente), v)));
		visibilitaIdOrganizzazione.ifPresent(v -> visibilita.add(perOrganizzazione(root, cb, v)));
		visibilitaIdServizio.ifPresent(v -> visibilita.add(visibilitaServizioConAdesioni
				? cb.equal(root.get(AuditOperazioneEntity_.idServizio), v)
				: cb.and(cb.equal(root.get(AuditOperazioneEntity_.idServizio), v), cb.isNull(root.get(AuditOperazioneEntity_.idAdesione)))));
		visibilitaIdAdesione.ifPresent(v -> visibilita.add(cb.equal(root.get(AuditOperazioneEntity_.idAdesione), v)));
		if(!visibilita.isEmpty()) {
			predLst.add(cb.or(visibilita.toArray(new Predicate[] {})));
		}

		if(predLst.isEmpty()) {
			return null;
		}
		return cb.and(predLst.toArray(new Predicate[] {}));
	}

	/** Operazioni eseguite nel contesto dell'organizzazione o su servizi e adesioni dell'organizzazione. */
	private static Predicate perOrganizzazione(Root<AuditOperazioneEntity> root, CriteriaBuilder cb, String idOrganizzazione) {
		return cb.or(
				cb.equal(root.get(AuditOperazioneEntity_.idOrganizzazione), idOrganizzazione),
				cb.equal(root.get(AuditOperazioneEntity_.idOrganizzazioneErogatrice), idOrganizzazione),
				cb.equal(root.get(AuditOperazioneEntity_.idOrganizzazioneAderente), idOrganizzazione));
	}

	public Optional<Date> getDataDa() {
		return dataDa;
	}

	public void setDataDa(Optional<Date> dataDa) {
		this.dataDa = dataDa;
	}

	public Optional<Date> getDataA() {
		return dataA;
	}

	public void setDataA(Optional<Date> dataA) {
		this.dataA = dataA;
	}

	public Optional<String> getIdUtente() {
		return idUtente;
	}

	public void setIdUtente(Optional<String> idUtente) {
		this.idUtente = idUtente;
	}

	public Optional<String> getPrincipal() {
		return principal;
	}

	public void setPrincipal(Optional<String> principal) {
		this.principal = principal;
	}

	public Optional<OrigineOperazione> getOrigine() {
		return origine;
	}

	public void setOrigine(Optional<OrigineOperazione> origine) {
		this.origine = origine;
	}

	public Optional<AMBITO> getAmbito() {
		return ambito;
	}

	public void setAmbito(Optional<AMBITO> ambito) {
		this.ambito = ambito;
	}

	public Optional<TIPO_OPERAZIONE> getTipoOperazione() {
		return tipoOperazione;
	}

	public void setTipoOperazione(Optional<TIPO_OPERAZIONE> tipoOperazione) {
		this.tipoOperazione = tipoOperazione;
	}

	public Optional<String> getOperazione() {
		return operazione;
	}

	public void setOperazione(Optional<String> operazione) {
		this.operazione = operazione;
	}

	public Optional<String> getTipoRisorsa() {
		return tipoRisorsa;
	}

	public void setTipoRisorsa(Optional<String> tipoRisorsa) {
		this.tipoRisorsa = tipoRisorsa;
	}

	public Optional<String> getIdRisorsa() {
		return idRisorsa;
	}

	public void setIdRisorsa(Optional<String> idRisorsa) {
		this.idRisorsa = idRisorsa;
	}

	public Optional<String> getIdServizio() {
		return idServizio;
	}

	public void setIdServizio(Optional<String> idServizio) {
		this.idServizio = idServizio;
	}

	public Optional<String> getIdAdesione() {
		return idAdesione;
	}

	public void setIdAdesione(Optional<String> idAdesione) {
		this.idAdesione = idAdesione;
	}

	public Optional<String> getIdApi() {
		return idApi;
	}

	public void setIdApi(Optional<String> idApi) {
		this.idApi = idApi;
	}

	public Optional<String> getIdOrganizzazione() {
		return idOrganizzazione;
	}

	public void setIdOrganizzazione(Optional<String> idOrganizzazione) {
		this.idOrganizzazione = idOrganizzazione;
	}

	public Optional<ESITO> getEsito() {
		return esito;
	}

	public void setEsito(Optional<ESITO> esito) {
		this.esito = esito;
	}

	public Optional<String> getAmbiente() {
		return ambiente;
	}

	public void setAmbiente(Optional<String> ambiente) {
		this.ambiente = ambiente;
	}

	public Optional<String> getVisibilitaIdUtente() {
		return visibilitaIdUtente;
	}

	public void setVisibilitaIdUtente(Optional<String> visibilitaIdUtente) {
		this.visibilitaIdUtente = visibilitaIdUtente;
	}

	public Optional<String> getVisibilitaIdOrganizzazione() {
		return visibilitaIdOrganizzazione;
	}

	public void setVisibilitaIdOrganizzazione(Optional<String> visibilitaIdOrganizzazione) {
		this.visibilitaIdOrganizzazione = visibilitaIdOrganizzazione;
	}

	public Optional<String> getIdOperazione() {
		return idOperazione;
	}

	public void setIdOperazione(Optional<String> idOperazione) {
		this.idOperazione = idOperazione;
	}

	public Optional<String> getVisibilitaIdServizio() {
		return visibilitaIdServizio;
	}

	public void setVisibilitaIdServizio(Optional<String> visibilitaIdServizio) {
		this.visibilitaIdServizio = visibilitaIdServizio;
	}

	public boolean isVisibilitaServizioConAdesioni() {
		return visibilitaServizioConAdesioni;
	}

	public void setVisibilitaServizioConAdesioni(boolean visibilitaServizioConAdesioni) {
		this.visibilitaServizioConAdesioni = visibilitaServizioConAdesioni;
	}

	public Optional<String> getVisibilitaIdAdesione() {
		return visibilitaIdAdesione;
	}

	public void setVisibilitaIdAdesione(Optional<String> visibilitaIdAdesione) {
		this.visibilitaIdAdesione = visibilitaIdAdesione;
	}
}
