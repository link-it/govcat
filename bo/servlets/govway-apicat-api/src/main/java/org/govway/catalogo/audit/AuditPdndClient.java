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
package org.govway.catalogo.audit;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import org.govway.catalogo.pdnd.controllers.IPDNDClient;
import org.govway.catalogo.pdnd.controllers.PDNDClientV3;
import org.govway.catalogo.servlets.pdnd.model.Agreement;
import org.springframework.http.ResponseEntity;

/**
 * Client PDND che segnala al registro di audit ogni operazione invocata (Issue 411), comprese quelle
 * delle API del catalogo che leggono dalla PDND (es. verifica delle finalita` nel rate limiting).
 * Un proxy dinamico sull'interfaccia evita di dover replicare ogni metodo del client.
 *
 * Le letture servite da una cache applicativa non arrivano al client e non sono quindi segnalate:
 * il registro riporta le operazioni effettivamente eseguite verso la PDND.
 *
 * Segnala anche l'e-service degli accordi restituiti e, con l'API PDND v3, delle finalita`, per
 * risalire all'API del catalogo a cui si riferisce l'operazione.
 */
public final class AuditPdndClient {

	private AuditPdndClient() {}

	public static IPDNDClient traccia(IPDNDClient client, AuditContesto auditContesto, String ambiente) {
		if(client instanceof PDNDClientV3 clientV3) {
			clientV3.setOsservatoreEservice(eservice -> auditContesto.registraEservicePdnd(eservice.toString()));
		}
		return (IPDNDClient) Proxy.newProxyInstance(IPDNDClient.class.getClassLoader(), new Class<?>[] { IPDNDClient.class },
				(proxy, metodo, args) -> {
					if(metodo.getDeclaringClass() != Object.class) {
						auditContesto.registraOperazionePdnd(ambiente, metodo.getName());
					}
					Object risultato;
					try {
						risultato = metodo.invoke(client, args);
					} catch(InvocationTargetException e) {
						throw e.getCause();
					}
					if(risultato instanceof ResponseEntity<?> risposta && risposta.getBody() instanceof Agreement accordo
							&& accordo.getEserviceId() != null) {
						auditContesto.registraEservicePdnd(accordo.getEserviceId().toString());
					}
					return risultato;
				});
	}
}
