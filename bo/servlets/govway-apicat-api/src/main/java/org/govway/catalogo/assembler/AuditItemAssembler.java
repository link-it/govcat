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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.govway.catalogo.controllers.AuditController;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.AMBITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.TIPO_OPERAZIONE;
import org.govway.catalogo.core.orm.entity.OrigineOperazione;
import org.govway.catalogo.core.orm.entity.RuoloOrganizzazione;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.servlets.model.AmbitoAuditEnum;
import org.govway.catalogo.servlets.model.Audit;
import org.govway.catalogo.servlets.model.ContenutiAudit;
import org.govway.catalogo.servlets.model.EsitoAuditEnum;
import org.govway.catalogo.servlets.model.ItemAudit;
import org.govway.catalogo.servlets.model.OrigineOperazioneEnum;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.TipoOperazioneAuditEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Riga del registro di audit esposta da GET /audit (Issue 411).
 */
@Component
public class AuditItemAssembler extends RepresentationModelAssemblerSupport<AuditOperazioneEntity, ItemAudit> {

	private static final Logger logger = LoggerFactory.getLogger(AuditItemAssembler.class);

	private static final ObjectMapper JSON = new ObjectMapper()
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

	@Autowired
	private UtenteEngineAssembler utenteEngineAssembler;

	@Autowired
	private UtenteDettaglioAssembler utenteDettaglioAssembler;

	public AuditItemAssembler() {
		super(AuditController.class, ItemAudit.class);
	}

	@Override
	public ItemAudit toModel(AuditOperazioneEntity e) {
		ItemAudit item = instantiateModel(e);
		item.setIdOperazione(UUID.fromString(e.getIdOperazione()));
		item.setData(e.getData().toInstant().atOffset(ZoneOffset.UTC));
		item.setDurata(e.getDurata());
		item.setOrigine(toOrigine(e.getOrigine()));
		item.setAmbito(toAmbito(e.getAmbito()));
		item.setTipoOperazione(toTipoOperazione(e.getTipoOperazione()));
		item.setOperazione(e.getOperazione());
		item.setMetodoHttp(e.getMetodoHttp());
		item.setPath(e.getPath());
		item.setQuery(e.getQuery());
		item.setAmbiente(e.getAmbiente());
		item.setTipoRisorsa(e.getTipoRisorsa());
		item.setIdRisorsa(e.getIdRisorsa());
		item.setDescrizioneRisorsa(e.getDescrizioneRisorsa());
		item.setIdServizio(toUUID(e.getIdServizio()));
		item.setIdAdesione(toUUID(e.getIdAdesione()));
		item.setIdApi(toUUID(e.getIdApi()));
		item.setIdOrganizzazioneErogatrice(toUUID(e.getIdOrganizzazioneErogatrice()));
		item.setIdOrganizzazioneAderente(toUUID(e.getIdOrganizzazioneAderente()));
		item.setIdUtente(toUUID(e.getIdUtente()));
		item.setPrincipal(e.getPrincipal());
		item.setRuolo(toEnum(UtenteEntity.Ruolo.class, e.getRuolo()).map(this.utenteEngineAssembler::toRuolo).orElse(null));
		item.setRuoloPdnd(toEnum(UtenteEntity.RuoloPdnd.class, e.getRuoloPdnd()).map(this.utenteEngineAssembler::toRuoloPdnd).orElse(null));
		item.setIdOrganizzazione(toUUID(e.getIdOrganizzazione()));
		item.setNomeOrganizzazione(e.getNomeOrganizzazione());
		item.setRuoloOrganizzazione(toEnum(RuoloOrganizzazione.class, e.getRuoloOrganizzazione())
				.map(this.utenteDettaglioAssembler::toRuoloOrganizzazioneEnum).orElse(null));
		item.setRuoliRisorsa(toRuoli(e.getRuoliRisorsa()));
		item.setModalitaAutenticazione(e.getModalitaAutenticazione());
		item.setTokenIssuer(e.getTokenIssuer());
		item.setTokenSubject(e.getTokenSubject());
		item.setTokenId(e.getTokenId());
		item.setTokenClient(e.getTokenClient());
		item.setEsito(toEsito(e.getEsito()));
		item.setStatoHttp(e.getStatoHttp());
		item.setCodiceErrore(e.getCodiceErrore());
		item.setDettaglio(toDettaglio(e));
		return item;
	}

	/**
	 * Dettaglio dell'operazione esposto da GET /audit/{id_operazione}: i dati della lista e i contenuti.
	 *
	 * @param conContenuti false se l'analisi dei contenuti e` ora disabilitata: i contenuti salvati non si mostrano
	 */
	public Audit toAudit(AuditOperazioneEntity e, boolean conContenuti) {
		Audit audit = new Audit();
		BeanUtils.copyProperties(toModel(e), audit);
		if(conContenuti) {
			audit.setContenuti(toContenuti(e));
		}
		return audit;
	}

	private static ContenutiAudit toContenuti(AuditOperazioneEntity e) {
		if(e.getContenuti() == null) {
			return null;
		}
		try {
			return JSON.readValue(e.getContenuti(), ContenutiAudit.class);
		} catch(Exception ex) {
			logger.warn("Contenuti dell'operazione di audit [{}] non leggibili: {}", e.getIdOperazione(), ex.getMessage());
			return null;
		}
	}

	public static OrigineOperazioneEnum toOrigine(OrigineOperazione origine) {
		return origine != null ? OrigineOperazioneEnum.fromValue(origine.name().toLowerCase(Locale.ROOT)) : null;
	}

	public static OrigineOperazione toOrigine(OrigineOperazioneEnum origine) {
		return origine != null ? OrigineOperazione.valueOf(origine.name()) : null;
	}

	public static AmbitoAuditEnum toAmbito(AMBITO ambito) {
		return ambito != null ? AmbitoAuditEnum.fromValue(ambito.name().toLowerCase(Locale.ROOT)) : null;
	}

	public static AMBITO toAmbito(AmbitoAuditEnum ambito) {
		return ambito != null ? AMBITO.valueOf(ambito.name()) : null;
	}

	public static TipoOperazioneAuditEnum toTipoOperazione(TIPO_OPERAZIONE tipo) {
		return tipo != null ? TipoOperazioneAuditEnum.fromValue(tipo.name().toLowerCase(Locale.ROOT)) : null;
	}

	public static TIPO_OPERAZIONE toTipoOperazione(TipoOperazioneAuditEnum tipo) {
		return tipo != null ? TIPO_OPERAZIONE.valueOf(tipo.name()) : null;
	}

	public static EsitoAuditEnum toEsito(ESITO esito) {
		return esito != null ? EsitoAuditEnum.fromValue(esito.name().toLowerCase(Locale.ROOT)) : null;
	}

	public static ESITO toEsito(EsitoAuditEnum esito) {
		return esito != null ? ESITO.valueOf(esito.name()) : null;
	}

	/**
	 * I ruoli sono registrati con i nomi interni e restituiti con i valori dell'API: un valore non piu`
	 * previsto non deve impedire la lettura del registro.
	 */
	private static <E extends Enum<E>> Optional<E> toEnum(Class<E> tipo, String valore) {
		if(valore == null) {
			return Optional.empty();
		}
		try {
			return Optional.of(Enum.valueOf(tipo, valore));
		} catch(IllegalArgumentException ex) {
			logger.debug("Ruolo [{}] non piu` previsto, ignorato", valore);
			return Optional.empty();
		}
	}

	/** Gli identificativi registrati sono UUID; un valore non valido non deve impedire la lettura del registro. */
	private static UUID toUUID(String valore) {
		if(valore == null) {
			return null;
		}
		try {
			return UUID.fromString(valore);
		} catch(IllegalArgumentException ex) {
			return null;
		}
	}

	private static List<Ruolo> toRuoli(String ruoli) {
		if(ruoli == null || ruoli.isBlank()) {
			return null;
		}
		List<Ruolo> lst = new ArrayList<>();
		for(String r: Arrays.asList(ruoli.split(","))) {
			try {
				lst.add(Ruolo.fromValue(r));
			} catch(IllegalArgumentException ex) {
				logger.debug("Ruolo [{}] non piu` previsto, ignorato", r);
			}
		}
		return lst;
	}

	private static Map<String, Object> toDettaglio(AuditOperazioneEntity e) {
		if(e.getDettaglio() == null) {
			return null;
		}
		try {
			return JSON.readValue(e.getDettaglio(), new TypeReference<Map<String, Object>>() {});
		} catch(Exception ex) {
			logger.warn("Dettaglio dell'operazione di audit [{}] non leggibile: {}", e.getIdOperazione(), ex.getMessage());
			return null;
		}
	}
}
