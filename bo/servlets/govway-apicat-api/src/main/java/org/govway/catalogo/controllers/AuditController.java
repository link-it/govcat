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

import java.time.OffsetDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.ApiV1Controller;
import org.govway.catalogo.assembler.AuditItemAssembler;
import org.govway.catalogo.audit.AuditContenuti;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.core.dao.specifications.AuditOperazioneSpecification;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.AuditService;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.servlets.api.AuditApi;
import org.govway.catalogo.servlets.model.AmbienteEnum;
import org.govway.catalogo.servlets.model.AmbitoAuditEnum;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.Audit;
import org.govway.catalogo.servlets.model.EsitoAuditEnum;
import org.govway.catalogo.servlets.model.ItemAudit;
import org.govway.catalogo.servlets.model.OrigineOperazioneEnum;
import org.govway.catalogo.servlets.model.PageMetadata;
import org.govway.catalogo.servlets.model.PagedModelItemAudit;
import org.govway.catalogo.servlets.model.TipoOperazioneAuditEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Ricerca nel registro di audit delle operazioni (Issue 411).
 */
@ApiV1Controller
public class AuditController implements AuditApi {

	private static final Logger logger = LoggerFactory.getLogger(AuditController.class);

	@Autowired
	private AuditService service;

	@Autowired
	private OrganizzazioneService organizzazioneService;

	@Autowired
	private CoreAuthorization coreAuthorization;

	@Autowired
	private AuditItemAssembler itemAssembler;

	@Autowired
	private PagedResourcesAssembler<AuditOperazioneEntity> pagedResourceAssembler;

	@Autowired
	private AuditContenuti auditContenuti;

	/**
	 * Dettaglio di un'operazione con i suoi contenuti. La visibilita` e` quella della lista: un'operazione
	 * non visibile all'utente risponde 404 come una inesistente.
	 */
	@Override
	public ResponseEntity<Audit> getAudit(UUID idOperazione) {
		try {
			logger.info("Invocazione in corso ...");

			return this.service.runTransaction(() -> {
				this.coreAuthorization.requireLogged();

				AuditOperazioneSpecification spec = new AuditOperazioneSpecification();
				spec.setIdOperazione(Optional.of(idOperazione.toString()));
				applicaVisibilita(spec);

				AuditOperazioneEntity entity = this.service.findOne(spec)
						.orElseThrow(() -> new NotFoundException(ErrorCode.AUD_404, Map.of("idOperazione", idOperazione.toString())));
				boolean conContenuti = this.auditContenuti.getModalita() != AnalisiContenutiAuditEnum.DISABLED;

				logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(this.itemAssembler.toAudit(entity, conContenuti));
			});
		} catch(RuntimeException e) {
			logger.error("Invocazione terminata con errore '4xx': " + e.getMessage(), e);
			throw e;
		} catch(Throwable e) {
			logger.error("Invocazione terminata con errore: " + e.getMessage(), e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	@Override
	public ResponseEntity<PagedModelItemAudit> listAudit(OffsetDateTime dataDa, OffsetDateTime dataA, UUID idUtente,
			String principal, OrigineOperazioneEnum origine, AmbitoAuditEnum ambito, TipoOperazioneAuditEnum tipoOperazione,
			String operazione, String tipoRisorsa, String idRisorsa, UUID idServizio, UUID idAdesione, UUID idApi,
			UUID idOrganizzazione, EsitoAuditEnum esito, AmbienteEnum ambiente, Integer page, Integer size,
			List<String> sort) {
		try {
			logger.info("Invocazione in corso ...");

			return this.service.runTransaction(() -> {
				this.coreAuthorization.requireLogged();

				AuditOperazioneSpecification spec = new AuditOperazioneSpecification();
				spec.setDataDa(Optional.ofNullable(dataDa).map(d -> Date.from(d.toInstant())));
				spec.setDataA(Optional.ofNullable(dataA).map(d -> Date.from(d.toInstant())));
				spec.setIdUtente(Optional.ofNullable(idUtente).map(UUID::toString));
				spec.setPrincipal(Optional.ofNullable(principal));
				spec.setOrigine(Optional.ofNullable(AuditItemAssembler.toOrigine(origine)));
				spec.setAmbito(Optional.ofNullable(AuditItemAssembler.toAmbito(ambito)));
				spec.setTipoOperazione(Optional.ofNullable(AuditItemAssembler.toTipoOperazione(tipoOperazione)));
				spec.setOperazione(Optional.ofNullable(operazione));
				spec.setTipoRisorsa(Optional.ofNullable(tipoRisorsa));
				spec.setIdRisorsa(Optional.ofNullable(idRisorsa));
				spec.setIdServizio(Optional.ofNullable(idServizio).map(UUID::toString));
				spec.setIdAdesione(Optional.ofNullable(idAdesione).map(UUID::toString));
				spec.setIdApi(Optional.ofNullable(idApi).map(UUID::toString));
				spec.setIdOrganizzazione(Optional.ofNullable(idOrganizzazione).map(UUID::toString));
				spec.setEsito(Optional.ofNullable(AuditItemAssembler.toEsito(esito)));
				spec.setAmbiente(Optional.ofNullable(ambiente).map(AmbienteEnum::getValue));
				applicaVisibilita(spec);

				CustomPageRequest pageable = new CustomPageRequest(page, size, sort, List.of("data,desc"));
				Page<AuditOperazioneEntity> findAll = this.service.findAll(spec, pageable);

				Link link = Link.of(ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString(), IanaLinkRelations.SELF);
				PagedModel<ItemAudit> lst = this.pagedResourceAssembler.toModel(findAll, this.itemAssembler, link);

				PagedModelItemAudit list = new PagedModelItemAudit();
				list.setContent(lst.getContent().stream().collect(Collectors.toList()));
				list.add(lst.getLinks());
				list.setPage(new PageMetadata().size((long) findAll.getSize()).number((long) findAll.getNumber())
						.totalElements(findAll.getTotalElements()).totalPages((long) findAll.getTotalPages()));

				logger.info("Invocazione completata con successo");
				return ResponseEntity.ok(list);
			});
		} catch(RuntimeException e) {
			logger.error("Invocazione terminata con errore '4xx': " + e.getMessage(), e);
			throw e;
		} catch(Throwable e) {
			logger.error("Invocazione terminata con errore: " + e.getMessage(), e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	/**
	 * Filtri impliciti: gestore e coordinatore vedono tutto il registro; l'amministratore di
	 * organizzazione le proprie operazioni e quelle che riguardano l'organizzazione di sessione;
	 * ogni altro utente solo le proprie operazioni.
	 */
	private void applicaVisibilita(AuditOperazioneSpecification spec) {
		UtenteEntity utente = this.coreAuthorization.getUtenteSessione();
		if(this.coreAuthorization.isAdmin(utente) || this.coreAuthorization.isCoordinatore(utente)) {
			return;
		}
		spec.setVisibilitaIdUtente(Optional.of(utente.getIdUtente()));
		this.coreAuthorization.getIdOrganizzazioneAmministrataSessione()
			.flatMap(this.organizzazioneService::findById)
			.ifPresent(org -> spec.setVisibilitaIdOrganizzazione(Optional.of(org.getIdOrganizzazione())));
	}
}
