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
package org.govway.catalogo.core.services;

import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.OrganizzazioneEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;

/**
 * Valorizzazione delle righe del registro di audit (Issue 411), condivisa tra le API e il batch.
 */
public final class AuditOperazioneUtils {

	static final int LUNGHEZZA_DEFAULT = 255;
	static final int LUNGHEZZA_PATH = 4000;
	static final int LUNGHEZZA_LUNGA = 1024;

	private AuditOperazioneUtils() {}

	/**
	 * Riporta nella riga il servizio coinvolto: identificativo, descrizione e organizzazione erogatrice
	 * (quella del soggetto referente del dominio).
	 */
	public static void setServizio(AuditOperazioneEntity operazione, ServizioEntity servizio) {
		operazione.setIdServizio(servizio.getIdServizio());
		operazione.setDescrizioneRisorsa(getDescrizione(servizio));
		operazione.setIdOrganizzazioneErogatrice(getIdOrganizzazioneErogatrice(servizio));
	}

	/**
	 * Riporta nella riga l'adesione coinvolta, il suo servizio e le organizzazioni aderente ed erogatrice.
	 */
	public static void setAdesione(AuditOperazioneEntity operazione, AdesioneEntity adesione) {
		if(adesione.getServizio() != null) {
			setServizio(operazione, adesione.getServizio());
		}
		operazione.setIdAdesione(adesione.getIdAdesione());
		operazione.setDescrizioneRisorsa(getDescrizione(adesione));
		operazione.setIdOrganizzazioneAderente(getIdOrganizzazione(adesione.getSoggetto()));
	}

	/**
	 * Riporta nella riga l'API coinvolta, con nome e versione come descrizione, e il servizio a cui
	 * appartiene.
	 */
	public static void setApi(AuditOperazioneEntity operazione, ApiEntity api) {
		if(api.getServizi() != null && !api.getServizi().isEmpty()) {
			setServizio(operazione, api.getServizio());
		}
		operazione.setIdApi(api.getIdApi());
		operazione.setDescrizioneRisorsa(getDescrizione(api));
	}

	public static String getDescrizione(ApiEntity api) {
		return api.getNome() + " v" + api.getVersione();
	}

	public static String getDescrizione(ServizioEntity servizio) {
		return servizio.getNome() + " v" + servizio.getVersione();
	}

	public static String getDescrizione(AdesioneEntity adesione) {
		StringBuilder sb = new StringBuilder();
		if(adesione.getServizio() != null) {
			sb.append(getDescrizione(adesione.getServizio()));
		}
		if(adesione.getSoggetto() != null) {
			sb.append(sb.length() > 0 ? " - " : "").append(adesione.getSoggetto().getNome());
		}
		if(adesione.getIdLogico() != null) {
			sb.append(" (").append(adesione.getIdLogico()).append(")");
		}
		return sb.toString();
	}

	private static String getIdOrganizzazioneErogatrice(ServizioEntity servizio) {
		return servizio.getDominio() != null ? getIdOrganizzazione(servizio.getDominio().getSoggettoReferente()) : null;
	}

	private static String getIdOrganizzazione(SoggettoEntity soggetto) {
		OrganizzazioneEntity organizzazione = soggetto != null ? soggetto.getOrganizzazione() : null;
		return organizzazione != null ? organizzazione.getIdOrganizzazione() : null;
	}

	/**
	 * Tronca i valori testuali alla lunghezza delle colonne: un valore troppo lungo (es. un path o un
	 * messaggio d'errore) non deve far perdere la riga.
	 */
	public static AuditOperazioneEntity normalizza(AuditOperazioneEntity o) {
		o.setOperazione(tronca(o.getOperazione(), LUNGHEZZA_DEFAULT));
		o.setMetodoHttp(tronca(o.getMetodoHttp(), LUNGHEZZA_DEFAULT));
		o.setPath(tronca(o.getPath(), LUNGHEZZA_PATH));
		o.setAmbiente(tronca(o.getAmbiente(), LUNGHEZZA_DEFAULT));
		o.setTipoRisorsa(tronca(o.getTipoRisorsa(), LUNGHEZZA_DEFAULT));
		o.setIdRisorsa(tronca(o.getIdRisorsa(), LUNGHEZZA_DEFAULT));
		o.setDescrizioneRisorsa(tronca(o.getDescrizioneRisorsa(), LUNGHEZZA_LUNGA));
		o.setIdApi(tronca(o.getIdApi(), LUNGHEZZA_DEFAULT));
		o.setPrincipal(tronca(o.getPrincipal(), LUNGHEZZA_DEFAULT));
		o.setNomeOrganizzazione(tronca(o.getNomeOrganizzazione(), LUNGHEZZA_DEFAULT));
		o.setRuoliRisorsa(tronca(o.getRuoliRisorsa(), LUNGHEZZA_LUNGA));
		o.setTokenIssuer(tronca(o.getTokenIssuer(), LUNGHEZZA_LUNGA));
		o.setTokenSubject(tronca(o.getTokenSubject(), LUNGHEZZA_DEFAULT));
		o.setTokenId(tronca(o.getTokenId(), LUNGHEZZA_DEFAULT));
		o.setTokenClient(tronca(o.getTokenClient(), LUNGHEZZA_DEFAULT));
		o.setCodiceErrore(tronca(o.getCodiceErrore(), LUNGHEZZA_DEFAULT));
		return o;
	}

	static String tronca(String valore, int lunghezza) {
		return valore != null && valore.length() > lunghezza ? valore.substring(0, lunghezza) : valore;
	}
}
