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
package org.govway.catalogo.assembler;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.audit.AuditContesto;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.controllers.ServiziController;
import org.govway.catalogo.core.dao.repositories.AdesioneRepository;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA;
import org.govway.catalogo.core.orm.entity.GruppoEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.StatoServizioEntity;
import org.govway.catalogo.core.orm.entity.TagEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.ApiService;
import org.govway.catalogo.core.services.ClasseUtenteService;
import org.govway.catalogo.core.services.DominioService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.core.services.SoggettoService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.exception.RichiestaNonValidaSemanticamenteException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.services.ApiUnivocitaService;
import org.govway.catalogo.services.SoggettoApiService;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.DatiGenericiServizioUpdate;
import org.govway.catalogo.servlets.model.Documento;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.Gruppo;
import org.govway.catalogo.servlets.model.IdentificativoServizioUpdate;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.Servizio;
import org.govway.catalogo.servlets.model.ServizioCreate;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.VisibilitaServizioEnum;
import org.govway.catalogo.servlets.model.TipoServizio;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;

public class ServizioDettaglioAssembler extends RepresentationModelAssemblerSupport<ServizioEntity, Servizio> {

	/** Parametro dell'errore che indica il campo della richiesta coinvolto */
	private static final String CAMPO = "campo";

	@Autowired
	private DominioService dominioService;

	@Autowired
	private SoggettoService soggettoService;

	@Autowired
	private ServizioService servizioService;

	@Autowired
	private AdesioneRepository adesioneRepository;

	@Autowired
	private ClasseUtenteService classeUtenteService;

	@Autowired
	private ApiUnivocitaService apiUnivocitaService;

	@Autowired
	private SoggettoApiService soggettoApiService;

	@Autowired
	private ApiService apiService;

	@Autowired
	private ServizioEngineAssembler engine;

	@Autowired
	private ClasseUtenteItemAssembler classeUtenteItemAssembler;

	@Autowired
	private UtenteItemAssembler utenteItemAssembler;

	@Autowired
	private SoggettoItemAssembler soggettoItemAssembler;

	@Autowired
	private ReferenteServizioAssembler referenteServizioAssembler;

	@Autowired
	private GruppoDettaglioAssembler gruppoDettaglioAssembler;

	@Autowired
	private Configurazione configurazione;
	
	@Autowired
	private ServizioAuthorization servizioAuthorization;   

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private CoreAuthorization coreAuthorization;   

	public ServizioDettaglioAssembler() {
		super(ServiziController.class, Servizio.class);
	}

	@Override
	public Servizio toModel(ServizioEntity entity) {
		
		Servizio dettaglio = instantiateModel(entity);

		BeanUtils.copyProperties(entity, dettaglio);

		if(entity.getStato().equals(configurazione.getServizio().getWorkflow().getStatoArchiviato())) {
			dettaglio.setStatoPrecedente(this.servizioAuthorization.getStatoPrecedente(entity));
		}
		
		dettaglio.setPackage(entity.is_package());

		dettaglio.setVincolaSkipCollaudo(isVincolaSkipCollaudo(entity, entity.isSkipCollaudo()));
		
		dettaglio.setIdServizio(UUID.fromString(entity.getIdServizio()));

		List<Gruppo> gruppi = new ArrayList<>();
		if(entity.getGruppi()!=null) {
			for(GruppoEntity g: entity.getGruppi()) {
				gruppi.add(gruppoDettaglioAssembler.toModel(g));
			}
		}
		dettaglio.setDominio(engine.getDominio(entity));
		dettaglio.setTipo(engine.toTipo(entity.getTipo()));
		
		dettaglio.setEliminabile(engine.isEliminabile(entity));
		
		if(entity.getSoggettoErogatore()!=null) {
			dettaglio.setSoggettoErogatore(soggettoItemAssembler.toModel(entity.getSoggettoErogatore()));
		}
		
		dettaglio.setDataCreazione(entity.getDataCreazione().toInstant().atOffset(ZoneOffset.UTC));
		if(entity.getDataUltimaModifica()!=null) {
			dettaglio.setDataUltimaModifica(entity.getDataUltimaModifica().toInstant().atOffset(ZoneOffset.UTC));
		}

		dettaglio.setUtenteRichiedente(utenteItemAssembler.toModel(entity.getRichiedente()));
		
		if(entity.getUtenteUltimaModifica()!=null) {
			dettaglio.setUtenteUltimaModifica(utenteItemAssembler.toModel(entity.getUtenteUltimaModifica()));
		}
		
		try {

			if(entity.getImmagine()!=null) {
				Link link = WebMvcLinkBuilder.
						linkTo(Class.forName(ServiziController.class.getName()).getMethod("getImmagineServizio", UUID.class), dettaglio.getIdServizio()).withRel("immagine");

				Documento documento = new Documento();
				documento.setUuid(UUID.fromString(entity.getImmagine().getUuid()));
				dettaglio.setImmagine(documento);
				dettaglio.add(link);
			}
		} catch (NoSuchMethodException | SecurityException | ClassNotFoundException e) {
			throw new RuntimeException(e);
		}

		dettaglio.setVisibilita(engine.toVisibilita(entity.getVisibilita()));
		dettaglio.setClassi(classeUtenteItemAssembler.toCollectionModel(entity.getClassi()).getContent().stream().collect(Collectors.toList()));
		
		if(!entity.getTags().isEmpty()) {
			List<String> tags = new ArrayList<>();
			for(TagEntity tag: entity.getTags()) {
				tags.add(tag.getTag());
			}
			dettaglio.setTags(tags);
		}
		
		dettaglio.setAdesioneDisabilitata(entity.isAdesioneDisabilitata());
		dettaglio.setMultiAdesione(entity.isMultiAdesione());
		dettaglio.setFruizione(entity.isFruizione());

		return dettaglio;
	}
	
	public ServizioEntity toEntity(IdentificativoServizioUpdate src, ServizioEntity entity) {
		// Namespace di univocita` delle api prima della modifica: il cambio di dominio, del flag di
		// intermediazione o dell'ente erogatore sposta le api del servizio su un altro namespace e
		// puo` far emergere conflitti (va letto prima di copyProperties, che sovrascrive il flag).
		NamespaceApi namespaceApiPrecedente = getNamespaceApi(entity);
		boolean skipCollaudoPrecedente = entity.isSkipCollaudo();

		BeanUtils.copyProperties(src, entity);
		
		if(src.isSkipCollaudo() != null) {
			// Un servizio senza collaudo impone lo skip alle sue adesioni: non lo si attiva se ci sono
			// adesioni che passano dal collaudo (Issue 478)
			if(src.isSkipCollaudo() && !skipCollaudoPrecedente && isVincolaSkipCollaudo(entity, false)) {
				throw new BadRequestException(ErrorCode.GEN_400_SKIP_COLLAUDO, Map.of(CAMPO, "skip_collaudo"));
			}
			setSkipCollaudo(src.isSkipCollaudo(), entity);
		}

		entity.setFruizione(Boolean.TRUE.equals(src.isFruizione()));

		if(src.getIdDominio()!=null) {
			saveDominioServizio(src.getIdDominio(), src.getIdSoggettoErogatore(), entity);
		} else {
			entity.setDominio(null);
		}

		checkUnivocitaApi(entity, namespaceApiPrecedente);

		entity.set_package(Boolean.TRUE.equals(src.isPackage()));
		entity.setVisibilita(engine.toVisibilita(src.getVisibilita(), !entity.is_package()));

		org.govway.catalogo.core.orm.entity.TipoServizio tipo = engine.toTipo(src.getTipo());
		
		if(!Objects.equals(tipo, entity.getTipo())) {
			if(!entity.getGruppi().isEmpty()) {
				throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "tipo"));
			}
			if(!entity.getApi().isEmpty()) {
				throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "tipo"));
			}
			
			entity.setTipo(tipo);
		}


		if(src.getClassi()!= null) {
			entity.getClassi().clear();
			for(UUID classe: src.getClassi()) {
				entity.getClassi().add(this.classeUtenteService.findByIdClasseUtente(classe)
						.orElseThrow(() -> new NotFoundException(ErrorCode.CLS_404, java.util.Map.of("idClasseUtente", classe.toString()))));
			}
		} else {
			entity.getClassi().clear();
		}
		
		if(this.configurazione.getServizio().isConsentiNonSottoscrivibile() != null && 
				this.configurazione.getServizio().isConsentiNonSottoscrivibile()) {
			if(src.isAdesioneDisabilitata() != null) {
				entity.setAdesioneDisabilitata(src.isAdesioneDisabilitata());
			} else {
				entity.setAdesioneDisabilitata(false);
			}
		} else {
			entity.setAdesioneDisabilitata(false);
		}

		if(entity.getVisibilita() != null && entity.getVisibilita().equals(VISIBILITA.COMPONENTE)) {
			// imposto package e adesione consentita a false
			entity.set_package(false);
			entity.setAdesioneDisabilitata(true);
		}

		entity.setMultiAdesione(src.isMultiAdesione());

		checkOpzioniAdesioneDominio(entity);

		setUltimaModifica(entity);
		return entity;
	}

	/**
	 * Le opzioni di adesione attive sul dominio (multi adesione, adesione disabilitata) devono
	 * essere attive anche sul servizio; se disattive sul dominio il servizio e` libero.
	 * L'adesione disabilitata del dominio vale solo se la configurazione consente servizi non
	 * sottoscrivibili, come quella del servizio.
	 */
	private void checkOpzioniAdesioneDominio(ServizioEntity entity) {
		DominioEntity dominio = entity.getDominio();
		if(dominio == null) {
			return;
		}

		if(dominio.isMultiAdesione() && !entity.isMultiAdesione()) {
			throw new BadRequestException(ErrorCode.SRV_400_MULTI_ADESIONE, Map.of("dominio", dominio.getNome()));
		}

		if(Boolean.TRUE.equals(this.configurazione.getServizio().isConsentiNonSottoscrivibile()) &&
				dominio.isAdesioneDisabilitata() && !entity.isAdesioneDisabilitata()) {
			throw new BadRequestException(ErrorCode.SRV_400_ADESIONE_DISABILITATA, Map.of("dominio", dominio.getNome()));
		}
	}

	private void saveDominioServizio(UUID idDominio, UUID idSoggetto, ServizioEntity entity) {
		DominioEntity newDominio = dominioService.find(idDominio).
				orElseThrow(() -> new NotFoundException(ErrorCode.DOM_404, Map.of("idDominio", idDominio.toString())));
		
		if(entity.isFruizione()) {
			if(idSoggetto==null) {
				throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "id_soggetto_erogatore"));
			}

			SoggettoEntity soggettoErogatore = this.soggettoService.find(idSoggetto).
					orElseThrow(() -> new NotFoundException(ErrorCode.SOG_404, Map.of("idSoggetto", idSoggetto.toString())));

			// L'ente erogatore deve appartenere a un'organizzazione referente o intermediata
			if(!soggettoErogatore.getOrganizzazione().isReferente() && !soggettoErogatore.getOrganizzazione().isIntermediata()) {
				throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "id_soggetto_erogatore"));
			}

			// Il dominio di una fruizione deve avere un referente interno (non intermediato)
			if(newDominio.getSoggettoReferente().getOrganizzazione().isIntermediata()) {
				throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "id_dominio"));
			}

			entity.setSoggettoErogatore(soggettoErogatore);

		}

		if(newDominio.equals(entity.getDominio())) {
			return;
		}
		
		entity.setDominio(newDominio);
		
		// Il nuovo dominio deve consentire lo skip collaudo gia` attivo sul servizio o sulle sue adesioni
		if(!entity.getDominio().isSkipCollaudo() && (entity.isSkipCollaudo() || hasAdesioniSkipCollaudo(entity))) {
			throw new BadRequestException(ErrorCode.GEN_400_SKIP_COLLAUDO, Map.of(CAMPO, "skip_collaudo"));
		}
		
		if(entity.getDominio().isDeprecato() && !this.coreAuthorization.isAdmin()) {
			throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_422, Map.of(CAMPO, "id_dominio"));
		}

	}

	/**
	 * Namespace di univocita` delle api di un servizio: dominio, da cui dipendono i soggetti che si possono
	 * associare alle api (Issue 479), flag di intermediazione e, per i soli servizi intermediati, ente erogatore.
	 * Restituisce null se il servizio non ha ancora un dominio.
	 */
	private NamespaceApi getNamespaceApi(ServizioEntity entity) {
		if(entity.getDominio() == null) {
			return null;
		}

		boolean intermediato = entity.isFruizione();
		SoggettoEntity erogatore = intermediato ? entity.getSoggettoErogatore() : null;

		return new NamespaceApi(
				entity.getDominio().getIdDominio(),
				intermediato,
				erogatore != null ? erogatore.getIdSoggetto() : null);
	}

	/**
	 * Se la modifica ha spostato le api del servizio su un altro namespace di univocita`, verifica
	 * che nessuna di esse entri in conflitto con api gia` presenti in quel namespace.
	 * Con il cambio di dominio ogni api mantiene il proprio soggetto se e` anche un soggetto del nuovo
	 * dominio ammesso dai suoi profili, altrimenti riceve quello automatico (Issue 479).
	 * Le api del servizio stesso sono escluse dal confronto: non possono collidere con se stesse.
	 */
	private void checkUnivocitaApi(ServizioEntity entity, NamespaceApi namespacePrecedente) {
		NamespaceApi namespaceAttuale = getNamespaceApi(entity);

		if(namespaceAttuale == null || namespaceAttuale.equals(namespacePrecedente)) {
			return;
		}

		if(namespacePrecedente == null || !namespaceAttuale.idDominio().equals(namespacePrecedente.idDominio())) {
			for(ApiEntity api: this.apiService.findByServizio(UUID.fromString(entity.getIdServizio()))) {
				this.soggettoApiService.assegnaSoggetto(api, null);
			}
		}

		this.apiUnivocitaService.checkUnivocitaApiServizio(entity, entity.isFruizione(), entity.getSoggettoErogatore());
	}

	private record NamespaceApi(String idDominio, boolean intermediato, String idSoggettoErogatore) {}

	public ServizioEntity toEntity(DatiGenericiServizioUpdate src, ServizioEntity entity) {
		BeanUtils.copyProperties(src, entity);

		if(src.getTags()!= null) {
			entity.getTags().clear();
			for(String tag: src.getTags()) {
				entity.getTags().add(this.servizioService.getTag(tag));
			}
		} else {
			entity.getTags().clear();
		}
		
		entity.setImmagine(engine.toImmagine(src.getImmagine(), entity.getImmagine()));
		setUltimaModifica(entity);
		return entity;
	}
	
	/**
	 * Indica se lo skip collaudo del servizio non puo` passare dal valore indicato all'opposto (Issue 478).
	 * Disattivarlo e` sempre consentito: le adesioni con skip lo ricevono dal dominio, non dal servizio.
	 * Attivarlo non e` consentito se ci sono adesioni (non archiviate) che passano dal collaudo, perche'
	 * un servizio senza collaudo impone lo skip alle sue adesioni.
	 */
	private boolean isVincolaSkipCollaudo(ServizioEntity entity, boolean skipCollaudo) {
		return !skipCollaudo && entity.getId() != null &&
				this.adesioneRepository.existsByServizioIdAndSkipCollaudoNonArchiviate(entity.getId(), false, getStatoArchiviatoAdesione());
	}

	/** Il servizio ha adesioni (non archiviate) con skip collaudo, che lo ricevono dal suo dominio. */
	private boolean hasAdesioniSkipCollaudo(ServizioEntity entity) {
		return entity.getId() != null &&
				this.adesioneRepository.existsByServizioIdAndSkipCollaudoNonArchiviate(entity.getId(), true, getStatoArchiviatoAdesione());
	}

	private String getStatoArchiviatoAdesione() {
		return this.configurazione.getAdesione().getWorkflow().getStatoArchiviato();
	}

	private void setSkipCollaudo(Boolean skipCollaudo, ServizioEntity entity) {
		entity.setSkipCollaudo(skipCollaudo);

		if(entity.isSkipCollaudo() && !entity.getDominio().isSkipCollaudo()) {
			throw new BadRequestException(ErrorCode.GEN_400_SKIP_COLLAUDO, Map.of(CAMPO, "skip_collaudo"));
		}
	}

	public ServizioEntity toEntity(StatoUpdate src, ServizioEntity entity) {
		String statoPrecedente = entity.getStato();
		BeanUtils.copyProperties(src, entity);
		
		StatoServizioEntity e = new StatoServizioEntity();
		BeanUtils.copyProperties(src, e);

		e.setUuid(UUID.randomUUID().toString());
		e.setServizio(entity);
		e.setData(new Date());
		e.setUtente(engine.getUtenteSessione());
		entity.getStati().add(e);
		this.auditContesto.registraCambioStato(entity.getIdServizio(), statoPrecedente, entity.getStato());
		setUltimaModifica(entity);
		return entity;
	}
	
	
	public void setUltimaModifica(ServizioEntity entity) {
		entity.setDataUltimaModifica(new Date());
		entity.setUtenteUltimaModifica(engine.getUtenteSessione());
		this.auditContesto.registraServizio(entity, () -> this.servizioAuthorization.getRuoliUtenteSessione(entity));
	}

	public ServizioEntity toEntity(ServizioCreate src) {
		ServizioEntity entity = new ServizioEntity();
		BeanUtils.copyProperties(src, entity);
		entity.setIdServizio(UUID.randomUUID().toString());
		if(src.getVisibilita() != null) {
			entity.setVisibilita(engine.toVisibilita(src.getVisibilita(), !Boolean.TRUE.equals(src.isPackage())));
		}
		if(configurazione.getServizio()!= null &&
				configurazione.getServizio().getWorkflow()!= null &&
				configurazione.getServizio().getWorkflow().getStatoIniziale()!=null) {
			entity.setStato(configurazione.getServizio().getWorkflow().getStatoIniziale());
		}

		UtenteEntity utenteSessione = engine.getUtenteSessione();

		entity.setTipo(engine.toTipo(src.getTipo()));

		entity.setFruizione(Boolean.TRUE.equals(src.isFruizione()));

		if(src.getIdDominio()!=null) {
			saveDominioServizio(src.getIdDominio(), src.getIdSoggettoErogatore(), entity);
		}
		
		setSkipCollaudo(src.isSkipCollaudo(), entity);
		
		if(src.getImmagine()!=null) {
			entity.setImmagine(engine.toImmagine(src.getImmagine()));
		}
		
		if(src.getTags()!= null) {
			for(String tag: src.getTags()) {
				entity.getTags().add(this.servizioService.getTag(tag));
			}
		} else {
			entity.getTags().clear();
		}
		
		if(src.getClassi()!= null) {
			entity.getClassi().clear();
			for(UUID classe: src.getClassi()) {
				entity.getClassi().add(this.classeUtenteService.findByIdClasseUtente(classe)
						.orElseThrow(() -> new NotFoundException(ErrorCode.CLS_404, java.util.Map.of("idClasseUtente", classe.toString()))));
			}
		} else {
			entity.getClassi().clear();
		}

		if(src.getReferenti()!=null) {
			for(ReferenteCreate referente: src.getReferenti()) {
				entity.getReferenti().add(referenteServizioAssembler.toEntity(referente, entity));
			}
		}
		// L'obbligatorieta` dei referenti (servizi non package) e` verificata dal controller dopo
		// l'autorizzazione, per non rispondere 400 a chi non puo` creare servizi (Issue 457)
		
		if(this.configurazione.getServizio().isConsentiNonSottoscrivibile() != null && 
				this.configurazione.getServizio().isConsentiNonSottoscrivibile()) {
			if(src.isAdesioneDisabilitata() != null) {
				entity.setAdesioneDisabilitata(src.isAdesioneDisabilitata());
			} else {
				entity.setAdesioneDisabilitata(false);
			}
		} else {
			entity.setAdesioneDisabilitata(false);
		}

		entity.set_package(Boolean.TRUE.equals(src.isPackage()));

		if(entity.getVisibilita() != null && entity.getVisibilita().equals(VISIBILITA.COMPONENTE)) {
			// imposto package e adesione consentita a false
			entity.set_package(false);
			entity.setAdesioneDisabilitata(true);
		}

		entity.setMultiAdesione(src.isMultiAdesione() != null ? src.isMultiAdesione(): false);

		checkOpzioniAdesioneDominio(entity);

		entity.setDataCreazione(new Date());
		entity.setRichiedente(utenteSessione);
		
		return entity;
	}

	public VISIBILITA toVisibilita(VisibilitaServizioEnum visibilita, boolean consentiComponente) {
		return engine.toVisibilita(visibilita, consentiComponente);
	}

	public Grant toGrant(ServizioEntity entity) {
		return servizioAuthorization.getGrant(entity);
	}

	public org.govway.catalogo.core.orm.entity.TipoServizio toTipo(TipoServizio tipo) {
		return engine.toTipo(tipo);
	}

}
