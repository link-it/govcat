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

import java.util.Map;
import java.util.UUID;

import org.govway.catalogo.controllers.SoggettiController;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.services.OrganizzazioneService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.services.SoggettoApiService;
import org.govway.catalogo.servlets.model.Soggetto;
import org.govway.catalogo.servlets.model.SoggettoCreate;
import org.govway.catalogo.servlets.model.SoggettoUpdate;
import org.govway.catalogo.servlets.model.TipoSoggettoGateway;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport;

public class SoggettoDettaglioAssembler extends RepresentationModelAssemblerSupport<SoggettoEntity, Soggetto> {

	@Autowired
	private OrganizzazioneService orgBd;

	@Autowired
	private OrganizzazioneItemAssembler organizzazioneItemAssembler;

	public SoggettoDettaglioAssembler() {
		super(SoggettiController.class, Soggetto.class);
	}

	@Override
	public Soggetto toModel(SoggettoEntity entity) {
		
		Soggetto dettaglio = instantiateModel(entity);

		BeanUtils.copyProperties(entity, dettaglio);

		dettaglio.setIdSoggetto(UUID.fromString(entity.getIdSoggetto()));
		dettaglio.setOrganizzazione(organizzazioneItemAssembler.toModel(entity.getOrganizzazione()));

		if(entity.getTipoGateway() != null) {
			dettaglio.setTipoGateway(toTipoGateway(entity.getTipoGateway()));
		}

		dettaglio.setVincolaSkipCollaudo(isVincolaSkipCollaudo(entity));
		dettaglio.setVincolaAderente(isVincolaAderente(entity));
		dettaglio.setVincolaReferente(isVincolaReferente(entity));

		return dettaglio;
	}
	
	public Boolean isVincolaReferente(SoggettoEntity entity) {
		return !entity.getDomini().isEmpty() || !entity.getDominiAssociati().isEmpty();
	}

	/**
	 * I soggetti di un dominio appartengono tutti alla stessa organizzazione (Issue 479): un soggetto non puo` passare
	 * a un'altra organizzazione se nei suoi domini ci sono altri soggetti. Per spostare un dominio si cambia prima il
	 * suo soggetto referente.
	 */
	private void checkOrganizzazioneDomini(SoggettoEntity entity) {
		Long idOrganizzazione = entity.getOrganizzazione().getId();
		for(DominioEntity dominio: entity.getDominiAssociati()) {
			boolean altraOrganizzazione = SoggettoApiService.getSoggettiDominio(dominio).stream()
					.anyMatch(s -> !s.getOrganizzazione().getId().equals(idOrganizzazione));
			if(altraOrganizzazione) {
				throw new BadRequestException(ErrorCode.SOG_400_DOMINIO_ORGANIZZAZIONE, Map.of("nome", entity.getNome(), "dominio", dominio.getNome()));
			}
		}
	}

	public Boolean isVincolaAderente(SoggettoEntity entity) {
		return !entity.getAdesioni().isEmpty();
	}

	public Boolean isVincolaSkipCollaudo(SoggettoEntity entity) {
		return entity.getDomini().stream().anyMatch(d -> d.isSkipCollaudo());
	}


	public SoggettoEntity toEntity(SoggettoUpdate src, SoggettoEntity entity) {
		BeanUtils.copyProperties(src, entity);
		

		if(src.getTipoGateway() != null) {
			entity.setTipoGateway(getTipoGateway(src.getTipoGateway()));
		} else {
			entity.setTipoGateway(null);
		}

		if(src.isSkipCollaudo() != null) {
			if(!src.isSkipCollaudo() && entity.isSkipCollaudo()) {
				if(isVincolaSkipCollaudo(entity)) {
					throw new BadRequestException(ErrorCode.ORG_400_CONSTRAINT_VIOLATION);
				}
			}
			entity.setSkipCollaudo(src.isSkipCollaudo());
		}


		if(src.isAderente() != null) {
			if(!src.isAderente() && entity.isAderente()) {
				if(isVincolaAderente(entity)) {
					throw new ConflictException(ErrorCode.ORG_409_ADERENTE);
				}
			}
		}
		
		entity.setAderente(src.isAderente());

		if(src.isReferente() != null) {
			if(!src.isReferente() && entity.isReferente()) {
				if(isVincolaReferente(entity)) {
					throw new BadRequestException(ErrorCode.DOM_404, Map.of("idDominio", entity.getIdSoggetto()));
				}
			}
		}
		
		entity.setReferente(src.isReferente());

		entity.setOrganizzazione(orgBd.find(src.getIdOrganizzazione()).orElseThrow(() -> new NotFoundException(ErrorCode.ORG_404, Map.of("idOrganizzazione", src.getIdOrganizzazione().toString()))));
		checkOrganizzazioneDomini(entity);
		return entity;
	}


	public SoggettoEntity toEntity(SoggettoCreate src) {
		SoggettoEntity entity = new SoggettoEntity();
		BeanUtils.copyProperties(src, entity);
		
		if(src.getTipoGateway() != null) {
			entity.setTipoGateway(getTipoGateway(src.getTipoGateway()));
		}

		entity.setSkipCollaudo(src.isSkipCollaudo());
		entity.setAderente(src.isAderente());
		entity.setReferente(src.isReferente());
		entity.setIdSoggetto(UUID.randomUUID().toString());
		entity.setOrganizzazione(orgBd.find(src.getIdOrganizzazione()).orElseThrow(() -> new NotFoundException(ErrorCode.ORG_404, Map.of("idOrganizzazione", src.getIdOrganizzazione().toString()))));
		return entity;
	}

	private String getTipoGateway(TipoSoggettoGateway tipoGateway) {
		return tipoGateway.getValue();
	}

	private TipoSoggettoGateway toTipoGateway(String tipoGateway) {
		return TipoSoggettoGateway.fromValue(tipoGateway);
	}



}
