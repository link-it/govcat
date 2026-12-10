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
package org.govway.catalogo.controllers;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

import org.govway.catalogo.audit.AuditContesto;
import org.govway.catalogo.ApiV1Controller;
import org.govway.catalogo.assembler.AdesioneDettaglioAssembler;
import org.govway.catalogo.assembler.AdesioneItemAssembler;
import org.govway.catalogo.assembler.ClientAdesioneItemAssembler;
import org.govway.catalogo.assembler.DocumentoAllegatoAssembler;
import org.govway.catalogo.assembler.ErogazioneItemAssembler;
import org.govway.catalogo.assembler.ItemMessaggioAdesioneAssembler;
import org.govway.catalogo.assembler.RateLimitingAssembler;
import org.govway.catalogo.assembler.ReferenteAdesioneAssembler;
import org.govway.catalogo.assembler.StoricoStatiAssembler;
import org.govway.catalogo.assembler.UtenteItemAssembler;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.controllers.csv.AdesioneCsvBuilder;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.core.business.utils.NotificheUtils;
import org.govway.catalogo.core.business.utils.SchedaAdesioneBuilder;
import org.govway.catalogo.core.business.utils.TargetComunicazioneAdesioneEnum;
import org.govway.catalogo.core.dao.specifications.AdesioneSpecification;
import org.govway.catalogo.core.dao.specifications.AdesioneSpecificationUtils;
import org.govway.catalogo.core.dao.specifications.MessaggioAdesioneSpecification;
import org.govway.catalogo.core.dao.specifications.ReferenteAdesioneSpecification;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AdesioneEntity.STATO_CONFIGURAZIONE;
import org.govway.catalogo.core.orm.entity.AmbienteEnum;
import org.govway.catalogo.core.orm.entity.ClientAdesioneEntity;
import org.govway.catalogo.core.orm.entity.DocumentoEntity;
import org.govway.catalogo.core.orm.entity.ErogazioneEntity;
import org.govway.catalogo.core.orm.entity.EstensioneAdesioneEntity;
import org.govway.catalogo.core.orm.entity.EstensioneClientEntity;
import org.govway.catalogo.core.orm.entity.MessaggioAdesioneEntity;
import org.govway.catalogo.core.orm.entity.NotificaEntity;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.ReferenteAdesioneEntity;
import org.govway.catalogo.core.orm.entity.StatoAdesioneEntity;
import org.govway.catalogo.core.orm.entity.TIPO_REFERENTE;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.orm.entity.UtenteOrganizzazioneEntity;
import org.govway.catalogo.core.services.AdesioneService;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.NotificaService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.services.DisclaimerService;
import org.govway.catalogo.services.RateLimitingFinalitaService;
import org.govway.catalogo.services.RateLimitingFinalitaService.FinalitaAdesione;
import org.govway.catalogo.services.RateLimitingFinalitaService.FinalitaAssegnata;
import org.govway.catalogo.services.RateLimitingService;
import org.govway.catalogo.exception.UpdateEntitaComplessaNonValidaSemanticamenteException;
import org.govway.catalogo.servlets.api.AdesioniApi;
import org.govway.catalogo.servlets.model.Adesione;
import org.govway.catalogo.servlets.model.RateLimitingAdesione;
import org.govway.catalogo.servlets.model.RateLimitingVerifica;
import org.govway.catalogo.servlets.model.AdesioneClientUpdate;
import org.govway.catalogo.servlets.model.AdesioneDisclaimer;
import org.govway.catalogo.servlets.model.AdesioneCreate;
import org.govway.catalogo.servlets.model.AdesioneErogazioneUpdate;
import org.govway.catalogo.servlets.model.AdesioneUpdate;
import org.govway.catalogo.servlets.model.AdesioniCambioStatoResponse;
import org.govway.catalogo.servlets.model.AllegatoMessaggio;
import org.govway.catalogo.servlets.model.AllegatoMessaggioCreate;
import org.govway.catalogo.servlets.model.CheckDati;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneAutomatica;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.ConfigurazioneRuolo;
import org.govway.catalogo.servlets.model.ConfigurazioneStatoDashboard;
import org.govway.catalogo.servlets.model.RuoloReferenteEnum;
import org.govway.catalogo.servlets.model.DatiCustomAdesioneUpdate;
import org.govway.catalogo.servlets.model.ErroreCambioStatoResponse;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.ItemAdesione;
import org.govway.catalogo.servlets.model.ItemComunicazione;
import org.govway.catalogo.servlets.model.ItemErogazioneAdesione;
import org.govway.catalogo.servlets.model.ItemMessaggio;
import org.govway.catalogo.servlets.model.ItemServizio;
import org.govway.catalogo.servlets.model.MessaggioAdesioneCreate;
import org.govway.catalogo.servlets.model.MessaggioCreate;
import org.govway.catalogo.servlets.model.MessaggioUpdate;
import org.govway.catalogo.servlets.model.OkKoEnum;
import org.govway.catalogo.servlets.model.PageMetadata;
import org.govway.catalogo.servlets.model.PagedModelItemAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemClientAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemComunicazione;
import org.govway.catalogo.servlets.model.PagedModelItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemConfigurazioneAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemErogazioneAdesione;
import org.govway.catalogo.servlets.model.PagedModelItemMessaggio;
import org.govway.catalogo.servlets.model.PagedModelReferente;
import org.govway.catalogo.servlets.model.Referente;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.StatoConfigurazioneAutomaticaEnum;
import org.govway.catalogo.servlets.model.StatoMessaggioAdesioneUpdate;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.TipoComunicazione;
import org.govway.catalogo.servlets.model.TipoReferenteEnum;
import org.govway.catalogo.servlets.model.VisibilitaRichiedenteReferentiEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@ApiV1Controller
public class AdesioniController implements AdesioniApi {

	private Logger logger = LoggerFactory.getLogger(AdesioniController.class);

	@Autowired
	private PagedResourcesAssembler<MessaggioAdesioneEntity> messaggioPagedResourceAssembler;

	@Autowired
	private PagedResourcesAssembler<AdesioneEntity> pagedResourceAssembler;

	@Autowired
	private Configurazione configurazione;

	@Autowired
	private AdesioneService service;

	@Autowired
	private SchedaAdesioneBuilder adesioneBuilder;

	@Autowired
	private ItemMessaggioAdesioneAssembler itemMessaggioAssembler;

	@Autowired
	private ReferenteAdesioneAssembler referenteAssembler;

	@Autowired
	private DocumentoAllegatoAssembler documentoAllegatoAssembler;

	@Autowired
	private AdesioneDettaglioAssembler dettaglioAssembler;

	@Autowired
	private AdesioneItemAssembler itemAssembler;

	@Autowired
	private ClientAdesioneItemAssembler clientAdesioneItemAssembler;

	@Autowired
    private ErogazioneItemAssembler erogazioneItemAssembler;   

	@Autowired
	private UtenteItemAssembler itemUtenteAssembler;

	@Autowired
	private AdesioneAuthorization authorization;   

	@Autowired
	private CoreAuthorization coreAuthorization;   

	@Autowired
	private NotificheUtils notificheUtils;   

	@Autowired
	private NotificaService notificaService;   

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private AdesioneCsvBuilder adesioneCsvBuilder;

	@Autowired
	private UtenteService utenteService;
	@Autowired
	private OrganizzazioneService organizzazioneService;


	@Autowired
	private DisclaimerService disclaimerService;

	@Autowired
	private RateLimitingService rateLimitingService;

	@Autowired
	private RateLimitingAssembler rateLimitingAssembler;

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private RateLimitingFinalitaService rateLimitingFinalitaService;

	@Autowired
	private StoricoStatiAssembler storicoStatiAssembler;

	@Override
	public ResponseEntity<Adesione> createAdesione(AdesioneCreate adesioneCreate) {
		try {
			return this.service.runTransaction( () -> {
				
				logger.info("PRE assembler toentity");
				
				this.logger.info("Invocazione in corso ...");
				this.authorization.authorizeCreate(adesioneCreate);

				AdesioneEntity entity = this.dettaglioAssembler.toEntity(adesioneCreate);

				logger.info("POST assembler toentity");

				logger.info("PRE authorization");

				this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.IDENTIFICATIVO));
				
				logger.info("POST authorization");
				
				checkReferenti(entity);

				logger.info("PRE existsBySoggettoServizioNonArchiviato");

				if(this.service.existsBySoggettoServizioNonArchiviato(entity, configurazione.getAdesione().getWorkflow().getStatoArchiviato())) {
					if(!entity.getServizio().isMultiAdesione()) {
						throw new ConflictException(ErrorCode.ADE_409, java.util.Map.of("soggetto", entity.getSoggetto().getNome(), "servizio", entity.getServizio().getNome(), "versione", entity.getServizio().getVersione().toString()));
					}
				}
				
				logger.info("POST existsBySoggettoServizioNonArchiviato");
				
				this.logger.debug("Autorizzazione completata con successo");     

				logger.info("PRE save entity");
				
				this.service.save(entity);
				
				logger.info("POST save entity");
				
				logger.info("PRE lstNotifiche");
				
				List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheCreazioneAdesione(entity);
				lstNotifiche.stream().forEach(n -> this.notificaService.save(n));

				logger.info("POST lstNotifiche");
				
				logger.info("PRE assembler tomodel");
				
				Adesione model = this.dettaglioAssembler.toModel(entity);
				this.logger.info("Invocazione completata con successo");
				
				logger.info("POST assembler tomodel");
				
				return ResponseEntity.ok(model);
			});
			
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
		
	}

	private AdesioneEntity findOne(UUID idAdesione) {
		return findOne(idAdesione, false);
	}

	/**
	 * Variante di {@link #findOne(UUID)} per le operazioni di sola consultazione (endpoint GET):
	 * l'amministratore dell'organizzazione di sessione può consultare anche le adesioni della
	 * propria organizzazione lato aderente, senza esserne referente o richiedente.
	 * Non va usata per le operazioni di scrittura: lato aderente l'amministratore non ha poteri
	 * di workflow (vedi AdesioneAuthorization.getRuoli).
	 */
	private AdesioneEntity findOneConsultazione(UUID idAdesione) {
		return findOne(idAdesione, true);
	}

	/**
	 * @param consultazione true per le operazioni di sola lettura: l'amministratore dell'organizzazione
	 *        di sessione vede anche le adesioni lato aderente. In ogni caso vede quelle ai servizi
	 *        di cui la sua organizzazione è titolare (lato erogatore), che può autorizzare.
	 */
	private AdesioneEntity findOne(UUID idAdesione, boolean consultazione) {

		UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
		
		if(utente == null) {
			throw new NotFoundException(ErrorCode.ADE_404, java.util.Map.of("idAdesione", idAdesione.toString()));
		}
		AdesioneSpecification aspec = new AdesioneSpecification();
		
		// Il coordinatore ha visibilita` su tutte le adesioni, come il gestore: e` coerente con
		// la lista adesioni (listAdesioni) e con i ruoli di workflow, dove il coordinatore assume
		// REFERENTE_SUPERIORE su qualsiasi adesione. Senza questo bypass riceve le comunicazioni
		// indirizzate al suo ruolo ma non puo` aprire l'adesione a cui si riferiscono.
		if(!this.coreAuthorization.isAdmin() && !this.coreAuthorization.isCoordinatore()) {
			aspec.setUtente(Optional.of(utente));
			Optional<Long> idOrganizzazioneAmministrata = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione();
			aspec.setIdOrganizzazioneAmministrataErogatrice(idOrganizzazioneAmministrata);
			if(consultazione) {
				aspec.setIdOrganizzazioneAmministrataAderente(idOrganizzazioneAmministrata);
			}
		}

		aspec.setIdAdesioni(List.of(idAdesione));

		return this.service.findOne(aspec).orElseThrow(() -> new NotFoundException(ErrorCode.ADE_404, Map.of("idAdesione", idAdesione.toString())));

	}
	
	@Override
	public ResponseEntity<AllegatoMessaggio> createAllegatoMessaggioAdesione(UUID idAdesione, UUID idMessaggio,
			AllegatoMessaggioCreate allegatoMessaggioCreate) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				AdesioneEntity adesione = findOne(idAdesione);
				
				MessaggioAdesioneEntity entity = this.service.findMessaggioAdesione(idAdesione.toString(), idMessaggio.toString())
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.NTF_404, Map.of("idNotifica", idMessaggio.toString())));

				this.authorization.authorizeModifica(adesione, Arrays.asList(ConfigurazioneClasseDato.COMUNICAZIONI));
				this.logger.debug("Autorizzazione completata con successo");     

				DocumentoEntity allegato = documentoAllegatoAssembler.toEntity(allegatoMessaggioCreate, coreAuthorization.getUtenteSessione());
				entity.getAllegati().add(allegato);
				this.service.save(entity);
				AllegatoMessaggio model = this.documentoAllegatoAssembler.toModel(allegato);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});


		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<ItemMessaggio> createMessaggioAdesione(UUID idAdesione, MessaggioAdesioneCreate messaggioCreate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");

				MessaggioAdesioneEntity messaggio = this.creaMessaggioAdesione(idAdesione, messaggioCreate);

				ItemMessaggio model = this.itemMessaggioAssembler.toModel(messaggio);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	/**
	 * Crea il messaggio e le relative notifiche. Va invocato all'interno di una transazione,
	 * condiviso tra createMessaggioAdesione e updateStatoMessaggioAdesione.
	 */
	private MessaggioAdesioneEntity creaMessaggioAdesione(UUID idAdesione, MessaggioAdesioneCreate messaggioCreate) {
		AdesioneEntity entity = findOne(idAdesione);

		this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COMUNICAZIONI));

		MessaggioAdesioneEntity messaggio = this.itemMessaggioAssembler.toEntity(messaggioCreate, entity);

		this.logger.debug("Autorizzazione completata con successo");

		this.service.save(messaggio);

		// Determina i target della comunicazione (multi-selezione)
		Set<TargetComunicazioneAdesioneEnum> target = messaggioCreate.getTarget().stream()
			.map(t -> TargetComunicazioneAdesioneEnum.valueOf(t.name()))
			.collect(Collectors.toSet());

		// Verifica che il target COORDINATORE sia usabile solo se abilitato
		if (target.contains(TargetComunicazioneAdesioneEnum.COORDINATORE) && !isCoordinatoreAbilitato()) {
			throw new BadRequestException(ErrorCode.UT_400_COORDINATORE_DISABLED);
		}

		boolean includiTecnici = messaggioCreate.isIncludiTecnici() != null ? messaggioCreate.isIncludiTecnici() : true;

		List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheMessaggioAdesione(messaggio, target, includiTecnici);
		lstNotifiche.stream().forEach(n -> this.notificaService.save(n));

		return messaggio;
	}

	@Override
	public ResponseEntity<Referente> createReferenteAdesione(UUID idAdesione, ReferenteCreate referente, Boolean force) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOne(idAdesione);

				// Lock esclusivo sull'adesione prima di navigare i referenti: serializza le richieste
				// concorrenti sulla stessa adesione, altrimenti due invocazioni sovrapposte (es. doppio
				// click sul salvataggio) leggono entrambe i referenti senza vedere l'insert dell'altra
				// e superano entrambe il controllo di duplicazione.
				this.service.lock(entity);

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.REFERENTI));
				}

				this.logger.debug("Autorizzazione completata con successo");

				ReferenteAdesioneEntity referenteEntity = referenteAssembler.toEntity(referente, entity);

				checkReferente(referenteEntity);

				this.service.save(referenteEntity);
				this.service.save(entity);
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.CREATED).build();
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Void> deleteAdesione(UUID idAdesione) {
		try {
			
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
				
				AdesioneEntity entity = findOne(idAdesione);
				// registro di audit: a cancellazione avvenuta l'adesione non e` piu` leggibile
				this.auditContesto.registraAdesione(entity, () -> this.authorization.getRuoliUtenteSessione(entity));
				
				this.authorization.authorizeDelete(entity);
				this.logger.debug("Autorizzazione completata con successo");     
	
				this.service.delete(entity);
				this.logger.info("Invocazione completata con successo");
	
				return ResponseEntity.ok().build();
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Void> deleteAllegatoMessaggioAdesione(UUID idAdesione, UUID idMessaggio, UUID idAllegato) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				findOne(idAdesione);
				this.logger.debug("Autorizzazione completata con successo");     
				MessaggioAdesioneEntity messaggio = this.service.findMessaggioAdesione(idAdesione.toString(), idMessaggio.toString())
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.NTF_404, Map.of("idNotifica", idMessaggio.toString())));

				DocumentoEntity allegato = messaggio.getAllegati().stream().filter(m -> m.getUuid().equals(idAllegato.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404));

				
				messaggio.getAllegati().remove(allegato);

				this.service.save(messaggio);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK).build();
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Void> deleteReferenteAdesione(UUID idAdesione, UUID idUtente,
			TipoReferenteEnum tipoReferente, Boolean force) {
		try {
			return this.service.runTransaction( () -> {
	
				this.logger.info("Invocazione in corso ...");     
	

				AdesioneEntity entity = findOne(idAdesione);

				List<ReferenteAdesioneEntity> entityLst = this.service.getReferenteAdesione(idAdesione, idUtente, this.referenteAssembler.toTipoReferente(tipoReferente));
				
				this.logger.debug("Autorizzazione completata con successo");     
	
				for(ReferenteAdesioneEntity rentity: entityLst) {
					this.service.deleteReferenteAdesione(rentity);
				}
				
				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.REFERENTI));
				}

				this.dettaglioAssembler.setUltimaModifica(entity);
				this.service.save(entity);
				
				this.logger.debug("Invocazione completata con successo");     
				return ResponseEntity.ok().build();
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Resource> downloadAllegatoMessaggioAdesione(UUID idAdesione, UUID idMessaggio,
			UUID idAllegato) {
		try {
			this.logger.info("Invocazione in corso ...");     
			this.logger.debug("Autorizzazione completata con successo");     

			return this.service.runTransaction( () -> {

				findOneConsultazione(idAdesione);

				MessaggioAdesioneEntity messaggio = this.service.findMessaggioAdesione(idAdesione.toString(), idMessaggio.toString())
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.NTF_404, Map.of("idNotifica", idMessaggio.toString())));
				DocumentoEntity allegato = messaggio.getAllegati().stream().filter(m -> m.getUuid().equals(idAllegato.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404));
				Resource resource = new ByteArrayResource(allegato.getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename="+allegato.getFilename())
						.body(resource);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> getAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

			this.logger.info("Invocazione in corso ...");    
			AdesioneEntity entity = findOneConsultazione(idAdesione);

			this.logger.debug("Autorizzazione completata con successo");     

			Adesione model = this.dettaglioAssembler.toModel(entity);

			this.logger.info("Invocazione completata con successo");

			return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Resource> exportAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ..."); 
				AdesioneEntity entity = findOneConsultazione(idAdesione);
				this.logger.debug("Autorizzazione completata con successo");     
				
				if(!this.configurazione.getAdesione().getStatiSchedaAdesione().contains(entity.getStato())) {
					throw new BadRequestException(ErrorCode.ADE_400_STATE, java.util.Map.of("stato", entity.getStato().toString()));
				}

				// Determina se mostrare richiedente, referenti e versione nel PDF
				// Se il valore è "enabled" o "onlypdf" (o null, che equivale al default "enabled"), mostra nel PDF
				// Se il valore è "disabled", non mostra
				boolean mostraRichiedente = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getAdesione().getMostraRichiedente());
				boolean mostraReferenti = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getAdesione().getMostraReferenti());
				boolean mostraVersione = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getAdesione().getMostraVersione());

				Resource resource;
				try {
					resource = new ByteArrayResource(this.adesioneBuilder.getSchedaAdesione(entity, mostraRichiedente, mostraReferenti, mostraVersione));
				} catch (Exception e) {
					this.logger.error("Errore nel recupero dell'eService: " + e.getMessage(), e);
					throw new InternalException(ErrorCode.SYS_500);
				}
				this.logger.info("Invocazione completata con successo");
				
				
				return ResponseEntity.status(HttpStatus.OK).header("Content-Disposition", "attachment; filename=adesione-"+entity.getIdAdesione()+".pdf").body(resource);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemErogazioneAdesione> listErogazioniCollaudoAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ..."); 
				
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				List<ItemErogazioneAdesione> content = entity.getErogazioni()
						.stream().filter(a -> a.getAmbiente().equals(AmbienteEnum.COLLAUDO))
						.map(a -> erogazioneItemAssembler.toModel(a))
						.collect(Collectors.toList());

				PagedModelItemErogazioneAdesione list = new PagedModelItemErogazioneAdesione();
				list.setContent(content);
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemErogazioneAdesione> listErogazioniProduzioneAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ..."); 
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				List<ItemErogazioneAdesione> content = entity.getErogazioni()
						.stream().filter(a -> a.getAmbiente().equals(AmbienteEnum.PRODUZIONE))
						.map(a -> erogazioneItemAssembler.toModel(a))
						.collect(Collectors.toList());

				PagedModelItemErogazioneAdesione list = new PagedModelItemErogazioneAdesione();
				list.setContent(content);
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemComunicazione> listComunicazioniAdesione(UUID idAdesione, Integer page,	Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");  
				
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				PagedModelItemComunicazione list = new PagedModelItemComunicazione();
				List<ItemComunicazione> content = new ArrayList<>();
				
				for(StatoAdesioneEntity stato: entity.getStati()) {
					ItemComunicazione itemStato = new ItemComunicazione();
					itemStato.setUuid(UUID.fromString(stato.getUuid()));
					itemStato.setTipo(TipoComunicazione.CAMBIO_STATO);
					itemStato.setAutore(itemUtenteAssembler.toModel(stato.getUtente()));
					itemStato.setData(stato.getData().toInstant().atOffset(ZoneOffset.UTC));
					itemStato.setStato(stato.getStato());
					itemStato.setOrigine(StoricoStatiAssembler.toOrigine(stato.getOrigine()));
					
					content.add(itemStato);
				}
				
				for(MessaggioAdesioneEntity messaggio: entity.getMessaggi()) {
					ItemComunicazione itemStato = new ItemComunicazione();
					itemStato.setUuid(UUID.fromString(messaggio.getUuid()));
					itemStato.setTipo(TipoComunicazione.MESSAGGIO);
					itemStato.setAutore(itemUtenteAssembler.toModel(messaggio.getUtente()));
					itemStato.setData(messaggio.getData().toInstant().atOffset(ZoneOffset.UTC));
					itemStato.setOggetto(messaggio.getOggetto());
					itemStato.setTesto(messaggio.getTesto());
					itemStato.setAllegati(documentoAllegatoAssembler.toCollectionModel(messaggio.getAllegati()).getContent().stream().collect(Collectors.toList()));
					
					content.add(itemStato);
				}
				
				Comparator<ItemComunicazione> c = new Comparator<ItemComunicazione>() {

					@Override
					public int compare(ItemComunicazione o1, ItemComunicazione o2) {
						return o1.getData().compareTo(o2.getData());
					}
				};
				
				
				list.setContent(content.stream().sorted(c).collect(Collectors.toList()));

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemStoricoStato> listStoricoStatiAdesione(UUID idAdesione, Integer page, Integer size) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");

				if(page < 0 || size < 1) {
					throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
				}

				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");

				// size+1 righe: l'ultima serve solo a ricavare lo stato precedente dell'ultimo cambio della pagina
				List<StoricoStatiAssembler.CambioStato> cambi = this.service.findStatiAdesione(entity, (long) page * size, (long) size + 1).stream()
						.map(s -> new StoricoStatiAssembler.CambioStato(s.getData(), s.getUtente(), s.getStato(), s.getOrigine()))
						.toList();
				long totaleCambi = this.service.countStatiAdesione(entity);
				StoricoStatiAssembler.CambioStato creazione = new StoricoStatiAssembler.CambioStato(entity.getDataCreazione(), entity.getRichiedente(),
						this.configurazione.getAdesione().getWorkflow().getStatoIniziale());

				PagedModelItemStoricoStato list = this.storicoStatiAssembler.toModel(cambi, totaleCambi, creazione, page, size);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemAdesione> listAdesioni(List<String> stato, UUID idSoggettoAderente, UUID idOrganizzazioneAderente, UUID idGruppo,
			UUID idDominio, UUID idServizio, String idLogico, UUID idAdesione, UUID idClient, UUID richiedente, Boolean inAttesa, List<RuoloReferenteEnum> ruoloReferente, Boolean dashboard, StatoConfigurazioneAutomaticaEnum statoConfigurazioneAutomatica, List<String> statoServizio, String q,  Integer page,
			Integer size, List<String> sort) {

		try {
			this.logger.info("Invocazione in corso ...");
			this.authorization.authorizeList();
			// Controllo se l'utente è anonimo
			boolean anounymous = this.coreAuthorization.isAnounymous();
			this.logger.debug("Autorizzazione completata con successo");

			return this.service.runTransaction( () -> {

				AdesioneSpecification specification = new AdesioneSpecification();
				specification.setStatoConfigurazione(Optional.ofNullable(statoConfigurazioneAutomatica).map(s -> {
					switch(s) {
					case FALLITA: return STATO_CONFIGURAZIONE.FALLITA;
					case IN_CODA: return STATO_CONFIGURAZIONE.IN_CODA;
					case KO: return STATO_CONFIGURAZIONE.KO;
					case OK: return STATO_CONFIGURAZIONE.OK;
					case RETRY: return STATO_CONFIGURAZIONE.RETRY;
					}
					return null;
				}));
				specification.setQ(Optional.ofNullable(q));
				specification.setGruppo(Optional.ofNullable(idGruppo));
				specification.setDominio(Optional.ofNullable(idDominio));
				specification.setClient(Optional.ofNullable(idClient));
				Optional.ofNullable(idAdesione)
					.ifPresent(a -> {
						specification.setIdAdesioni(Arrays.asList(a));
						});
				specification.setIdLogico(Optional.ofNullable(idLogico));
				specification.setIdSoggetto(Optional.ofNullable(idSoggettoAderente));
				specification.setIdOrganizzazione(Optional.ofNullable(idOrganizzazioneAderente));
				specification.setIdRichiedente(Optional.ofNullable(richiedente));
				specification.setIdServizio(Optional.ofNullable(idServizio));

				boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();

				if(!admin) {
					UtenteEntity utenteSessione = this.coreAuthorization.getUtenteSessione();
					specification.setUtente(Optional.of(utenteSessione));
					applicaVisibilitaAmministratoreOrganizzazione(specification);
					applicaFiltroOrganizzazioneSessione(specification);
				}

				specification.setStati(stato);
				specification.setStatiServizio(statoServizio);

				Specification<AdesioneEntity> realSpecification = null;

				if(ruoloReferente != null && !ruoloReferente.isEmpty()) {
					if(!anounymous) {
						UtenteEntity utenteRuolo = this.coreAuthorization.getUtenteSessione();
						Specification<AdesioneEntity> specRuoli = null;

						for(RuoloReferenteEnum r : ruoloReferente) {
							Specification<AdesioneEntity> specRuolo = null;
							switch(r) {
								case REFERENTE_DOMINIO:
									specRuolo = AdesioneSpecificationUtils.byReferenteDominioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE);
									break;
								case REFERENTE_TECNICO_DOMINIO:
									specRuolo = AdesioneSpecificationUtils.byReferenteDominioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE_TECNICO);
									break;
								case REFERENTE_SERVIZIO:
									specRuolo = AdesioneSpecificationUtils.byReferenteServizioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE);
									break;
								case REFERENTE_TECNICO_SERVIZIO:
									specRuolo = AdesioneSpecificationUtils.byReferenteServizioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE_TECNICO);
									break;
								case REFERENTE_ADESIONE:
									specRuolo = AdesioneSpecificationUtils.byReferenteAdesioneWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE);
									break;
								case REFERENTE_TECNICO_ADESIONE:
									specRuolo = AdesioneSpecificationUtils.byReferenteAdesioneWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE_TECNICO);
									break;
								case RICHIEDENTE_SERVIZIO:
									specRuolo = AdesioneSpecificationUtils.byRichiedenteServizio(utenteRuolo);
									break;
								case RICHIEDENTE_ADESIONE:
									specRuolo = AdesioneSpecificationUtils.byRichiedente(utenteRuolo);
									break;
								case AMMINISTRATORE_ORGANIZZAZIONE:
									// Adesioni dell'organizzazione di sessione, aderente o erogatrice
									// (stessa regola con cui ruoli_referente riporta il ruolo)
									specRuolo = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione()
											.map(idOrg -> AdesioneSpecificationUtils.byOrganizzazioneAderente(idOrg)
													.or(AdesioneSpecificationUtils.byOrganizzazioneErogatrice(idOrg)))
											.orElse(null);
									break;
								case AMMINISTRATORE_ORGANIZZAZIONE_EROGATRICE:
									// Solo il lato erogatore: adesioni ai servizi dell'organizzazione di sessione
									specRuolo = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione()
											.map(AdesioneSpecificationUtils::byOrganizzazioneErogatrice)
											.orElse(null);
									break;
								case AMMINISTRATORE_ORGANIZZAZIONE_ADERENTE:
									// Solo il lato aderente: adesioni dell'organizzazione di sessione
									specRuolo = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione()
											.map(AdesioneSpecificationUtils::byOrganizzazioneAderente)
											.orElse(null);
									break;
								default:
									break;
							}
							if(specRuolo != null) {
								specRuoli = (specRuoli == null) ? specRuolo : specRuoli.or(specRuolo);
							}
						}

						if(specRuoli != null) {
							realSpecification = specification.and(specRuoli);
						} else {
							realSpecification = specification.and((root, query, cb) -> cb.disjunction());
						}
					} else {
						throw new BadRequestException(ErrorCode.ADE_400_STATE, Map.of("stato", "richiesto ruolo utente per filtro"));
					}
				} else if(dashboard != null && dashboard) {
					if(!anounymous) {
						UtenteEntity utente = this.coreAuthorization.getUtenteSessione();

						// Clausola comune: ogni utente vede sempre in dashboard le PROPRIE adesioni
						// (di cui è referente) in stato di bozza (stato iniziale del workflow),
						// indipendentemente dal ruolo globale (gestore/coordinatore/referente).
						String statoBozza = this.configurazione.getAdesione().getWorkflow().getStatoIniziale();
						Specification<AdesioneEntity> specBozzaReferente = (statoBozza != null)
								? AdesioneSpecificationUtils.byReferenteAdesione(utente)
										.and(AdesioneSpecificationUtils.byStati(List.of(statoBozza)))
								: null;

						// Filtro per stati in base al ruolo
						Specification<AdesioneEntity> specRuolo = null;
						boolean vediTuttiGliStati = false;

						// Gestione dashboard in base al ruolo
						if(this.coreAuthorization.isAdmin()) {
							// Gestore: filtra per stati del ruolo "gestore"
							List<String> statiGestore = getStatiDashboardAdesione(ConfigurazioneRuolo.GESTORE);
							if(!statiGestore.isEmpty()) {
								specRuolo = AdesioneSpecificationUtils.byStati(statiGestore);
							} else {
								vediTuttiGliStati = true;
							}
						} else if(this.coreAuthorization.isCoordinatore()) {
							// Coordinatore: usa ruolo "referente_superiore"
							List<String> statiCoordinatore = getStatiDashboardAdesione(ConfigurazioneRuolo.REFERENTE_SUPERIORE);
							if(!statiCoordinatore.isEmpty()) {
								specRuolo = AdesioneSpecificationUtils.byStati(statiCoordinatore);
							} else {
								vediTuttiGliStati = true;
							}
						} else {
							// Altri utenti: verifica ruoli tramite getRuoliReferente
							Set<String> ruoliUtente = this.utenteService.getRuoliReferente(utente);

							List<String> statiReferenteSuperiore = getStatiDashboardAdesione(ConfigurazioneRuolo.REFERENTE_SUPERIORE);
							List<String> statiReferente = getStatiDashboardAdesione(ConfigurazioneRuolo.REFERENTE);

							// Se referente di dominio -> adesioni con servizi di quel dominio negli stati "referente_superiore"
							if(ruoliUtente.contains("REFERENTE_DOMINIO") && !statiReferenteSuperiore.isEmpty()) {
								specRuolo = AdesioneSpecificationUtils.byReferenteDominio(utente)
										.and(AdesioneSpecificationUtils.byStati(statiReferenteSuperiore));
							}

							// Se referente di servizio -> adesioni dove è referente del servizio negli stati "referente"
							if(ruoliUtente.contains("REFERENTE_SERVIZIO") && !statiReferente.isEmpty()) {
								Specification<AdesioneEntity> specRefServizio = AdesioneSpecificationUtils.byReferenteServizio(utente)
										.and(AdesioneSpecificationUtils.byStati(statiReferente));
								specRuolo = (specRuolo != null) ? specRuolo.or(specRefServizio) : specRefServizio;
							}

							// Se amministratore dell'organizzazione di sessione -> adesioni ai servizi di cui
							// l'organizzazione è titolare negli stati "referente_superiore", come il referente di dominio
							Optional<Long> idOrganizzazioneAmministrata = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione();
							if(idOrganizzazioneAmministrata.isPresent() && !statiReferenteSuperiore.isEmpty()) {
								Specification<AdesioneEntity> specAmmOrg = AdesioneSpecificationUtils.byOrganizzazioneErogatrice(idOrganizzazioneAmministrata.get())
										.and(AdesioneSpecificationUtils.byStati(statiReferenteSuperiore));
								specRuolo = (specRuolo != null) ? specRuolo.or(specAmmOrg) : specAmmOrg;
							}
						}

						if(vediTuttiGliStati) {
							// admin/coordinatore senza stati dashboard configurati: nessun filtro di stato
							realSpecification = specification;
						} else {
							// Unione tra il filtro del ruolo e le proprie adesioni in bozza
							Specification<AdesioneEntity> specDashboard = specRuolo;
							if(specBozzaReferente != null) {
								specDashboard = (specDashboard != null) ? specDashboard.or(specBozzaReferente) : specBozzaReferente;
							}
							if(specDashboard != null) {
								realSpecification = specification.and(specDashboard);
							} else {
								// Nessun ruolo rilevante e nessuna bozza: nessun risultato
								realSpecification = specification.and((root, query, cb) -> cb.disjunction());
							}
						}
					} else {
						throw new BadRequestException(ErrorCode.ADE_400_STATE, Map.of("stato", "richiesto utente autenticato per dashboard"));
					}
				} else {
					realSpecification = specification;
				}

				// In dashboard l'ordinamento di default è cronologico decrescente per data di creazione
				// (sempre valorizzata e portabile tra DB), resta sovrascrivibile da un sort esplicito.
				List<String> sortDefault = (dashboard != null && dashboard)
						? Arrays.asList("dataCreazione,desc")
						: Arrays.asList("searchTerms");
				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, sortDefault);

				Page<AdesioneEntity> findAll = this.service.findAll(
						realSpecification,
						pageable
						);

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				// Cache per-richiesta dell'ItemServizio condivisa tra tutte le adesioni della pagina:
				// adesioni sullo stesso servizio riusano l'ItemServizio gia` assemblato (incluso il dominio
				// dettagliato), evitando di ricostruirlo per ogni elemento.
				Map<String, ItemServizio> cacheServizi = new HashMap<>();
				PagedModel<ItemAdesione> lst = pagedResourceAssembler.toModel(findAll,
						(AdesioneEntity a) -> this.itemAssembler.toModel(a, cacheServizi), link);

				PagedModelItemAdesione list = new PagedModelItemAdesione();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));

				// Popola ruoli_referente per utenti autenticati
				if(!anounymous) {
					UtenteEntity utente = this.coreAuthorization.getUtenteSessione();

					// Calcola i set di domini, servizi e adesioni per cui l'utente è referente (e referente tecnico)
					Set<Long> dominiReferente = new HashSet<>();
					Set<Long> dominiReferenteTecnico = new HashSet<>();
					Set<Long> serviziReferente = new HashSet<>();
					Set<Long> serviziReferenteTecnico = new HashSet<>();
					Set<Long> adesioniReferente = new HashSet<>();
					Set<Long> adesioniReferenteTecnico = new HashSet<>();

					for(var ref : this.service.findReferentiDominioByUtente(utente)) {
						if(ref.getTipo() == TIPO_REFERENTE.REFERENTE) {
							dominiReferente.add(ref.getDominio().getId());
						} else if(ref.getTipo() == TIPO_REFERENTE.REFERENTE_TECNICO) {
							dominiReferenteTecnico.add(ref.getDominio().getId());
						}
					}
					for(var ref : this.service.findReferentiServizioByUtente(utente)) {
						if(ref.getTipo() == TIPO_REFERENTE.REFERENTE) {
							serviziReferente.add(ref.getServizio().getId());
						} else if(ref.getTipo() == TIPO_REFERENTE.REFERENTE_TECNICO) {
							serviziReferenteTecnico.add(ref.getServizio().getId());
						}
					}
					for(var ref : this.service.findReferentiAdesioneByUtente(utente)) {
						if(ref.getTipo() == TIPO_REFERENTE.REFERENTE) {
							adesioniReferente.add(ref.getAdesione().getId());
						} else if(ref.getTipo() == TIPO_REFERENTE.REFERENTE_TECNICO) {
							adesioniReferenteTecnico.add(ref.getAdesione().getId());
						}
					}

					// Pre-carica le associazioni utente-organizzazione via repository per evitare lazy loading
					List<UtenteOrganizzazioneEntity> utenteOrganizzazioni = this.organizzazioneService.findUtenteOrganizzazioniByUtente(utente);

					// Mappa per l'associazione adesione -> entity
					Map<String, AdesioneEntity> adesioneEntityMap = new HashMap<>();
					for(AdesioneEntity ae : findAll.getContent()) {
						adesioneEntityMap.put(ae.getIdAdesione(), ae);
					}

					// Aggiorna i ruoli_referente per ogni ItemAdesione
					for(ItemAdesione item : list.getContent()) {
						AdesioneEntity ae = adesioneEntityMap.get(item.getIdAdesione().toString());
						if(ae != null) {
							List<RuoloReferenteEnum> ruoli = calcolaRuoliReferenteAdesione(ae, utente, dominiReferente, dominiReferenteTecnico, serviziReferente, serviziReferenteTecnico, adesioniReferente, adesioniReferenteTecnico, utenteOrganizzazioni);
							item.setRuoliReferente(ruoli);
						}
					}
				}

				list.add(lst.getLinks());
				list.setPage(new PageMetadata().size((long)findAll.getSize()).number((long)findAll.getNumber()).totalElements(findAll.getTotalElements()).totalPages((long)findAll.getTotalPages()));

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);

			});
		} catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}

	}

	@Override
	public ResponseEntity<Resource> exportAdesioni(List<String> stato, UUID idSoggettoAderente, UUID idOrganizzazioneAderente, UUID idGruppo,
			UUID idDominio, UUID idServizio, String idLogico, UUID idClient, UUID richiedente, Boolean inAttesa,
			StatoConfigurazioneAutomaticaEnum statoConfigurazioneAutomatica, List<UUID> idAdesioni, List<String> statoServizio, String q) {
		try {
			this.logger.info("Invocazione in corso ...");
			this.authorization.authorizeList();
			this.logger.debug("Autorizzazione completata con successo");

			return this.service.runTransaction( () -> {

				AdesioneSpecification specification = new AdesioneSpecification();
				specification.setStatoConfigurazione(Optional.ofNullable(statoConfigurazioneAutomatica).map(s -> {
					switch(s) {
					case FALLITA: return STATO_CONFIGURAZIONE.FALLITA;
					case IN_CODA: return STATO_CONFIGURAZIONE.IN_CODA;
					case KO: return STATO_CONFIGURAZIONE.KO;
					case OK: return STATO_CONFIGURAZIONE.OK;
					case RETRY: return STATO_CONFIGURAZIONE.RETRY;
					}
					return null;
				}));
				specification.setQ(Optional.ofNullable(q));
				specification.setGruppo(Optional.ofNullable(idGruppo));
				specification.setDominio(Optional.ofNullable(idDominio));
				specification.setClient(Optional.ofNullable(idClient));

				if (idAdesioni != null && !idAdesioni.isEmpty()) {
					specification.setIdAdesioni(idAdesioni);
				}

				specification.setIdLogico(Optional.ofNullable(idLogico));
				specification.setIdSoggetto(Optional.ofNullable(idSoggettoAderente));
				specification.setIdOrganizzazione(Optional.ofNullable(idOrganizzazioneAderente));
				specification.setIdRichiedente(Optional.ofNullable(richiedente));
				specification.setIdServizio(Optional.ofNullable(idServizio));

				// Coordinatore e gestore possono esportare tutte le adesioni
				// I referenti possono esportare solo le adesioni dei propri servizi
				boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();
				boolean isWhiteListed = this.coreAuthorization.isWhiteListed();

				if(!admin && !isWhiteListed) {
					specification.setUtente(Optional.of(this.coreAuthorization.getUtenteSessione()));
					applicaVisibilitaAmministratoreOrganizzazione(specification);
					applicaFiltroOrganizzazioneSessione(specification);
				}

				specification.setStati(stato);
				specification.setStatiServizio(statoServizio);

				List<AdesioneEntity> findAll = this.service.findAll(
						specification,
						Pageable.unpaged()
						).toList();

				byte[] csv = this.adesioneCsvBuilder.getCSV(findAll);

				Resource resource = new ByteArrayResource(csv);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename=adesioni.csv")
						.body(resource);

			});
		} catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemClientAdesione> listClientCollaudoAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");  
				
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				List<ClientAdesioneEntity> lst = entity.getClient().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.COLLAUDO))
						.collect(Collectors.toList());
		        
				PagedModelItemClientAdesione list = new PagedModelItemClientAdesione();
				list.setContent(clientAdesioneItemAssembler.toCollectionModel(lst).getContent().stream().collect(Collectors.toList()));
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemClientAdesione> listClientProduzioneAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOneConsultazione(idAdesione);
				this.logger.debug("Autorizzazione completata con successo");     

				List<ClientAdesioneEntity> lst = entity.getClient().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.PRODUZIONE))
						.collect(Collectors.toList());
		        
		        
				PagedModelItemClientAdesione list = new PagedModelItemClientAdesione();
				list.setContent(clientAdesioneItemAssembler.toCollectionModel(lst).getContent().stream().collect(Collectors.toList()));
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemMessaggio> listMessaggiAdesione(UUID idAdesione, String q, Integer page,
			Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ..."); 
				
				findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				MessaggioAdesioneSpecification spec = new MessaggioAdesioneSpecification();
				spec.setQ(Optional.ofNullable(q));
				spec.setIdAdesione(Optional.of(idAdesione.toString()));
				
				
				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("data,desc"));
				
				Page<MessaggioAdesioneEntity> findAll = service.findAllMessaggiAdesione(spec, pageable);
				
				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				PagedModel<ItemMessaggio> lst = messaggioPagedResourceAssembler.toModel(findAll, this.itemMessaggioAssembler, link);

				PagedModelItemMessaggio list = new PagedModelItemMessaggio();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));
				list.add(lst.getLinks());
				list.setPage(new PageMetadata().size((long)findAll.getSize()).number((long)findAll.getNumber()).totalElements(findAll.getTotalElements()).totalPages((long)findAll.getTotalPages()));

				this.logger.info("Invocazione completata con successo");


				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelReferente> listReferentiAdesione(UUID idAdesione, String q,
			TipoReferenteEnum tipoReferente, Integer page,
			Integer size, List<String> sort) {
		try {
			
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
	
				findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     
	
				ReferenteAdesioneSpecification spec = new ReferenteAdesioneSpecification();
				spec.setQ(Optional.ofNullable(q));
				if(idAdesione!= null) {
					spec.setIdAdesione(Optional.of(idAdesione.toString()));
				}
				if(tipoReferente!= null) {
					spec.setTipoReferente(Optional.of(this.referenteAssembler.toTipoReferente(tipoReferente)));
				}
	
				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("id,desc"));
				
				Page<ReferenteAdesioneEntity> findAll = this.service.findAllReferentiAdesione(spec, pageable);
	
				CollectionModel<Referente> lst = this.referenteAssembler.toCollectionModel(findAll.getContent());
	
				PagedModelReferente list = new PagedModelReferente();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));
				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);

	
				list.add(link);
				list.setPage(new PageMetadata().size((long)findAll.getSize()).number((long)findAll.getNumber()).totalElements(findAll.getTotalElements()).totalPages((long)findAll.getTotalPages()));
	
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> updateAdesione(UUID idAdesione,
			AdesioneUpdate adesioneUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");  
				
				AdesioneEntity entity = findOne(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				List<ConfigurazioneClasseDato> lstClassiDato = new ArrayList<>();
				if(adesioneUpdate.getIdentificativo() != null) {
					lstClassiDato.add(ConfigurazioneClasseDato.IDENTIFICATIVO);
					this.dettaglioAssembler.toEntity(adesioneUpdate.getIdentificativo(), entity);
				}
				
//				if(adesioneUpdate.getCollaudo() != null) {
//					lstClassiDato.add(ConfigurazioneClasseDato.COLLAUDO);
////					if(!this.configurazione.getAdesione().getWorkflowProduzioneSenzaCollaudo().equals(WorkflowProduzioneSenzaCollaudoEnum.LINK_ALTRA_ADESIONE)) {
////						throw new BadRequestException("Workflow produzione senza collaudo: " + this.configurazione.getAdesione().getWorkflowProduzioneSenzaCollaudo() + " Expected: " +WorkflowProduzioneSenzaCollaudoEnum.LINK_ALTRA_ADESIONE);
////					}
//					this.dettaglioAssembler.toEntity(adesioneUpdate.getCollaudo(), entity);
//				}

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, lstClassiDato);
				}

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> saveClientCollaudoAdesione(UUID idAdesione, String profilo,
			AdesioneClientUpdate adesioneClientUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(adesioneClientUpdate, profilo, true, entity);
				
				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COLLAUDO));
				}
				
				this.logger.debug("Autorizzazione completata con successo");     

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> saveClientProduzioneAdesione(UUID idAdesione, String profilo,
			AdesioneClientUpdate adesioneClientUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     

				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(adesioneClientUpdate, profilo, false, entity);
				
				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.PRODUZIONE));
				}
				
				this.logger.debug("Autorizzazione completata con successo");     

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> saveErogazioneCollaudoAdesione(UUID idAdesione, UUID idErogazione,
			AdesioneErogazioneUpdate adesioneServerUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     

				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(adesioneServerUpdate, idErogazione, true, entity);

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COLLAUDO));
				}
				
				this.logger.debug("Autorizzazione completata con successo");     

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> saveErogazioneProduzioneAdesione(UUID idAdesione, UUID idErogazione,
			AdesioneErogazioneUpdate adesioneServerUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     

				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(adesioneServerUpdate, idErogazione, false, entity);

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.PRODUZIONE));
				}
				
				this.logger.debug("Autorizzazione completata con successo");     

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> updateStatoAdesione(UUID idAdesione, StatoUpdate statoUpdate, Boolean checkOnly) {
		try {
			// check_only: la transizione e` solo verificata, nessuna modifica (entita`, storico, notifiche) viene salvata
			return this.runTransaction(isCheckOnly(checkOnly), () -> {
				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = this.cambiaStatoAdesione(idAdesione, statoUpdate, checkOnly);

				Adesione model = this.dettaglioAssembler.toModel(entity);

				if(isCheckOnly(checkOnly)) {
					this.entityManager.detach(entity);
				}

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> updateStatoMessaggioAdesione(UUID idAdesione, StatoMessaggioAdesioneUpdate statoMessaggioAdesioneUpdate) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");

				// Cambio stato e messaggio nella stessa transazione: un errore su uno dei due annulla entrambi.
				// Il messaggio e` creato dopo il cambio stato, come invocando le due API in sequenza.
				AdesioneEntity entity = this.cambiaStatoAdesione(idAdesione, statoMessaggioAdesioneUpdate.getStato(), false);
				this.creaMessaggioAdesione(idAdesione, statoMessaggioAdesioneUpdate.getMessaggio());

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	/**
	 * Applica il cambio stato e, se non in checkOnly, salva l'adesione e le notifiche di cambio stato.
	 * Va invocato all'interno di una transazione, condiviso tra updateStatoAdesione e updateStatoMessaggioAdesione.
	 */
	private AdesioneEntity cambiaStatoAdesione(UUID idAdesione, StatoUpdate statoUpdate, Boolean checkOnly) {
		AdesioneEntity entity = findOne(idAdesione);

		this.logger.debug("Autorizzazione completata con successo");

		String statoIniziale = entity.getStato();
		String statoFinale = statoUpdate.getStato();

		this.authorization.authorizeCambioStato(entity, statoUpdate.getStato());
		this.authorization.authorizeUtenteCambioStato(entity, statoIniziale, statoFinale);
		this.dettaglioAssembler.toEntity(statoUpdate, entity);

		if(!isCheckOnly(checkOnly)) {
			this.service.save(entity);
			List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheCambioStatoAdesione(entity);
			lstNotifiche.stream().forEach(n -> this.notificaService.save(n));
		}

		return entity;
	}

	@Override
	public ResponseEntity<Adesione> retryConfigurazioneAutomaticaAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");
				this.coreAuthorization.requireAdmin();
				this.logger.debug("Autorizzazione completata con successo");

				AdesioneEntity entity = findOne(idAdesione);

				// L'operazione ha senso solo se l'adesione e' in uno degli stati "in configurazione automatica"
				Set<String> statiInConfigurazione = this.configurazione.getAdesione().getConfigurazioneAutomatica().stream()
						.map(ConfigurazioneAutomatica::getStatoInConfigurazione)
						.collect(Collectors.toSet());

				if(!statiInConfigurazione.contains(entity.getStato())) {
					throw new BadRequestException(ErrorCode.ADE_400_STATE, Map.of("stato", entity.getStato()));
				}

				// Ripristina le condizioni di selezione del batch di configurazione automatica
				entity.setStatoConfigurazione(null);
				entity.setTentativi(0);
				entity.setMessaggioConfigurazione(null);

				this.service.save(entity);

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Void> deleteMessaggioAdesione(UUID idAdesione, UUID idMessaggio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				findOne(idAdesione);
				
				MessaggioAdesioneEntity entity = this.service.findMessaggioAdesione(idAdesione.toString(), idMessaggio.toString())
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.NTF_404, Map.of("idNotifica", idMessaggio.toString())));

				this.logger.debug("Autorizzazione completata con successo");     

				this.service.delete(entity);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.noContent().build();
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<ItemMessaggio> updateMessaggioAdesione(UUID idAdesione, UUID idMessaggio,
			MessaggioUpdate messaggioUpdate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				findOne(idAdesione);

				MessaggioAdesioneEntity entity = this.service.findMessaggioAdesione(idAdesione.toString(), idMessaggio.toString())
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.NTF_404, Map.of("idNotifica", idMessaggio.toString())));

				this.logger.debug("Autorizzazione completata con successo");     

				this.itemMessaggioAssembler.toEntity(messaggioUpdate,entity);

				this.service.save(entity);
				ItemMessaggio model = this.itemMessaggioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Resource> downloadClientCProduzioneAdesione(UUID idAdesione, UUID idAllegato) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     
				DocumentoEntity allegato = null;
				
				for(ClientAdesioneEntity c: entity.getClient()) {
					if(c.getAmbiente().equals(AmbienteEnum.PRODUZIONE)) {
						for(EstensioneClientEntity e: c.getClient().getEstensioni()) {
							if(e.getDocumento()!=null && e.getDocumento().getUuid().equals(idAllegato.toString())) {
								allegato = e.getDocumento();
							}
						}
					}
				}
				
				if(allegato == null) {
					throw new NotFoundException(ErrorCode.DOC_404_ALLEGATO, java.util.Map.of("idAllegato", idAllegato.toString(), "idAdesione", idAdesione.toString()));
				}

				Resource resource = new ByteArrayResource(allegato.getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename="+allegato.getFilename())
						.body(resource);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Resource> downloadClientCollaudoAdesione(UUID idAdesione, UUID idAllegato) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");   
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     
				DocumentoEntity allegato = null;
				
				for(ClientAdesioneEntity c: entity.getClient()) {
					if(c.getAmbiente().equals(AmbienteEnum.COLLAUDO)) {
						for(EstensioneClientEntity e: c.getClient().getEstensioni()) {
							if(e.getDocumento()!=null && e.getDocumento().getUuid().equals(idAllegato.toString())) {
								allegato = e.getDocumento();
							}
						}
					}
				}

				if(allegato == null) {
					throw new NotFoundException(ErrorCode.DOC_404_ALLEGATO, java.util.Map.of("idAllegato", idAllegato.toString(), "idAdesione", idAdesione.toString()));
				}

				Resource resource = new ByteArrayResource(allegato.getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename="+allegato.getFilename())
						.body(resource);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> deleteClientCollaudoAdesione(UUID idAdesione, String profilo, Boolean force) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				AdesioneEntity entity = findOne(idAdesione);

				Optional<ClientAdesioneEntity> oEntity = entity.getClient().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.COLLAUDO) && c.getProfilo().equals(profilo))
						.findAny();

				if(oEntity.isPresent()) {
					entity.getClient().remove(oEntity.get());
					
					Grant grant = this.dettaglioAssembler.toGrant(entity);

					if(!isForce(force, grant.getRuoli())) {
						this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COLLAUDO));
					}
					this.logger.debug("Autorizzazione completata con successo");     
				} else {
					throw new BadRequestException(ErrorCode.CLT_404_PROFILE, java.util.Map.of("profilo", profilo.toString(), "idAdesione", idAdesione.toString()));
				}

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> deleteClientProduzioneAdesione(UUID idAdesione, String profilo, Boolean force) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOne(idAdesione);

				Optional<ClientAdesioneEntity> oEntity = entity.getClient().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.PRODUZIONE) && c.getProfilo().equals(profilo))
						.findAny();

				if(oEntity.isPresent()) {
					entity.getClient().remove(oEntity.get());
					Grant grant = this.dettaglioAssembler.toGrant(entity);

					if(!isForce(force, grant.getRuoli())) {
						this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.PRODUZIONE));
					}
					this.logger.debug("Autorizzazione completata con successo");     
				} else {
					throw new BadRequestException(ErrorCode.CLT_404_PROFILE, java.util.Map.of("profilo", profilo.toString(), "idAdesione", idAdesione.toString()));
				}

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> deleteErogazioneCollaudoAdesione(UUID idAdesione, UUID idErogazione, Boolean force) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOne(idAdesione);

				Optional<ErogazioneEntity> oEntity = entity.getErogazioni().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.COLLAUDO) && c.getApi().getIdApi().equals(idErogazione.toString()))
						.findAny();

				if(oEntity.isPresent()) {
					entity.getErogazioni().remove(oEntity.get());
					Grant grant = this.dettaglioAssembler.toGrant(entity);

					if(!isForce(force, grant.getRuoli())) {
						this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COLLAUDO));
					}
					this.logger.debug("Autorizzazione completata con successo");     
				} else {
					throw new BadRequestException(ErrorCode.API_404_EROGATION, java.util.Map.of("idErogazione", idErogazione.toString(), "idAdesione", idAdesione.toString()));
				}

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> deleteErogazioneProduzioneAdesione(UUID idAdesione, UUID idErogazione, Boolean force) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOne(idAdesione);

				Optional<ErogazioneEntity> oEntity = entity.getErogazioni().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.PRODUZIONE) && c.getApi().getIdApi().equals(idErogazione.toString()))
						.findAny();

				if(oEntity.isPresent()) {
					entity.getErogazioni().remove(oEntity.get());
					Grant grant = this.dettaglioAssembler.toGrant(entity);

					if(!isForce(force, grant.getRuoli())) {
						this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.PRODUZIONE));
					}
					this.logger.debug("Autorizzazione completata con successo");     
				} else {
					throw new BadRequestException(ErrorCode.API_404_EROGATION, java.util.Map.of("idErogazione", idErogazione.toString(), "idAdesione", idAdesione.toString()));
				}

				Adesione model = this.dettaglioAssembler.toModel(entity);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Grant> getGrantAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");    
				
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");     

				Grant grant = dettaglioAssembler.toGrant(entity);
				
				return ResponseEntity.ok(grant);
				
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemConfigurazioneAdesione> listConfigurazioniCollaudoAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");

				List<EstensioneAdesioneEntity> lst = entity.getEstensioni().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.COLLAUDO))
						.collect(Collectors.toList());

				PagedModelItemConfigurazioneAdesione list = new PagedModelItemConfigurazioneAdesione();

				list.setContent(this.dettaglioAssembler.toConfigurazioni(lst));
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemConfigurazioneAdesione> listConfigurazioniProduzioneAdesione(UUID idAdesione) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");

				List<EstensioneAdesioneEntity> lst = entity.getEstensioni().stream()
						.filter(c -> c.getAmbiente().equals(AmbienteEnum.PRODUZIONE))
						.collect(Collectors.toList());


				PagedModelItemConfigurazioneAdesione list = new PagedModelItemConfigurazioneAdesione();

				list.setContent(this.dettaglioAssembler.toConfigurazioni(lst));
				
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});

		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}
	@Override
	public ResponseEntity<Adesione> saveConfigurazioneCustomCollaudoAdesione(UUID idAdesione, DatiCustomAdesioneUpdate datiCustomUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(datiCustomUpdate, true, entity);
				
				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModificaProprietaCustom(datiCustomUpdate, entity);
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COLLAUDO));
				}
				this.logger.debug("Autorizzazione completata con successo");

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);
				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<Adesione> saveConfigurazioneCustomProduzioneAdesione(UUID idAdesione, DatiCustomAdesioneUpdate datiCustomUpdate, Boolean force) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOne(idAdesione);

				this.dettaglioAssembler.toEntity(datiCustomUpdate, false, entity);
				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.authorization.authorizeModificaProprietaCustom(datiCustomUpdate, entity);
					this.authorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.PRODUZIONE));
				}
				this.logger.debug("Autorizzazione completata con successo");

				this.service.save(entity);
				Adesione model = this.dettaglioAssembler.toModel(entity);
				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(model);

			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<RateLimitingAdesione> getRateLimitingCollaudoAdesione(UUID idAdesione) {
		return getRateLimitingAdesione(idAdesione, AmbienteEnum.COLLAUDO);
	}

	@Override
	public ResponseEntity<RateLimitingAdesione> getRateLimitingProduzioneAdesione(UUID idAdesione) {
		return getRateLimitingAdesione(idAdesione, AmbienteEnum.PRODUZIONE);
	}

	@Override
	public ResponseEntity<RateLimitingAdesione> updateRateLimitingCollaudoAdesione(UUID idAdesione, RateLimitingAdesione rateLimitingAdesione) {
		return updateRateLimitingAdesione(idAdesione, rateLimitingAdesione, AmbienteEnum.COLLAUDO);
	}

	@Override
	public ResponseEntity<RateLimitingAdesione> updateRateLimitingProduzioneAdesione(UUID idAdesione, RateLimitingAdesione rateLimitingAdesione) {
		return updateRateLimitingAdesione(idAdesione, rateLimitingAdesione, AmbienteEnum.PRODUZIONE);
	}

	@Override
	public ResponseEntity<RateLimitingVerifica> verificaRateLimitingCollaudoAdesione(UUID idAdesione) {
		return verificaRateLimitingAdesione(idAdesione, AmbienteEnum.COLLAUDO);
	}

	@Override
	public ResponseEntity<RateLimitingVerifica> verificaRateLimitingProduzioneAdesione(UUID idAdesione) {
		return verificaRateLimitingAdesione(idAdesione, AmbienteEnum.PRODUZIONE);
	}

	/** Verifica letta dal DB, da completare con le finalita` lette dalla PDND fuori dalla transazione. */
	private record VerificaRateLimiting(RateLimitingVerifica model, List<FinalitaAdesione> finalitaAdesione, List<FinalitaAssegnata> finalitaAssegnate) {}

	/**
	 * Verifica, per chi gestisce il servizio, se le quote dell'adesione rientrano nella quota totale
	 * residua e nelle finalita` PDND indicate: espone le quote impegnate dagli altri fruitori, quindi
	 * non e` aperta all'aderente.
	 */
	private ResponseEntity<RateLimitingVerifica> verificaRateLimitingAdesione(UUID idAdesione, AmbienteEnum ambiente) {
		try {
			VerificaRateLimiting verifica = this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOneConsultazione(idAdesione);
				this.rateLimitingService.authorizeGestioneServizio(entity.getServizio());

				this.logger.debug("Autorizzazione completata con successo");

				RateLimitingVerifica model = this.rateLimitingAssembler.toVerifica(entity, ambiente,
						this.rateLimitingService.getRateLimiting(entity, ambiente),
						this.rateLimitingService.getQuoteAssegnateAltreAdesioni(entity, ambiente));

				List<FinalitaAdesione> finalitaAdesione = this.rateLimitingFinalitaService.getFinalitaAdesione(entity, ambiente);
				return new VerificaRateLimiting(model, finalitaAdesione,
						finalitaAdesione.isEmpty() ? List.of() : this.rateLimitingFinalitaService.getFinalitaAssegnate(entity.getServizio(), ambiente));
			});

			RateLimitingVerifica model = verifica.model();
			if(this.rateLimitingFinalitaService.isAbilitata(ambiente)) {
				model.setFinalita(this.rateLimitingAssembler.toFinalitaAdesione(verifica.finalitaAdesione(),
						this.rateLimitingFinalitaService.leggiFinalita(ambiente, verifica.finalitaAssegnate(), verifica.finalitaAdesione())));
			}

			this.logger.info("Invocazione completata con successo");
			return ResponseEntity.ok(model);
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	private ResponseEntity<RateLimitingAdesione> getRateLimitingAdesione(UUID idAdesione, AmbienteEnum ambiente) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");

				RateLimitingAdesione model = this.rateLimitingAssembler.toModel(this.rateLimitingService.getRateLimiting(entity, ambiente));

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	private ResponseEntity<RateLimitingAdesione> updateRateLimitingAdesione(UUID idAdesione, RateLimitingAdesione rateLimitingAdesione, AmbienteEnum ambiente) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOne(idAdesione);

				this.rateLimitingService.authorizeModifica(entity, ambiente);
				this.logger.debug("Autorizzazione completata con successo");

				RateLimitingAdesione prima = this.rateLimitingAssembler.toModel(this.rateLimitingService.getRateLimiting(entity, ambiente));
				this.rateLimitingService.setRateLimiting(rateLimitingAdesione.getRateLimiting(), entity, ambiente);
				this.dettaglioAssembler.setUltimaModifica(entity);

				this.service.save(entity);
				RateLimitingAdesione model = this.rateLimitingAssembler.toModel(this.rateLimitingService.getRateLimiting(entity, ambiente));
				this.auditContesto.registraDettaglio("rate_limiting", "ambiente", ambiente.name(),
						"prima", prima.getRateLimiting(), "dopo", model.getRateLimiting());

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(model);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	private List<Ruolo> listRuoloForce = Arrays.asList(Ruolo.GESTORE);
	
	private boolean isForce(Boolean force, List<Ruolo> listRuoli) {
		

		boolean realForce = force != null && force;
		if(realForce) {
			if(!listRuoli.stream().anyMatch(r -> this.listRuoloForce.contains(r))) {
				throw new NotAuthorizedException(ErrorCode.AUT_403_ROLE, java.util.Map.of("ruoli", listRuoloForce.toString()));
			}
		}
		return realForce;
	}
	
	private boolean isCheckOnly(Boolean checkOnly) {
		return checkOnly != null && checkOnly;
	}

	/**
	 * In check_only la transazione e` annullata e le query non forzano il flush:
	 * le modifiche applicate per la verifica non arrivano al database.
	 */
	private <T> T runTransaction(boolean checkOnly, Supplier<T> supplier) {
		return checkOnly ? this.service.runTransactionSenzaModifiche(supplier) : this.service.runTransaction(supplier);
	}

	// Metodo per registrare un errore
    private boolean registraErrore(List<String> errorIds, Map<String, List<String>> errorMessages, AdesioneEntity entity, String errorMessage) {
    	this.entityManager.detach(entity);
    	
    	String id = entity.getIdLogico() != null ? entity.getIdLogico() : entity.getSoggetto().getNome() + " / " + entity.getServizio().getNome() + " v" +entity.getServizio().getVersione();
    	boolean isNewError = false;
        // Se l'ID non è ancora stato registrato, lo aggiungo alla lista
        if (!errorIds.contains(id)) {
            errorIds.add(id);
            isNewError = true;
        }
        List <String> lista = errorMessages.computeIfAbsent(id, k -> new ArrayList<>());
        // Aggiungo il messaggio di errore associato all'ID
        if(!lista.contains(errorMessage)) {
        	lista.add(errorMessage);
        }
          
        return isNewError;
    }

    // Metodo per ottenere la lista di errori di un ID
    private List<String> getErrorMessages(Map<String, List<String>> errorMessages, String id) {
        return errorMessages.getOrDefault(id, new ArrayList<>());
    }
    
	@Override
	public ResponseEntity<AdesioniCambioStatoResponse> updateStatoAdesioni(StatoUpdate statoUpdate,
		List<String> stato, UUID idSoggetto, UUID idOrganizzazione, UUID idGruppoPadre,
		UUID idDominio, UUID idServizio, String idLogico,
		UUID idClient, UUID richiedente, Boolean inAttesa,
		List<UUID> id, List<String> statoServizio, String q,
		Integer page, Integer size, List<String> sort) {
		try {

			return this.service.runTransaction( () -> {

				AdesioniCambioStatoResponse response = new AdesioniCambioStatoResponse();
				AtomicLong numeroOk = new AtomicLong(0);
				//List<String> numeroKo = new ArrayList<>();
				//AtomicLong numeroKo = new AtomicLong(0);
				//long numeroKo = 0;
				List<ErroreCambioStatoResponse> errori = new ArrayList<ErroreCambioStatoResponse>();

				this.logger.info("Invocazione in corso ...");     
				this.coreAuthorization.requireAdmin();
				this.logger.debug("Autorizzazione completata con successo");     

				AdesioneSpecification specification = new AdesioneSpecification();
				specification.setQ(Optional.ofNullable(q));
				specification.setGruppo(Optional.ofNullable(idGruppoPadre));
				specification.setDominio(Optional.ofNullable(idDominio));
				specification.setClient(Optional.ofNullable(idClient));
				specification.setIdAdesioni(id);
				specification.setIdLogico(Optional.ofNullable(idLogico));
				specification.setIdSoggetto(Optional.ofNullable(idSoggetto));
				specification.setIdOrganizzazione(Optional.ofNullable(idOrganizzazione));
				specification.setIdServizio(Optional.ofNullable(idServizio));
				specification.setIdRichiedente(Optional.ofNullable(richiedente));
				//specification.setStati(stato);
				//specification.setUtente(null);

				boolean admin = this.coreAuthorization.isAdmin();

				if(!admin) {
					specification.setUtente(Optional.of(this.coreAuthorization.getUtenteSessione()));
				}

				specification.setStati(stato);
				specification.setStatiServizio(statoServizio);

				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("searchTerms"));

				Page<AdesioneEntity> findAll = this.service.findAll(specification, pageable);

				List<ConfigurazioneAutomatica> lista = configurazione.getAdesione().getConfigurazioneAutomatica();

				List<AdesioneEntity> listAdesioniNonStatoIniziale = new ArrayList<AdesioneEntity>();
				//il ciclo seguente verifica lo stato_iniziale definito nel file configurazione
				/*
					"configurazione_automatica": [
				    {
				        "stato_iniziale": "autorizzato_collaudo",
				        "stato_in_configurazione": "in_configurazione_collaudo",
				        "stato_finale": "pubblicato_collaudo"
				        },
				        {
				        "stato_iniziale": "autorizzato_produzione",
				        "stato_in_configurazione": "in_configurazione_produzione",
				        "stato_finale": "pubblicato_produzione"
				        }
				        ]
				 */
				Set<String> statiIniziali = lista.stream().map(confAutomatica -> confAutomatica.getStatoIniziale()).collect(Collectors.toSet());
				
				findAll.stream().forEach(v->{
					if(!statiIniziali.contains(v.getStato())) {
						listAdesioniNonStatoIniziale.add(v);
					} 
				});
				
				List<String> errorIds = new ArrayList<>();
				Map<String, List<String>> errorMessages = new HashMap<>();

				if(!listAdesioniNonStatoIniziale.isEmpty()) {
					listAdesioniNonStatoIniziale.stream().forEach(v->{
						//ErroreCambioStatoResponse errore = new ErroreCambioStatoResponse();
						//errore.setIdAdesione(v.getIdAdesione());
						//errore.setMessaggio("Elemento non in uno degli stati stato_iniziale definiti in configurazione");
						//errori.add(errore);
						this.registraErrore(errorIds, errorMessages, v,"Elemento non in uno degli stati stato_iniziale definiti in configurazione");
					});
					//throw new BadRequestException("Uno o piu' elementi non sono in uno degli stati stato_iniziale definiti in configurazione");
				}

				findAll.stream().forEach(v->{
					try {
						//Se non dovessero esserci errori che riguardano l'adesione allora procedo al cambio di stato
						if(this.getErrorMessages(errorMessages, v.getIdAdesione()).isEmpty()) {
							// nel caso in cui non dovesse esserci un errore riguardo l'adesione incremento il numero di ok
							// e procedo al cambio di stato
							//if(!this.checkErrore(v.getIdAdesione())) {
								//numeroOk.incrementAndGet();
							//}

							String statoIniziale = v.getStato();
							String statoFinale = statoUpdate.getStato();

							this.authorization.authorizeCambioStato(v, statoUpdate.getStato());
							this.dettaglioAssembler.toEntity(statoUpdate, v);
							this.authorization.authorizeUtenteCambioStato(v, statoIniziale, statoFinale);


							this.service.save(v);

							List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheCambioStatoAdesione(v);
							lstNotifiche.stream().forEach(n -> this.notificaService.save(n));
							numeroOk.incrementAndGet();
						}
					} catch(UpdateEntitaComplessaNonValidaSemanticamenteException ex) {
						//ErroreCambioStatoResponse errore = new ErroreCambioStatoResponse();
						//errore.setIdAdesione(v.getIdAdesione());
						//errore.setMessaggio("Dati incompleti");
						//errori.add(errore);
						this.registraErrore(errorIds, errorMessages, v,"Dati incompleti");
					} catch(NotAuthorizedException ex) {
						//ErroreCambioStatoResponse errore = new ErroreCambioStatoResponse();
						//errore.setIdAdesione(v.getIdAdesione());
						//errore.setMessaggio("Utente non autorizzato");
						//errori.add(errore);
						this.registraErrore(errorIds, errorMessages, v,"Utente non autorizzato");
					} catch(BadRequestException ex) {
						// Le transizioni non ammesse dal workflow escono con 400 (Issue 457): restano un errore
						// della singola adesione e non interrompono il cambio stato delle altre
						if(ex.getErrorCode() != ErrorCode.WFL_400_TRANSITION && ex.getErrorCode() != ErrorCode.WFL_400_PROFILO) {
							throw ex;
						}
						this.registraErrore(errorIds, errorMessages, v,"Transizione di stato non consentita");
					} catch(ConflictException ex) {
						// Servizio non ancora in produzione (Issue 478): errore della singola adesione
						if(ex.getErrorCode() != ErrorCode.ADE_409_STATE_SERVICE_NOT_PRODUCTION) {
							throw ex;
						}
						this.registraErrore(errorIds, errorMessages, v,"Servizio non ancora pubblicato in produzione");
					}
				});
				response.setNumeroOk(numeroOk.get());
				//numeroKo = findAll.getSize()-numeroOk.get();
				long num = errorIds.size();
				response.setNumeroKo(num);

				if(!errorIds.isEmpty()) {
					for (String error : errorIds){
						ErroreCambioStatoResponse errore = new ErroreCambioStatoResponse();
						errore.setIdAdesione(error);
						errore.setMessaggi(this.getErrorMessages(errorMessages, error));
						errori.add(errore);
					}
				}
 
				response.setErrori(errori);

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(response);

			});
		} catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}

	}
	
	@Override
	public ResponseEntity<Resource> downloadAllegatoAdesione(UUID idAdesione, UUID idAllegato) {
		try {
			this.logger.info("Invocazione in corso ...");     
			this.logger.debug("Autorizzazione completata con successo");     

			return this.service.runTransaction( () -> {

				AdesioneEntity entity = findOneConsultazione(idAdesione);

				List<EstensioneAdesioneEntity> lst = entity.getEstensioni().stream()
						.filter(c -> c.getDocumento()!= null && c.getDocumento().getUuid().equals(idAllegato.toString()))
						.collect(Collectors.toList());

				if(lst.size() != 1) {
					throw new NotFoundException(ErrorCode.DOC_404_ALLEGATO, java.util.Map.of("idAllegato", idAllegato.toString(), "idAdesione", idAdesione.toString()));
				}

				DocumentoEntity allegato = lst.get(0).getDocumento();
				Resource resource = new ByteArrayResource(allegato.getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename="+allegato.getFilename())
						.body(resource);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<CheckDati> checkDatiAdesione(UUID idAdesione, String statoFinale) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				AdesioneEntity entity = findOneConsultazione(idAdesione);
				this.logger.debug("Autorizzazione completata con successo");     

				CheckDati checkDatiGenerale = new CheckDati();
				try {
					this.authorization.checkCampiObbligatori(entity, statoFinale);
					checkDatiGenerale.setEsito(OkKoEnum.OK);
				} catch(UpdateEntitaComplessaNonValidaSemanticamenteException e) {
					checkDatiGenerale.setEsito(OkKoEnum.KO);
					checkDatiGenerale.setErrori(e.getErrori());
				}

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(checkDatiGenerale);
			});
		}
		catch(RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " +e.getMessage(),e);
			throw e;
		}
		catch(Throwable e) {
			this.logger.error("Invocazione terminata con errore: " +e.getMessage(),e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	private List<String> getStatiDashboardAdesione(ConfigurazioneRuolo ruolo) {
		List<ConfigurazioneStatoDashboard> statiDashboard = this.configurazione.getAdesione().getWorkflow().getStatiDashboard();
		if (statiDashboard != null) {
			for (ConfigurazioneStatoDashboard sd : statiDashboard) {
				if (sd.getRuolo() != null && sd.getRuolo().equals(ruolo)) {
					return sd.getStati() != null ? sd.getStati() : new ArrayList<>();
				}
			}
		}
		return new ArrayList<>();
	}

	private List<RuoloReferenteEnum> calcolaRuoliReferenteAdesione(AdesioneEntity adesione, UtenteEntity utente,
			Set<Long> dominiReferente, Set<Long> dominiReferenteTecnico,
			Set<Long> serviziReferente, Set<Long> serviziReferenteTecnico,
			Set<Long> adesioniReferente, Set<Long> adesioniReferenteTecnico,
			List<UtenteOrganizzazioneEntity> utenteOrganizzazioni) {
		List<RuoloReferenteEnum> ruoli = new ArrayList<>();

		// Ruoli di dominio
		if (adesione.getServizio() != null && adesione.getServizio().getDominio() != null) {
			Long idDominio = adesione.getServizio().getDominio().getId();
			if (dominiReferente.contains(idDominio)) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_DOMINIO);
			}
			if (dominiReferenteTecnico.contains(idDominio)) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_TECNICO_DOMINIO);
			}
		}

		// Ruoli di servizio
		if (adesione.getServizio() != null) {
			if (serviziReferente.contains(adesione.getServizio().getId())) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_SERVIZIO);
			}
			if (serviziReferenteTecnico.contains(adesione.getServizio().getId())) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_TECNICO_SERVIZIO);
			}
			// Richiedente del servizio
			if (adesione.getServizio().getRichiedente() != null && adesione.getServizio().getRichiedente().getId().equals(utente.getId())) {
				ruoli.add(RuoloReferenteEnum.RICHIEDENTE_SERVIZIO);
			}
		}

		// Ruoli di adesione
		if (adesioniReferente.contains(adesione.getId())) {
			ruoli.add(RuoloReferenteEnum.REFERENTE_ADESIONE);
		}
		if (adesioniReferenteTecnico.contains(adesione.getId())) {
			ruoli.add(RuoloReferenteEnum.REFERENTE_TECNICO_ADESIONE);
		}

		// Richiedente dell'adesione
		if (adesione.getRichiedente() != null && adesione.getRichiedente().getId().equals(utente.getId())) {
			ruoli.add(RuoloReferenteEnum.RICHIEDENTE_ADESIONE);
		}

		// TODO [MULTI-ORG] Da chiarire: per un'adesione è corretto considerare il ruolo
		// dell'utente sia sull'organizzazione aderente sia su quella erogatrice?
		// Per ora aggiungiamo entrambi con deduplicazione, ma è un punto aperto da rivedere.
		aggiungiRuoloOrganizzazione(ruoli, utenteOrganizzazioni, getOrganizzazioneAderente(adesione));
		aggiungiRuoloOrganizzazione(ruoli, utenteOrganizzazioni, getOrganizzazioneErogatrice(adesione));

		return ruoli;
	}

	/**
	 * Organizzazione aderente: quella del soggetto dell'adesione (lato consumer).
	 */
	private org.govway.catalogo.core.orm.entity.OrganizzazioneEntity getOrganizzazioneAderente(AdesioneEntity adesione) {
		if (adesione.getSoggetto() == null) {
			return null;
		}
		return adesione.getSoggetto().getOrganizzazione();
	}

	/**
	 * Organizzazione erogatrice: quella del soggetto referente del dominio del servizio (lato provider).
	 */
	private org.govway.catalogo.core.orm.entity.OrganizzazioneEntity getOrganizzazioneErogatrice(AdesioneEntity adesione) {
		if (adesione.getServizio() == null || adesione.getServizio().getDominio() == null) {
			return null;
		}
		if (adesione.getServizio().getDominio().getSoggettoReferente() == null) {
			return null;
		}
		return adesione.getServizio().getDominio().getSoggettoReferente().getOrganizzazione();
	}

	/**
	 * Isolamento multi-organizzazione: la lista delle adesioni e` ristretta a quelle collegate
	 * all'organizzazione di sessione (header X-Organization-Context), come aderente o come
	 * erogatrice del servizio.
	 *
	 * Il chiamante applica il filtro solo agli utenti gia` soggetti al filtro per referenze:
	 * gestore e coordinatore hanno visibilita` globale e restano esclusi. Senza contesto di
	 * sessione (utente con piu` organizzazioni che non ne ha selezionata alcuna, oppure chiamata
	 * diretta all'API) il filtro non si applica.
	 */
	private void applicaFiltroOrganizzazioneSessione(AdesioneSpecification specification) {
		if(this.coreAuthorization.getOrganizationContext() == null
				|| !this.coreAuthorization.getOrganizationContext().hasOrganizzazione()) {
			return;
		}
		specification.setIdOrganizzazioneVisibilita(
				Optional.of(this.coreAuthorization.getOrganizationContext().getIdOrganizzazione()));
	}

	/**
	 * Visibilità in elenco dell'amministratore dell'organizzazione di sessione, anche senza
	 * esserne referente o richiedente: le adesioni della sua organizzazione (lato aderente)
	 * e quelle ai servizi di cui la sua organizzazione è titolare (lato erogatore).
	 */
	private void applicaVisibilitaAmministratoreOrganizzazione(AdesioneSpecification specification) {
		Optional<Long> idOrganizzazioneAmministrata = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione();
		specification.setIdOrganizzazioneAmministrataAderente(idOrganizzazioneAmministrata);
		specification.setIdOrganizzazioneAmministrataErogatrice(idOrganizzazioneAmministrata);
	}

	/**
	 * Aggiunge alla lista dei ruoli il ruolo per-organizzazione dell'utente sull'organizzazione
	 * indicata (se presente). Se l'utente non ha un'associazione con l'organizzazione, oppure
	 * l'associazione ha ruolo null (nessun ruolo / sola lettura), non aggiunge nulla.
	 * Evita duplicati se il ruolo è già presente nella lista.
	 */
	private void aggiungiRuoloOrganizzazione(List<RuoloReferenteEnum> ruoli,
			List<UtenteOrganizzazioneEntity> utenteOrganizzazioni,
			org.govway.catalogo.core.orm.entity.OrganizzazioneEntity organizzazione) {
		if (organizzazione == null || utenteOrganizzazioni == null) {
			return;
		}
		for (UtenteOrganizzazioneEntity assoc : utenteOrganizzazioni) {
			if (assoc.getOrganizzazione() != null
					&& assoc.getOrganizzazione().getId().equals(organizzazione.getId())) {
				var ruoloOrg = assoc.getRuoloOrganizzazione();
				if (ruoloOrg == null) {
					return; // Nessun ruolo = sola lettura
				}
				RuoloReferenteEnum mapped;
				switch (ruoloOrg) {
				case AMMINISTRATORE_ORGANIZZAZIONE:
					mapped = RuoloReferenteEnum.AMMINISTRATORE_ORGANIZZAZIONE;
					break;
				case OPERATORE_API:
					mapped = RuoloReferenteEnum.OPERATORE_API;
					break;
				default:
					return;
				}
				if (!ruoli.contains(mapped)) {
					ruoli.add(mapped);
				}
				return;
			}
		}
	}

	/**
	 * Verifica se il ruolo coordinatore è abilitato nella configurazione.
	 * Default: true (se non configurato, il ruolo è abilitato)
	 */
	private boolean isCoordinatoreAbilitato() {
		if (this.configurazione.getUtente() == null) {
			return true; // default: abilitato
		}
		Boolean abilitato = this.configurazione.getUtente().isCoordinatoreAbilitato();
		return abilitato == null || abilitato; // default: true
	}

	@Override
	public ResponseEntity<List<AdesioneDisclaimer>> getDisclaimersAdesione(UUID idAdesione, String languageCode) {
		try {
			return this.service.runTransaction(() -> {

				this.logger.info("Invocazione in corso ...");
				AdesioneEntity entity = findOneConsultazione(idAdesione);

				this.logger.debug("Autorizzazione completata con successo");

				List<AdesioneDisclaimer> disclaimers = this.disclaimerService.resolveDisclaimers(entity, languageCode);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(disclaimers);
			});

		} catch (RuntimeException e) {
			this.logger.error("Invocazione terminata con errore '4xx': " + e.getMessage(), e);
			throw e;
		} catch (Throwable e) {
			this.logger.error("Invocazione terminata con errore: " + e.getMessage(), e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	/**
	 * Valida che tutti i referenti di un'adesione (sia REFERENTE che REFERENTE_TECNICO) possano
	 * essere referenti per l'organizzazione del soggetto aderente. Gestori esentati.
	 */
	private void checkReferenti(AdesioneEntity adesione) {
		OrganizzazioneEntity organizzazione = adesione.getSoggetto().getOrganizzazione();
		adesione.getReferenti().forEach(r -> this.coreAuthorization.checkReferente(r.getReferente(), organizzazione));
	}

	/**
	 * Valida che il singolo referente (REFERENTE o REFERENTE_TECNICO) possa essere referente per
	 * l'organizzazione del soggetto aderente. Gestori esentati.
	 */
	private void checkReferente(ReferenteAdesioneEntity referenteEntity) {
		this.coreAuthorization.checkReferente(referenteEntity.getReferente(), referenteEntity.getAdesione().getSoggetto().getOrganizzazione());
	}

}
