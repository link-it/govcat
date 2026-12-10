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

import java.text.SimpleDateFormat;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;

import org.govway.catalogo.ApiV1Controller;
import org.govway.catalogo.ImageUtils;
import org.govway.catalogo.assembler.AllegatoServizioAssembler;
import org.govway.catalogo.assembler.CategoriaServizioItemAssembler;
import org.govway.catalogo.assembler.DocumentoAllegatoAssembler;
import org.govway.catalogo.assembler.GruppoItemAssembler;
import org.govway.catalogo.assembler.ItemMessaggioServizioAssembler;
import org.govway.catalogo.assembler.OrganizzazioneItemAssembler;
import org.govway.catalogo.assembler.RateLimitingAssembler;
import org.govway.catalogo.assembler.ReferenteServizioAssembler;
import org.govway.catalogo.assembler.ServizioDettaglioAssembler;
import org.govway.catalogo.assembler.ServizioGruppoItemAssembler;
import org.govway.catalogo.assembler.ServizioItemAssembler;
import org.govway.catalogo.assembler.SoggettoItemAssembler;
import org.govway.catalogo.assembler.StoricoStatiAssembler;
import org.govway.catalogo.assembler.UtenteItemAssembler;
import org.govway.catalogo.audit.AuditContesto;
import org.govway.catalogo.authorization.AbstractServizioAuthorization;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.authorization.PackageAuthorization;
import org.govway.catalogo.authorization.ServizioAuthorization;
import org.govway.catalogo.controllers.csv.ServizioBuilder;
import org.govway.catalogo.core.business.utils.EServiceBuilder;
import org.govway.catalogo.core.business.utils.NotificheUtils;
import org.govway.catalogo.core.business.utils.TargetComunicazioneServizioEnum;
import org.govway.catalogo.core.dao.specifications.AllegatoServizioSpecification;
import org.govway.catalogo.core.dao.specifications.FiltroArchiviati;
import org.govway.catalogo.core.dao.specifications.MessaggioServizioSpecification;
import org.govway.catalogo.core.dao.specifications.OrganizzazioneSpecification;
import org.govway.catalogo.core.dao.specifications.PackageServizioSpecification;
import org.govway.catalogo.core.dao.specifications.ReferenteServizioSpecification;
import org.govway.catalogo.core.dao.specifications.ServizioGruppoSpecification;
import org.govway.catalogo.core.dao.specifications.ServizioSpecification;
import org.govway.catalogo.core.dao.specifications.ServizioSpecification.TipoMieiServizi;
import org.govway.catalogo.core.dao.specifications.ServizioSpecificationUtils;
import org.govway.catalogo.core.dao.specifications.TagSpecification;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AllegatoServizioEntity;
import org.govway.catalogo.core.orm.entity.AllegatoServizioEntity.VISIBILITA;
import org.govway.catalogo.core.orm.entity.CategoriaEntity;
import org.govway.catalogo.core.orm.entity.DocumentoEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.GruppoEntity;
import org.govway.catalogo.core.orm.entity.MessaggioServizioEntity;
import org.govway.catalogo.core.orm.entity.NotificaEntity;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.PackageServizioEntity;
import org.govway.catalogo.core.orm.entity.ReferenteServizioEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.ServizioGruppoEntity;
import org.govway.catalogo.core.orm.entity.ServizioGruppoEntity.TipoServizioGruppoEnum;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.StatoServizioEntity;
import org.govway.catalogo.core.orm.entity.TIPO_REFERENTE;
import org.govway.catalogo.core.orm.entity.TagEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.orm.entity.UtenteOrganizzazioneEntity;
import org.govway.catalogo.core.services.DominioService;
import org.govway.catalogo.core.services.GruppoService;
import org.govway.catalogo.core.services.NotificaService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.core.services.ServizioService.MotivoNonEliminabile;
import org.govway.catalogo.core.services.TagService;
import org.govway.catalogo.core.services.TassonomiaService;
import org.govway.catalogo.core.services.UtenteService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.exception.RichiestaNonValidaSemanticamenteException;
import org.govway.catalogo.exception.UpdateEntitaComplessaNonValidaSemanticamenteException;
import org.govway.catalogo.services.ApiUnivocitaService;
import org.govway.catalogo.services.SoggettoApiService;
import org.govway.catalogo.services.DisclaimerService;
import org.govway.catalogo.services.RateLimitingFinalitaService;
import org.govway.catalogo.services.RateLimitingFinalitaService.Finalita;
import org.govway.catalogo.services.RateLimitingFinalitaService.FinalitaAdesione;
import org.govway.catalogo.services.RateLimitingFinalitaService.FinalitaAssegnata;
import org.govway.catalogo.services.RateLimitingService;
import org.govway.catalogo.servlets.api.ServiziApi;
import org.govway.catalogo.servlets.model.Allegato;
import org.govway.catalogo.servlets.model.AllegatoItemCreate;
import org.govway.catalogo.servlets.model.AllegatoMessaggio;
import org.govway.catalogo.servlets.model.AllegatoMessaggioCreate;
import org.govway.catalogo.servlets.model.AllegatoUpdate;
import org.govway.catalogo.servlets.model.CategorieCreate;
import org.govway.catalogo.servlets.model.CheckDati;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneCambioStato;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.ConfigurazioneRuolo;
import org.govway.catalogo.servlets.model.ConfigurazioneStatoDashboard;
import org.govway.catalogo.servlets.model.RuoloReferenteEnum;
import org.govway.catalogo.servlets.model.FiltroArchiviatiEnum;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.GrantType;
import org.govway.catalogo.servlets.model.ItemCategoriaServizio;
import org.govway.catalogo.servlets.model.ItemComunicazione;
import org.govway.catalogo.servlets.model.ItemGruppo;
import org.govway.catalogo.servlets.model.ItemMessaggio;
import org.govway.catalogo.servlets.model.ItemOrganizzazione;
import org.govway.catalogo.servlets.model.ItemServizio;
import org.govway.catalogo.servlets.model.ItemServizioGruppo;
import org.govway.catalogo.servlets.model.ListItemCategoria;
import org.govway.catalogo.servlets.model.ListItemGruppo;
import org.govway.catalogo.servlets.model.ListItemSoggetto;
import org.govway.catalogo.servlets.model.MessaggioCreate;
import org.govway.catalogo.servlets.model.MessaggioUpdate;
import org.govway.catalogo.servlets.model.OkKoEnum;
import org.govway.catalogo.servlets.model.PageMetadata;
import org.govway.catalogo.servlets.model.PagedModelItemRateLimitingFruitore;
import org.govway.catalogo.servlets.model.RateLimitingServizio;
import org.govway.catalogo.servlets.model.PagedModelAllegato;
import org.govway.catalogo.servlets.model.PagedModelComponente;
import org.govway.catalogo.servlets.model.PagedModelItemComunicazione;
import org.govway.catalogo.servlets.model.PagedModelItemMessaggio;
import org.govway.catalogo.servlets.model.PagedModelItemOrganizzazione;
import org.govway.catalogo.servlets.model.PagedModelItemServizio;
import org.govway.catalogo.servlets.model.PagedModelItemStoricoStato;
import org.govway.catalogo.servlets.model.PagedModelItemServizioGruppo;
import org.govway.catalogo.servlets.model.PagedModelReferente;
import org.govway.catalogo.servlets.model.Referente;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.Servizio;
import org.govway.catalogo.servlets.model.ServizioCreate;
import org.govway.catalogo.servlets.model.ServizioDisclaimer;
import org.govway.catalogo.servlets.model.ServizioUpdate;
import org.govway.catalogo.servlets.model.StatoMessaggioServizioUpdate;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.TipoComunicazione;
import org.govway.catalogo.servlets.model.TipoReferenteEnum;
import org.govway.catalogo.servlets.model.TipoServizio;
import org.govway.catalogo.servlets.model.TipologiaAllegatoEnum;
import org.govway.catalogo.servlets.model.VisibilitaAllegatoEnum;
import org.govway.catalogo.servlets.model.VisibilitaRichiedenteReferentiEnum;
import org.govway.catalogo.servlets.model.VisibilitaServizioEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Order;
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
public class ServiziController implements ServiziApi {

	/**
	 * Stato archiviato assunto quando il workflow non lo dichiara: e` il valore che le
	 * Specification usavano cablato prima che diventasse un parametro.
	 */
	private static final String STATO_ARCHIVIATO_DEFAULT = "archiviato";

	private Logger logger = LoggerFactory.getLogger(ServiziController.class);
	
	@Autowired
	private ServizioService service;

	@Autowired
	private GruppoService gruppoService;

	@Autowired
	private DominioService dominioService;

	@Autowired
	private EServiceBuilder serviceBuilder;

	@Autowired
	private TagService tagService;

	@Autowired
	private PagedResourcesAssembler<ServizioEntity> pagedResourceAssembler;

	@Autowired
	private PagedResourcesAssembler<ServizioGruppoEntity> pagedResourceServizioGruppoAssembler;

	@Autowired
	private PagedResourcesAssembler<OrganizzazioneEntity> pagedResourceOrganizzazioneAssembler;

	@Autowired
	private PagedResourcesAssembler<MessaggioServizioEntity> messaggioPagedResourceAssembler;

	@Autowired
	private PagedResourcesAssembler<AllegatoServizioEntity> allegatoPagedResourceAssembler;

	@Autowired
	private UtenteItemAssembler itemUtenteAssembler;

	@Autowired
	private GruppoItemAssembler itemGruppoAssembler;

	@Autowired
	private OrganizzazioneItemAssembler itemOrganizzazioneAssembler;

	@Autowired
	private OrganizzazioneService organizzazioneService;

	@Autowired
	private ItemMessaggioServizioAssembler itemMessaggioAssembler;

	@Autowired
	private ReferenteServizioAssembler referenteAssembler;

	@Autowired
	private DocumentoAllegatoAssembler documentoAllegatoAssembler;

	@Autowired
	private CategoriaServizioItemAssembler categoriaServizioItemAssembler;

	@Autowired
	private ServizioDettaglioAssembler dettaglioAssembler;

	@Autowired
	private ServizioItemAssembler itemAssembler;   

	@Autowired
	private ServizioGruppoItemAssembler itemServizioGruppoAssembler;   

	@Autowired
	private AllegatoServizioAssembler allegatoAssembler;

	@Autowired
	private ServizioAuthorization servizioAuthorization;   

	@Autowired
	private AuditContesto auditContesto;

	@Autowired
	private PackageAuthorization packageAuthorization;   

	@Autowired
	private ServizioBuilder servizioBuilder;   

	@Autowired
	private CoreAuthorization coreAuthorization;   

	@Autowired
	private Configurazione configurazione;   

	@Autowired
	private NotificheUtils notificheUtils;   

	@Autowired
	private NotificaService notificaService;   

	@Autowired
	private TassonomiaService tassonomiaService;

	@Autowired
	private UtenteService utenteService;

	@Autowired
	private EntityManager entityManager;   

	@Autowired
	private DisclaimerService disclaimerService;

	@Autowired
	private RateLimitingService rateLimitingService;

	@Autowired
	private ApiUnivocitaService apiUnivocitaService;

	@Autowired
	private SoggettoApiService soggettoApiService;

	@Autowired
	private SoggettoItemAssembler soggettoItemAssembler;

	@Autowired
	private RateLimitingAssembler rateLimitingAssembler;

	@Autowired
	private RateLimitingFinalitaService rateLimitingFinalitaService;

	@Autowired
	private StoricoStatiAssembler storicoStatiAssembler;

	private AbstractServizioAuthorization getServizioAuthorization(ServizioEntity entity) {
		if(entity.is_package()) {
			return this.packageAuthorization;
		} else {
			return this.servizioAuthorization;
		}
	}
	
	@Override
	public ResponseEntity<List<Allegato>> createAllegatoServizio(UUID idServizio, List<AllegatoItemCreate> allegatoCreate) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				ServizioEntity entity = this.findOne(idServizio);
				
				Set<ConfigurazioneClasseDato> confS = new HashSet<>();
				for(AllegatoItemCreate allegato: allegatoCreate) {
					confS.add(allegato.getTipologia().equals(TipologiaAllegatoEnum.GENERICO) ? ConfigurazioneClasseDato.GENERICO : ConfigurazioneClasseDato.SPECIFICA);
				}

				this.getServizioAuthorization(entity).authorizeModifica(entity, confS.stream().collect(Collectors.toList()));
				this.logger.debug("Autorizzazione completata con successo");     


				List<Allegato> allegatoLst = new ArrayList<>();

				Set<String> keys = new HashSet<>();

				for(AllegatoItemCreate allegato: allegatoCreate) {
					if(!this.configurazione.getServizio().getVisibilitaAllegatiConsentite().contains(allegato.getVisibilita())) {
						throw new BadRequestException(ErrorCode.SRV_400_INVALID);
					}
					
					AllegatoServizioEntity allEntity = this.allegatoAssembler.toEntity(allegato, entity);
					String key = allEntity.getDocumento().getFilename()+ "_" + allEntity.getTipologia();
					String keyString = "Nome: " + allEntity.getDocumento().getFilename()+ " di tipo: " + allegato.getTipologia();
					
					if(keys.contains(key)) {
						throw new BadRequestException(ErrorCode.SRV_400_DUPLICATE, Map.of("allegato", keyString));
					}

					keys.add(key);

					if(entity.getAllegati().stream().anyMatch(a-> key.equals(a.getDocumento().getFilename()+ "_" + a.getTipologia()))) {
						throw new BadRequestException(ErrorCode.SRV_400_DUPLICATE, Map.of("allegato", keyString));
					}

					this.service.save(allEntity);
					allegatoLst.add(this.allegatoAssembler.toModel(allEntity));
				}

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.status(HttpStatus.OK)
						.body(allegatoLst);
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
	public ResponseEntity<Referente> createReferenteServizio(UUID idServizio, Boolean forceParam, ReferenteCreate referente) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				ServizioEntity entity = this.findOne(idServizio);

				// Lock esclusivo sul servizio prima di navigare i referenti: serializza le richieste
				// concorrenti sullo stesso servizio, altrimenti due invocazioni sovrapposte (es. doppio
				// click sul salvataggio) leggono entrambe i referenti senza vedere l'insert dell'altra
				// e superano entrambe il controllo di duplicazione.
				this.service.lock(entity);

				// L'autorizzazione a modificare i referenti precede i controlli sul referente (utente,
				// duplicato): chi non ha ruolo sul servizio riceve 403 e non SRV.409.REFERENT (Issue 457).
				// Il grant dipende solo dai ruoli dell'utente sul servizio, non dal referente da aggiungere.
				Grant grant = this.dettaglioAssembler.toGrant(entity);
				boolean force = isForce(forceParam, grant.getRuoli());
				if(!force) {
					this.getServizioAuthorization(entity).authorizeModificaDati(entity, Arrays.asList(ConfigurazioneClasseDato.REFERENTI));
				}

				ReferenteServizioEntity referenteEntity = referenteAssembler.toEntity(referente, entity);
				
				checkReferente(referenteEntity);
				
				entity.getReferenti().add(referenteEntity);

				if(!force) {
					this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.REFERENTI));
				}
				this.logger.debug("Autorizzazione completata con successo");     

				this.service.save(referenteEntity);
				this.service.save(entity);

				Referente model = this.referenteAssembler.toModel(referenteEntity);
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
				throw new NotAuthorizedException(ErrorCode.AUT_403);
			}
		}
		return realForce;
	}
	
	/**
	 * In creazione: i referenti indicati nella richiesta devono poter essere referenti del servizio.
	 */
	private void checkReferenti(ServizioEntity servizioEntity) {
		CoreAuthorization.getOrganizzazioneReferenti(servizioEntity).ifPresent(organizzazione ->
			servizioEntity.getReferenti().forEach(r -> this.coreAuthorization.checkReferente(r.getReferente(), organizzazione)));
	}

	/**
	 * In modifica i referenti gia` presenti si verificano solo se il servizio passa sotto un'altra
	 * organizzazione (spostamento su un dominio di un'altra organizzazione, o da fruizione a
	 * erogazione): le altre modifiche non toccano i referenti e non vanno bloccate da un referente
	 * che nel frattempo ha perso il ruolo nell'organizzazione (Issue 473).
	 */
	private void checkReferentiCambioOrganizzazione(ServizioEntity servizioEntity, OrganizzazioneEntity organizzazionePrecedente) {
		CoreAuthorization.getOrganizzazioneReferenti(servizioEntity)
			.filter(organizzazione -> organizzazionePrecedente == null || !organizzazionePrecedente.getId().equals(organizzazione.getId()))
			.ifPresent(organizzazione -> this.coreAuthorization.checkReferentiNuovaOrganizzazione(
					servizioEntity.getReferenti().stream().map(ReferenteServizioEntity::getReferente).toList(), organizzazione));
	}

	private void checkReferente(ReferenteServizioEntity referenteEntity) {

		if(referenteEntity.getServizio().is_package()) {
			for(PackageServizioEntity componente: referenteEntity.getServizio().getComponenti()) {
				if(!componente.getServizio().getReferenti().stream().filter(r -> r.getReferente().equals(referenteEntity.getReferente())).findAny().isPresent()) {
					throw new NotAuthorizedException(ErrorCode.AUT_401_TOKEN);
				}
			}
		}

		CoreAuthorization.getOrganizzazioneReferenti(referenteEntity.getServizio())
			.ifPresent(organizzazione -> this.coreAuthorization.checkReferente(referenteEntity.getReferente(), organizzazione));
	}


	@Override
	public ResponseEntity<AllegatoMessaggio> createAllegatoMessaggioServizio(UUID idServizio, UUID idMessaggio,
			AllegatoMessaggioCreate allegatoCreate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");   
				
				this.findOne(idServizio);
				MessaggioServizioEntity entity = this.service.findMessaggioServizio(idServizio, idMessaggio)
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_MESSAGGIO, Map.of("idMessaggio", idMessaggio.toString())));
				

				this.servizioAuthorization.authorizeModifica(entity.getServizio(), Arrays.asList(ConfigurazioneClasseDato.COMUNICAZIONI));
				this.logger.debug("Autorizzazione completata con successo");     

				DocumentoEntity allegato = documentoAllegatoAssembler.toEntity(allegatoCreate, coreAuthorization.getUtenteSessione());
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
	public ResponseEntity<ItemMessaggio> createMessaggioServizio(UUID idServizio, MessaggioCreate messaggioCreate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");

				MessaggioServizioEntity messaggio = this.creaMessaggioServizio(idServizio, messaggioCreate);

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
	 * condiviso tra createMessaggioServizio e updateStatoMessaggioServizio.
	 */
	private MessaggioServizioEntity creaMessaggioServizio(UUID idServizio, MessaggioCreate messaggioCreate) {
		ServizioEntity entity = this.service.find(idServizio)
				.orElseThrow(() -> new NotFoundException(ErrorCode.SRV_404, Map.of("idServizio", idServizio.toString())));


		this.servizioAuthorization.authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.COMUNICAZIONI));

		this.logger.debug("Autorizzazione completata con successo");

		MessaggioServizioEntity messaggio = this.itemMessaggioAssembler.toEntity(messaggioCreate, entity);

		this.service.save(messaggio);

		// Determina i target della comunicazione (multi-selezione)
		Set<TargetComunicazioneServizioEnum> target = messaggioCreate.getTarget().stream()
			.map(t -> TargetComunicazioneServizioEnum.valueOf(t.name()))
			.collect(Collectors.toSet());

		// Verifica che il target COORDINATORE sia usabile solo se abilitato
		if (target.contains(TargetComunicazioneServizioEnum.COORDINATORE) && !isCoordinatoreAbilitato()) {
			throw new BadRequestException(ErrorCode.UT_400_COORDINATORE_DISABLED);
		}

		boolean includiTecnici = messaggioCreate.isIncludiTecnici() != null ? messaggioCreate.isIncludiTecnici() : true;

		List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheMessaggioServizio(messaggio, target, includiTecnici);
		lstNotifiche.stream().forEach(n -> this.notificaService.save(n));

		return messaggio;
	}

	@Override
	public ResponseEntity<Servizio> createServizio(ServizioCreate servizioCreate) {
		try {

			// Valida e processa l'immagine se presente
			if (servizioCreate.getImmagine() != null) {
				servizioCreate.setImmagine(ImageUtils.validateAndProcessImage(
						servizioCreate.getImmagine(),
						this.configurazione.getServizio().getMaxImageSize()));
			}

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				// L'autorizzazione alla creazione precede la validazione dei dati: chi non puo` creare
				// servizi riceve 403 e non gli errori sul contenuto della richiesta (Issue 457)
				boolean isPackage = Boolean.TRUE.equals(servizioCreate.isPackage());
				(isPackage ? this.packageAuthorization : this.servizioAuthorization).authorizeCreate(servizioCreate);
				ServizioEntity entity = this.dettaglioAssembler.toEntity(servizioCreate);
				this.getServizioAuthorization(entity).authorizeDominio(entity.getDominio(), true);
				if(servizioCreate.getReferenti() == null && !isPackage) {
					throw new BadRequestException(ErrorCode.VAL_400_REQUIRED, Map.of("campo", "referenti"));
				}
				this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.IDENTIFICATIVO));
				this.checkReferenti(entity);
				this.logger.debug("Autorizzazione completata con successo");

				UUID idDominio = getIdDominio(entity);
				Optional<ServizioEntity> conflitto = this.service.findConflittoNomeVersioneNonArchiviato(
						entity.getNome(), entity.getVersione(), idDominio, configurazione.getServizio().getWorkflow().getStatoArchiviato());
				if(conflitto.isPresent()) {
					throw toConflittoServizio(entity.getNome(), entity.getVersione(), idDominio, conflitto.get());
				}

				this.service.save(entity);
				Servizio model = this.dettaglioAssembler.toModel(entity);

				List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheCreazioneServizio(entity);
				lstNotifiche.stream().forEach(n -> this.notificaService.save(n));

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
	public ResponseEntity<Void> deleteAllegatoServizio(UUID idServizio, UUID idAllegato) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");   
				this.findOne(idServizio);
				
				AllegatoServizioEntity entity = this.service.findAllegatoServizio(idServizio, idAllegato)
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));

				this.servizioAuthorization.authorizeModifica(entity.getServizio(), Arrays.asList(ConfigurazioneClasseDato.GENERICO));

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
	public ResponseEntity<Void> deleteAllegatoMessaggioServizio(UUID idServizio, UUID idMessaggio, UUID idAllegato) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");   
				
				this.findOne(idServizio);
				
				MessaggioServizioEntity messaggio = this.service.findMessaggioServizio(idServizio, idMessaggio)
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));
				DocumentoEntity allegato = messaggio.getAllegati().stream().filter(m -> m.getUuid().equals(idAllegato.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));

				this.logger.debug("Autorizzazione completata con successo");     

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
	public ResponseEntity<Void> deleteReferenteServizio(UUID idServizio, UUID idUtente,
			TipoReferenteEnum tipoReferente, Boolean force) {
		try {
			return this.service.runTransaction( () -> {
	
				this.logger.info("Invocazione in corso ...");     
	
				ServizioEntity entity = this.findOne(idServizio);
				
				List<ReferenteServizioEntity> entityLst = this.service.getReferenteServizio(idServizio, idUtente, this.referenteAssembler.toTipoReferente(tipoReferente));
				
				this.logger.debug("Autorizzazione completata con successo");     
	
				for(ReferenteServizioEntity rentity: entityLst) {
					
					if(!rentity.getServizio().is_package()) {
						// si controlla che l'utente non sia referente di nessun package di cui il servizio è componente
						for(PackageServizioEntity s: rentity.getServizio().getPackages()) {
							if(!s.getServizio().getReferenti().stream().filter(r -> r.getReferente().equals(rentity.getReferente())).findAny().isPresent()) {
								throw new NotAuthorizedException(ErrorCode.AUT_401_SESSION);					
							}
						}
					}
					
					this.service.deleteReferenteServizio(rentity);
				}

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				if(!isForce(force, grant.getRuoli())) {
					this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.REFERENTI));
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
	public ResponseEntity<Resource> downloadAllegatoMessaggioServizio(UUID idServizio, UUID idMessaggio, UUID idAllegato) {
		try {
			this.logger.info("Invocazione in corso ...");     
			this.logger.debug("Autorizzazione completata con successo");     

			return this.service.runTransaction( () -> {

				this.findOne(idServizio);
				
				MessaggioServizioEntity messaggio = this.service.findMessaggioServizio(idServizio, idMessaggio)
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));
				DocumentoEntity allegato = messaggio.getAllegati().stream().filter(m -> m.getUuid().equals(idAllegato.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));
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
	public ResponseEntity<Resource> downloadAllegatoServizio(UUID idServizio, UUID idAllegato) {
		try {
			this.logger.info("Invocazione in corso ...");     
			this.logger.debug("Autorizzazione completata con successo");     

			return this.service.runTransaction( () -> {

				this.findOne(idServizio);
				
				AllegatoServizioEntity entity = this.service.findAllegatoServizio(idServizio, idAllegato)
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));

				Resource resource = new ByteArrayResource(entity.getDocumento().getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename="+entity.getDocumento().getFilename())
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
	public ResponseEntity<Servizio> getServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);
				
				this.logger.debug("Autorizzazione completata con successo");     


				Servizio model = this.dettaglioAssembler.toModel(entity);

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

	/** Riepilogo letto dal DB, da completare con le finalita` lette dalla PDND fuori dalla transazione. */
	private record RiepilogoRateLimiting(RateLimitingServizio model, Map<org.govway.catalogo.core.orm.entity.AmbienteEnum, List<FinalitaAssegnata>> finalita) {}

	@Override
	public ResponseEntity<RateLimitingServizio> getRateLimitingServizio(UUID idServizio) {
		try {
			RiepilogoRateLimiting riepilogo = this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);
				this.rateLimitingService.authorizeGestioneServizio(entity);

				this.logger.debug("Autorizzazione completata con successo");

				return new RiepilogoRateLimiting(this.rateLimitingAssembler.toRiepilogo(entity, this.rateLimitingService.getQuoteAssegnate(entity)),
						this.rateLimitingFinalitaService.getFinalitaAssegnate(entity));
			});

			RateLimitingServizio model = riepilogo.model();
			model.setFinalita(this.rateLimitingAssembler.toFinalitaServizio(this.rateLimitingFinalitaService.leggiFinalita(riepilogo.finalita())));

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

	/**
	 * Pagina dei fruitori letta dal DB, con le finalita` indicate da ciascuno (stesso ordine del
	 * contenuto) e quelle assegnate nell'ambiente, da completare fuori dalla transazione.
	 */
	private record FruitoriRateLimiting(PagedModelItemRateLimitingFruitore list, List<List<FinalitaAdesione>> finalitaFruitori,
			List<FinalitaAssegnata> finalitaAssegnate) {}

	@Override
	public ResponseEntity<PagedModelItemRateLimitingFruitore> listRateLimitingFruitoriServizio(UUID idServizio,
			org.govway.catalogo.servlets.model.AmbienteEnum ambiente, Boolean autorizzate, String q, Integer page, Integer size) {
		try {
			org.govway.catalogo.core.orm.entity.AmbienteEnum ambienteEntity = org.govway.catalogo.core.orm.entity.AmbienteEnum.valueOf(ambiente.name());

			FruitoriRateLimiting fruitori = this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);
				this.rateLimitingService.authorizeGestioneServizio(entity);

				this.logger.debug("Autorizzazione completata con successo");

				Page<AdesioneEntity> adesioni = this.rateLimitingService.getAdesioniNonArchiviate(entity, ambienteEntity, autorizzate, q, page, size);

				PagedModelItemRateLimitingFruitore list = new PagedModelItemRateLimitingFruitore();
				list.setContent(adesioni.getContent().stream()
						.map(a -> this.rateLimitingAssembler.toFruitore(a, this.rateLimitingService.isAutorizzata(a, ambienteEntity),
								this.rateLimitingService.getRateLimiting(a, ambienteEntity)))
						.toList());
				list.setPage(new PageMetadata().size((long)adesioni.getSize()).number((long)adesioni.getNumber()).totalElements(adesioni.getTotalElements()).totalPages((long)adesioni.getTotalPages()));

				List<List<FinalitaAdesione>> finalitaFruitori = adesioni.getContent().stream()
						.map(a -> this.rateLimitingFinalitaService.getFinalitaAdesione(a, ambienteEntity))
						.toList();
				boolean usate = finalitaFruitori.stream().anyMatch(f -> !f.isEmpty());
				return new FruitoriRateLimiting(list, finalitaFruitori,
						usate ? this.rateLimitingFinalitaService.getFinalitaAssegnate(entity, ambienteEntity) : List.of());
			});

			PagedModelItemRateLimitingFruitore list = fruitori.list();
			if(this.rateLimitingFinalitaService.isAbilitata(ambienteEntity)) {
				Map<String, Finalita> finalita = this.rateLimitingFinalitaService.leggiFinalita(ambienteEntity, fruitori.finalitaAssegnate(),
						fruitori.finalitaFruitori().stream().flatMap(List::stream).toList());
				for(int i = 0; i < list.getContent().size(); i++) {
					list.getContent().get(i).setFinalita(this.rateLimitingAssembler.toFinalitaAdesione(fruitori.finalitaFruitori().get(i), finalita));
				}
			}

			this.logger.info("Invocazione completata con successo");
			return ResponseEntity.ok(list);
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
	public ResponseEntity<PagedModelItemComunicazione> listComunicazioniServizio(UUID idServizio, Integer page, Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);
				
				this.logger.debug("Autorizzazione completata con successo");     


				PagedModelItemComunicazione list = new PagedModelItemComunicazione();
				List<ItemComunicazione> content = new ArrayList<>();

				for(StatoServizioEntity stato: entity.getStati()) {
					ItemComunicazione itemStato = new ItemComunicazione();
					itemStato.setUuid(UUID.fromString(stato.getUuid()));
					itemStato.setTipo(TipoComunicazione.CAMBIO_STATO);
					itemStato.setAutore(itemUtenteAssembler.toModel(stato.getUtente()));
					itemStato.setData(stato.getData().toInstant().atOffset(ZoneOffset.UTC));
					itemStato.setStato(stato.getStato());
					itemStato.setOrigine(StoricoStatiAssembler.toOrigine(null));

					content.add(itemStato);
				}

				for(MessaggioServizioEntity messaggio: entity.getMessaggi()) {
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
	public ResponseEntity<PagedModelItemStoricoStato> listStoricoStatiServizio(UUID idServizio, Integer page, Integer size) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");

				if(page < 0 || size < 1) {
					throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
				}

				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");

				// size+1 righe: l'ultima serve solo a ricavare lo stato precedente dell'ultimo cambio della pagina
				List<StoricoStatiAssembler.CambioStato> cambi = this.service.findStatiServizio(entity, (long) page * size, (long) size + 1).stream()
						.map(s -> new StoricoStatiAssembler.CambioStato(s.getData(), s.getUtente(), s.getStato()))
						.toList();
				long totaleCambi = this.service.countStatiServizio(entity);
				StoricoStatiAssembler.CambioStato creazione = new StoricoStatiAssembler.CambioStato(entity.getDataCreazione(), entity.getRichiedente(),
						this.configurazione.getServizio().getWorkflow().getStatoIniziale());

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
	public ResponseEntity<PagedModelItemMessaggio> listMessaggiServizio(UUID idServizio, String q, Integer page, Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");  
				
				this.findOne(idServizio);
				
				this.logger.debug("Autorizzazione completata con successo");     

				MessaggioServizioSpecification spec = new MessaggioServizioSpecification();
				spec.setQ(Optional.ofNullable(q));
				spec.setIdServizio(Optional.of(idServizio));

				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("data,desc"));

				Page<MessaggioServizioEntity> findAll = service.findAllMessaggiServizio(spec, pageable);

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
	public ResponseEntity<PagedModelReferente> listReferentiServizio(UUID idServizio, String q,
			TipoReferenteEnum tipoReferente, Integer page, Integer size, List<String> sort) {
		try {
			
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
	
				this.findOne(idServizio);
				
				this.logger.debug("Autorizzazione completata con successo");     
	
				ReferenteServizioSpecification spec = new ReferenteServizioSpecification();
				spec.setQ(Optional.ofNullable(q));
				spec.setIdServizio(Optional.of(idServizio.toString()));

				if(tipoReferente!= null) {
					spec.setTipoReferente(Optional.of(this.referenteAssembler.toTipoReferente(tipoReferente)));
				}
	
				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("id,desc"));

				Page<ReferenteServizioEntity> findAll = this.service.findAllReferentiServizio(spec, pageable);
	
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
	public ResponseEntity<List<String>> listTags(String q, Integer page, Integer size, List<String> sort) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     

				this.logger.debug("Autorizzazione completata con successo");     

				TagSpecification tagFilter = new TagSpecification();
				tagFilter.setQ(Optional.ofNullable(q));

				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, null);

				Page<TagEntity> tagList = this.tagService.findAll(tagFilter, pageable);

				List<String> resource = tagList.stream().map(t -> t.getTag()).collect(Collectors.toList());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(resource);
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
	public ResponseEntity<Servizio> updateServizio(UUID idServizio, Boolean force,
			ServizioUpdate servizioUpdate) {
		try {

			// Valida e processa l'immagine se presente nei dati generici
			if (servizioUpdate.getDatiGenerici() != null && servizioUpdate.getDatiGenerici().getImmagine() != null) {
				servizioUpdate.getDatiGenerici().setImmagine(ImageUtils.validateAndProcessImage(
						servizioUpdate.getDatiGenerici().getImmagine(),
						this.configurazione.getServizio().getMaxImageSize()));
			}

			return this.service.runTransaction(() -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);
				OrganizzazioneEntity organizzazioneReferentiPrecedente = CoreAuthorization.getOrganizzazioneReferenti(entity).orElse(null);

				this.logger.debug("Autorizzazione completata con successo");

				if(servizioUpdate.getIdentificativo()!= null) {
					String nome = servizioUpdate.getIdentificativo().getNome();
					String versione = servizioUpdate.getIdentificativo().getVersione();
					// Il dominio fa parte del criterio di univocita`: anche il solo spostamento del
					// servizio su un altro dominio puo` creare un omonimo e va quindi verificato.
					UUID idDominioRichiesto = servizioUpdate.getIdentificativo().getIdDominio();

					boolean nomeCambiato = !entity.getNome().equalsIgnoreCase(nome);
					boolean versioneCambiata = !entity.getVersione().equals(versione);
					boolean dominioCambiato = !Objects.equals(getIdDominio(entity), idDominioRichiesto);

					if(dominioCambiato && idDominioRichiesto != null) {
						DominioEntity dominioRichiesto = this.dominioService.find(idDominioRichiesto)
								.orElseThrow(() -> new NotFoundException(ErrorCode.DOM_404, Map.of("idDominio", idDominioRichiesto.toString())));
						this.getServizioAuthorization(entity).authorizeDominio(dominioRichiesto, false);
					}

					if(nomeCambiato || versioneCambiata || dominioCambiato) {
						Optional<ServizioEntity> conflitto = this.service.findConflittoNomeVersioneNonArchiviato(
								nome, versione, idDominioRichiesto, configurazione.getServizio().getWorkflow().getStatoArchiviato());
						if(conflitto.isPresent()) {
							throw toConflittoServizio(nome, versione, idDominioRichiesto, conflitto.get());
						}

					}
				}

				List<ConfigurazioneClasseDato> lstClassiDato = new ArrayList<>();
				if(servizioUpdate.getIdentificativo()!=null) {
					lstClassiDato.add(ConfigurazioneClasseDato.IDENTIFICATIVO);
					this.dettaglioAssembler.toEntity(servizioUpdate.getIdentificativo(), entity);
				}
				if(servizioUpdate.getDatiGenerici()!=null) {
					lstClassiDato.add(ConfigurazioneClasseDato.GENERICO);
					this.dettaglioAssembler.toEntity(servizioUpdate.getDatiGenerici(), entity);
				}

				Grant grant = this.dettaglioAssembler.toGrant(entity);

				// Con force il gestore puo` spostare il servizio anche con referenti non validi
				// nella nuova organizzazione, da sistemare poi (sono evidenziati nella scheda)
				if(!isForce(force, grant.getRuoli())) {
					this.getServizioAuthorization(entity).authorizeModifica(entity, lstClassiDato);
					this.checkReferentiCambioOrganizzazione(entity, organizzazioneReferentiPrecedente);
				}

				this.service.save(entity);
				Servizio model = this.dettaglioAssembler.toModel(entity);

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

	/**
	 * Codice di errore che spiega perche` il servizio non e` eliminabile e cosa fare.
	 */
	private static ErrorCode toErrorCode(MotivoNonEliminabile motivo) {
		return switch(motivo) {
			case ADESIONI -> ErrorCode.SRV_400_NOT_DELETABLE_ADESIONI;
			case API -> ErrorCode.SRV_400_NOT_DELETABLE_API;
			case PACKAGE -> ErrorCode.SRV_400_NOT_DELETABLE_PACKAGE;
		};
	}

	private static UUID getIdDominio(ServizioEntity entity) {
		return entity.getDominio() != null ? UUID.fromString(entity.getDominio().getIdDominio()) : null;
	}

	/**
	 * Conflitto sul criterio di univocita` del servizio, che comprende il dominio: il messaggio
	 * lo riporta, perche` lo stesso nome e versione restano disponibili sugli altri domini.
	 *
	 * Quando il dominio di destinazione non e` determinato (richiesta senza dominio) il confronto
	 * e` rimasto globale su nome e versione, e si usa il messaggio generico: indicare il dominio
	 * del servizio in conflitto sarebbe fuorviante, non essendo quello del servizio in modifica.
	 */
	private ConflictException toConflittoServizio(String nome, String versione, UUID idDominio, ServizioEntity conflitto) {
		DominioEntity dominio = idDominio != null ? conflitto.getDominio() : null;

		if(dominio != null) {
			return new ConflictException(ErrorCode.SRV_409_CONFLICT, Map.of(
					"nome", nome,
					"versione", versione,
					"dominio", dominio.getNome()));
		}

		return new ConflictException(ErrorCode.SRV_409, Map.of(
				"nome", nome,
				"versione", versione));
	}

	@Override
	public ResponseEntity<Servizio> updateStatoServizio(UUID idServizio, StatoUpdate statoServizioUpdate, Boolean checkOnly) {
		try {
			// check_only: la transizione e` solo verificata, nessuna modifica (entita`, storico, notifiche) viene salvata
			return this.runTransaction(isCheckOnly(checkOnly), () -> {
				this.logger.info("Invocazione in corso ...");

				ServizioEntity entity = this.cambiaStatoServizio(idServizio, statoServizioUpdate, checkOnly);

				Servizio model = this.dettaglioAssembler.toModel(entity);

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
	public ResponseEntity<Servizio> updateStatoMessaggioServizio(UUID idServizio, StatoMessaggioServizioUpdate statoMessaggioServizioUpdate) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");

				// Cambio stato e messaggio nella stessa transazione: un errore su uno dei due annulla entrambi.
				// Il messaggio e` autorizzato sullo stato finale, come invocando le due API in sequenza.
				ServizioEntity entity = this.cambiaStatoServizio(idServizio, statoMessaggioServizioUpdate.getStato(), false);
				this.creaMessaggioServizio(idServizio, statoMessaggioServizioUpdate.getMessaggio());

				Servizio model = this.dettaglioAssembler.toModel(entity);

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
	 * Applica il cambio stato e, se non in checkOnly, salva il servizio e le notifiche di cambio stato.
	 * Va invocato all'interno di una transazione, condiviso tra updateStatoServizio e updateStatoMessaggioServizio.
	 */
	private ServizioEntity cambiaStatoServizio(UUID idServizio, StatoUpdate statoServizioUpdate, Boolean checkOnly) {
		ServizioEntity entity = this.findOne(idServizio);

		boolean wasArchiviato = entity.getStato().equals(configurazione.getServizio().getWorkflow().getStatoArchiviato());
		boolean isArchiviato = statoServizioUpdate.getStato().equals(configurazione.getServizio().getWorkflow().getStatoArchiviato());
		if(wasArchiviato && !isArchiviato) {
			UUID idDominio = getIdDominio(entity);
			Optional<ServizioEntity> conflitto = this.service.findConflittoNomeVersioneNonArchiviato(
					entity.getNome(), entity.getVersione(), idDominio, configurazione.getServizio().getWorkflow().getStatoArchiviato());
			if(conflitto.isPresent()) {
				throw toConflittoServizio(entity.getNome(), entity.getVersione(), idDominio, conflitto.get());
			}

			// Le api dei servizi archiviati non occupano nome e versione: nel frattempo un altro
			// servizio puo` averle riusate, e il ripristino le riporterebbe in conflitto.
			if(entity.getDominio() != null) {
				this.apiUnivocitaService.checkUnivocitaApiServizio(entity, entity.isFruizione(), entity.getSoggettoErogatore());
			}
		}

		String statoIniziale = entity.getStato();
		String statoFinale = statoServizioUpdate.getStato();

		this.getServizioAuthorization(entity).authorizeCambioStato(entity, statoServizioUpdate.getStato());
		this.getServizioAuthorization(entity).authorizeUtenteCambioStato(entity, statoIniziale, statoFinale);
		this.dettaglioAssembler.toEntity(statoServizioUpdate, entity);

		this.logger.debug("Autorizzazione completata con successo");

		if(!isCheckOnly(checkOnly)) {
			this.service.save(entity);

			List<NotificaEntity> lstNotifiche = this.notificheUtils.getNotificheCambioStatoServizio(entity);
			lstNotifiche.stream().forEach(n -> this.notificaService.save(n));
		}

		return entity;
	}

	@Override
	public ResponseEntity<CheckDati> checkDatiServizio(UUID idServizio, String statoFinale) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);
				this.logger.debug("Autorizzazione completata con successo");

				CheckDati checkDatiGenerale = new CheckDati();
				try {
					this.getServizioAuthorization(entity).checkCampiObbligatori(entity, statoFinale);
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

	@Override
	public ResponseEntity<Resource> exportServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");

				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");

				// Determina se mostrare richiedente, referenti e versione nel PDF
				// Se il valore è "enabled" o "onlypdf" (o null, che equivale al default "enabled"), mostra nel PDF
				// Se il valore è "disabled", non mostra
				boolean mostraRichiedente = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getServizio().getMostraRichiedente());
				boolean mostraReferenti = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getServizio().getMostraReferenti());
				boolean mostraVersione = !VisibilitaRichiedenteReferentiEnum.DISABLED.equals(
						this.configurazione.getServizio().getMostraVersione());

				Resource resource;
				try {
					resource = new ByteArrayResource(this.serviceBuilder.getEService(entity, mostraRichiedente, mostraReferenti, mostraVersione));
				} catch (Exception e) {
					this.logger.error("Errore nel recupero dell'eService: " + e.getMessage(), e);
					throw new InternalException(ErrorCode.SYS_500);
				}
				this.logger.info("Invocazione completata con successo");

//				String date = new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss").format(new Date());
				return ResponseEntity.status(HttpStatus.OK).header("Content-Disposition", "attachment; filename=eService.zip").body(resource);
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
	public ResponseEntity<PagedModelItemServizio> listServizi(String referente, UUID idDominio, UUID idOrganizzazioneErogatore, UUID idGruppo, VisibilitaServizioEnum visibilita, UUID idApi,
			List<String> stato, FiltroArchiviatiEnum archiviati, List<String> categoria, List<String> tag, List<String> profilo, Boolean inAttesa, Boolean mieiServizi, List<RuoloReferenteEnum> ruoloReferente, Boolean dashboard, Boolean adesioneConsentita, String nome, String versione, List<UUID> idServizi, Boolean _package, TipoServizio tipo, Boolean fruizione, Boolean apiErogateAderente, String q, Integer page, Integer size, List<String> sort) {
		try {
			this.logger.info("Invocazione in corso ...");
			return this.service.runTransaction( () -> {

				this.servizioAuthorization.authorizeList();
				// Controllo se l'utente è anonimo
	            boolean anounymous = this.coreAuthorization.isAnounymous();
	            
				this.logger.debug("Autorizzazione completata con successo");     

				ServizioSpecification specification = new ServizioSpecification();
				specification.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());
				specification.setDominio(Optional.ofNullable(idDominio));
				specification.setIdOrganizzazioneErogatore(Optional.ofNullable(idOrganizzazioneErogatore));
				specification.setIdApi(Optional.ofNullable(idApi));
				specification.setIdServizi(idServizi);
				specification.set_package(Optional.ofNullable(_package));
				specification.setNome(Optional.ofNullable(nome));
				specification.setVersione(Optional.ofNullable(versione));

				specification.setIdGruppo(Optional.ofNullable(idGruppo).map( id -> {return this.gruppoService.find(id).get().getId();}));
				
				if(categoria !=null) {
					List<UUID> categoriaLst = new ArrayList<>();
					for(String c: categoria) {
						categoriaLst.add(UUID.fromString(c));
					}
					specification.setCategorie(categoriaLst);
				}

				if(visibilita != null) {
					specification.setVisibilita(Optional.of(this.dettaglioAssembler.toVisibilita(visibilita, true)));
				}

				if(tipo != null) {
					specification.setTipo(Optional.of(this.dettaglioAssembler.toTipo(tipo)));
				}

				specification.setFruizione(Optional.ofNullable(fruizione));
				specification.setApiErogateAderente(Optional.ofNullable(apiErogateAderente));

				specification.setQ(Optional.ofNullable(q));

				specification.setTag(tag);

				if(profilo != null && !profilo.isEmpty()) {
					List<String> profiliValidi = this.configurazione.getServizio().getApi().getProfili().stream()
							.map(p -> p.getCodiceInterno())
							.toList();
					for(String p : profilo) {
						if(!profiliValidi.contains(p)) {
							throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
						}
					}
					specification.setProfilo(profilo);
				}

				specification.setStati(stato);

				String statoArchiviato = getStatoArchiviatoServizio();
				specification.setStatoArchiviato(statoArchiviato);
				specification.setFiltroArchiviati(getFiltroArchiviati(archiviati, stato, statoArchiviato));

				specification.setAderibili(Optional.ofNullable(adesioneConsentita));
				specification.setUtenteAdmin(Optional.of(this.coreAuthorization.isAdmin()));
				
				boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();

				Specification<ServizioEntity> specInAttesa = null;

				if(!anounymous) {
					UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
					boolean isWhiteListed = this.coreAuthorization.isWhiteListed();
					specInAttesa = getSpecInAttesa(utente, admin || isWhiteListed);
					if(!admin && !isWhiteListed) {
						applicaFiltroUtente(specification, utente);
					}

				} else {
					specification.setUtente(Optional.of(new UtenteEntity()));
				}

				applicaFiltroOrganizzazioneSessione(specification, admin, anounymous,
						isVistaOperativa(inAttesa, mieiServizi, dashboard, ruoloReferente));

				Specification<ServizioEntity> realSpecification = null;
				if(inAttesa!= null && inAttesa) {
					if(!anounymous) {
						realSpecification = specification.and(specInAttesa);
					} else {
						throw new BadRequestException(ErrorCode.SRV_400_NOT_REGISTERED);  // "Utente non registrato, impossibile recuperare servizi in attesa");
					}
				} else if(mieiServizi!= null && mieiServizi) {
					if(!anounymous) {
						if(ruoloReferente != null && !ruoloReferente.isEmpty()) {
							// Validazione: i ruoli di adesione non sono ammessi per il filtro servizi
							for(RuoloReferenteEnum r : ruoloReferente) {
								if(r == RuoloReferenteEnum.REFERENTE_ADESIONE || r == RuoloReferenteEnum.REFERENTE_TECNICO_ADESIONE || r == RuoloReferenteEnum.RICHIEDENTE_ADESIONE
										|| r == RuoloReferenteEnum.AMMINISTRATORE_ORGANIZZAZIONE_ADERENTE) {
									throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
								}
							}

							UtenteEntity utenteRuolo = this.coreAuthorization.getUtenteSessione();
							Specification<ServizioEntity> specRuoli = null;

							for(RuoloReferenteEnum r : ruoloReferente) {
								Specification<ServizioEntity> specRuolo = null;
								switch(r) {
									case REFERENTE_SERVIZIO:
										specRuolo = ServizioSpecificationUtils.byReferenteServizioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE);
										break;
									case REFERENTE_TECNICO_SERVIZIO:
										specRuolo = ServizioSpecificationUtils.byReferenteServizioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE_TECNICO);
										break;
									case REFERENTE_DOMINIO:
										specRuolo = ServizioSpecificationUtils.byReferenteDominioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE);
										break;
									case REFERENTE_TECNICO_DOMINIO:
										specRuolo = ServizioSpecificationUtils.byReferenteDominioWithTipo(utenteRuolo, TIPO_REFERENTE.REFERENTE_TECNICO);
										break;
									case RICHIEDENTE_SERVIZIO:
										specRuolo = ServizioSpecificationUtils.byRichiedente(utenteRuolo);
										break;
									case AMMINISTRATORE_ORGANIZZAZIONE:
									case AMMINISTRATORE_ORGANIZZAZIONE_EROGATRICE:
										// Servizi di cui l'organizzazione di sessione e` titolare
										// (stessa regola con cui ruoli_referente riporta il ruolo)
										specRuolo = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione()
												.map(ServizioSpecificationUtils::byOrganizzazioneTitolare)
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
						} else if(admin) {
							realSpecification = specification;
						} else {
							specification.setTipoMieiServizi(TipoMieiServizi.MIEI_SERVIZI);
							realSpecification = specification;
						}

					} else {
						throw new BadRequestException(ErrorCode.SRV_400_NOT_REGISTERED);
					}
				} else if(ruoloReferente != null && !ruoloReferente.isEmpty()) {
					// ruolo_referente senza miei_servizi=true non è ammesso
					throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
				} else if(dashboard != null && dashboard) {
					if(!anounymous) {
						UtenteEntity utente = this.coreAuthorization.getUtenteSessione();

						// Clausola comune: ogni utente vede sempre in dashboard i PROPRI servizi
						// (di cui è referente) in stato di bozza (stato iniziale del workflow),
						// indipendentemente dal ruolo globale (gestore/coordinatore/referente).
						String statoBozza = this.configurazione.getServizio().getWorkflow().getStatoIniziale();
						Specification<ServizioEntity> specBozzaReferente = (statoBozza != null)
								? ServizioSpecificationUtils.byReferenteServizio(utente)
										.and(ServizioSpecificationUtils.byStati(List.of(statoBozza)))
								: null;

						// Filtro per stati in base al ruolo
						Specification<ServizioEntity> specRuolo = null;
						boolean vediTuttiGliStati = false;

						if(this.coreAuthorization.isAdmin()) {
							// Gestore: filtra per stati del ruolo "gestore"
							List<String> statiGestore = getStatiDashboard(ConfigurazioneRuolo.GESTORE);
							if(!statiGestore.isEmpty()) {
								specRuolo = ServizioSpecificationUtils.byStati(statiGestore);
							} else {
								vediTuttiGliStati = true;
							}
						} else if(this.coreAuthorization.isCoordinatore()) {
							// Coordinatore: usa ruolo "referente_superiore"
							List<String> statiCoordinatore = getStatiDashboard(ConfigurazioneRuolo.REFERENTE_SUPERIORE);
							if(!statiCoordinatore.isEmpty()) {
								specRuolo = ServizioSpecificationUtils.byStati(statiCoordinatore);
							} else {
								vediTuttiGliStati = true;
							}
						} else {
							// Altri utenti: verifica ruoli tramite getRuoliReferente
							Set<String> ruoliUtente = this.utenteService.getRuoliReferente(utente);

							List<String> statiReferenteSuperiore = getStatiDashboard(ConfigurazioneRuolo.REFERENTE_SUPERIORE);
							List<String> statiReferente = getStatiDashboard(ConfigurazioneRuolo.REFERENTE);

							// Se referente di dominio -> servizi con quel dominio negli stati "referente_superiore"
							if(ruoliUtente.contains("REFERENTE_DOMINIO") && !statiReferenteSuperiore.isEmpty()) {
								specRuolo = ServizioSpecificationUtils.byReferenteDominio(utente)
										.and(ServizioSpecificationUtils.byStati(statiReferenteSuperiore));
							}

							// Se referente di servizio -> servizi dove è referente negli stati "referente"
							if(ruoliUtente.contains("REFERENTE_SERVIZIO") && !statiReferente.isEmpty()) {
								Specification<ServizioEntity> specRefServizio = ServizioSpecificationUtils.byReferenteServizio(utente)
										.and(ServizioSpecificationUtils.byStati(statiReferente));
								specRuolo = (specRuolo != null) ? specRuolo.or(specRefServizio) : specRefServizio;
							}

							// Se amministratore dell'organizzazione di sessione -> servizi di cui l'organizzazione
							// è titolare negli stati "referente_superiore", come il referente di dominio
							Optional<Long> idOrganizzazioneAmministrata = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione();
							if(idOrganizzazioneAmministrata.isPresent() && !statiReferenteSuperiore.isEmpty()) {
								Specification<ServizioEntity> specAmmOrg = ServizioSpecificationUtils.byOrganizzazioneTitolare(idOrganizzazioneAmministrata.get())
										.and(ServizioSpecificationUtils.byStati(statiReferenteSuperiore));
								specRuolo = (specRuolo != null) ? specRuolo.or(specAmmOrg) : specAmmOrg;
							}
						}

						if(vediTuttiGliStati) {
							// admin/coordinatore senza stati dashboard configurati: nessun filtro di stato
							realSpecification = specification;
						} else {
							// Unione tra il filtro del ruolo e i propri servizi in bozza
							Specification<ServizioEntity> specDashboard = specRuolo;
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
						throw new BadRequestException(ErrorCode.SRV_400_NOT_REGISTERED);
					}
				} else {
					realSpecification = specification;
				}

				// In dashboard l'ordinamento di default è cronologico decrescente per data di creazione
				// (sempre valorizzata e portabile tra DB), resta sovrascrivibile da un sort esplicito.
				List<String> sortDefault = (dashboard != null && dashboard)
						? Arrays.asList("dataCreazione,desc")
						: Arrays.asList("nome","versione");
				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, sortDefault);

				Page<ServizioEntity> findAll = this.service.findAll(
						realSpecification,
						pageable
						);

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);

				PagedModel<ItemServizio> lst = pagedResourceAssembler.toModel(findAll, this.itemAssembler, link);

				PagedModelItemServizio list = new PagedModelItemServizio();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));

				// Popola ruoli_referente per utenti autenticati
				if(!anounymous) {
					UtenteEntity utente = this.coreAuthorization.getUtenteSessione();

					// Calcola i set di domini e servizi per cui l'utente è referente (e referente tecnico)
					Set<Long> dominiReferente = new HashSet<>();
					Set<Long> dominiReferenteTecnico = new HashSet<>();
					Set<Long> serviziReferente = new HashSet<>();
					Set<Long> serviziReferenteTecnico = new HashSet<>();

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

					// Pre-carica le associazioni utente-organizzazione via repository per evitare lazy loading
					List<UtenteOrganizzazioneEntity> utenteOrganizzazioni = this.organizzazioneService.findUtenteOrganizzazioniByUtente(utente);

					// Mappa per l'associazione servizio -> entity
					Map<String, ServizioEntity> servizioEntityMap = new java.util.HashMap<>();
					for(ServizioEntity se : findAll.getContent()) {
						servizioEntityMap.put(se.getIdServizio(), se);
					}

					// Aggiorna i ruoli_referente per ogni ItemServizio
					for(ItemServizio item : list.getContent()) {
						ServizioEntity se = servizioEntityMap.get(item.getIdServizio().toString());
						if(se != null) {
							List<RuoloReferenteEnum> ruoli = calcolaRuoliReferente(se, utente, dominiReferente, dominiReferenteTecnico, serviziReferente, serviziReferenteTecnico, utenteOrganizzazioni);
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
	public ResponseEntity<Resource> exportServizi(
			String referente, UUID idDominio,
			UUID idGruppo, VisibilitaServizioEnum visibilita, UUID idApi, List<String> stato,
			FiltroArchiviatiEnum archiviati,
			List<String> categoria, List<String> tag, Boolean inAttesa, Boolean mieiServizi,
			Boolean adesioneConsentita, String nome,
			String versione, List<UUID> idServizi,
			String q) {
		try {
			this.logger.info("Invocazione in corso ...");
			return this.service.runTransaction( () -> {
				this.servizioAuthorization.authorizeList();
				boolean anounymous = this.coreAuthorization.isAnounymous();

				this.logger.debug("Autorizzazione completata con successo");

				ServizioSpecification specification = new ServizioSpecification();
				specification.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());
				specification.setIdGruppo(Optional.ofNullable(idGruppo).map( id -> {return this.gruppoService.find(id).get().getId();}));
				specification.setDominio(Optional.ofNullable(idDominio));
				specification.setIdApi(Optional.ofNullable(idApi));
				specification.setIdServizi(idServizi);
				specification.setNome(Optional.ofNullable(nome));
				specification.setVersione(Optional.ofNullable(versione));

				if(categoria !=null) {
					List<UUID> categoriaLst = new ArrayList<>();
					for(String c: categoria) {
						categoriaLst.add(UUID.fromString(c));
					}
					specification.setCategorie(categoriaLst);
				}

				if(visibilita != null) {
					specification.setVisibilita(Optional.of(this.dettaglioAssembler.toVisibilita(visibilita, true)));
				}
				specification.setQ(Optional.ofNullable(q));

				specification.setTag(tag);

				specification.setStati(stato);

				String statoArchiviato = getStatoArchiviatoServizio();
				specification.setStatoArchiviato(statoArchiviato);
				specification.setFiltroArchiviati(getFiltroArchiviati(archiviati, stato, statoArchiviato));

				specification.setAderibili(Optional.ofNullable(adesioneConsentita));
				specification.setUtenteAdmin(Optional.of(this.coreAuthorization.isAdmin()));

				boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();

				Specification<ServizioEntity> specInAttesa = null;

				if(!anounymous) {
					UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
					boolean isWhiteListed = this.coreAuthorization.isWhiteListed();
					specInAttesa = getSpecInAttesa(utente, admin || isWhiteListed);
					if(!admin && !isWhiteListed) {
						applicaFiltroUtente(specification, utente);
					}

				} else {
					specification.setUtente(Optional.of(new UtenteEntity()));
				}

				applicaFiltroOrganizzazioneSessione(specification, admin, anounymous,
						isVistaOperativa(inAttesa, mieiServizi, null, null));

				Specification<ServizioEntity> realSpecification = null;
				if(inAttesa!= null && inAttesa) {
					if(!anounymous) {
						realSpecification = specification.and(specInAttesa);
					} else {
						throw new BadRequestException(ErrorCode.SRV_400_NOT_REGISTERED);  // "Utente non registrato, impossibile recuperare servizi in attesa");
					}
				} else if(mieiServizi!= null && mieiServizi) {
					if(!anounymous) {
						if(admin) {
							realSpecification = specification;
						} else {
							specification.setTipoMieiServizi(TipoMieiServizi.MIEI_SERVIZI);
							realSpecification = specification;
						}

					} else {
						throw new BadRequestException(ErrorCode.SRV_400_NOT_REGISTERED);
					}
				} else {
					realSpecification = specification;
				}

				List<ServizioEntity> findAll = this.service.findAll(
						realSpecification,
						Pageable.unpaged()
						).toList();

				byte[] csv = this.servizioBuilder.getCSVEsteso(findAll, getStatoArchiviatoServizio());

				Resource resource = new ByteArrayResource(csv);
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Disposition", "attachment; filename=servizi.csv")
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


	/**
	 * Nome dello stato "archiviato" nel workflow dei servizi. In configurazione il dato e`
	 * opzionale: in sua assenza si ricade sul valore storicamente cablato nelle Specification,
	 * cosi` il filtro resta attivo anche sulle installazioni che non lo dichiarano.
	 */
	private String getStatoArchiviatoServizio() {
		String statoArchiviato = this.configurazione.getServizio().getWorkflow().getStatoArchiviato();
		return statoArchiviato != null ? statoArchiviato : STATO_ARCHIVIATO_DEFAULT;
	}

	/**
	 * Risolve il trattamento dei servizi archiviati nelle liste.
	 *
	 * I servizi archiviati sono esclusi di default. Le eccezioni, in ordine di precedenza:
	 * <ol>
	 * <li>per chi non e` gestore restano sempre esclusi, come avveniva prima
	 *     dell'introduzione del parametro;</li>
	 * <li>il parametro esplicito, quando presente, decide;</li>
	 * <li>in sua assenza, un filtro `stato` che chiede esplicitamente lo stato archiviato
	 *     e` gia` di per se` una richiesta esplicita e non va contraddetto dal default.</li>
	 * </ol>
	 *
	 * @param stato filtro per stato della richiesta, {@code null} dove l'endpoint non lo prevede
	 */
	private FiltroArchiviati getFiltroArchiviati(FiltroArchiviatiEnum archiviati, List<String> stato, String statoArchiviato) {
		if(!this.coreAuthorization.isAdmin()) {
			return FiltroArchiviati.ESCLUDI;
		}

		if(archiviati != null) {
			switch(archiviati) {
			case INCLUDI: return FiltroArchiviati.INCLUDI;
			case SOLO: return FiltroArchiviati.SOLO;
			case ESCLUDI:
			default: return FiltroArchiviati.ESCLUDI;
			}
		}

		if(stato != null && stato.contains(statoArchiviato)) {
			return FiltroArchiviati.INCLUDI;
		}

		return FiltroArchiviati.ESCLUDI;
	}

	/**
	 * Le viste "operative" della lista servizi sono quelle che mostrano gli elementi su cui
	 * l'utente ha un ruolo: servizi in attesa, i propri servizi (con o senza filtro per ruolo)
	 * e la dashboard. La lista di catalogo (nessuno di questi filtri) non e` una vista operativa
	 * e non va ristretta all'organizzazione di sessione, altrimenti nasconderebbe i servizi
	 * pubblici delle altre organizzazioni, che sono proprio quelli a cui si puo` aderire.
	 */
	private boolean isVistaOperativa(Boolean inAttesa, Boolean mieiServizi, Boolean dashboard, List<RuoloReferenteEnum> ruoloReferente) {
		return Boolean.TRUE.equals(inAttesa)
				|| Boolean.TRUE.equals(mieiServizi)
				|| Boolean.TRUE.equals(dashboard)
				|| (ruoloReferente != null && !ruoloReferente.isEmpty());
	}

	/**
	 * Isolamento multi-organizzazione: nelle viste operative la lista e` ristretta ai servizi
	 * collegati all'organizzazione di sessione (header X-Organization-Context).
	 *
	 * Non si applica a gestore e coordinatore, che hanno visibilita` globale su tutte le
	 * organizzazioni, ne` agli utenti in white list, che nelle stesse viste non ricevono il
	 * filtro per referenze. Senza contesto di sessione (utente con piu` organizzazioni che non
	 * ne ha selezionata alcuna, oppure chiamata diretta all'API) il filtro non si applica.
	 */
	private void applicaFiltroOrganizzazioneSessione(ServizioSpecification specification, boolean admin, boolean anounymous, boolean vistaOperativa) {
		if(!vistaOperativa || admin || anounymous || this.coreAuthorization.isWhiteListed()) {
			return;
		}
		if(this.coreAuthorization.getOrganizationContext() == null
				|| !this.coreAuthorization.getOrganizationContext().hasOrganizzazione()) {
			return;
		}
		specification.setIdOrganizzazioneVisibilita(
				Optional.of(this.coreAuthorization.getOrganizationContext().getIdOrganizzazione()));
	}

	/**
	 * Filtro di visibilita` per utente (referenze, classi, richiedente, servizi pubblici) esteso,
	 * per l'amministratore dell'organizzazione di sessione, ai servizi di cui l'organizzazione e`
	 * titolare (in ogni stato) e a quelli a cui ha aderito.
	 */
	private void applicaFiltroUtente(ServizioSpecification specification, UtenteEntity utente) {
		specification.setUtente(Optional.of(utente));
		specification.setIdOrganizzazioneAmministrata(this.coreAuthorization.getIdOrganizzazioneAmministrataSessione());
	}

	/**
	 * Servizi in attesa di un'azione dell'utente: quelli negli stati in cui agisce secondo il proprio
	 * ruolo (referente del servizio o del dominio, richiedente, amministratore dell'organizzazione
	 * titolare come il referente del dominio) e, per gestore, coordinatore e white list, quelli
	 * negli stati del gestore.
	 */
	private Specification<ServizioEntity> getSpecInAttesa(UtenteEntity utente, boolean statiAdmin) {
		Specification<ServizioEntity> specInAttesa = ServizioSpecificationUtils.byReferenteServizio(utente)
				.and(ServizioSpecificationUtils.byStati(getStatiReferenteServizio()))
				.or(ServizioSpecificationUtils.byReferenteDominio(utente)
						.and(ServizioSpecificationUtils.byStati(getStatiReferenteDominio())))
				.or(ServizioSpecificationUtils.byRichiedente(utente)
						.and(ServizioSpecificationUtils.byStati(getStatiRichiedenteServizio())));
		Optional<Long> idOrganizzazioneAmministrata = this.coreAuthorization.getIdOrganizzazioneAmministrataSessione();
		if(idOrganizzazioneAmministrata.isPresent()) {
			specInAttesa = specInAttesa.or(ServizioSpecificationUtils.byOrganizzazioneTitolare(idOrganizzazioneAmministrata.get())
					.and(ServizioSpecificationUtils.byStati(getStatiReferenteDominio())));
		}
		if(statiAdmin) {
			specInAttesa = specInAttesa.or(ServizioSpecificationUtils.byStati(getStatiAdmin()));
		}
		return specInAttesa;
	}

	private List<String> getStatiAdmin() {
		return getStati(ConfigurazioneRuolo.GESTORE, Arrays.asList(ConfigurazioneRuolo.RICHIEDENTE, ConfigurazioneRuolo.REFERENTE, ConfigurazioneRuolo.REFERENTE_SUPERIORE));
	}

	private List<String> getStatiReferenteDominio() {
		return getStati(ConfigurazioneRuolo.REFERENTE_SUPERIORE, Arrays.asList(ConfigurazioneRuolo.RICHIEDENTE, ConfigurazioneRuolo.REFERENTE));
	}

	private List<String> getStatiReferenteServizio() {
		return getStati(ConfigurazioneRuolo.REFERENTE, Arrays.asList(ConfigurazioneRuolo.RICHIEDENTE));
	}

	private List<String> getStatiRichiedenteServizio() {
		return getStati(ConfigurazioneRuolo.RICHIEDENTE, new ArrayList<>());
	}

	private List<String> getStati(ConfigurazioneRuolo ruoloAttuale, List<ConfigurazioneRuolo> ruoliInferiori) {
		List<String> cambi = new ArrayList<>();
		for(ConfigurazioneCambioStato cambio: this.configurazione.getServizio().getWorkflow().getCambiStato()) {
			boolean ruoliInferioriPresent = false;
			boolean ruoloPresent = false;
			if(cambio.getStatoSuccessivo()!= null) {
				for(ConfigurazioneRuolo ruolo: cambio.getStatoSuccessivo().getRuoliAbilitati()) {
					if(ruolo.equals(ruoloAttuale)) {
						ruoloPresent = true;
					} else if(ruoliInferiori.contains(ruolo)) {
						ruoliInferioriPresent = true;
					}
				}
				
				if(ruoloPresent && !ruoliInferioriPresent) {
					cambi.add(cambio.getStatoAttuale());
				}
			}
		}
		return cambi;
	}

	private List<String> getStatiDashboard(ConfigurazioneRuolo ruolo) {
		List<ConfigurazioneStatoDashboard> statiDashboard = this.configurazione.getServizio().getWorkflow().getStatiDashboard();
		if (statiDashboard != null) {
			for (ConfigurazioneStatoDashboard sd : statiDashboard) {
				if (sd.getRuolo() != null && sd.getRuolo().equals(ruolo)) {
					return sd.getStati() != null ? sd.getStati() : new ArrayList<>();
				}
			}
		}
		return new ArrayList<>();
	}

	private List<RuoloReferenteEnum> calcolaRuoliReferente(ServizioEntity servizio, UtenteEntity utente,
			Set<Long> dominiReferente, Set<Long> dominiReferenteTecnico, Set<Long> serviziReferente, Set<Long> serviziReferenteTecnico,
			List<UtenteOrganizzazioneEntity> utenteOrganizzazioni) {
		List<RuoloReferenteEnum> ruoli = new ArrayList<>();

		// Verifica se l'utente è referente del dominio del servizio
		if (servizio.getDominio() != null) {
			Long idDominio = servizio.getDominio().getId();
			if (dominiReferente.contains(idDominio)) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_DOMINIO);
			}
			if (dominiReferenteTecnico.contains(idDominio)) {
				ruoli.add(RuoloReferenteEnum.REFERENTE_TECNICO_DOMINIO);
			}
		}

		// Verifica se l'utente è referente del servizio
		if (serviziReferente.contains(servizio.getId())) {
			ruoli.add(RuoloReferenteEnum.REFERENTE_SERVIZIO);
		}
		if (serviziReferenteTecnico.contains(servizio.getId())) {
			ruoli.add(RuoloReferenteEnum.REFERENTE_TECNICO_SERVIZIO);
		}

		// Verifica se l'utente è richiedente del servizio
		if (servizio.getRichiedente() != null && servizio.getRichiedente().getId().equals(utente.getId())) {
			ruoli.add(RuoloReferenteEnum.RICHIEDENTE_SERVIZIO);
		}

		// Ruolo organizzazione: determina il ruolo dell'utente sull'organizzazione di riferimento del servizio
		// (organizzazione del soggetto referente del dominio)
		aggiungiRuoloOrganizzazione(ruoli, utenteOrganizzazioni, getOrganizzazioneContesto(servizio));

		return ruoli;
	}

	/**
	 * Restituisce l'organizzazione di contesto per un servizio, ovvero l'organizzazione
	 * del soggetto referente del dominio. Può essere null se il dominio o il soggetto referente
	 * non sono ancora impostati.
	 */
	private org.govway.catalogo.core.orm.entity.OrganizzazioneEntity getOrganizzazioneContesto(ServizioEntity servizio) {
		if (servizio.getDominio() == null) {
			return null;
		}
		if (servizio.getDominio().getSoggettoReferente() == null) {
			return null;
		}
		return servizio.getDominio().getSoggettoReferente().getOrganizzazione();
	}

	/**
	 * Aggiunge alla lista dei ruoli il ruolo per-organizzazione dell'utente sull'organizzazione
	 * di contesto (se presente). Se l'utente non ha un'associazione con l'organizzazione, oppure
	 * l'associazione ha ruolo null (nessun ruolo / sola lettura), non aggiunge nulla.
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
				switch (ruoloOrg) {
				case AMMINISTRATORE_ORGANIZZAZIONE:
					ruoli.add(RuoloReferenteEnum.AMMINISTRATORE_ORGANIZZAZIONE);
					break;
				case OPERATORE_API:
					ruoli.add(RuoloReferenteEnum.OPERATORE_API);
					break;
				}
				return;
			}
		}
	}

	@Override
	public ResponseEntity<Resource> getImmagineServizio(UUID idServizio) {
		try {

			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");  
				ServizioEntity entity = this.findOne(idServizio);
				this.logger.debug("Autorizzazione completata con successo");     

				if(entity.getImmagine() == null) {
					throw new NotFoundException(ErrorCode.DOC_404_IMAGE, Map.of("idServizio", idServizio.toString()));
				}
				Resource resource = new ByteArrayResource(entity.getImmagine().getRawData());
				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.status(HttpStatus.OK)
						.header("Content-Type", entity.getImmagine().getTipo())
						.header("Content-Length", entity.getImmagine().getRawData().length + "")
						//						.header("Content-Disposition", "attachment; filename="+entity.getImmagine().getFilename())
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
	public ResponseEntity<Void> deleteMessaggioServizio(UUID idServizio, UUID idMessaggio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				MessaggioServizioEntity entity = this.service.findMessaggioServizio(idServizio, idMessaggio)
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_MESSAGGIO, Map.of("idMessaggio", idMessaggio.toString())));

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
	public ResponseEntity<Allegato> updateAllegatoServizio(UUID idServizio, UUID idAllegato, AllegatoUpdate allegatoUpdate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				
				this.findOne(idServizio);

				AllegatoServizioEntity entity = this.service.findAllegatoServizio(idServizio, idAllegato)
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_ALLEGATO_SERVIZIO, Map.of("idAllegato", idAllegato.toString())));

				this.getServizioAuthorization(entity.getServizio()).authorizeModifica(entity.getServizio(), Arrays.asList(ConfigurazioneClasseDato.GENERICO));

				this.logger.debug("Autorizzazione completata con successo");     

				if(!this.configurazione.getServizio().getVisibilitaAllegatiConsentite().contains(allegatoUpdate.getVisibilita())) {
					throw new BadRequestException(ErrorCode.SRV_400_INVALID);
				}
				
				String key = allegatoUpdate.getFilename()+ "_" + this.allegatoAssembler.toTipologia(allegatoUpdate.getTipologia());
				String keyString = "Nome: " + allegatoUpdate.getFilename()+ " di tipo: " + allegatoUpdate.getTipologia();

				
				if(entity.getServizio().getAllegati().stream().anyMatch(a-> !idAllegato.toString().equals(a.getDocumento().getUuid()) && key.equals(a.getDocumento().getFilename()+ "_" + a.getTipologia()))) {
					throw new BadRequestException(ErrorCode.SRV_400_DUPLICATE, Map.of("allegato", keyString));
				}

				this.allegatoAssembler.toEntity(allegatoUpdate,entity);

				this.service.save(entity);
				Allegato model = this.allegatoAssembler.toModel(entity);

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
	public ResponseEntity<ItemMessaggio> updateMessaggioServizio(UUID idServizio, UUID idMessaggio,
			MessaggioUpdate messaggioUpdate) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ..."); 
				
				this.findOne(idServizio);

				MessaggioServizioEntity entity = this.service.findMessaggioServizio(idServizio, idMessaggio)
						.stream()
						.filter(m -> m.getUuid().equals(idMessaggio.toString())).findAny()
						.orElseThrow(() -> new NotFoundException(ErrorCode.DOC_404_MESSAGGIO, Map.of("idMessaggio", idMessaggio.toString())));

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
	public ResponseEntity<PagedModelAllegato> listAllegatiServizio(UUID idServizio, String q, String filename,
			TipologiaAllegatoEnum tipologiaAllegato, VisibilitaAllegatoEnum visibilitaAllegato, 
			Integer page, Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     

				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     

				AllegatoServizioSpecification spec = new AllegatoServizioSpecification();
				spec.setQ(Optional.ofNullable(q));
				spec.setFilename(Optional.ofNullable(filename));
				spec.setIdServizio(Optional.of(idServizio));

				if(tipologiaAllegato != null) {
					spec.setTipologia(Optional.of(allegatoAssembler.toTipologia(tipologiaAllegato)));
				}

				List<VISIBILITA> lstVisibilita = this.getServizioAuthorization(entity).getVisibilitaAllegato(entity);
				
				if(visibilitaAllegato != null) {
					VISIBILITA visibilita = allegatoAssembler.toVisibilita(visibilitaAllegato);
					if(lstVisibilita == null || lstVisibilita.contains(visibilita)) {
						spec.setVisibilita(Arrays.asList(visibilita));
					} else {
						spec.setVisibilita(new ArrayList<>());
					}
				} else {
					spec.setVisibilita(lstVisibilita);
				}

				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, Arrays.asList("documento.filename"));

				Page<AllegatoServizioEntity> findAll = service.findAllAllegatiServizio(spec, pageable);

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				PagedModel<Allegato> lst = allegatoPagedResourceAssembler.toModel(findAll, this.allegatoAssembler, link);

				PagedModelAllegato list = new PagedModelAllegato();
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
	public ResponseEntity<Void> deleteServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);

				// registro di audit: a cancellazione avvenuta il servizio non e` piu` leggibile
				this.auditContesto.registraServizio(entity, () -> this.getServizioAuthorization(entity).getRuoliUtenteSessione(entity));
				this.getServizioAuthorization(entity).authorizeDelete(entity);
				this.logger.debug("Autorizzazione completata con successo");
				Optional<MotivoNonEliminabile> motivo = service.getMotivoNonEliminabile(entity);
				if (motivo.isPresent()) {
				    throw new BadRequestException(toErrorCode(motivo.get()));
				}

				// Cancellazione degli allegati del servizio
				AllegatoServizioSpecification spec = new AllegatoServizioSpecification();
				spec.setIdServizio(Optional.of(idServizio));
				Page<AllegatoServizioEntity> allegati = service.findAllAllegatiServizio(spec, Pageable.unpaged());
				for (AllegatoServizioEntity allegato : allegati.getContent()) {
				    this.service.delete(allegato);
				}

				service.delete(entity);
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
	public ResponseEntity<PagedModelItemServizioGruppo> listServiziGruppi(UUID idGruppoPadre, Boolean gruppoPadreNull, TipoServizio tipo, FiltroArchiviatiEnum archiviati, String q, 
			Integer page, Integer size, List<String> sort) {
		try {
			
			this.logger.info("Invocazione in corso ...");     
			this.servizioAuthorization.authorizeList();
			this.logger.debug("Autorizzazione completata con successo");     
			return this.service.runTransaction( () -> {

				this.logger.info("PRE init Specification");

				ServizioGruppoSpecification specification = new ServizioGruppoSpecification();
				specification.setGruppo(Optional.ofNullable(idGruppoPadre));
				specification.setGruppoPadreNull(Optional.ofNullable(gruppoPadreNull));
				specification.setQ(Optional.ofNullable(q));
				specification.setUtenteAdmin(Optional.of(this.coreAuthorization.isAdmin()));
				// Stessi stati del ramo pubblico usati per idsServiziVisibili (e da listServizi): se divergono,
				// un gruppo puo` risultare non vuoto in elenco ma vuoto una volta aperto.
				specification.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());

				final org.govway.catalogo.core.orm.entity.TipoServizio tipoComponente = tipo != null ? this.dettaglioAssembler.toTipo(tipo) : null;
				if(tipoComponente != null) {
					specification.setTipoComponente(Optional.of(tipoComponente));
				}

				String statoArchiviato = getStatoArchiviatoServizio();
				FiltroArchiviati filtroArchiviati = getFiltroArchiviati(archiviati, null, statoArchiviato);
				specification.setStatoArchiviato(statoArchiviato);
				specification.setFiltroArchiviati(filtroArchiviati);

				this.logger.info("POST init Specification");

				this.logger.info("PRE isAdmin");
				boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();
				this.logger.info("POST isAdmin");
				this.logger.info("PRE isAnounymous");
				boolean anounymous = this.coreAuthorization.isAnounymous();
				this.logger.info("POST isAnounymous");

				if(!admin) {
					if(anounymous) {
						specification.setUtente(Optional.of(new UtenteEntity()));
					} else {
						this.logger.info("PRE getUtenteSessione");
						UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
						this.logger.info("POST getUtenteSessione");
						specification.setUtente(Optional.of(utente));
						specification.setIdOrganizzazioneAmministrata(this.coreAuthorization.getIdOrganizzazioneAmministrataSessione());
					}
				}
				
//				PageRequest pageable = PageRequest.of(0, Integer.MAX_VALUE, (sort != null) ? Sort.by(sort.toArray(new String[]{})): Sort.by("nome","versione"));
				CustomPageRequest pageable = new CustomPageRequest(0, Integer.MAX_VALUE, sort, Arrays.asList("nome","versione"));

				this.logger.info("PRE findAllServiziGruppi");
				Page<ServizioGruppoEntity> findAll = this.service.findAllServiziGruppi(
						specification,
						pageable
						);

				this.logger.info("POST findAllServiziGruppi");

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				this.logger.info("PRE filtered");
				UtenteEntity utenteSessione = this.coreAuthorization.getUtenteSessione();

				// Visibilita` in BULK: una sola query restituisce gli id dei servizi visibili all'utente,
				// riusando la stessa ServizioSpecification che listServizi applica (referente servizio/dominio,
				// classi, richiedente, referente/richiedente adesione, ramo PUBBLICO+stati). Sostituisce la
				// navigazione in memoria di referenti e di TUTTE le adesioni per ogni servizio di ogni gruppo.
				// Per admin/coordinatore ogni servizio e` visibile: il set resta null (come gia` faceva
				// isVisibile) a meno che il filtro sugli archiviati non richieda comunque una selezione.
				Set<Long> idsServiziVisibili = null;
				boolean vedeTuttiIServizi = this.coreAuthorization.isAdmin(utenteSessione) || this.coreAuthorization.isCoordinatore(utenteSessione);
				// Il calcolo serve anche ad admin/coordinatore quando gli archiviati sono filtrati: senza,
				// un gruppo i cui servizi sono tutti esclusi resterebbe in elenco pur risultando vuoto.
				if(!vedeTuttiIServizi || filtroArchiviati != FiltroArchiviati.INCLUDI) {
					ServizioSpecification specVisibilita = new ServizioSpecification();
					if(!vedeTuttiIServizi) {
						// Accesso anonimo: getUtenteSessione() puo` restituire null (consentiAccessoAnonimo=true).
						// Usa un UtenteEntity "vuoto" come gia` fa il filtro principale (vedi ramo `anounymous` sopra),
						// evitando l'NPE di Optional.of(null).
						specVisibilita.setUtente(Optional.of(utenteSessione != null ? utenteSessione : new UtenteEntity()));
						specVisibilita.setIdOrganizzazioneAmministrata(this.coreAuthorization.getIdOrganizzazioneAmministrataSessione());
						specVisibilita.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());
						specVisibilita.setUtenteAdmin(Optional.of(false));
					}
					specVisibilita.setStatoArchiviato(statoArchiviato);
					specVisibilita.setFiltroArchiviati(filtroArchiviati);
					idsServiziVisibili = this.service.findIds(specVisibilita);
				}
				final Set<Long> idsVisibili = idsServiziVisibili;

				List<ServizioGruppoEntity> filtered = findAll
														.stream()
														.filter(sg -> !isEmpty(sg, idsVisibili, tipoComponente))
														.collect(Collectors.toList());

				this.logger.info("POST filtered");
				this.logger.info("PRE assembler");
				PagedModel<ItemServizioGruppo> lst = pagedResourceServizioGruppoAssembler.toModel(new PageImpl<>(filtered, pageable, filtered.size()), this.itemServizioGruppoAssembler, link);

				this.logger.info("POST assembler");
				this.logger.info("PRE pagedmodel");
				PagedModelItemServizioGruppo list = new PagedModelItemServizioGruppo();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));
				list.add(lst.getLinks());
				list.setPage(new PageMetadata().size((long)filtered.size()).number(0L).totalElements((long)filtered.size()).totalPages(1L));
				this.logger.info("POST pagedmodel");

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
	public ResponseEntity<List<ServizioDisclaimer>> getDisclaimersServizio(UUID idServizio, String languageCode, List<String> profilo) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");

				// profili aggiuntivi (es. API in creazione non ancora associata al servizio):
				// quelli non presenti in configurazione sono ignorati
				List<String> profiliAggiuntivi = List.of();
				if(profilo != null && !profilo.isEmpty()) {
					List<String> profiliValidi = this.configurazione.getServizio().getApi().getProfili().stream()
							.map(p -> p.getCodiceInterno())
							.toList();
					profiliAggiuntivi = profilo.stream()
							.filter(profiliValidi::contains)
							.toList();
				}

				List<ServizioDisclaimer> disclaimers = this.disclaimerService.resolveDisclaimersServizio(entity, languageCode, profiliAggiuntivi);

				this.logger.info("Invocazione completata con successo");

				return ResponseEntity.ok(disclaimers);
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

	private ServizioEntity findOne(UUID idServizio) {
		
		UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
		
		ServizioSpecification aspec = new ServizioSpecification();
		aspec.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());

		boolean admin = this.coreAuthorization.isAdmin() || this.coreAuthorization.isCoordinatore();

		if(!admin) {
			if(this.coreAuthorization.isAnounymous()) {
				aspec.setUtente(Optional.of(new UtenteEntity()));
			} else {
				applicaFiltroUtente(aspec, utente);
			}
		}

		aspec.setIdServizi(List.of(idServizio));

		return this.service.findOne(aspec).orElseThrow(() -> new NotFoundException(ErrorCode.SRV_404, Map.of("idServizio", idServizio.toString())));

	}
	

	/*
	private boolean isEmpty(ServizioGruppoEntity sg) {
		if(sg.getTipo().equals(TipoServizioGruppoEnum.SERVIZIO)) {
			return false;
		}
		Optional<GruppoEntity> gruppoEntity = this.gruppoService.find(UUID.fromString(sg.getIdEntita()));
		GruppoEntity gruppo = null;
		if(gruppoEntity.isPresent())
			gruppoEntity.get();

		return isEmpty(gruppo);	
	}
	 */
	
	private boolean isEmpty(ServizioGruppoEntity sg, Set<Long> idsServiziVisibili, org.govway.catalogo.core.orm.entity.TipoServizio tipoComponente) {
	    if (sg.getTipo().equals(TipoServizioGruppoEnum.SERVIZIO)) {
	        return false;
	    }

	    Optional<GruppoEntity> gruppoEntity = this.gruppoService.find(UUID.fromString(sg.getIdEntita()));

	    if (gruppoEntity.isPresent()) {
	        return isEmpty(gruppoEntity.get(), idsServiziVisibili, tipoComponente);
	    }

	    return true;
	}

	/**
	 * Un gruppo e` "vuoto" (da nascondere) se non contiene, ne` direttamente ne` nei sottogruppi,
	 * alcun servizio visibile all'utente. La visibilita` e` pre-calcolata in BULK dal chiamante:
	 * {@code idsServiziVisibili} contiene gli id dei servizi visibili, oppure e` {@code null} per
	 * admin/coordinatore (ogni servizio e` visibile). Cosi` qui si naviga solo l'alberatura
	 * gruppi/servizi (leggera), senza toccare referenti e adesioni di ogni servizio.
	 * Se {@code tipoComponente} e` valorizzato, servizi e sottogruppi di tipo diverso non contano: il
	 * contenuto del gruppo (filtrato per tipo componente) non li mostrerebbe.
	 */
	private boolean isEmpty(GruppoEntity gruppo, Set<Long> idsServiziVisibili, org.govway.catalogo.core.orm.entity.TipoServizio tipoComponente) {

		for(ServizioEntity servizio: gruppo.getServizi()) {
			if(tipoComponente != null && !tipoComponente.equals(servizio.getTipo())) {
				continue;
			}
			if(idsServiziVisibili == null || idsServiziVisibili.contains(servizio.getId())) {
				return false;
			}
		}

		for(GruppoEntity figlio: gruppo.getFigli()) {
			if(tipoComponente != null && !tipoComponente.equals(figlio.getTipo())) {
				continue;
			}
			if(!isEmpty(figlio, idsServiziVisibili, tipoComponente)) {
				return false;
			}
		}

		return true;
	}

	@Override
	public ResponseEntity<PagedModelItemOrganizzazione> listOrganizzazioniAmmissibili(UUID idServizio, String q, Integer page,
	Integer size, List<String> sort) {
		try {
			return this.service.runTransaction( () -> {

				OrganizzazioneSpecification specification = new OrganizzazioneSpecification();
				specification.setAderente(Optional.of(true));
				specification.setQ(Optional.ofNullable(q));

				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);
				
				this.logger.debug("Autorizzazione completata con successo");     

				Page<OrganizzazioneEntity> findAllUnf = this.organizzazioneService.findAll(
						specification,
						Pageable.unpaged()
						);
				
				
				List<OrganizzazioneEntity> findAllFiltered = new ArrayList<>();
				
				if(!entity.isMultiAdesione()) {
					Set<Long> setSoggetti = entity.getAdesioni().stream().map(a -> a.getSoggetto().getId()).collect(Collectors.toSet());
					for(OrganizzazioneEntity o: findAllUnf) {
						boolean existsSoggetto = false;
						for(SoggettoEntity s: o.getSoggetti()) {
							if(!setSoggetti.contains(s.getId())) {
								existsSoggetto = true;
							}
						}
						
						if(existsSoggetto) {
							findAllFiltered.add(o);
						}
					}
				} else {
					findAllFiltered = findAllUnf.getContent();
				}
				
				Page<OrganizzazioneEntity> findAll = new PageImpl<>(findAllFiltered);

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				PagedModel<ItemOrganizzazione> lst = pagedResourceOrganizzazioneAssembler.toModel(findAll, this.itemOrganizzazioneAssembler, link);

				PagedModelItemOrganizzazione list = new PagedModelItemOrganizzazione();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));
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
	public ResponseEntity<ItemGruppo> addGruppoServizio(UUID idServizio, UUID idGruppo) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     

				GruppoEntity gentity = this.gruppoService.find(idGruppo)
						.orElseThrow(() -> new NotFoundException(ErrorCode.GRP_404, Map.of("idGruppo", idGruppo.toString())));

				boolean added = entity.getGruppi().add(gentity);
				if(!added) {
					throw new ConflictException(ErrorCode.SRV_409_GROUP, Map.of("gruppo", gentity.getNome()));
				}
				
//				this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.GENERICO));
				
				if(!entity.getTipo().equals(gentity.getTipo())) {
					throw new RichiestaNonValidaSemanticamenteException(ErrorCode.VAL_400_FORMAT);
				}
				
				this.service.save(entity);
				ItemGruppo model = this.itemGruppoAssembler.toModel(gentity);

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
	public ResponseEntity<Void> deleteGruppoServizio(UUID idServizio, UUID idGruppo) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     

				GruppoEntity gentity = this.gruppoService.find(idGruppo)
						.orElseThrow(() -> new NotFoundException(ErrorCode.GRP_404, Map.of("idGruppo", idGruppo.toString())));

				entity.getGruppi().remove(gentity);
//				this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.GENERICO));

				this.service.save(entity);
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
	public ResponseEntity<ListItemGruppo> listGruppiServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     


				ListItemGruppo list = new ListItemGruppo();
				List<ItemGruppo> lstGruppi = new ArrayList<>();
				for(GruppoEntity g: entity.getGruppi()) {
					lstGruppi.add(this.itemGruppoAssembler.toModel(g));
				}
				list.setContent(lstGruppi);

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
	public ResponseEntity<Grant> getGrantServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				if(this.coreAuthorization.isAnounymous() && this.configurazione.getUtente().isConsentiAccessoAnonimo()) {

					Grant grant = new Grant();

					grant.setRuoli(new ArrayList<>());

					grant.setIdentificativo(GrantType.NESSUNO);
					grant.setReferenti(GrantType.NESSUNO);
					grant.setSpecifica(GrantType.NESSUNO);
					grant.setGenerico(GrantType.NESSUNO);
					grant.setCollaudo(GrantType.NESSUNO);
					grant.setProduzione(GrantType.NESSUNO);
					grant.setComunicazioni(GrantType.NESSUNO);

					return ResponseEntity.ok(grant);
				}
				
				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);
				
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

	/**
	 * Soggetti che si possono associare alle API del servizio con i profili indicati (Issue 479): il primo e` quello
	 * associato automaticamente. Serve alla console del gestore per proporre la scelta del soggetto.
	 */
	@Override
	public ResponseEntity<ListItemSoggetto> listSoggettiApiServizio(UUID idServizio, List<String> profilo) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");
				this.coreAuthorization.requireLogged();

				ServizioEntity entity = this.findOne(idServizio);
				this.logger.debug("Autorizzazione completata con successo");

				List<String> profili = profilo != null ? profilo : List.of();
				ListItemSoggetto lst = new ListItemSoggetto();
				lst.setContent(this.soggettoApiService.getSoggettiAmmessi(entity.getDominio(), profili).stream()
						.map(this.soggettoItemAssembler::toModel)
						.collect(Collectors.toList()));

				this.logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(lst);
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
	public ResponseEntity<ListItemCategoria> addCategorieServizio(UUID idServizio, CategorieCreate categorieCreate) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     

				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     

				List<CategoriaEntity> cLst = new ArrayList<>();
				
				for(UUID id: categorieCreate.getCategorie()) {
					CategoriaEntity centity = this.tassonomiaService.findCategoria(id)
							.orElseThrow(() -> new NotFoundException(ErrorCode.CAT_404, Map.of("idCategoria", id.toString())));

					if(!centity.getFigli().isEmpty()) {
						throw new ConflictException(ErrorCode.CAT_409, Map.of("nome", centity.getNome(), "tassonomia", centity.getTassonomia().getNome()));
					}
					
					boolean added = entity.getCategorie().add(centity);
					if(!added) {
						throw new ConflictException(ErrorCode.CAT_409, Map.of("nome", centity.getNome(), "tassonomia", centity.getTassonomia().getNome()));
					}
					
					cLst.add(centity);					
				}
				
				this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.SPECIFICA));
				
				this.service.save(entity);
				
				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


				ListItemCategoria model = new ListItemCategoria();

				model.setContent(cLst.stream().map(e -> this.categoriaServizioItemAssembler.toModel(e)).collect(Collectors.toList()));
				model.add(link);
				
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
	public ResponseEntity<Void> deleteCategoriaServizio(UUID idServizio, UUID idCategoria) {
		try {
			return this.service.runTransaction(() -> {
				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     

				CategoriaEntity centity = this.tassonomiaService.findCategoria(idCategoria)
						.orElseThrow(() -> new NotFoundException(ErrorCode.CAT_404, Map.of("idCategoria", idCategoria.toString())));

				entity.getCategorie().remove(centity);
				this.getServizioAuthorization(entity).authorizeModifica(entity, Arrays.asList(ConfigurazioneClasseDato.SPECIFICA));

				this.service.save(entity);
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
	public ResponseEntity<ListItemCategoria> listCategorieServizio(UUID idServizio) {
		try {
			return this.service.runTransaction( () -> {

				this.logger.info("Invocazione in corso ...");     
				ServizioEntity entity = this.findOne(idServizio);

				this.logger.debug("Autorizzazione completata con successo");     



				ListItemCategoria list = new ListItemCategoria();
				List<ItemCategoriaServizio> lstCategorie = new ArrayList<>();
				for(CategoriaEntity g: entity.getCategorie()) {
					lstCategorie.add(this.categoriaServizioItemAssembler.toModel(g));
				}

				Comparator<? super ItemCategoriaServizio> c = new Comparator<>() {

					@Override
					public int compare(ItemCategoriaServizio o1, ItemCategoriaServizio o2) {

						String p1 = o1.getPathCategoria().stream().map(e -> e.getNome()).collect(Collectors.joining());
						String p2 = o2.getPathCategoria().stream().map(e -> e.getNome()).collect(Collectors.joining());

						return p1.compareTo(p2);
					}
				};

				lstCategorie= lstCategorie.stream().sorted(c).collect(Collectors.toList());

				list.setContent(lstCategorie);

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
	public ResponseEntity<Servizio> associaComponentePackage(UUID idPackage, UUID idComponente) {
		try {
			return this.service.runTransaction( () -> {

					this.logger.info("Invocazione in corso ...");     
					this.findOne(idPackage);

					this.logger.debug("Autorizzazione completata con successo");     

					ServizioSpecification specification = new ServizioSpecification();
					specification.set_package(Optional.of(true));
					specification.setIdServizi(List.of(idPackage));
					
					ServizioEntity _package = this.service.findOne(specification)
							.orElseThrow(() -> new NotFoundException(ErrorCode.SRV_404_PACKAGE, Map.of("idPackage", idPackage.toString())));

					ServizioEntity componente = this.findOne(idComponente);

					PackageServizioEntity pse = new PackageServizioEntity();
					pse.set_package(_package);
					pse.setServizio(componente);
					
					_package.getComponenti().add(pse);
					
					this.packageAuthorization.authorizeGet(_package);

					this.service.save(_package);
					
					Servizio model = this.dettaglioAssembler.toModel(_package);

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
	public ResponseEntity<Void> deleteComponentePackage(UUID idPackage, UUID idComponente) {
		try {
			return this.service.runTransaction( () -> {

					this.logger.info("Invocazione in corso ...");     
					
					this.findOne(idPackage);
					this.findOne(idComponente);
					this.logger.debug("Autorizzazione completata con successo");     

					PackageServizioSpecification specification = new PackageServizioSpecification();
					specification.setIdPackage(Optional.of(idPackage));
					specification.setIdComponente(Optional.of(idComponente));
					
					PackageServizioEntity componente = this.service.findOnePackageServizio(specification)
							.orElseThrow(() -> new NotFoundException(ErrorCode.SRV_400_NOT_REGISTERED));

					this.packageAuthorization.authorizeDelete(componente.get_package());
					
					this.service.delete(componente);
					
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
	public ResponseEntity<PagedModelComponente> listComponentiPackage(UUID idPackage, Pageable pageRequest) {
		try {
			return this.service.runTransaction( () -> {

					this.logger.info("Invocazione in corso ...");     
					this.findOne(idPackage);
					this.logger.debug("Autorizzazione completata con successo");     

					ServizioSpecification specification = new ServizioSpecification();
					specification.setIdPackage(Optional.of(idPackage));
					
					PageRequest pageable = pageRequest.getSort().equals(Sort.unsorted()) ?
							PageRequest.of(pageRequest.getPageNumber(), pageRequest.getPageSize(), Sort.by(Order.asc("nome"), Order.asc("versione"))) :
								PageRequest.of(pageRequest.getPageNumber(), pageRequest.getPageSize(), pageRequest.getSort());

					Page<ServizioEntity> findAll = this.service.findAll(
							specification,
							pageable
							);

					this.packageAuthorization.authorizeList();


					Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);


					PagedModel<ItemServizio> lst = pagedResourceAssembler.toModel(findAll, this.itemAssembler, link);

					PagedModelComponente list = new PagedModelComponente();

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

}
