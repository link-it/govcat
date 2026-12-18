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
package org.govway.catalogo;

import org.govway.catalogo.servlets.model.APIDatiAmbienteUpdate;
import org.govway.catalogo.servlets.model.DocumentoUpdate;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@link APIDatiAmbienteUpdate} che ricorda se la richiesta conteneva il campo {@code specifica}.
 *
 * <p>Il modello generato non distingue il campo assente (specifica invariata) da {@code "specifica": null}
 * (specifica da rimuovere). Jackson invoca il setter anche per il null esplicito ma non per il campo
 * assente: il setter registra quindi la presenza del campo. Le richieste REST vengono lette in questa
 * classe tramite {@link APIDatiAmbienteUpdateMixin} (Issue 527).
 */
public class APIDatiAmbienteUpdateConPresenza extends APIDatiAmbienteUpdate {

	@JsonIgnore
	private boolean specificaPresente;

	@Override
	@JsonProperty("specifica")
	public void setSpecifica(DocumentoUpdate specifica) {
		super.setSpecifica(specifica);
		this.specificaPresente = true;
	}

	@Override
	public APIDatiAmbienteUpdateConPresenza specifica(DocumentoUpdate specifica) {
		setSpecifica(specifica);
		return this;
	}

	/**
	 * @return true se la richiesta conteneva il campo {@code specifica}, anche valorizzato a null
	 */
	@JsonIgnore
	public boolean isSpecificaPresente() {
		return this.specificaPresente;
	}

	/**
	 * @return true se la richiesta chiede di rimuovere la specifica ({@code "specifica": null})
	 */
	public static boolean isSpecificaRimossa(APIDatiAmbienteUpdate src) {
		return src.getSpecifica() == null
				&& src instanceof APIDatiAmbienteUpdateConPresenza conPresenza
				&& conPresenza.isSpecificaPresente();
	}
}
