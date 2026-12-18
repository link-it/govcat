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
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.audit.AuditContesto;
import org.govway.catalogo.authorization.AdesioneAuthorization;
import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.controllers.AdesioniController;
import org.govway.catalogo.core.dao.specifications.ServizioSpecification;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AmbienteEnum;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity.RUOLO;
import org.govway.catalogo.core.orm.entity.ClientAdesioneEntity;
import org.govway.catalogo.core.orm.entity.ClientEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity.VISIBILITA;
import org.govway.catalogo.core.orm.entity.ErogazioneEntity;
import org.govway.catalogo.core.orm.entity.ErogazioneEntity.StatoEnum;
import org.govway.catalogo.core.orm.entity.EstensioneAdesioneEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.StatoAdesioneEntity;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.core.services.ApiService;
import org.govway.catalogo.core.services.ClientService;
import org.govway.catalogo.core.services.ServizioService;
import org.govway.catalogo.core.services.SoggettoService;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.services.SoggettoApiService;
import org.govway.catalogo.servlets.model.Adesione;
import org.govway.catalogo.servlets.model.AdesioneClientCreate;
import org.govway.catalogo.servlets.model.AdesioneClientProposto;
import org.govway.catalogo.servlets.model.AdesioneClientUpdate;
import org.govway.catalogo.servlets.model.AdesioneCreate;
import org.govway.catalogo.servlets.model.AdesioneErogazioneUpdate;
import org.govway.catalogo.servlets.model.AdesioneIdClient;
import org.govway.catalogo.servlets.model.AdesioneIdentificativoUpdate;
import org.govway.catalogo.servlets.model.AuthTypeApiResourceProprietaCustom;
import org.govway.catalogo.servlets.model.ClientRichiesto;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomAdesioneProprietaList;
import org.govway.catalogo.servlets.model.ConfigurazioneCustomProprieta;
import org.govway.catalogo.servlets.model.ConfigurazioneProfilo;
import org.govway.catalogo.servlets.model.DatiCustomAdesioneUpdate;
import org.govway.catalogo.servlets.model.DocumentoCreate;
import org.govway.catalogo.servlets.model.ErogazioneRichiesta;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.ProprietaCustom;
import org.govway.catalogo.servlets.model.ProprietaCustomAdesione;
import org.govway.catalogo.servlets.model.ReferenteCreate;
import org.govway.catalogo.servlets.model.StatoConfigurazioneAutomaticaEnum;
import org.govway.catalogo.servlets.model.StatoUpdate;
import org.govway.catalogo.servlets.model.TipoAdesioneClientUpdateEnum;
import org.govway.catalogo.servlets.model.TipoConfigurazioneCustomProprieta;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport;

public class AdesioneDettaglioAssembler extends RepresentationModelAssemblerSupport<AdesioneEntity, Adesione> {

	@Autowired
	private ServizioService servizioService;

	@Autowired
	private CoreAuthorization coreAuthorization;

	@Autowired
	private org.govway.catalogo.core.services.UtenteService utenteService;

	@Autowired
	private org.govway.catalogo.core.services.OrganizzazioneService organizzazioneService;

	@Autowired
	private ApiService apiService;

	@Autowired
	private SoggettoService soggettoService;

	@Autowired
	private ClientDettaglioAssembler clientDettaglioAssembler;
	
	@Autowired
	private ClientService clientService;
	
	@Autowired
	private AdesioneEngineAssembler adesioneEngineAssembler;
	
	@Autowired
	private SoggettoItemAssembler soggettoAssembler;
	
	@Autowired
	private ServizioItemAssembler servizioAssembler;
	
	@Autowired
	private UtenteItemAssembler utenteAssembler;
	
	@Autowired
	private ReferenteAdesioneAssembler referenteAdesioneAssembler;

	@Autowired
	private DocumentoAssembler documentoAssembler;

	@Autowired
	private Configurazione configurazione;
	
	@Autowired
	private AdesioneAuthorization adesioneAuthorization;   

	@Autowired
	private AuditContesto auditContesto;

	public AdesioneDettaglioAssembler() {
		super(AdesioniController.class, Adesione.class);
	}

	@Override
	public Adesione toModel(AdesioneEntity entity) {
		
		Adesione dettaglio = instantiateModel(entity);

		BeanUtils.copyProperties(entity, dettaglio);

		if(entity.getStato().equals(configurazione.getAdesione().getWorkflow().getStatoArchiviato())) {
			dettaglio.setStatoPrecedente(this.adesioneAuthorization.getStatoPrecedente(entity));
		}
		

		dettaglio.setIdAdesione(UUID.fromString(entity.getIdAdesione()));

		dettaglio.setSoggetto(this.soggettoAssembler.toModel(entity.getSoggetto()));
		dettaglio.setServizio(this.servizioAssembler.toModel(entity.getServizio()));

		dettaglio.setUtenteRichiedente(this.utenteAssembler.toModel(entity.getRichiedente()));
		dettaglio.setDataCreazione(entity.getDataCreazione().toInstant().atOffset(ZoneOffset.UTC));

		if(entity.getDataUltimaModifica()!=null) {
			dettaglio.setDataUltimoAggiornamento(entity.getDataUltimaModifica().toInstant().atOffset(ZoneOffset.UTC));
		}
		if(entity.getUtenteUltimaModifica()!=null) {
			dettaglio.setUtenteUltimoAggiornamento(this.utenteAssembler.toModel(entity.getUtenteUltimaModifica()));
		}

		dettaglio.setStatoConfigurazioneAutomatica(Optional.ofNullable(entity.getStatoConfigurazione()).map(statoConfigurazione -> {
			switch(statoConfigurazione) {
			case FALLITA: return StatoConfigurazioneAutomaticaEnum.FALLITA;
			case IN_CODA: return StatoConfigurazioneAutomaticaEnum.IN_CODA;
			case KO: return StatoConfigurazioneAutomaticaEnum.KO;
			case OK: return StatoConfigurazioneAutomaticaEnum.OK;
			case RETRY: return StatoConfigurazioneAutomaticaEnum.RETRY;
			}
			
			return null;	
		}).orElse(null));

		List<ClientRichiesto> client = this.adesioneAuthorization.getClientRichiesti(entity.getServizio());
		List<ErogazioneRichiesta> erogazioni = this.adesioneAuthorization.getErogazioniRichieste(entity.getServizio());
		dettaglio.setClientRichiesti(client);
		dettaglio.setErogazioniRichieste(erogazioni);
		
		return dettaglio;
	}

	public AdesioneEntity toEntity(AdesioneClientUpdate src, String profilo, boolean collaudo, AdesioneEntity entity) {
		ClientEntity client = null;
		String nomeProposto;
		AmbienteEnum ambiente;
		
		ConfigurazioneProfilo pr = this.configurazione.getServizio().getApi().getProfili()
			.stream()
			.filter(p -> p.getCodiceInterno().equals(profilo))
			.findAny()
			.orElseThrow(() -> new BadRequestException(ErrorCode.GEN_404));

		ambiente = collaudo ? AmbienteEnum.COLLAUDO : AmbienteEnum.PRODUZIONE;

		AmbienteEnum ambienteBody;
		if(src.getTipoClient().equals(TipoAdesioneClientUpdateEnum.RIFERITO)) {
			AdesioneIdClient specSrc = (AdesioneIdClient)src;
			ambienteBody = specSrc.getAmbiente().equals(org.govway.catalogo.servlets.model.AmbienteEnum.COLLAUDO) ? AmbienteEnum.COLLAUDO : AmbienteEnum.PRODUZIONE;

			client = this.clientService.findByNomeSoggettoAmbiente(specSrc.getNome(), specSrc.getIdSoggetto(), ambiente)
			.orElseThrow(() -> new BadRequestException(ErrorCode.CLT_404));

			nomeProposto = null;
			this.clientDettaglioAssembler.checkClientProfilo(pr, client);
		} else if(src.getTipoClient().equals(TipoAdesioneClientUpdateEnum.PROPOSTO)) {

			if(this.configurazione.getAdesione().isVisualizzaElencoClientEsistenti()!= null && this.configurazione.getAdesione().isVisualizzaElencoClientEsistenti()) {
				throw new BadRequestException(ErrorCode.CLT_400_CONFIG, Map.of("expectedType", "elencoClient"));
			}
			AdesioneClientProposto specSrc = (AdesioneClientProposto) src;
			ambienteBody = specSrc.getAmbiente().equals(org.govway.catalogo.servlets.model.AmbienteEnum.COLLAUDO) ? AmbienteEnum.COLLAUDO : AmbienteEnum.PRODUZIONE;
			nomeProposto = specSrc.getNomeProposto();
		} else {
			AdesioneClientCreate specSrc = (AdesioneClientCreate)src;
			ambienteBody = specSrc.getAmbiente().equals(org.govway.catalogo.servlets.model.AmbienteEnum.COLLAUDO) ? AmbienteEnum.COLLAUDO : AmbienteEnum.PRODUZIONE;
			client = clientDettaglioAssembler.toEntity(specSrc);
			nomeProposto = null;

			if(this.clientService.existsByNomeSoggettoAmbiente(client)) {
				throw new ConflictException(ErrorCode.CLT_409, java.util.Map.of("nome", client.getNome(), "soggetto", entity.getSoggetto().getNome(), "ambiente", client.getAmbiente().toString()));
			}
			
			this.clientDettaglioAssembler.checkClientProfilo(pr, client);
			clientService.save(client);
		}

		if(!ambiente.equals(ambienteBody)) {
			throw new BadRequestException(ErrorCode.VAL_400_ENVIRONMENT_MISMATCH, java.util.Map.of("ambienteUrl", ambiente.toString(), "ambienteBody", ambienteBody.toString()));
		}

		// Il soggetto del client (nuovo o riferito) deve coincidere con quello dell'adesione:
		// non e' ammesso associare/creare un client di un soggetto diverso da quello dell'adesione.
		if(client != null && !client.getSoggetto().getIdSoggetto().equals(entity.getSoggetto().getIdSoggetto())) {
			throw new BadRequestException(ErrorCode.CLT_400_SUBJECT_MISMATCH, java.util.Map.of(
					"nomeClient", client.getNome(),
					"soggettoClient", client.getSoggetto().getNome(),
					"soggettoAdesione", entity.getSoggetto().getNome()));
		}

		ClientAdesioneEntity adC = entity.getClient().stream().filter(ac -> ac.getProfilo().equals(profilo) && ac.getAmbiente().equals(ambiente)).findAny()
				.orElseGet(() -> {
					ClientAdesioneEntity adC1 = new ClientAdesioneEntity();
					adC1.setAdesione(entity);
					adC1.setProfilo(profilo);
					adC1.setAmbiente(ambiente);
					
					entity.getClient().add(adC1);
					return adC1;
				});

		if(nomeProposto!=null) {
			adC.setNomeProposto(nomeProposto);
		}
		adC.setClient(client);

		setUltimaModifica(entity);
		return entity;
	}

	public AdesioneEntity toEntity(AdesioneIdentificativoUpdate src, AdesioneEntity entity) {
		boolean skipCollaudoPrecedente = entity.isSkipCollaudo();
		ServizioEntity servizioPrecedente = entity.getServizio();

		BeanUtils.copyProperties(src, entity);
		
		entity.setIdLogico(src.getIdLogico());
		entity.setServizio(getServizio(src.getIdServizio()));

		// Flag non indicato: resta invariato
		boolean skipCollaudo = src.isSkipCollaudo() != null ? src.isSkipCollaudo() : skipCollaudoPrecedente;
		// Le adesioni pregresse senza skip a un servizio senza collaudo restano modificabili:
		// lo skip obbligatorio si verifica solo se cambiano il flag o il servizio
		boolean verificaSkipObbligatorio = skipCollaudo != skipCollaudoPrecedente
				|| !entity.getServizio().equals(servizioPrecedente);
		setSkipCollaudo(skipCollaudo, entity, verificaSkipObbligatorio);

		SoggettoEntity soggettoPrecedente = entity.getSoggetto();
		SoggettoEntity soggetto = getSoggetto(src.getIdSoggetto());

		if(!soggetto.getOrganizzazione().equals(entity.getSoggetto().getOrganizzazione())) {
			throw new BadRequestException(ErrorCode.SOG_400_ORG_MISMATCH, java.util.Map.of("nomeSoggetto", soggetto.getNome(), "nomeOrganizzazione", entity.getSoggetto().getOrganizzazione().getNome()));
		}
		
		entity.setSoggetto(soggetto);
		
		check(entity);
		checkSoggettoFruizione(entity, soggettoPrecedente);

		setUltimaModifica(entity);
		return entity;
	}

	private SoggettoEntity getSoggetto(UUID idSoggetto) {
		SoggettoEntity soggetto = this.soggettoService.find(idSoggetto).
				orElseThrow(() -> new NotFoundException(ErrorCode.SOG_404, java.util.Map.of("idSoggetto", idSoggetto.toString())));
		return soggetto;
	}
	
//	public AdesioneEntity toEntity(AdesioneCollaudoUpdate src, AdesioneEntity entity) {
//		BeanUtils.copyProperties(src, entity);
//		
//		setUltimaModifica(entity);
//		return entity;
//	}
//	
	/**
	 * Lo skip collaudo dell'adesione e` consentito dal dominio del servizio, come per i servizi, ed e`
	 * imposto dal servizio senza collaudo, che non ha un ambiente di collaudo a cui aderire (Issue 478).
	 */
	private void setSkipCollaudo(boolean skipCollaudo, AdesioneEntity entity, boolean verificaSkipObbligatorio) {
		entity.setSkipCollaudo(skipCollaudo);

		ServizioEntity servizio = entity.getServizio();
		if(entity.isSkipCollaudo() && !servizio.getDominio().isSkipCollaudo()) {
			throw new ConflictException(ErrorCode.ADE_409_STATE_SKIP_COLLAUDO, java.util.Map.of("nomeDominio", servizio.getDominio().getNome(),
					"nomeServizio", servizio.getNome(), "versioneServizio", servizio.getVersione()));
		}

		if(verificaSkipObbligatorio && !entity.isSkipCollaudo() && servizio.isSkipCollaudo()) {
			throw new ConflictException(ErrorCode.ADE_409_STATE_SKIP_COLLAUDO_REQUIRED, java.util.Map.of("nomeServizio", servizio.getNome(),
					"versioneServizio", servizio.getVersione()));
		}
	}

	public AdesioneEntity toEntity(StatoUpdate src, AdesioneEntity entity) {
		String statoPrecedente = entity.getStato();
		BeanUtils.copyProperties(src, entity);
		
		StatoAdesioneEntity e = new StatoAdesioneEntity();
		BeanUtils.copyProperties(src, e);

		e.setUuid(UUID.randomUUID().toString());
		e.setAdesione(entity);
		e.setData(new Date());
		e.setUtente(getUtenteSessione());
		e.setOrigine(OrigineOperazione.UTENTE);
		entity.getStati().add(e);

		this.auditContesto.registraCambioStato(entity.getIdAdesione(), statoPrecedente, entity.getStato());
		setUltimaModifica(entity);
		return entity;
	}
	
	
	public void setUltimaModifica(AdesioneEntity entity) {
		entity.setDataUltimaModifica(new Date());
		entity.setUtenteUltimaModifica(getUtenteSessione());
		this.auditContesto.registraAdesione(entity, () -> this.adesioneAuthorization.getRuoliUtenteSessione(entity));
	}

	public AdesioneEntity toEntity(AdesioneCreate src) {
		AdesioneEntity entity = new AdesioneEntity();
		BeanUtils.copyProperties(src, entity);
		entity.setIdAdesione(UUID.randomUUID().toString());

		UtenteEntity utenteSessione = getUtenteSessione();

		if(configurazione.getAdesione()!= null &&
				configurazione.getAdesione().getWorkflow()!= null &&
				configurazione.getAdesione().getWorkflow().getStatoIniziale()!=null) {
			entity.setStato(configurazione.getAdesione().getWorkflow().getStatoIniziale());
		}

		entity.setServizio(getServizio(src.getIdServizio()));
		entity.setSoggetto(getSoggetto(src.getIdSoggetto()));

		setSkipCollaudo(Boolean.TRUE.equals(src.isSkipCollaudo()), entity, true);

		check(entity);
		checkSoggettoFruizione(entity, null);

		if(src.getReferenti()!=null) {
			for(ReferenteCreate referente: src.getReferenti()) {
				entity.getReferenti().add(referenteAdesioneAssembler.toEntity(referente, entity));
			}
		}

		entity.setDataCreazione(new Date());
		entity.setRichiedente(utenteSessione);

		if(configurazione.getAdesione()!= null &&
				!configurazione.getAdesione().isSceltaLiberaOrganizzazione()) {

			// Il controllo non usa il grant dell'adesione: i ruoli per-organizzazione (AMM_ORG/OPERATORE_API)
			// lo arricchirebbero anche sull'organizzazione erogatrice, consentendo di aderire a nome di altri (Issue 451).
			if(!this.adesioneAuthorization.isAbilitatoAdesionePerAltraOrganizzazione(entity)) {
				// Multi-org: l'utente di sessione deve essere associato all'organizzazione del soggetto dell'adesione
				if (!this.organizzazioneService.isAssociatoA(utenteSessione, entity.getSoggetto().getOrganizzazione())) {
					throw new NotAuthorizedException(ErrorCode.AUT_403_ORG_ADHESION,
							java.util.Map.of("nomeOrganizzazione", entity.getSoggetto().getOrganizzazione().getNome()));
				}
			}
		}
		
		entity.setSearchTerms(entity.getServizio().getNome() + "_" + entity.getServizio().getVersione() + "_" + entity.getSoggetto().getNome());		
		return entity;
	}

	private void check(AdesioneEntity entity) {

		String servizioK = entity.getServizio().getNome()+"/"+entity.getServizio().getVersione();
		if(!this.configurazione.getServizio().getStatiAdesioneConsentita().contains(entity.getServizio().getStato())) {
			throw new BadRequestException(ErrorCode.ADE_400_STATE_SERVICE, java.util.Map.of("servizio", servizioK));
		}

		if(entity.getServizio().isAdesioneDisabilitata()) {
			throw new ConflictException(ErrorCode.ADE_409_STATE_DISABLED, java.util.Map.of("servizio", servizioK));
		}

		if(entity.getServizio().getVisibilita() != null && entity.getServizio().getVisibilita().equals(VISIBILITA.COMPONENTE)) {
			throw new ConflictException(ErrorCode.ADE_409_STATE_VISIBILITY, java.util.Map.of("servizio", servizioK));
		}

		if(entity.getServizio().isMultiAdesione() && entity.getIdLogico()==null) {
			throw new BadRequestException(ErrorCode.VAL_400_REQUIRED, Map.of("campo", "id_logico"));
		}

		// Fruizione: aderisce uno dei soggetti interni, cioe` dei soggetti del dominio (Issue 479)
		if(entity.getServizio().isFruizione()) {
			List<SoggettoEntity> soggettiInterni = SoggettoApiService.getSoggettiDominio(entity.getServizio().getDominio());
			if(soggettiInterni.stream().noneMatch(s -> s.getId().equals(entity.getSoggetto().getId()))) {
				throw new ConflictException(ErrorCode.ADE_409_STATE_SUBJECT_MISMATCH, java.util.Map.of("servizio", servizioK, "soggetto", entity.getSoggetto().getNome(),
						"soggettoInterno", soggettiInterni.stream().map(SoggettoEntity::getNome).collect(Collectors.joining(", "))));
			}
		}

		if(!entity.getSoggetto().isAderente()) {
			throw new BadRequestException(ErrorCode.SOG_400_NOT_ADERENTE, java.util.Map.of("nomeSoggetto", entity.getSoggetto().getNome()));
		}
	}

	/**
	 * Soggetto aderente di una fruizione (Issue 479): per tutti e` il soggetto di default del dominio, un altro soggetto
	 * del dominio lo sceglie solo il gestore, come il soggetto delle API. Il soggetto attuale si accetta sempre, cosi` le
	 * adesioni esistenti restano modificabili anche dopo un cambio del soggetto di default.
	 *
	 * @param soggettoPrecedente soggetto dell'adesione prima della modifica, null in creazione
	 * @throws NotAuthorizedException se un utente diverso dal gestore indica un soggetto diverso dal default e dall'attuale
	 */
	private void checkSoggettoFruizione(AdesioneEntity entity, SoggettoEntity soggettoPrecedente) {
		if(!entity.getServizio().isFruizione() || this.coreAuthorization.isAdmin()) {
			return;
		}

		SoggettoEntity soggetto = entity.getSoggetto();
		SoggettoEntity soggettoDefault = entity.getServizio().getDominio().getSoggettoReferente();
		if(soggetto.getId().equals(soggettoDefault.getId())
				|| (soggettoPrecedente != null && soggetto.getId().equals(soggettoPrecedente.getId()))) {
			return;
		}

		throw new NotAuthorizedException(ErrorCode.AUT_403_SOGGETTO_ADESIONE, java.util.Map.of(
				"soggetto", soggetto.getNome(),
				"soggettoDefault", soggettoDefault.getNome()));
	}

	private ServizioEntity getServizio(UUID idServizio) {
		ServizioSpecification spec = new ServizioSpecification();
		spec.setStatiAderibili(this.configurazione.getServizio().getStatiAdesioneConsentita());
		spec.setIdServizi(Arrays.asList(idServizio));

		ServizioEntity servizio = this.servizioService.findOne(spec).
				orElseThrow(() -> new NotFoundException(ErrorCode.SRV_404, Map.of("idServizio", idServizio.toString())));

		return servizio;
	}

	private UtenteEntity getUtenteSessione() {
		return this.adesioneEngineAssembler.getUtenteSessione();
	}

	public void toEntity(AdesioneErogazioneUpdate src, UUID idErogazione, boolean collaudo,
			AdesioneEntity entity) {

		AmbienteEnum ambiente = collaudo ? AmbienteEnum.COLLAUDO: AmbienteEnum.PRODUZIONE;
		
		ErogazioneEntity erogazione = entity.getErogazioni().stream()
		.filter(e -> e.getAmbiente().equals(ambiente) && e.getApi().getIdApi().equals(idErogazione.toString())).findAny()
		.orElseGet(() -> {
			ErogazioneEntity erog = new ErogazioneEntity();
			
			erog.setAmbiente(ambiente);
			erog.setApi(this.apiService.find(idErogazione).orElseThrow(() -> new NotFoundException(ErrorCode.API_404, Map.of("idApi", idErogazione.toString()))));
			erog.setStato(StatoEnum.CONFIGURATO);
			
			entity.getErogazioni().add(erog);
			
			return erog;
		});
		
		BeanUtils.copyProperties(src, erogazione);

		setUltimaModifica(entity);
	}

	public Grant toGrant(AdesioneEntity entity) {
		return this.adesioneAuthorization.getGrant(entity);
	}

    public void toEntity(DatiCustomAdesioneUpdate src, boolean collaudo, AdesioneEntity entity) {
		BeanUtils.copyProperties(src, entity);

		if(src.getProprietaCustom()!=null) {
			for(ProprietaCustomAdesione pca: src.getProprietaCustom()) {
				
				for(ProprietaCustom g: pca.getGruppi()) {
				
					List<EstensioneAdesioneEntity> eDaSovrascrivere = entity.getEstensioni().stream().filter(e -> {
						boolean gruppo = g.getGruppo().equals(e.getGruppo());
						boolean api = false;
						if(pca.getApi() != null) {
							if(e.getApi() != null) {
								api = e.getApi().getIdApi().equals(pca.getApi().toString());
							}
						} else {
							api = e.getApi() == null;
						}
						
						boolean ambiente = collaudo ? e.getAmbiente().equals(AmbienteEnum.COLLAUDO):e.getAmbiente().equals(AmbienteEnum.PRODUZIONE);					
						return gruppo && api && ambiente;
					}).collect(Collectors.toList());

					getProprietaCustom(g, pca.getApi(), eDaSovrascrivere, entity);

				}

			}
		}

    }

	private void getProprietaCustom(ProprietaCustom apc, UUID idApi, List<EstensioneAdesioneEntity> oldProprietaCustom, AdesioneEntity entity) {
		
		List<ClientRichiesto> cr = this.adesioneAuthorization.getClientRichiesti(entity.getServizio());
		
		ApiEntity api = idApi != null ? this.apiService.find(idApi)
				.orElseThrow(() -> new NotFoundException(ErrorCode.API_404, Map.of("idApi", idApi.toString()))) : null;

		ConfigurazioneCustomAdesioneProprietaList g = configurazione.getAdesione().getProprietaCustom().stream()
				.filter(c -> c.getNomeGruppo().equals(apc.getGruppo()) && this.adesioneAuthorization.applies(c, cr))
				.findAny().orElseThrow(() -> new BadRequestException(ErrorCode.GRP_404, Map.of("idGruppo", apc.getGruppo())));

		AmbienteEnum ambiente = g.getClasseDato().equals(ConfigurazioneClasseDato.COLLAUDO)
				|| g.getClasseDato().equals(ConfigurazioneClasseDato.COLLAUDO_CONFIGURATO)
				|| g.getClasseDato().equals(ConfigurazioneClasseDato.COLLAUDO_PDND) ? AmbienteEnum.COLLAUDO
						: AmbienteEnum.PRODUZIONE;

		if (g.getSpecificoPer() != null) {
			switch (g.getSpecificoPer()) {
			case ADESIONE:
				checkApiNull(apc.getGruppo(), api);
				break;
			case API:
				checkApiNotNull(apc.getGruppo(), api, null);
				break;
			case API_SOGGETTO_ADERENTE:
				checkApiNotNull(apc.getGruppo(), api, RUOLO.EROGATO_SOGGETTO_ADERENTE);
				break;
			case API_SOGGETTO_DOMINIO:
				checkApiNotNull(apc.getGruppo(), api, RUOLO.EROGATO_SOGGETTO_DOMINIO);
				break;
			}
		} else {
			checkApiNull(apc.getGruppo(), api);
		}

		for (AuthTypeApiResourceProprietaCustom p : apc.getProprieta()) {
			ConfigurazioneCustomProprieta pr = g.getProprieta().stream().filter(c -> c.getNome().equals(p.getNome()))
					.findAny().orElseThrow(() -> new BadRequestException(ErrorCode.GEN_404));

			EstensioneAdesioneEntity e = oldProprietaCustom.stream().filter(est -> {
				boolean nomeGruppoAmbiente = est.getGruppo().equals(apc.getGruppo())
						&& est.getNome().equals(p.getNome()) && est.getAmbiente().equals(ambiente);
				boolean aapi = false;

				if (api == null) {
					aapi = est.getApi() == null;
				} else {
					aapi = est.getApi() != null && est.getApi().getId().equals(api.getId());
				}

				return nomeGruppoAmbiente && aapi;
			}).findAny().orElseGet(() -> {
				EstensioneAdesioneEntity est = new EstensioneAdesioneEntity();
				est.setApi(api);
				est.setGruppo(apc.getGruppo());
				est.setNome(p.getNome());
				est.setAmbiente(ambiente);
				est.setAdesione(entity);
				entity.getEstensioni().add(est);
				return est;
			});

			if (pr.getTipo().equals(TipoConfigurazioneCustomProprieta.FILE)) {
				if (p.getContent() != null) {
					DocumentoCreate docSrc = new DocumentoCreate();
					docSrc.setContent(p.getContent());
					docSrc.setContentType(p.getContentType());
					docSrc.setFilename(p.getFilename());
					e.setDocumento(documentoAssembler.toEntity(docSrc, getUtenteSessione()));
				} else if (p.getUuid() != null) {

					e.setDocumento(oldProprietaCustom.stream()
							.filter(est -> est.getGruppo().equals(g.getNomeGruppo())
									&& est.getNome().equals(p.getNome()) && est.getAmbiente().equals(ambiente)
									&& est.getDocumento() != null && est.getDocumento().getUuid().equals(p.getUuid()))
							.map(ee -> ee.getDocumento()).findAny().orElseThrow(() -> new BadRequestException(ErrorCode.DOC_404)));
				} else {
					// proprieta` di tipo file senza contenuto ne' riferimento a un documento gia` caricato
					throw new BadRequestException(ErrorCode.VAL_400_REQUIRED,
							Map.of("campo", "proprieta_custom." + apc.getGruppo() + "." + p.getNome() + ".content"));
				}
			} else {
				e.setValore(p.getValore());
			}

		}
		
		for(EstensioneAdesioneEntity opc: oldProprietaCustom) {
			if(!apc.getProprieta().stream().anyMatch(pc -> {
				return pc.getNome().equals(opc.getNome());
			})) {
				entity.getEstensioni().remove(opc);
			}
		}

		
	}

	private void checkApiNull(String gruppo, ApiEntity api) {
		if(api != null) {
			throw new BadRequestException(ErrorCode.VAL_400_GROUP, java.util.Map.of("gruppo", gruppo));
		}
	}

	private void checkApiNotNull(String gruppo, ApiEntity api, RUOLO ruolo) {
		if(api == null) {
			throw new BadRequestException(ErrorCode.VAL_400_GROUP, java.util.Map.of("gruppo", gruppo));
		} else {
			if(ruolo!= null && !ruolo.equals(api.getRuolo())) {
				throw new BadRequestException(ErrorCode.VAL_400_GROUP_ROLE, java.util.Map.of("gruppo", gruppo, "ruoloRichiesto", ruolo.toString(), "nomeApi", api.getNome(), "versioneApi", String.valueOf(api.getVersione()), "ruoloApi", api.getRuolo().toString()));
			}
		}
	}

	public List<ProprietaCustomAdesione> toConfigurazioni(List<EstensioneAdesioneEntity> lst) {
		List<ProprietaCustomAdesione> pcs = new ArrayList<>();
		
		Map<String, List<EstensioneAdesioneEntity>> map = new HashMap<>();
		for(EstensioneAdesioneEntity e: lst) {
			String k = null;
			if(e.getApi() == null) {
				k = "NULL";
			} else {
				k = e.getApi().getIdApi();
			}

			if(!map.containsKey(k)) {
				map.put(k, new ArrayList<>());
			}
			
			map.get(k).add(e);
		}
		
		for(Entry<String, List<EstensioneAdesioneEntity>> e: map.entrySet()) {
			pcs.add(toProprietaCustom(e.getKey(), e.getValue()));
		}
		
		return pcs;
	}

	private ProprietaCustomAdesione toProprietaCustom(String idApi, List<EstensioneAdesioneEntity> lst) {
		ProprietaCustomAdesione pca = new ProprietaCustomAdesione();
		
		if(!idApi.equals("NULL")) {
			pca.setApi(UUID.fromString(idApi));
		}
		
		Map<String, List<EstensioneAdesioneEntity>> map = new HashMap<>();
		for(EstensioneAdesioneEntity e: lst) {
			String k = e.getGruppo();
			if(!map.containsKey(k)) {
				map.put(k, new ArrayList<>());
			}
			
			map.get(k).add(e);
		}

        if(pca.getGruppi() == null) pca.setGruppi(new ArrayList<>());
		
		for(Entry<String, List<EstensioneAdesioneEntity>> e: map.entrySet()) {
			pca.getGruppi().add(toProprietaCustomPerGruppo(e.getKey(), e.getValue()));
		}

		
		return pca;
	}

	public ProprietaCustom toProprietaCustomPerGruppo(String gruppo, List<EstensioneAdesioneEntity> lst) {

		ProprietaCustom pc = new ProprietaCustom();
		pc.setGruppo(gruppo);

		List<AuthTypeApiResourceProprietaCustom> lstOut = new ArrayList<>();
		for(EstensioneAdesioneEntity e: lst) {
			AuthTypeApiResourceProprietaCustom p = new AuthTypeApiResourceProprietaCustom();
			p.setNome(e.getNome());
			if(e.getValore()!= null) {
				p.setValore(e.getValore());
			} else {
				p.setUuid(e.getDocumento().getUuid());
				p.setFilename(e.getDocumento().getFilename());
				p.setContentType(e.getDocumento().getTipo());
			}
			
			lstOut.add(p);
			
		}
		
		pc.setProprieta(lstOut);

		return pc;

	}
	
	


}
