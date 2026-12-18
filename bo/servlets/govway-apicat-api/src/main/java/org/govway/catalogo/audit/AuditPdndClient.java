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
import org.govway.catalogo.servlets.pdnd.model.Agreements;
import org.govway.catalogo.servlets.pdnd.model.Attribute;
import org.govway.catalogo.servlets.pdnd.model.EService;
import org.govway.catalogo.servlets.pdnd.model.Organization;
import org.govway.catalogo.servlets.pdnd.model.Purpose;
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
 * risalire all'API del catalogo a cui si riferisce l'operazione, e il nome dell'oggetto PDND
 * restituito (e-service, finalita`, attributo, ente), usato come nome della risorsa quando
 * l'operazione non e` collegata a un'API del catalogo.
 */
public final class AuditPdndClient {

	private AuditPdndClient() {}

	/** E-service e nome dell'oggetto restituito dalla PDND. */
	static void segnala(Object body, AuditContesto auditContesto) {
		if(body instanceof Agreement accordo && accordo.getEserviceId() != null) {
			auditContesto.registraEservicePdnd(accordo.getEserviceId().toString());
		} else if(body instanceof Agreements accordi && accordi.getAgreements() != null) {
			// l'API e` determinata solo se gli accordi riguardano tutti lo stesso e-service
			accordi.getAgreements().stream().filter(a -> a.getEserviceId() != null)
				.forEach(a -> auditContesto.registraEservicePdnd(a.getEserviceId().toString()));
		} else if(body instanceof EService eservice && eservice.getName() != null) {
			auditContesto.registraDescrizioneRipiego(eservice.getName() + (eservice.getVersion() != null ? " v" + eservice.getVersion() : ""));
		} else if(body instanceof Purpose finalita && finalita.getTitle() != null) {
			auditContesto.registraDescrizioneRipiego(finalita.getTitle());
		} else if(body instanceof Attribute attributo && attributo.getName() != null) {
			auditContesto.registraDescrizioneRipiego(attributo.getName());
		} else if(body instanceof Organization ente && ente.getName() != null) {
			auditContesto.registraDescrizioneRipiego(ente.getName());
		}
	}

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
					if(risultato instanceof ResponseEntity<?> risposta) {
						segnala(risposta.getBody(), auditContesto);
					}
					return risultato;
				});
	}
}
