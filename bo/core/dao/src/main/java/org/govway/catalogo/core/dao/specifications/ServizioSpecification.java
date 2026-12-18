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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.govway.catalogo.core.orm.entity.AdesioneEntity_;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity_;
import org.govway.catalogo.core.orm.entity.AuthTypeEntity;
import org.govway.catalogo.core.orm.entity.AuthTypeEntity_;
import org.govway.catalogo.core.orm.entity.CategoriaEntity;
import org.govway.catalogo.core.orm.entity.CategoriaEntity_;
import org.govway.catalogo.core.orm.entity.ClasseUtenteEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA;
import org.govway.catalogo.core.orm.entity.DominioEntity_;
import org.govway.catalogo.core.orm.entity.GruppoEntity;
import org.govway.catalogo.core.orm.entity.GruppoEntity_;
import org.govway.catalogo.core.orm.entity.PackageServizioEntity_;
import org.govway.catalogo.core.orm.entity.ReferenteAdesioneEntity_;
import org.govway.catalogo.core.orm.entity.ReferenteDominioEntity_;
import org.govway.catalogo.core.orm.entity.ReferenteServizioEntity_;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity_;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity_;
import org.govway.catalogo.core.orm.entity.SoggettoEntity_;
import org.govway.catalogo.core.orm.entity.TagEntity;
import org.govway.catalogo.core.orm.entity.TagEntity_;
import org.govway.catalogo.core.orm.entity.TipoServizio;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity_;
import org.springframework.data.jpa.domain.Specification;

public class ServizioSpecification implements Specification<ServizioEntity> {


	private static final long serialVersionUID = 1L;

	private Optional<String> q = Optional.empty();
	private List<UUID> idServizi = null;
	private Optional<UUID> idPackage = Optional.empty();
	private Optional<Boolean> _package = Optional.empty();
	private Optional<String> nome = Optional.empty();
	private Optional<String> versione = Optional.empty();
	private Optional<String> idReferente = Optional.empty();
	private List<UUID> gruppoList = null;
	private Optional<Long> idGruppo = Optional.empty();
	private Optional<UUID> dominio = Optional.empty();
	private Optional<UUID> idOrganizzazioneErogatore = Optional.empty();
	private List<UUID> categorie = null;
	private Optional<VISIBILITA> visibilita = Optional.empty();
	private Optional<TipoServizio> tipo = Optional.empty();
	private Optional<Boolean> fruizione = Optional.empty();
	private Optional<Boolean> apiErogateAderente = Optional.empty();
	private Optional<UUID> idApi = Optional.empty();
	private Optional<UtenteEntity> utente = Optional.empty();
	private Optional<Boolean> utenteAdmin = Optional.empty();
	private Optional<Boolean> aderibili = Optional.empty();
	private Optional<Long> idOrganizzazioneVisibilita = Optional.empty();
	private Optional<Long> idOrganizzazioneAmministrata = Optional.empty();
	private List<String> stati = null;
	private List<String> statiAderibili = new ArrayList<>();
	private List<String> tag = null;
	private List<String> profilo = null;
	private Set<ClasseUtenteEntity> classi = null;
	private Set<ClasseUtenteEntity> classiDominio = null;
	
	public enum TipoMieiServizi {TUTTI,MIEI_SERVIZI}
	private TipoMieiServizi tipoMieiServizi = TipoMieiServizi.TUTTI;

	private FiltroArchiviati filtroArchiviati = FiltroArchiviati.INCLUDI;
	private String statoArchiviato = null;

	@Override
	public Predicate toPredicate(Root<ServizioEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
		List<Predicate> predLst = this._toPredicateList(root, query, cb);
		
		if(predLst.isEmpty()) {
			return null;
		}
		return cb.and(predLst.toArray(new Predicate[]{}));
	}
	
	/*
	 * I filtri su collezioni con piu` valori (profili, tag, categorie, gruppi) usano subquery EXISTS
	 * e non join sulla root: un join per ogni valore moltiplica le righe di ogni servizio (prodotto
	 * cartesiano ridotto solo dal distinct finale) e con piu` valori selezionati la query esplode
	 * (Issue 500).
	 */
	protected List<Predicate> _toPredicateList(Root<ServizioEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
		List<Predicate> predLst = new ArrayList<>();
		
		query.distinct(true); 

		if(idReferente.isPresent()) {
			Path<String> joinedReferentIds = root.join(ServizioEntity_.referenti).join(ReferenteServizioEntity_.referente).get(UtenteEntity_.idUtente);
			predLst.add(cb.literal(idReferente.get()).in(joinedReferentIds));
		}

		if (q.isPresent()) {
			List<Predicate> predLstQ = new ArrayList<>();
			String pattern = "%" + q.get().toUpperCase() + "%";
			predLstQ.add(cb.like(cb.upper(root.get(ServizioEntity_.nome)), pattern)); 
			predLstQ.add(cb.like(cb.upper(root.get(ServizioEntity_.descrizione)), pattern));
			predLstQ.add(cb.like(cb.upper(root.get(ServizioEntity_.descrizioneSintetica)), pattern));
			predLstQ.add(cb.like(cb.upper(root.get(ServizioEntity_.terminiRicerca)), pattern));
			
			predLst.add(cb.or(predLstQ.toArray(new Predicate[] {})));
		}
		
		if (nome.isPresent()) {
			predLst.add(cb.equal(cb.upper(root.get(ServizioEntity_.nome)), nome.get().toUpperCase()));
		}
		

		if(idServizi != null) {
			if(!idServizi.isEmpty()) {
				ArrayList<Predicate> preds2 = new ArrayList<>();
				
				for(UUID idServizio: idServizi) {
					preds2.add(cb.equal(root.get(ServizioEntity_.idServizio), idServizio.toString()));				
				}
				
				predLst.add(cb.or(preds2.toArray(new Predicate[]{})));
			} else {
				predLst.add(cb.disjunction());
			}
		}

		if (versione.isPresent()) {
			predLst.add(cb.equal(root.get(ServizioEntity_.versione), versione.get().toString()));
		}
		
		if (idPackage.isPresent()) {
			predLst.add(cb.equal(root.join(ServizioEntity_.packages).join(PackageServizioEntity_._package).get(ServizioEntity_.idServizio), idPackage.get().toString()));
		}
		
		if (_package.isPresent()) {
			predLst.add(cb.equal(root.get(ServizioEntity_._package), _package.get()));
		}
		if (visibilita.isPresent()) {
			predLst.add(getVisibilitaFilter(visibilita.get(), root, cb));
		}
		
		if (tipo.isPresent()) {
			predLst.add(cb.equal(root.get(ServizioEntity_.tipo), tipo.get()));
		}

		if (fruizione.isPresent()) {
			predLst.add(cb.equal(root.get(ServizioEntity_.fruizione), fruizione.get()));
		}

		if (apiErogateAderente.isPresent()) {
			// Servizi con almeno una API erogata dal soggetto aderente (true) o senza alcuna (false):
			// EXISTS per non duplicare le righe e includere nel ramo false anche i servizi senza API
			Subquery<Integer> subApi = query.subquery(Integer.class);
			Root<ApiEntity> api = subApi.from(ApiEntity.class);
			subApi.select(cb.literal(1)).where(
					cb.equal(api.join(ApiEntity_.servizi), root),
					cb.equal(api.get(ApiEntity_.ruolo), ApiEntity.RUOLO.EROGATO_SOGGETTO_ADERENTE));
			predLst.add(apiErogateAderente.get() ? cb.exists(subApi) : cb.not(cb.exists(subApi)));
		}

		if (idApi.isPresent()) {
			Path<String> joinedComponentId = root.join(ServizioEntity_.api).get(ApiEntity_.idApi);
			predLst.add(joinedComponentId.in(idApi.get().toString()));
		}
		
		if(gruppoList != null) {
			if(!gruppoList.isEmpty()) {
				Subquery<Integer> subGruppi = query.subquery(Integer.class);
				Join<ServizioEntity, GruppoEntity> gruppoJoin = subGruppi.correlate(root).join(ServizioEntity_.gruppi);
				subGruppi.select(cb.literal(1)).where(gruppoJoin.get(GruppoEntity_.idGruppo).in(toStringList(gruppoList)));
				predLst.add(cb.exists(subGruppi));
			} else {
				predLst.add(cb.disjunction());
			}
		}
		
		if(idGruppo.isPresent()) {
			// Servizi del gruppo indicato o di un suo discendente
			Subquery<Integer> subGruppo = query.subquery(Integer.class);
			Join<ServizioEntity, GruppoEntity> gruppoJoin = subGruppo.correlate(root).join(ServizioEntity_.gruppi);
			subGruppo.select(cb.literal(1)).where(cb.or(
					cb.like(gruppoJoin.get(GruppoEntity_.alberatura), "%#"+idGruppo.get()+"#%"),
					cb.equal(gruppoJoin.get(GruppoEntity_.id), idGruppo.get())));
			predLst.add(cb.exists(subGruppo));
		}

		if(categorie != null) {
			if(!categorie.isEmpty()) {
				Subquery<Integer> subCategorie = query.subquery(Integer.class);
				Join<ServizioEntity, CategoriaEntity> categoriaJoin = subCategorie.correlate(root).join(ServizioEntity_.categorie);
				subCategorie.select(cb.literal(1)).where(categoriaJoin.get(CategoriaEntity_.idCategoria).in(toStringList(categorie)));
				predLst.add(cb.exists(subCategorie));
			} else {
				predLst.add(cb.disjunction());
			}
		}
		
		if(dominio.isPresent()) {
			predLst.add(cb.equal(root.get(ServizioEntity_.dominio).get(DominioEntity_.idDominio), dominio.get().toString()));
		}

		if(idOrganizzazioneErogatore.isPresent()) {
			String idOrg = idOrganizzazioneErogatore.get().toString();

			// Servizi di tipo fruizione: l'erogatore è il soggetto erogatore indicato sul servizio
			Predicate fruizioneErogatore = cb.and(
					cb.isTrue(root.get(ServizioEntity_.fruizione)),
					cb.equal(root.join(ServizioEntity_.soggettoErogatore, JoinType.LEFT)
							.get(SoggettoEntity_.organizzazione).get(OrganizzazioneEntity_.idOrganizzazione), idOrg));

			// Altri servizi: l'erogatore è l'organizzazione del soggetto referente del dominio
			Predicate nonFruizioneErogatore = cb.and(
					cb.isFalse(root.get(ServizioEntity_.fruizione)),
					cb.equal(root.join(ServizioEntity_.dominio, JoinType.LEFT)
							.join(DominioEntity_.soggettoReferente, JoinType.LEFT)
							.get(SoggettoEntity_.organizzazione).get(OrganizzazioneEntity_.idOrganizzazione), idOrg));

			predLst.add(cb.or(fruizioneErogatore, nonFruizioneErogatore));
		}

		if(stati != null) {
			if(!stati.isEmpty()) {
				ArrayList<Predicate> preds2 = new ArrayList<>();
				
				for(String stato: stati) {
					preds2.add(cb.equal(root.get(ServizioEntity_.stato), stato));
				}
				
				predLst.add(cb.or(preds2.toArray(new Predicate[]{})));
			} else {
				predLst.add(cb.disjunction());
			}
		}
		
		if(aderibili.isPresent()) {

			ArrayList<Predicate> preds2 = new ArrayList<>();
			
			for(String stato: getStatiAderibili()) {
				if(aderibili.get()) {
					preds2.add(cb.equal(root.get(ServizioEntity_.stato), stato));
				} else {
					preds2.add(cb.notEqual(root.get(ServizioEntity_.stato), stato));
				}
			}
			
			predLst.add(cb.or(preds2.toArray(new Predicate[]{})));
			predLst.add(cb.equal(root.get(ServizioEntity_.adesioneDisabilitata), false));
		}
		
		if(tag != null && !tag.isEmpty()) {

			// Il servizio deve avere tutti i tag indicati: una EXISTS per tag
			for(String t: tag) {
				Subquery<Integer> subTag = query.subquery(Integer.class);
				Join<ServizioEntity, TagEntity> tagJoin = subTag.correlate(root).join(ServizioEntity_.tags);
				subTag.select(cb.literal(1)).where(cb.equal(tagJoin.get(TagEntity_.tag), t));
				predLst.add(cb.exists(subTag));
			}

		}

		if(profilo != null && !profilo.isEmpty()) {

			// Servizi con almeno un'API che prevede uno dei profili indicati
			Subquery<Integer> subProfilo = query.subquery(Integer.class);
			Join<ApiEntity, AuthTypeEntity> authTypeJoin = subProfilo.correlate(root).join(ServizioEntity_.api).join(ApiEntity_.authType);
			subProfilo.select(cb.literal(1)).where(authTypeJoin.get(AuthTypeEntity_.profilo).in(profilo));
			predLst.add(cb.exists(subProfilo));

		}

		if(classi != null) {
			if(!classi.isEmpty()) {
				predLst.add(root.join(ServizioEntity_.classi, JoinType.LEFT).in(classi));
			} else {
				predLst.add(cb.disjunction());
			}
		}
		
		if(classiDominio != null) {
			if(!classiDominio.isEmpty()) {
				predLst.add(root.join(ServizioEntity_.dominio).join(DominioEntity_.classi, JoinType.LEFT).in(classiDominio));
			} else {
				predLst.add(cb.disjunction());
			}
		}
		
		if(this.utente.isPresent()) {

			UtenteEntity utente = this.utente.get();

			List<Predicate> predListMieiServizi = new ArrayList<>();
			if(utente.getId() != null) {
				predListMieiServizi.add(cb.equal(root.join(ServizioEntity_.referenti, JoinType.LEFT).get(ReferenteServizioEntity_.referente).get(UtenteEntity_.id), utente.getId()));
				predListMieiServizi.add(cb.equal(root.join(ServizioEntity_.dominio, JoinType.LEFT).join(DominioEntity_.referenti, JoinType.LEFT).get(ReferenteDominioEntity_.referente).get(UtenteEntity_.id), utente.getId()));
				predListMieiServizi.add(ServizioSpecificationUtils.visibilitaClassiUtente(root, cb, utente.getId()));
				predListMieiServizi.add(cb.equal(root.get(ServizioEntity_.richiedente).get(UtenteEntity_.id), utente.getId()));
				predListMieiServizi.add(cb.literal(utente.getId()).in(root.join(ServizioEntity_.adesioni, JoinType.LEFT).join(AdesioneEntity_.referenti, JoinType.LEFT).join(ReferenteAdesioneEntity_.referente, JoinType.LEFT).get(UtenteEntity_.id)));
				predListMieiServizi.add(cb.literal(utente.getId()).in(root.join(ServizioEntity_.adesioni, JoinType.LEFT).get(AdesioneEntity_.richiedente).get(UtenteEntity_.id)));
			}

			// Amministratore dell'organizzazione di sessione: vede i servizi di cui l'organizzazione
			// e` titolare (in ogni stato) e quelli a cui ha aderito (anche riservati o privati).
			if(this.idOrganizzazioneAmministrata.isPresent()) {
				predListMieiServizi.add(ServizioSpecificationUtils.visibilitaAmministratoreOrganizzazione(root, query, cb, this.idOrganizzazioneAmministrata.get()));
			}
			

			List<Predicate> predLstUtente = new ArrayList<>();
			if(this.tipoMieiServizi.equals(TipoMieiServizi.TUTTI)) {

				List<Predicate> predLstPubblico = new ArrayList<>();
				ArrayList<Predicate> predsStati = new ArrayList<>();
				
				for(String stato: getStatiAderibili()) {
					predsStati.add(cb.equal(root.get(ServizioEntity_.stato), stato));
				}
				
				predLstPubblico.add(getVisibilitaFilter(VISIBILITA.PUBBLICO, root, cb));
				predLstPubblico.add(cb.or(predsStati.toArray(new Predicate[]{})));
				predLstUtente.add(cb.and(predLstPubblico.toArray(new Predicate[]{})));

			}
			

			if(!predListMieiServizi.isEmpty()) {
				predLstUtente.add(cb.or(predListMieiServizi.toArray(new Predicate[]{})));
			}

			predLst.add(cb.or(predLstUtente.toArray(new Predicate[] {})));

			Predicate visibilitaNonComponente = cb.not(cb.equal(root.get(ServizioEntity_.visibilita), VISIBILITA.COMPONENTE)); 
			Predicate visibilitaNull = cb.isNull(root.get(ServizioEntity_.visibilita)); 
			
			predLst.add(cb.or(visibilitaNull, visibilitaNonComponente));

		}

		if(this.idOrganizzazioneVisibilita.isPresent()) {
			predLst.add(getOrganizzazioneVisibilitaFilter(this.idOrganizzazioneVisibilita.get(), root, query, cb));
		}

		if(this.utenteAdmin.isPresent() && !this.utenteAdmin.get()) {
			predLst.add(cb.notEqual(root.get(ServizioEntity_.stato), "archiviato"));
		}

		if(this.statoArchiviato != null) {
			switch(this.filtroArchiviati) {
			case ESCLUDI:
				predLst.add(cb.notEqual(root.get(ServizioEntity_.stato), this.statoArchiviato));
				break;
			case SOLO:
				predLst.add(cb.equal(root.get(ServizioEntity_.stato), this.statoArchiviato));
				break;
			case INCLUDI:
			default:
				break;
			}
		}

		return predLst;
	}

	/**
	 * Filtro di isolamento multi-organizzazione: il servizio e` collegato all'organizzazione
	 * indicata quando ne e` titolare (organizzazione del soggetto referente del dominio),
	 * quando l'organizzazione ne e` l'ente erogatore in una fruizione, oppure quando
	 * l'organizzazione ha aderito al servizio.
	 *
	 * Le tre gambe in OR sono necessarie per non nascondere nulla di legittimo: le fruizioni
	 * possono avere il dominio riferito a un'altra organizzazione (dati legacy) e un utente
	 * vede i servizi di terzi ai quali la propria organizzazione ha aderito.
	 *
	 * Tutti i join sono LEFT: un join implicito (inner) all'interno di un OR eliminerebbe
	 * dal risultato le righe prive della relazione, non solo quelle che non soddisfano il
	 * predicato. Per lo stesso motivo la gamba sulle adesioni usa una subquery EXISTS, che
	 * non altera la cardinalita` del result set.
	 */
	private Predicate getOrganizzazioneVisibilitaFilter(Long idOrganizzazione, Root<ServizioEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {

		Predicate titolareDominio = ServizioSpecificationUtils.organizzazioneTitolare(root, cb, idOrganizzazione);

		Predicate erogatoreFruizione = cb.and(
				cb.isTrue(root.get(ServizioEntity_.fruizione)),
				cb.equal(
						root.join(ServizioEntity_.soggettoErogatore, JoinType.LEFT)
							.join(SoggettoEntity_.organizzazione, JoinType.LEFT)
							.get(OrganizzazioneEntity_.id),
						idOrganizzazione));

		return cb.or(titolareDominio, erogatoreFruizione,
				ServizioSpecificationUtils.organizzazioneAderente(root, query, cb, idOrganizzazione));
	}
	
	private static List<String> toStringList(List<UUID> ids) {
		return ids.stream().map(UUID::toString).toList();
	}

	private Predicate getVisibilitaFilter(VISIBILITA visibilita, Root<ServizioEntity> root, CriteriaBuilder cb) {
		Predicate statoServizio = cb.equal(root.get(ServizioEntity_.visibilita), visibilita); 
		Predicate statoNull = cb.isNull(root.get(ServizioEntity_.visibilita)); 
		Predicate statoDominio = cb.equal(root.join(ServizioEntity_.dominio).get(DominioEntity_.visibilita), visibilita);
		return cb.or(statoServizio, cb.and(statoNull, statoDominio));
	}
	
	public Optional<String> getQ() {
		return q;
	}

	public void setQ(Optional<String> q) {
		this.q = q;
	}

	public Optional<String> getNome() {
		return nome;
	}

	public void setNome(Optional<String> nome) {
		this.nome = nome;
	}


	public Optional<String> getVersione() {
		return versione;
	}

	public void setVersione(Optional<String> versione) {
		this.versione = versione;
	}

	public Optional<UUID> getDominio() {
		return dominio;
	}

	public void setDominio(Optional<UUID> dominio) {
		this.dominio = dominio;
	}

	public Optional<UUID> getIdOrganizzazioneErogatore() {
		return idOrganizzazioneErogatore;
	}

	public void setIdOrganizzazioneErogatore(Optional<UUID> idOrganizzazioneErogatore) {
		this.idOrganizzazioneErogatore = idOrganizzazioneErogatore;
	}

	public Optional<VISIBILITA> getVisibilita() {
		return visibilita;
	}

	public void setVisibilita(Optional<VISIBILITA> visibilita) {
		this.visibilita = visibilita;
	}

	public List<String> getStati() {
		return stati;
	}

	public void setStati(List<String> stati) {
		this.stati = stati;
	}

	public List<String> getTag() {
		return tag;
	}

	public void setTag(List<String> tag) {
		this.tag = tag;
	}

	public List<String> getProfilo() {
		return profilo;
	}

	public void setProfilo(List<String> profilo) {
		this.profilo = profilo;
	}

	public Set<ClasseUtenteEntity> getClassi() {
		return classi;
	}

	public void setClassi(Set<ClasseUtenteEntity> classi) {
		this.classi = classi;
	}

	public Set<ClasseUtenteEntity> getClassiDominio() {
		return classiDominio;
	}

	public void setClassiDominio(Set<ClasseUtenteEntity> classiDominio) {
		this.classiDominio = classiDominio;
	}

	public Optional<String> getIdReferente() {
		return idReferente;
	}

	public void setIdReferente(Optional<String> idReferente) {
		this.idReferente = idReferente;
	}

	public Optional<UUID> getIdApi() {
		return idApi;
	}

	public void setIdApi(Optional<UUID> idApi) {
		this.idApi = idApi;
	}

	public Optional<UtenteEntity> getUtente() {
		return utente;
	}

	public void setUtente(Optional<UtenteEntity> utente) {
		this.utente = utente;
	}

	public Optional<Boolean> getAderibili() {
		return aderibili;
	}

	public void setAderibili(Optional<Boolean> aderibili) {
		this.aderibili = aderibili;
	}

	public Optional<Long> getIdOrganizzazioneVisibilita() {
		return idOrganizzazioneVisibilita;
	}

	public void setIdOrganizzazioneVisibilita(Optional<Long> idOrganizzazioneVisibilita) {
		this.idOrganizzazioneVisibilita = idOrganizzazioneVisibilita;
	}

	public Optional<Long> getIdOrganizzazioneAmministrata() {
		return idOrganizzazioneAmministrata;
	}

	/**
	 * Organizzazione di cui l'utente e` amministratore nel contesto di sessione: amplia la
	 * visibilita` del filtro per utente ai servizi di cui l'organizzazione e` titolare o a cui
	 * ha aderito. Ha effetto solo insieme a {@link #setUtente(Optional)}.
	 */
	public void setIdOrganizzazioneAmministrata(Optional<Long> idOrganizzazioneAmministrata) {
		this.idOrganizzazioneAmministrata = idOrganizzazioneAmministrata;
	}

	public List<String> getStatiAderibili() {
		return statiAderibili;
	}

	public void setStatiAderibili(List<String> statiAderibili) {
		this.statiAderibili = statiAderibili;
	}

	public TipoMieiServizi getTipoMieiServizi() {
		return tipoMieiServizi;
	}

	public void setTipoMieiServizi(TipoMieiServizi tipoMieiServizi) {
		this.tipoMieiServizi = tipoMieiServizi;
	}

	public List<UUID> getCategorie() {
		return categorie;
	}

	public void setCategorie(List<UUID> categorie) {
		this.categorie = categorie;
	}

	public List<UUID> getIdServizi() {
		return idServizi;
	}

	public void setIdServizi(List<UUID> idServizi) {
		this.idServizi = idServizi;
	}

	public List<UUID> getGruppoList() {
		return gruppoList;
	}

	public void setGruppoList(List<UUID> gruppoList) {
		this.gruppoList = gruppoList;
	}

	public Optional<UUID> getIdPackage() {
		return idPackage;
	}

	public void setIdPackage(Optional<UUID> idPackage) {
		this.idPackage = idPackage;
	}

	public Optional<Boolean> get_package() {
		return _package;
	}

	public void set_package(Optional<Boolean> _package) {
		this._package = _package;
	}
	
	public Optional<TipoServizio> getTipo() {
		return tipo;
	}

	public void setTipo(Optional<TipoServizio> tipo) {
		this.tipo = tipo;
	}

	public Optional<Boolean> getFruizione() {
		return fruizione;
	}

	public void setFruizione(Optional<Boolean> fruizione) {
		this.fruizione = fruizione;
	}

	public Optional<Boolean> getApiErogateAderente() {
		return apiErogateAderente;
	}

	public void setApiErogateAderente(Optional<Boolean> apiErogateAderente) {
		this.apiErogateAderente = apiErogateAderente;
	}

	public Optional<Boolean> getUtenteAdmin() {
		return utenteAdmin;
	}

	public void setUtenteAdmin(Optional<Boolean> utenteAdmin) {
		this.utenteAdmin = utenteAdmin;
	}

	public Optional<Long> getIdGruppo() {
		return idGruppo;
	}

	public void setIdGruppo(Optional<Long> idGruppo) {
		this.idGruppo = idGruppo;
	}

	public FiltroArchiviati getFiltroArchiviati() {
		return filtroArchiviati;
	}

	public void setFiltroArchiviati(FiltroArchiviati filtroArchiviati) {
		this.filtroArchiviati = filtroArchiviati;
	}

	public String getStatoArchiviato() {
		return statoArchiviato;
	}

	public void setStatoArchiviato(String statoArchiviato) {
		this.statoArchiviato = statoArchiviato;
	}

}
