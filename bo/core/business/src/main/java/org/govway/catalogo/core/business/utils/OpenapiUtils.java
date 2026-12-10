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

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.SwaggerParseResult;

public class OpenapiUtils {

	private static final Logger logger = LoggerFactory.getLogger(OpenapiUtils.class);

	private static final String REQUEST_BODIES_REF_PREFIX = "#/components/requestBodies/";

	/** Limite alla catena di riferimenti tra requestBody, a protezione da riferimenti circolari. */
	private static final int MAX_REF_DEPTH = 10;

	public static boolean isOpenapi(byte[] openapiBytes) {
		try {

			return getOpenAPI(openapiBytes)!=null;
		} catch(RuntimeException e) {
			return false;
		} catch(Throwable e) {
			return false;
		}
	}

	private static OpenAPI getOpenAPI(byte[] openapi) throws IOException {

		byte[] minimalOpenApi = YamltoJsonUtils.convertYamlToJson(openapi);

		SwaggerParseResult pr = new OpenAPIV3Parser().readContents(new String(minimalOpenApi));

		if(pr.getOpenAPI() == null) {
			// DEBUG e non WARN: i documenti Swagger 2.0 passano sempre da qui prima di essere riconosciuti
			logger.debug("Documento non riconosciuto come OpenAPI 3: {}", pr.getMessages());
		}

		return pr.getOpenAPI();
	}

	public static List<ResourceInfo> getProtocolInfoFromOpenapi(byte[] openapiBytes) throws Exception {

		try {
			Set<ResourceInfo> resources = new HashSet<>();

			OpenAPI openapi = getOpenAPI(openapiBytes);

			// Il parser non risolve i $ref: i requestBody definiti come riferimento ai components
			// vanno risolti qui, altrimenti hanno solo il $ref e nessun content
			Map<String, RequestBody> requestBodies = openapi.getComponents() != null && openapi.getComponents().getRequestBodies() != null
					? openapi.getComponents().getRequestBodies()
					: Map.of();

			if(openapi.getPaths()!= null) {
				for(Entry<String, PathItem> entry: openapi.getPaths().entrySet()) {

					String path = entry.getKey();

					PathItem pathV = entry.getValue();

					if(pathV.getGet()!=null) {
						List<String> lst = getContentTypes(pathV.getGet(), requestBodies);
						resources.add(newResourceInfo("GET", path, lst));
					}
					if(pathV.getPost()!=null) {
						List<String> lst = getContentTypes(pathV.getPost(), requestBodies);
						resources.add(newResourceInfo("POST", path, lst));
					}
					if(pathV.getPut()!=null) {
						List<String> lst = getContentTypes(pathV.getPut(), requestBodies);
						resources.add(newResourceInfo("PUT", path, lst));
					}
					if(pathV.getHead()!=null) {
						List<String> lst = getContentTypes(pathV.getHead(), requestBodies);
						resources.add(newResourceInfo("HEAD", path, lst));
					}
					if(pathV.getDelete()!=null) {
						List<String> lst = getContentTypes(pathV.getDelete(), requestBodies);
						resources.add(newResourceInfo("DELETE", path, lst));
					}
					if(pathV.getPatch()!=null) {
						List<String> lst = getContentTypes(pathV.getPatch(), requestBodies);
						resources.add(newResourceInfo("PATCH", path, lst));
					}
				}
			}
			
			return resources.stream().collect(Collectors.toList());
		} catch(Throwable e) {
			logger.error("Errore durante l'analisi delle risorse del descrittore OpenAPI: {}", e.getMessage(), e);
			throw new Exception("Impossibile recuperare le informazioni sulle azioni/risorse dal descrittore fornito", e);
		}

	}

	private static List<String> getContentTypes(Operation oper, Map<String, RequestBody> requestBodies) {
		RequestBody requestBody = resolveRequestBody(oper.getRequestBody(), requestBodies);
		if(requestBody == null || requestBody.getContent() == null) {
			return Arrays.asList();
		}
		return requestBody.getContent().keySet().stream().collect(Collectors.toList());
	}

	/**
	 * Risolve un requestBody definito come riferimento interno ai components
	 * ({@code #/components/requestBodies/<nome>}), seguendo eventuali catene di riferimenti.
	 * I riferimenti esterni (URL o file) non vengono risolti: nessun accesso alla rete o al file system.
	 *
	 * @return il requestBody risolto, oppure null se il riferimento non e` risolvibile
	 */
	private static RequestBody resolveRequestBody(RequestBody requestBody, Map<String, RequestBody> requestBodies) {
		RequestBody current = requestBody;
		for(int depth = 0; current != null && current.get$ref() != null; depth++) {
			String ref = current.get$ref();
			if(depth >= MAX_REF_DEPTH || !ref.startsWith(REQUEST_BODIES_REF_PREFIX)) {
				logger.warn("Riferimento al requestBody non risolvibile: {}", ref);
				return null;
			}
			String nome = ref.substring(REQUEST_BODIES_REF_PREFIX.length()).replace("~1", "/").replace("~0", "~");
			current = requestBodies.get(nome);
			if(current == null) {
				logger.warn("Riferimento al requestBody non trovato tra i components: {}", ref);
			}
		}
		return current;
	}

	private static ResourceInfo newResourceInfo(String op, String path, List<String> contentTypes) {
		ResourceInfo operationInfo = new ResourceInfo();

		operationInfo.setOp(op);
		operationInfo.setPath(path);
		operationInfo.setContentTypes(contentTypes);

		return operationInfo;
	}


}
