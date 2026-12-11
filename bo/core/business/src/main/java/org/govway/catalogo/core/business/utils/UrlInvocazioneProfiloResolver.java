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
package org.govway.catalogo.core.business.utils;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Valori della URL di invocazione predefinita che un'API riceve dai propri profili, in base al
 * dominio del servizio e al fatto che sia intermediato (fruizione) o no.
 *
 * <p>Per ogni profilo vale la voce del dominio specifica per il tipo di servizio, altrimenti
 * quella generica (senza intermediato). Un profilo senza voci per il dominio non fornisce alcun
 * valore: la URL resta quella della catena api, servizio, dominio, soggetto, configurazione.
 *
 * <p>Tutti i profili dell'API devono portare agli stessi valori, compreso il caso di nessun
 * valore: altrimenti la URL predefinita sarebbe ambigua. La coerenza e` verificata al
 * salvataggio dell'API; se viene meno in seguito (configurazione modificata) prevalgono i
 * valori del primo profilo nell'ordine della configurazione.
 */
public final class UrlInvocazioneProfiloResolver {

	/** Valori della URL forniti da un profilo; i campi nulli si ereditano dalla catena. */
	public record Valori(String urlInvocazione, String urlPrefixCollaudo, String urlPrefixProduzione) {

		public static final Valori NESSUNO = new Valori(null, null, null);

		public String urlPrefix(boolean collaudo) {
			return collaudo ? this.urlPrefixCollaudo : this.urlPrefixProduzione;
		}
	}

	/**
	 * Esito della risoluzione. {@code profiloDiscordante} e` valorizzato quando almeno un profilo
	 * dell'API porta a valori diversi da quelli di {@code profilo}, il primo che li fornisce.
	 */
	public record Esito(Valori valori, String profilo, String profiloDiscordante) {

		public boolean isDiscordante() {
			return this.profiloDiscordante != null;
		}
	}

	private UrlInvocazioneProfiloResolver() {}

	/**
	 * Valori forniti dal singolo profilo per il dominio e il tipo di servizio indicati.
	 *
	 * @param vociProfili voci dei domini per profilo, nell'ordine della configurazione
	 */
	public static Valori getValori(Map<String, List<UrlInvocazioneProfiloDominio>> vociProfili, String profilo,
			String dominio, boolean intermediato) {

		List<UrlInvocazioneProfiloDominio> voci = vociProfili.getOrDefault(profilo, List.of()).stream()
				.filter(v -> v.dominio().equals(dominio))
				.toList();

		Optional<UrlInvocazioneProfiloDominio> voce = voci.stream()
				.filter(v -> v.intermediato() != null && v.intermediato() == intermediato)
				.findFirst()
				.or(() -> voci.stream().filter(v -> v.intermediato() == null).findFirst());

		return voce
				.map(v -> new Valori(valore(v.urlInvocazione()), valore(v.urlPrefixCollaudo()), valore(v.urlPrefixProduzione())))
				.orElse(Valori.NESSUNO);
	}

	/**
	 * Valori della URL per un'API con i profili indicati. I profili non presenti in configurazione
	 * sono ignorati; l'ordine e` quello della configurazione, non quello dell'API.
	 */
	public static Esito risolvi(Map<String, List<UrlInvocazioneProfiloDominio>> vociProfili, Collection<String> profiliApi,
			String dominio, boolean intermediato) {

		Valori valori = Valori.NESSUNO;
		String profilo = null;

		for(String p: vociProfili.keySet()) {
			if(!profiliApi.contains(p)) {
				continue;
			}

			Valori v = getValori(vociProfili, p, dominio, intermediato);
			if(profilo == null) {
				profilo = p;
				valori = v;
			} else if(!v.equals(valori)) {
				return new Esito(valori, profilo, p);
			}
		}

		return new Esito(valori, profilo, null);
	}

	/** Le stringhe vuote valgono come valore assente, per non produrre URL senza template o prefisso. */
	private static String valore(String s) {
		return s != null && !s.isBlank() ? s : null;
	}
}
