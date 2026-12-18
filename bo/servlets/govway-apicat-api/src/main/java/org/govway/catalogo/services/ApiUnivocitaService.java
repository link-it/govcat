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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.services.ApiService;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.servlets.model.Configurazione;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Verifica del criterio di univocita` delle api del catalogo.
 *
 * Il criterio e` nome + versione + soggetto dell'api, uno dei soggetti del dominio del servizio
 * (Issue 479). Per i servizi INTERMEDIATI (fruizioni) fa parte del criterio anche l'ente erogatore,
 * perche` sul gateway l'identita` di una fruizione comprende il soggetto che eroga: due servizi
 * intermediati possono quindi pubblicare la stessa api con lo stesso soggetto se gli enti erogatori
 * sono diversi.
 *
 * Servizi intermediati e non intermediati ricadono in namespace distinti: la stessa api (nome,
 * versione, soggetto) puo` esistere una volta su un servizio non intermediato e una volta su
 * ciascun servizio intermediato con ente erogatore diverso.
 *
 * Le api dei servizi archiviati non occupano nome e versione, come gia` avviene per i servizi:
 * chi rifa` un servizio puo` riusare le api di quello archiviato. L'univocita` e` verificata di
 * nuovo quando il servizio archiviato torna in un altro stato.
 */
@Service
public class ApiUnivocitaService {

	@Autowired
	private ApiService apiService;

	@Autowired
	private Configurazione configurazione;

	/**
	 * Verifica l'univocita` dell'api nel namespace dato dal suo soggetto e dal suo servizio. L'api
	 * stessa e` esclusa dal confronto: non puo` entrare in conflitto con se stessa.
	 */
	public void checkUnivocita(ApiEntity api) {
		ServizioEntity servizio = api.getServizio();
		checkUnivocita(api.getNome(), api.getVersione(), api.getSoggetto(), servizio.isFruizione(), servizio.getSoggettoErogatore(),
				List.of(UUID.fromString(api.getIdApi())));
	}

	/**
	 * Verifica che tutte le api del servizio siano univoche, ciascuna con il proprio soggetto, nel
	 * namespace indicato: serve quando la modifica del servizio (dominio, flag di intermediazione o
	 * ente erogatore) le sposta in un namespace diverso da quello in cui erano state create, e
	 * quando il servizio esce dallo stato archiviato e le sue api tornano a occupare nome e versione.
	 *
	 * Le api del servizio sono escluse dal confronto, perche` non possono entrare in conflitto con
	 * se stesse.
	 */
	public void checkUnivocitaApiServizio(ServizioEntity servizio, boolean intermediato, SoggettoEntity soggettoErogatore) {
		List<ApiEntity> apiServizio = this.apiService.findByServizio(UUID.fromString(servizio.getIdServizio()));

		if(apiServizio.isEmpty()) {
			return;
		}

		List<UUID> idApiEscluse = apiServizio.stream()
				.map(api -> UUID.fromString(api.getIdApi()))
				.collect(Collectors.toList());

		for(ApiEntity api: apiServizio) {
			checkUnivocita(api.getNome(), api.getVersione(), api.getSoggetto(), intermediato, soggettoErogatore, idApiEscluse);
		}
	}

	/**
	 * Verifica l'univocita` di nome/versione in un namespace descritto esplicitamente.
	 *
	 * @param idApiEscluse api da non considerare nel confronto, tipicamente quelle del servizio
	 *        che si sta modificando: non possono entrare in conflitto con se stesse.
	 */
	private void checkUnivocita(String nome, Integer versione, SoggettoEntity soggetto, boolean intermediato, SoggettoEntity soggettoErogatore, List<UUID> idApiEscluse) {
		UUID idSoggetto = UUID.fromString(soggetto.getIdSoggetto());
		SoggettoEntity erogatore = intermediato ? soggettoErogatore : null;
		UUID idSoggettoErogatore = erogatore != null ? UUID.fromString(erogatore.getIdSoggetto()) : null;

		String statoArchiviato = this.configurazione.getServizio().getWorkflow().getStatoArchiviato();

		if(!this.apiService.existsApiInConflitto(nome, versione, idSoggetto, intermediato, idSoggettoErogatore, idApiEscluse, statoArchiviato)) {
			return;
		}

		if(erogatore != null) {
			throw new ConflictException(ErrorCode.API_409_INTERMEDIATO, Map.of(
					"nome", nome,
					"versione", String.valueOf(versione),
					"soggetto", soggetto.getNome(),
					"erogatore", erogatore.getNome()));
		}

		throw new ConflictException(ErrorCode.API_409, Map.of(
				"nome", nome,
				"versione", String.valueOf(versione),
				"soggetto", soggetto.getNome()));
	}

}
