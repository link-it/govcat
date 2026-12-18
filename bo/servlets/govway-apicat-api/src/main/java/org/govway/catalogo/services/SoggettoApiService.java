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
package org.govway.catalogo.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.authorization.CoreAuthorization;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuthTypeEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.servlets.model.Configurazione;
import org.govway.catalogo.servlets.model.ConfigurazioneProfilo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Soggetto delle API (Issue 479).
 *
 * Un dominio ha piu` soggetti, tra cui il soggetto referente che e` il soggetto di default. A ogni API
 * si associa uno dei soggetti del dominio del suo servizio: e` l'erogatore su GovWay per le erogazioni
 * e il fruitore interno per le fruizioni, e con nome e versione determina l'univocita` dell'API.
 *
 * I profili di autenticazione possono limitare i soggetti con la lista ordinata servizio.api.profili[].soggetti.
 * Sono ammessi i soggetti del dominio presenti nelle liste di tutti i profili dell'API che ne indicano una;
 * il soggetto associato automaticamente e` il primo nell'ordine del primo profilo con una lista, altrimenti,
 * se nessun profilo limita i soggetti, il soggetto di default del dominio.
 *
 * Il soggetto lo sceglie solo il gestore: gli altri utenti non lo vedono e ricevono quello automatico.
 */
@Service
public class SoggettoApiService {

	@Autowired
	private Configurazione configurazione;

	@Autowired
	private CoreAuthorization coreAuthorization;

	/**
	 * Soggetti del dominio: il soggetto di default (referente) seguito dagli altri in ordine di nome.
	 */
	public static List<SoggettoEntity> getSoggettiDominio(DominioEntity dominio) {
		List<SoggettoEntity> soggetti = new ArrayList<>();
		SoggettoEntity soggettoDefault = dominio.getSoggettoReferente();
		if(soggettoDefault != null) {
			soggetti.add(soggettoDefault);
		}
		dominio.getSoggetti().stream()
			.filter(s -> soggettoDefault == null || !isStessoSoggetto(s, soggettoDefault))
			.sorted(Comparator.comparing(SoggettoEntity::getNome))
			.forEach(soggetti::add);
		return soggetti;
	}

	/**
	 * Soggetti del dominio ammessi dai profili di autenticazione indicati, nell'ordine di scelta: il primo e` quello
	 * associato automaticamente. Lista vuota se i profili escludono tutti i soggetti del dominio.
	 *
	 * @param profili codici interni dei profili, nell'ordine dei gruppi dell'API
	 * @throws BadRequestException se un profilo non e` presente nella configurazione
	 */
	public List<SoggettoEntity> getSoggettiAmmessi(DominioEntity dominio, List<String> profili) {
		List<SoggettoEntity> soggettiDominio = getSoggettiDominio(dominio);
		List<List<String>> liste = getListeSoggetti(profili);

		if(liste.isEmpty()) {
			return soggettiDominio;
		}

		List<String> ordine = liste.get(0);
		return soggettiDominio.stream()
				.filter(s -> liste.stream().allMatch(l -> l.contains(s.getNome())))
				.sorted(Comparator.comparingInt(s -> ordine.indexOf(s.getNome())))
				.collect(Collectors.toList());
	}

	/**
	 * Associa all'API il soggetto, sullo stato finale dell'API (servizio, dominio e profili gia` aggiornati).
	 *
	 * Senza richiesta esplicita si mantiene il soggetto attuale se ancora ammesso, altrimenti si applica quello
	 * automatico. Il soggetto richiesto deve essere ammesso e, se diverso da quello che risulterebbe comunque,
	 * puo` sceglierlo solo il gestore.
	 *
	 * @param idSoggettoRichiesto soggetto indicato nella richiesta, null se assente
	 * @throws BadRequestException se nessun soggetto del dominio e` ammesso dai profili o se il soggetto richiesto
	 *         non e` ammesso
	 * @throws NotAuthorizedException se un utente diverso dal gestore sceglie un soggetto diverso da quello calcolato
	 */
	public void assegnaSoggetto(ApiEntity api, UUID idSoggettoRichiesto) {
		DominioEntity dominio = api.getServizio().getDominio();
		List<String> profili = getProfili(api);
		List<SoggettoEntity> ammessi = getSoggettiAmmessi(dominio, profili);

		if(ammessi.isEmpty()) {
			throw new BadRequestException(ErrorCode.VAL_400_PROFILO_SOGGETTO, Map.of(
					"profilo", String.join(", ", getProfiliConSoggetti(profili)),
					"dominio", dominio.getNome(),
					"campo", "gruppi_auth_type.profilo"));
		}

		SoggettoEntity attuale = api.getSoggetto();
		SoggettoEntity calcolato = attuale != null && contiene(ammessi, attuale) ? attuale : ammessi.get(0);

		if(idSoggettoRichiesto == null) {
			api.setSoggetto(calcolato);
			return;
		}

		SoggettoEntity richiesto = ammessi.stream()
				.filter(s -> s.getIdSoggetto().equals(idSoggettoRichiesto.toString()))
				.findAny()
				.orElseThrow(() -> new BadRequestException(ErrorCode.API_400_SOGGETTO, Map.of(
						"idSoggetto", idSoggettoRichiesto.toString(),
						"dominio", dominio.getNome(),
						"soggettiAmmessi", ammessi.stream().map(SoggettoEntity::getNome).collect(Collectors.joining(", ")))));

		if(!isStessoSoggetto(richiesto, calcolato) && !this.coreAuthorization.isAdmin()) {
			throw new NotAuthorizedException(ErrorCode.AUT_403_SOGGETTO_API, Map.of("soggetto", richiesto.getNome()));
		}

		api.setSoggetto(richiesto);
	}

	private static List<String> getProfili(ApiEntity api) {
		return api.getAuthType().stream()
				.map(AuthTypeEntity::getProfilo)
				.distinct()
				.collect(Collectors.toList());
	}

	/**
	 * Liste dei soggetti dei profili indicati che limitano i soggetti, nell'ordine dei profili.
	 */
	private List<List<String>> getListeSoggetti(List<String> profili) {
		return profili.stream()
				.map(this::getProfilo)
				.map(ConfigurazioneProfilo::getSoggetti)
				.filter(Objects::nonNull)
				.filter(l -> !l.isEmpty())
				.collect(Collectors.toList());
	}

	private List<String> getProfiliConSoggetti(List<String> profili) {
		return profili.stream()
				.filter(p -> {
					List<String> soggetti = getProfilo(p).getSoggetti();
					return soggetti != null && !soggetti.isEmpty();
				})
				.collect(Collectors.toList());
	}

	private ConfigurazioneProfilo getProfilo(String codiceInterno) {
		return this.configurazione.getServizio().getApi().getProfili()
				.stream()
				.filter(p -> p.getCodiceInterno().equals(codiceInterno))
				.findAny()
				.orElseThrow(() -> new BadRequestException(ErrorCode.VAL_400_PROFILE, Map.of("profilo", codiceInterno)));
	}

	private static boolean contiene(List<SoggettoEntity> soggetti, SoggettoEntity soggetto) {
		return soggetti.stream().anyMatch(s -> isStessoSoggetto(s, soggetto));
	}

	private static boolean isStessoSoggetto(SoggettoEntity s1, SoggettoEntity s2) {
		return s1.getIdSoggetto().equals(s2.getIdSoggetto());
	}
}
