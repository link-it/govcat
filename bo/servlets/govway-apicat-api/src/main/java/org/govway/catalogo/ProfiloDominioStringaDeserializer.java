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

import java.io.IOException;

import org.govway.catalogo.servlets.model.ConfigurazioneProfiloDominio;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.deser.std.DelegatingDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;

/**
 * I domini di un profilo erano una lista di nomi; oggi sono oggetti che portano anche la URL di
 * invocazione predefinita per dominio. Questo deserializer accetta ancora il solo nome, letto come
 * un oggetto con il solo campo {@code dominio}, cosi` i {@code configurazione.json} esistenti
 * continuano a funzionare senza modifiche. Gli oggetti sono letti dal deserializer standard.
 *
 * <p>Registrato solo sull'ObjectMapper che legge il file di configurazione (vedi {@link #module()}).
 */
public class ProfiloDominioStringaDeserializer extends DelegatingDeserializer {

	private static final long serialVersionUID = 1L;

	public ProfiloDominioStringaDeserializer(JsonDeserializer<?> delegatee) {
		super(delegatee);
	}

	@Override
	protected JsonDeserializer<?> newDelegatingInstance(JsonDeserializer<?> newDelegatee) {
		return new ProfiloDominioStringaDeserializer(newDelegatee);
	}

	@Override
	public Object deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
		if(p.hasToken(JsonToken.VALUE_STRING)) {
			return new ConfigurazioneProfiloDominio().dominio(p.getText());
		}
		return super.deserialize(p, ctxt);
	}

	public static Module module() {
		SimpleModule module = new SimpleModule("govcat-profilo-dominio-stringa");
		module.setDeserializerModifier(new BeanDeserializerModifier() {

			private static final long serialVersionUID = 1L;

			@Override
			public JsonDeserializer<?> modifyDeserializer(DeserializationConfig config, BeanDescription beanDesc,
					JsonDeserializer<?> deserializer) {
				if(ConfigurazioneProfiloDominio.class.equals(beanDesc.getBeanClass())) {
					return new ProfiloDominioStringaDeserializer(deserializer);
				}
				return deserializer;
			}
		});
		return module;
	}
}
