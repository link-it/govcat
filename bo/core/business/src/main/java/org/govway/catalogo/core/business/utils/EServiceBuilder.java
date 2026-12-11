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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import jakarta.xml.bind.JAXBException;

import org.govway.catalogo.core.orm.entity.AllegatoApiEntity;
import org.govway.catalogo.core.orm.entity.AllegatoServizioEntity;
import org.govway.catalogo.core.orm.entity.AllegatoServizioEntity.VISIBILITA;
import org.govway.catalogo.core.orm.entity.ApiConfigEntity;
import org.govway.catalogo.core.orm.entity.ApiConfigUrlInvocazioneEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.ApiEntity.PROTOCOLLO;
import org.govway.catalogo.core.orm.entity.ApiEntity.RUOLO;
import org.govway.catalogo.core.orm.entity.AuthTypeEntity;
import org.govway.catalogo.core.orm.entity.DocumentoEntity;
import org.govway.catalogo.core.orm.entity.PackageServizioEntity;
import org.govway.catalogo.core.orm.entity.ReferenteServizioEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.govway.catalogo.core.orm.entity.TIPO_REFERENTE;
import org.govway.catalogo.core.orm.entity.UtenteEntity;
import org.govway.catalogo.stampe.StampePdf;
import org.govway.catalogo.stampe.model.EService;
import org.govway.catalogo.stampe.model.ReferentItemType;
import org.govway.catalogo.stampe.model.ReferentType;
import org.govway.catalogo.stampe.model.ReferentsType;
import org.govway.catalogo.stampe.model.EtichetteProfiliType;
import org.govway.catalogo.stampe.model.EtichetteScopoType;
import org.govway.catalogo.stampe.model.ProfiliType;
import org.govway.catalogo.stampe.model.RigaProfiliType;
import org.govway.catalogo.stampe.model.RigaScopoType;
import org.govway.catalogo.stampe.model.RigheProfiliType;
import org.govway.catalogo.stampe.model.RigheScopoType;
import org.govway.catalogo.stampe.model.ScopoType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class EServiceBuilder {

	private Logger logger = LoggerFactory.getLogger(EServiceBuilder.class);

	/** Identificativo riservato alla URL di invocazione predefinita. */
	public static final String ID_URL_INVOCAZIONE_DEFAULT = "default";

	private static char SPLIT_RESOURCES = ',';

	@Autowired
	private ConfigurazioneEService configurazione;

	@Autowired
	private StampeLabels stampeLabels;

	public byte[] getEService(ServizioEntity servizio) throws Exception {
		return getEService(servizio, true, true, true);
	}

	public byte[] getEService(ServizioEntity servizio, boolean mostraRichiedente, boolean mostraReferenti) throws Exception {
		return getEService(servizio, mostraRichiedente, mostraReferenti, true);
	}

	public byte[] getEService(ServizioEntity servizio, boolean mostraRichiedente, boolean mostraReferenti, boolean mostraVersione) throws Exception {
		if(servizio.is_package()) {
			return getEServicePackage(servizio, mostraRichiedente, mostraReferenti, mostraVersione);
		} else {
			return getEServiceServizio(servizio, mostraRichiedente, mostraReferenti, mostraVersione);
		}
	}

	public byte[] getSpecificaApi(ApiEntity api, ApiConfigEntity config) throws Exception {
        Map<String, byte[]> map = new HashMap<>();

        this.addDocumentFilesApi(api.getAllegati(), "", map);

        DocumentoEntity specifica = config.getSpecifica();

        if(specifica!=null) {
                map.put(specifica.getFilename(), specifica.getRawData());
        }

        return this.mapToZip(map);

	}

	private byte[] getEServiceServizio(ServizioEntity servizio, boolean mostraRichiedente, boolean mostraReferenti, boolean mostraVersione) throws Exception {
		Map<String, byte[]> map = new HashMap<>();
		populateEServiceServizio(servizio, map, "", mostraRichiedente, mostraReferenti, mostraVersione);
		return this.mapToZip(map);
	}

	private void populateEServiceServizio(ServizioEntity servizio, Map<String, byte[]> map, String prefix, boolean mostraRichiedente, boolean mostraReferenti, boolean mostraVersione) throws Exception {
		this.addDocumentFilesServizio(servizio.getAllegati(), prefix, map);

		if(servizio.getApi().isEmpty()) {
			throw new Exception("Servizio "+servizio.getNome()+"_v"+servizio.getVersione()+" non ha api");
		}

		for(ApiEntity api: servizio.getApi()) {
			String nometrimmed = api.getNome().length() > 50 ? api.getNome().substring(0,50) : api.getNome();

			map.putAll(this.getApiFiles(api, nometrimmed+"_"+api.getVersione() + "/" + prefix, true, mostraRichiedente, mostraReferenti, mostraVersione));
		}
	}

	private byte[] getEServicePackage(ServizioEntity servizio, boolean mostraRichiedente, boolean mostraReferenti, boolean mostraVersione) throws Exception {
		Map<String, byte[]> map = new HashMap<>();

		this.addDocumentFilesServizio(servizio.getAllegati(), servizio.getNome()+"_v"+servizio.getVersione() + "/", map);

		Map<String, String> prefissi = getPrefissiComponenti(servizio.getComponenti());

		for(PackageServizioEntity componente: servizio.getComponenti()) {
			populateEServiceServizio(componente.getServizio(), map, prefissi.get(componente.getServizio().getIdServizio()), mostraRichiedente, mostraReferenti, mostraVersione);
		}
		return this.mapToZip(map);
	}

	/**
	 * Prefisso nello zip di ciascun componente del package, indicizzato per id del servizio.
	 *
	 * Nome e versione non identificano piu` da soli un servizio, potendo esistere gli stessi su
	 * domini diversi: due componenti omonimi produrrebbero lo stesso prefisso e si
	 * sovrascriverebbero le voci nello zip. Il dominio entra nel prefisso dei soli omonimi, cosi`
	 * il layout dell'export resta invariato quando l'ambiguita` non si presenta; se nemmeno il
	 * dominio li distingue (componenti senza dominio) si ricade sull'id del servizio.
	 */
	private Map<String, String> getPrefissiComponenti(Set<PackageServizioEntity> componenti) {
		// Lo stesso servizio puo` comparire piu` volte fra i componenti: va contato una sola volta,
		// altrimenti risulterebbe omonimo di se stesso.
		Map<String, ServizioEntity> serviziPerId = new LinkedHashMap<>();
		for(PackageServizioEntity componente: componenti) {
			serviziPerId.putIfAbsent(componente.getServizio().getIdServizio(), componente.getServizio());
		}

		Map<String, Long> occorrenzeNomeVersione = serviziPerId.values().stream()
				.collect(Collectors.groupingBy(EServiceBuilder::getNomeVersione, Collectors.counting()));

		Map<String, String> candidati = new HashMap<>();
		for(ServizioEntity componente: serviziPerId.values()) {
			String nomeVersione = getNomeVersione(componente);
			candidati.put(componente.getIdServizio(), occorrenzeNomeVersione.get(nomeVersione) > 1
					? nomeVersione + getSegmentoDominio(componente)
					: nomeVersione);
		}

		Map<String, Long> occorrenzeCandidati = candidati.values().stream()
				.collect(Collectors.groupingBy(prefisso -> prefisso, Collectors.counting()));

		Map<String, String> prefissi = new HashMap<>();
		for(Entry<String, String> candidato: candidati.entrySet()) {
			String prefisso = candidato.getValue();
			prefissi.put(candidato.getKey(), occorrenzeCandidati.get(prefisso) > 1
					? prefisso + "_" + candidato.getKey()
					: prefisso);
		}

		return prefissi;
	}

	private static String getNomeVersione(ServizioEntity servizio) {
		return servizio.getNome() + "_" + servizio.getVersione();
	}

	/**
	 * Segmento di prefisso che identifica il dominio del servizio, ridotto ai caratteri ammessi in
	 * un path per non introdurre separatori nel nome delle voci dello zip. Vuoto se il servizio
	 * non ha dominio, cosi` il prefisso non resta con un separatore finale a vuoto.
	 */
	private static String getSegmentoDominio(ServizioEntity servizio) {
		if(servizio.getDominio() == null) {
			return "";
		}

		String nome = servizio.getDominio().getNome().replaceAll("[^A-Za-z0-9._-]", "_");
		return "_" + (nome.length() > 50 ? nome.substring(0, 50) : nome);
	}
	
    public byte[] getTryOutOpenAPI(ApiEntity api, ApiConfigEntity entity, boolean isCollaudo) throws IOException {
    	ConfigurazioneTryout conf = new ConfigurazioneTryout();
    	conf.setServerUrls(this.getUrlInvocazioni(api, isCollaudo));
		return getTryOutOpenAPI(entity.getSpecifica().getRawData(), conf);
	}
	
    public static byte[] getTryOutOpenAPI(byte[] originalOpenapi, ConfigurazioneTryout conf) throws IOException {
    	byte[] jsonOpenapi = YamltoJsonUtils.convertYamlToJson(originalOpenapi);
    	return getTryOutOpenAPIFromJson(jsonOpenapi, conf);
	}
	
	
    public static byte[] getTryOutOpenAPIFromJson(byte[] originalOpenapi, ConfigurazioneTryout conf) throws IOException {
    	return applicaServerUrls(originalOpenapi, conf.getServerUrls());
	}

    /**
     * Riscrive il server URL nella specifica OpenAPI/Swagger passata (JSON) e la riserializza.
     * Per OpenAPI 3.0 aggiorna il nodo {@code servers}, per Swagger 2.0 aggiorna {@code host}/{@code basePath}/{@code schemes}.
     * Non aggiunge alcuna funzionalita` di try-out: si limita a sovrascrivere l'endpoint dichiarato nel documento.
     */
    public static byte[] applicaServerUrl(byte[] openapiJson, String serverUrl) throws IOException {
        return applicaServerUrls(openapiJson, List.of(new UrlInvocazioneRisolta(ID_URL_INVOCAZIONE_DEFAULT, null, serverUrl)));
    }

    /**
     * Variante di {@link #applicaServerUrl(byte[], String)} con piu` URL di invocazione.
     *
     * La prima URL della lista e` trattata esattamente come nel caso a URL singola; le successive
     * sono aggiunte come ulteriori elementi di {@code servers} (OpenAPI 3.0), con l'etichetta come
     * {@code description}, cosi` che il visualizzatore della specifica ne proponga la scelta.
     * Swagger 2.0 non supporta piu` endpoint nello stesso documento ({@code host}/{@code basePath}
     * sono singoli): in quel caso le URL aggiuntive vengono ignorate.
     */
    public static byte[] applicaServerUrls(byte[] openapiJson, List<UrlInvocazioneRisolta> serverUrls) throws IOException {

        String serverUrl = serverUrls.isEmpty() ? null : serverUrls.get(0).url();

        ObjectMapper reader = new ObjectMapper();
        reader.setSerializationInclusion(JsonInclude.Include.NON_NULL);

        Logger logger = LoggerFactory.getLogger(EServiceBuilder.class);

        // Step 2: Parse OpenAPI file
        JsonNode openApiJson = reader.readTree(openapiJson);

        logger.debug("Parsing OpenAPI JSON for try-out. OpenAPI root type: {}", openApiJson.getClass().getName());

        // Detect if it's Swagger 2.0 or OpenAPI 3.0
        JsonNode swaggerVersion = openApiJson.path("swagger");
        JsonNode openapiVersion = openApiJson.path("openapi");

        boolean isSwagger2 = !swaggerVersion.isMissingNode() && swaggerVersion.asText().startsWith("2.");
        boolean isOpenApi3 = !openapiVersion.isMissingNode() && openapiVersion.asText().startsWith("3.");

        logger.debug("Detected format - isSwagger2: {}, isOpenApi3: {}", isSwagger2, isOpenApi3);

        if (isSwagger2) {
            // Swagger 2.0: parse URL and set host, basePath, schemes
            logger.debug("Processing Swagger 2.0 format");

            if (serverUrls.size() > 1) {
                // host/basePath sono singoli: il formato non permette di dichiarare piu` endpoint
                logger.debug("Swagger 2.0 does not support multiple servers: ignoring {} additional URLs", serverUrls.size() - 1);
            }

            try {
                java.net.URL url = new java.net.URL(serverUrl);
                String scheme = url.getProtocol();
                String host = url.getHost();
                if (url.getPort() != -1 && url.getPort() != 80 && url.getPort() != 443) {
                    host = host + ":" + url.getPort();
                }
                String basePath = url.getPath();
                if (basePath == null || basePath.isEmpty()) {
                    basePath = "/";
                }

                logger.debug("Parsed URL - scheme: {}, host: {}, basePath: {}", scheme, host, basePath);

                // Set schemes
                ArrayNode schemesArray = reader.createArrayNode();
                schemesArray.add(scheme);
                ((ObjectNode) openApiJson).set("schemes", schemesArray);

                // Set host
                ((ObjectNode) openApiJson).put("host", host);

                // Set basePath
                ((ObjectNode) openApiJson).put("basePath", basePath);

                logger.debug("Updated Swagger 2.0 with host: {}, basePath: {}, schemes: [{}]", host, basePath, scheme);

            } catch (Exception e) {
                logger.error("Failed to parse URL: {} - {}", serverUrl, e.getMessage(), e);
            }

        } else if (isOpenApi3) {
            // OpenAPI 3.0: set servers array
            logger.debug("Processing OpenAPI 3.0 format");
            JsonNode serversNode = openApiJson.path("servers");
            logger.debug("serversNode type: {}, isMissingNode: {}, isArray: {}, size: {}",
                    serversNode.getClass().getName(),
                    serversNode.isMissingNode(),
                    serversNode.isArray(),
                    serversNode.isArray() ? serversNode.size() : "N/A");

            String etichettaPrimo = serverUrls.isEmpty() ? null : serverUrls.get(0).etichetta();

            ArrayNode serversArray;
            if (serversNode.isArray() && serversNode.size() > 0) {
                logger.debug("Modifying existing servers node with first server");
                ObjectNode serverNode = ((ObjectNode) serversNode.get(0));
                serverNode.put("url", serverUrl);
                // La description del documento originale viene sostituita solo da un'etichetta configurata
                if (hasValore(etichettaPrimo)) {
                    serverNode.put("description", etichettaPrimo);
                }

                serversArray = reader.createArrayNode().add(serverNode);
                ((ObjectNode) openApiJson).set("servers", serversArray);
                logger.debug("Updated servers node with URL: {}", serverUrl);
            } else {
                logger.debug("Creating new servers node (servers was missing or empty)");
                ObjectNode serverNode = reader.createObjectNode();
                serverNode.put("url", serverUrl);
                if (hasValore(etichettaPrimo)) {
                    serverNode.put("description", etichettaPrimo);
                }

                // If no servers node exists, create one
                serversArray = reader.createArrayNode().add(serverNode);
                ((ObjectNode) openApiJson).set("servers", serversArray);
                logger.debug("Created new servers array with URL: {}", serverUrl);

                // Verify the node was actually set
                JsonNode verifyServers = openApiJson.path("servers");
                logger.debug("Verification after set - servers exists: {}, isArray: {}, size: {}",
                        !verifyServers.isMissingNode(),
                        verifyServers.isArray(),
                        verifyServers.isArray() ? verifyServers.size() : "N/A");
            }

            // URL di invocazione aggiuntive: un ulteriore elemento di servers per ciascuna,
            // con l'etichetta come description.
            for (int i = 1; i < serverUrls.size(); i++) {
                UrlInvocazioneRisolta aggiuntiva = serverUrls.get(i);
                ObjectNode serverNode = reader.createObjectNode();
                serverNode.put("url", aggiuntiva.url());
                if (hasValore(aggiuntiva.etichetta())) {
                    serverNode.put("description", aggiuntiva.etichetta());
                }
                serversArray.add(serverNode);
                logger.debug("Added additional server URL: {}", aggiuntiva.url());
            }
        } else {
            logger.warn("Unknown API specification format (not Swagger 2.0 or OpenAPI 3.0)");
        }

        ObjectMapper writer = new ObjectMapper();
        writer.setSerializationInclusion(JsonInclude.Include.NON_NULL);

        // Step 5: Serialize updated OpenAPI object back in JSON
        byte[] result = writer.writeValueAsBytes(openApiJson);
        logger.debug("Serialized OpenAPI to {} bytes", result.length);

        return result;
    }

	public Map<String, byte[]> getApiFiles(ApiEntity api, String prefix, boolean collaudo) {
		return getApiFiles(api, prefix, collaudo, true, true, true);
	}

	public Map<String, byte[]> getApiFiles(ApiEntity api, String prefix, boolean collaudo, boolean mostraRichiedente, boolean mostraReferenti) {
		return getApiFiles(api, prefix, collaudo, mostraRichiedente, mostraReferenti, true);
	}

	public Map<String, byte[]> getApiFiles(ApiEntity api, String prefix, boolean collaudo, boolean mostraRichiedente, boolean mostraReferenti, boolean mostraVersione) {
		Map<String, byte[]> map = new HashMap<String, byte[]>();

		DocumentoEntity specificaCollaudo = api.getCollaudo().getSpecifica();
		DocumentoEntity specificaProduzione = Optional.ofNullable(api.getProduzione()).map(s -> s.getSpecifica()).orElse(null);

		if(specificaCollaudo!=null) {
			map.put(getPrefixFolder(org.govway.catalogo.core.orm.entity.AllegatoApiEntity.TIPOLOGIA.SPECIFICA_COLLAUDO, prefix)+specificaCollaudo.getFilename(), specificaCollaudo.getRawData());
		}

		if(specificaProduzione!=null) {
			map.put(getPrefixFolder(org.govway.catalogo.core.orm.entity.AllegatoApiEntity.TIPOLOGIA.SPECIFICA_PRODUZIONE, prefix)+specificaProduzione.getFilename(), specificaProduzione.getRawData());
		}

		this.addDocumentFilesApi(api.getAllegati(), prefix, map);

		if(api.getRuolo().equals(RUOLO.EROGATO_SOGGETTO_DOMINIO)) {

			EService eser = new EService();

			if(this.configurazione.getPdfLogo()!=null) {
				eser.setLogo(this.configurazione.getPdfLogo());
			}
			eser.setTitolo(this.stampeLabels.getEservice().getTitolo());
			eser.setSottotitolo(api.getNome());

			ScopoType tabscopo = new ScopoType();

			EtichetteScopoType etichette = new EtichetteScopoType();

			etichette.setTitolo(Optional.ofNullable(api.getDescrizione()).map(d -> new String(d)).orElse(null));
			etichette.setDato(this.stampeLabels.getEservice().getLabel().getDato());
			etichette.setValore(this.stampeLabels.getEservice().getLabel().getValore());
			tabscopo.setEtichette(etichette);

			List<RigaScopoType> righeLst = new ArrayList<>();

			RigaScopoType rigaNome = new RigaScopoType();
			rigaNome.setDato(this.stampeLabels.getEservice().getLabel().getNomeServizio());
			rigaNome.setValore(api.getNome());
			righeLst.add(rigaNome);

			// Aggiungi versione se configurato
			if(mostraVersione) {
				RigaScopoType rigaVersione = new RigaScopoType();
				rigaVersione.setDato(this.stampeLabels.getEservice().getLabel().getVersione());
				rigaVersione.setValore(api.getVersione()+"");
				righeLst.add(rigaVersione);
			}

			RigaScopoType rigaTecnologia = new RigaScopoType();
			rigaTecnologia.setDato(this.stampeLabels.getEservice().getLabel().getTecnologia());
			String tecnoString = getTecnologia(api, collaudo);
			rigaTecnologia.setValore(tecnoString);
			righeLst.add(rigaTecnologia);

			RigaScopoType rigaDescrittore = new RigaScopoType();
			rigaDescrittore.setDato(this.stampeLabels.getEservice().getLabel().getDescrittore());
			if(specificaCollaudo!=null) {
				rigaDescrittore.setValore(specificaCollaudo.getFilename());
			} else {
				rigaDescrittore.setValore("Descrittore non presente");
			}
			righeLst.add(rigaDescrittore);

			RigaScopoType rigaBaseurlCollaudo = new RigaScopoType();
			rigaBaseurlCollaudo.setDato(this.stampeLabels.getEservice().getLabel().getBaseurlCollaudo());

			String valoreCollaudo = this.getUrlInvocazione(api, true);

			rigaBaseurlCollaudo.setValore(valoreCollaudo);
			righeLst.add(rigaBaseurlCollaudo);

			RigaScopoType rigaBaseurlProd = new RigaScopoType();
			rigaBaseurlProd.setDato(this.stampeLabels.getEservice().getLabel().getBaseurlProduzione());

			String valoreProduzione = this.getUrlInvocazione(api, false);
			rigaBaseurlProd.setValore(valoreProduzione);
			righeLst.add(rigaBaseurlProd);

			// Aggiungi richiedente se configurato
			if(mostraRichiedente && api.getServizio() != null && api.getServizio().getRichiedente() != null) {
				RigaScopoType rigaRichiedente = new RigaScopoType();
				rigaRichiedente.setDato("Richiedente");
				UtenteEntity richiedente = api.getServizio().getRichiedente();
				rigaRichiedente.setValore(richiedente.getNome() + " " + richiedente.getCognome());
				righeLst.add(rigaRichiedente);
			}

			RigheScopoType righe = new RigheScopoType();
			righe.getRiga().addAll(righeLst);

			tabscopo.setRighe(righe);
			eser.setScopo(tabscopo);

			List<AuthTypeEntity> authTypeList = api.getAuthType();

			if(authTypeList!=null && !authTypeList.isEmpty()) {
				ProfiliType profilo = new ProfiliType();

				EtichetteProfiliType etichetteProfilo = new EtichetteProfiliType();

				etichetteProfilo.setNome(this.stampeLabels.getEservice().getProfili().getColonnaProfilo());
				etichetteProfilo.setTitolo(this.stampeLabels.getEservice().getProfili().getTitolo());
				etichetteProfilo.setRisorse(this.stampeLabels.getEservice().getProfili().getColonnaOperations());
				profilo.setEtichette(etichetteProfilo);

				List<RigaProfiliType> righeProfilo = new ArrayList<RigaProfiliType>();

				for(AuthTypeEntity at: authTypeList) {
					RigaProfiliType rigaProfilo = new RigaProfiliType();
					rigaProfilo.setNome(getProfiloString(at.getProfilo(), this.configurazione.getProfili()));

					if(authTypeList.size() == 1) {
						rigaProfilo.setRisorsa(this.stampeLabels.getEservice().getProfili().getTutteOperations());
						rigaProfilo.getRisorse().add(this.stampeLabels.getEservice().getProfili().getTutteOperations());
					} else {
						String[] res = new String(at.getResources()).split(SPLIT_RESOURCES +"");
						rigaProfilo.setRisorsa(String.join(",", res));
						for(String risorsa: res) {
							rigaProfilo.getRisorse().add(risorsa);
						}
					}
		
					righeProfilo.add(rigaProfilo);
		
				}
				
				RigheProfiliType righeP = new RigheProfiliType();
				righeP.getRiga().addAll(righeProfilo);
				profilo.setRighe(righeP);

				eser.setProfili(profilo);
			}

			// Aggiungi referenti del servizio se configurato
			if(mostraReferenti && api.getServizio() != null && !api.getServizio().getReferenti().isEmpty()) {
				ReferentType servRef = new ReferentType();

				for(ReferenteServizioEntity ref: api.getServizio().getReferenti()) {
					String tipoRef = null;
					if(ref.getTipo().equals(TIPO_REFERENTE.REFERENTE)) {
						tipoRef = "Referente";
					} else {
						tipoRef = "Referente tecnico";
					}
					ReferentItemType gritm = getReferentItem(ref.getReferente(), tipoRef, api.getServizio());
					servRef.getItem().add(gritm);
				}

				if(!servRef.getItem().isEmpty()) {
					ReferentsType referents = new ReferentsType();
					referents.setService(servRef);
					eser.setReferents(referents);
				}
			}

			try {
				String nometrimmed = api.getNome().length() > 50 ? api.getNome().substring(0,50) : api.getNome();
				map.put(prefix+"eService-"+nometrimmed+"-"+api.getVersione()+".pdf", StampePdf.getInstance().creaEServicePDF(logger,eser));
			} catch(IOException e) {
				this.logger.error("Errore:" + e.getMessage(), e);
			} catch (JAXBException e) {
				this.logger.error("Errore:" + e.getMessage(), e);
			} catch (Exception e) {
				this.logger.error("Errore generazione PDF:" + e.getMessage(), e);
			}
		}
		
		return map;
	}
	
	
	public String getProfiloString(String profiloKey) {
		return getProfiloString(profiloKey, this.configurazione.getProfili());
	}

	private String getProfiloString(String profiloKey, Map<String, String> mapProfili) {
		return mapProfili.containsKey(profiloKey) ? mapProfili.get(profiloKey) : profiloKey;
	}

	public void addDocumentFilesServizio(Set<AllegatoServizioEntity> documenti, String prefix, Map<String, byte[]> map) {
		for(AllegatoServizioEntity d: documenti) {
			if(d.getVisibilita().equals(VISIBILITA.PUBBLICO)) {
				String prefixFolder = getPrefixFolder(d.getTipologia(), prefix);
				map.put(prefixFolder + d.getDocumento().getFilename(), d.getDocumento().getRawData());
			}
		}
	}

	public void addDocumentFilesApi(Set<AllegatoApiEntity> documenti, String prefix, Map<String, byte[]> map) {
		
		for(AllegatoApiEntity d: documenti) {
			if(d.getVisibilita().equals(org.govway.catalogo.core.orm.entity.AllegatoApiEntity.VISIBILITA.PUBBLICO)) {
				String prefixFolder = getPrefixFolder(d.getTipologia(), prefix);
				map.put(prefixFolder+ d.getDocumento().getFilename(), d.getDocumento().getRawData());
			}
		}
	}

	private String getPrefixFolder(org.govway.catalogo.core.orm.entity.AllegatoApiEntity.TIPOLOGIA tipologia, String prefix) {
		String prefixSpecifica = prefix+"specifica/";
		String prefixSpecificaCollaudo = prefix+"specifica/collaudo/";
		String prefixSpecificaProduzione = prefix+"specifica/produzione/";
		String prefixAllegati = prefix+"allegati/";

		switch(tipologia) {
		case GENERICO: return prefixAllegati;
		case SPECIFICA: return prefixSpecifica;
		case SPECIFICA_COLLAUDO: return prefixSpecificaCollaudo;
		case SPECIFICA_PRODUZIONE: return prefixSpecificaProduzione;
		}
		
		return "";
	}
	
	private String getPrefixFolder(org.govway.catalogo.core.orm.entity.AllegatoServizioEntity.TIPOLOGIA tipologia, String prefix) {
		String prefixSpecifica = prefix+"specifica/";
		String prefixSpecificaCollaudo = prefix+"specifica/collaudo/";
		String prefixSpecificaProduzione = prefix+"specifica/produzione/";
		String prefixAllegati = prefix+"allegati/";

		switch(tipologia) {
		case GENERICO: return prefixAllegati;
		case SPECIFICA: return prefixSpecifica;
		case SPECIFICA_COLLAUDO: return prefixSpecificaCollaudo;
		case SPECIFICA_PRODUZIONE: return prefixSpecificaProduzione;
		}
		
		return "";
	}
	
//	private String getPrefixFolder(org.govway.catalogo.core.orm.entity.AllegatoApiEntity.TIPOLOGIA tipologia, String prefixAllegati, String prefixSpecifica) {
//
//		
//		String prefixSpecificaCollaudo = prefixSpecifica+"collaudo/";
//		String prefixSpecificaProduzione = prefixSpecifica+"produzione/";
//
//		switch(tipologia) {
//		case GENERICO: return prefixAllegati;
//		case SPECIFICA: return prefixSpecifica;
//		case SPECIFICA_COLLAUDO: return prefixSpecificaCollaudo;
//		case SPECIFICA_PRODUZIONE: return prefixSpecificaProduzione;
//		}
//		
//		return "";
//	}

	private String getTecnologia(ApiEntity api, boolean collaudo) {
		String tecnoString = "";

		PROTOCOLLO protocollo = getProtocollo(api, collaudo);

		if(protocollo == null) {
			return tecnoString;
		}

		switch(protocollo) {
		case WSDL11:
		case WSDL12: tecnoString = "soap";
		break;
		case OPENAPI_3:
		case SWAGGER_2: tecnoString = "rest";
			break;}
		return tecnoString;
	}
	
	public byte[] mapToZip(Map<String, byte[]> mapReport) throws IOException {
		try(ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
			try(ZipOutputStream zos = new ZipOutputStream(baos)) {
				for (Entry<String, byte[]> report : mapReport.entrySet()) {
					ZipEntry entry = new ZipEntry(report.getKey());
					entry.setSize(report.getValue().length);
					zos.putNextEntry(entry);
					zos.write(report.getValue());
					zos.closeEntry();
				}
				zos.close();
				return baos.toByteArray();
			}
		}
	}

	/**
	 * Soggetto erogatore dell'API: per le fruizioni è l'ente erogatore indicato sul servizio,
	 * per le erogazioni il soggetto dell'API (Issue 479), che per le fruizioni è invece il
	 * fruitore interno. Il flag isFruizione() è il segnale autoritativo; il null check su
	 * soggettoErogatore protegge da dati sporchi.
	 */
	public SoggettoEntity getSoggettoErogatore(ApiEntity api) {
		ServizioEntity servizio = api.getServizio();
		if(servizio.isFruizione() && servizio.getSoggettoErogatore() != null) {
			return servizio.getSoggettoErogatore();
		}

		return api.getSoggetto();
	}

	/**
	 * Soggetti erogatori delle API del servizio, distinti e in ordine di nome: per le fruizioni l'ente
	 * erogatore indicato sul servizio, per le erogazioni i soggetti delle API (Issue 479). Per i servizi
	 * senza API (es. package) il soggetto di default del dominio.
	 */
	public List<SoggettoEntity> getSoggettiErogatori(ServizioEntity servizio) {
		if(servizio.isFruizione() && servizio.getSoggettoErogatore() != null) {
			return List.of(servizio.getSoggettoErogatore());
		}

		Map<String, SoggettoEntity> soggetti = new TreeMap<>();
		servizio.getApi().stream()
			.map(ApiEntity::getSoggetto)
			.filter(Objects::nonNull)
			.forEach(s -> soggetti.putIfAbsent(s.getNome(), s));

		if(soggetti.isEmpty() && servizio.getDominio() != null && servizio.getDominio().getSoggettoReferente() != null) {
			return List.of(servizio.getDominio().getSoggettoReferente());
		}
		return new ArrayList<>(soggetti.values());
	}

	/**
	 * URL di invocazione principale dell'API per l'ambiente indicato, risolta dalla gerarchia
	 * api -> servizio -> profili dell'api nel dominio -> dominio -> soggetto dell'api -> configurazione.
	 */
	public String getUrlInvocazione(ApiEntity api, boolean collaudo) {
		return risolviUrlInvocazione(api, collaudo, null, null);
	}

	/**
	 * URL di invocazione associate alla specifica dell'ambiente indicato, nell'ordine di
	 * selezione. Una selezione assente, vuota o che non trova piu` riscontro in configurazione
	 * (voce rimossa) ricade sulla sola URL predefinita, cosi` l'API resta sempre invocabile.
	 */
	public List<UrlInvocazioneRisolta> getUrlInvocazioni(ApiEntity api, boolean collaudo) {

		List<UrlInvocazioneRisolta> urls = new ArrayList<>();

		for(String identificativo: getIdentificativiUrlInvocazione(api, collaudo)) {
			risolviUrlInvocazioneSelezionata(api, collaudo, identificativo).ifPresent(urls::add);
		}

		if(urls.isEmpty()) {
			urls.add(getUrlInvocazioneDefault(api, collaudo));
		}

		return urls;
	}

	/** Identificativi associati alla specifica dell'ambiente, nell'ordine di selezione. */
	private List<String> getIdentificativiUrlInvocazione(ApiEntity api, boolean collaudo) {
		ApiConfigEntity config = collaudo ? api.getCollaudo() : api.getProduzione();

		if(config == null) {
			return Collections.emptyList();
		}

		return config.getUrlInvocazione().stream()
				.map(ApiConfigUrlInvocazioneEntity::getIdentificativo)
				.toList();
	}

	/**
	 * Risolve una URL selezionata. Restituisce un valore vuoto se l'identificativo non e` piu`
	 * censito in configurazione per quell'ambiente: la selezione salvata resta valida per le
	 * altre voci e la URL sparita viene semplicemente ignorata.
	 */
	private Optional<UrlInvocazioneRisolta> risolviUrlInvocazioneSelezionata(ApiEntity api, boolean collaudo, String identificativo) {

		if(ID_URL_INVOCAZIONE_DEFAULT.equals(identificativo)) {
			return Optional.of(getUrlInvocazioneDefault(api, collaudo));
		}

		Optional<UrlInvocazioneConfigurata> configurata = this.configurazione.getUrlInvocazione(collaudo).stream()
				.filter(u -> identificativo.equals(u.identificativo()))
				.findFirst();

		if(configurata.isEmpty()) {
			this.logger.debug("URL di invocazione [{}] non censita in configurazione per l'ambiente [{}]: ignorata",
					identificativo, collaudo ? "collaudo" : "produzione");
			return Optional.empty();
		}

		return configurata.map(u -> new UrlInvocazioneRisolta(
				u.identificativo(),
				u.etichetta(),
				risolviUrlInvocazione(api, collaudo, u.templateUrl(), u.urlPrefix())));
	}

	private UrlInvocazioneRisolta getUrlInvocazioneDefault(ApiEntity api, boolean collaudo) {
		return new UrlInvocazioneRisolta(
				ID_URL_INVOCAZIONE_DEFAULT,
				this.configurazione.getEtichettaUrlInvocazioneDefault(),
				getUrlInvocazione(api, collaudo));
	}

	/**
	 * Risolve i placeholder di una URL di invocazione. Quando templateOverride o prefixOverride
	 * non sono valorizzati si ricade sulle catene di fallback della URL principale: e` cosi` che
	 * una URL aggiuntiva puo` limitarsi a indicare il solo prefix (stesso path su un altro gateway).
	 */
	private String risolviUrlInvocazione(ApiEntity api, boolean collaudo, String templateOverride, String prefixOverride) {

		UrlInvocazioneProfiloResolver.Valori valoriProfili = getValoriProfili(api);
		String prefix = hasValore(prefixOverride) ? prefixOverride : getPrefix(api, collaudo, valoriProfili);
		// Swap coerente col nuovo modello: per le fruizioni il "referente" della URL è il provider
		// (ente erogatore indicato sul servizio) e il "soggetto interno" è il soggetto dell'API (Issue 479).
		String soggettoReferente;
		String soggettoInterno;
		if (api.getServizio().isFruizione()) {
			soggettoReferente = getNome(api.getServizio().getSoggettoErogatore()); // provider
			soggettoInterno = getNome(api.getSoggetto());                          // interno
		} else {
			soggettoReferente = getNome(api.getSoggetto());                        // erogatore interno
			soggettoInterno = "";                                                  // nessun soggetto interno
		}
		
		String urlInvocazione = hasValore(templateOverride) ? templateOverride : Optional.ofNullable(api.getUrlInvocazione())
		        .or(() -> Optional.ofNullable(api.getServizio().getUrlInvocazione()))
		        .or(() -> Optional.ofNullable(valoriProfili.urlInvocazione()))
		        .or(() -> Optional.ofNullable(api.getServizio().getDominio().getUrlInvocazione()))
		        .or(() -> Optional.ofNullable(api.getSoggetto().getUrlInvocazione()))
		        .orElse(this.configurazione.getTemplateUrlInvocazione());

		// Campo opzionale: stessa gerarchia/ordine della urlInvocazione, stringa vuota se assente a tutti i livelli
		String canale = Optional.ofNullable(api.getCanale())
		        .or(() -> Optional.ofNullable(api.getServizio().getCanale()))
		        .or(() -> Optional.ofNullable(api.getServizio().getDominio().getCanale()))
		        .or(() -> Optional.ofNullable(api.getSoggetto().getCanale()))
		        .orElse("");

		PROTOCOLLO protocollo = getProtocollo(api, collaudo);
		String url = urlInvocazione
				.replaceAll("#prefix#", prefix)
				.replaceAll("#soggetto_interno#", soggettoInterno)
				.replaceAll("#soggetto_referente#", soggettoReferente)
				.replaceAll("#nome#", getNome(api, collaudo))
				.replaceAll("#versione#", getVersione(api, collaudo) + "")
				.replaceAll("#tecnologia#", getTecnologia(api, collaudo))
				.replaceAll("#canale#", canale)
				.replaceAll("#protocollo#", protocollo != null ? protocollo.toString() : "");

		while(url.contains("//")) {
			url = url.replaceAll("//", "/");
		}
		url = url.replace("http:/", "http://");
		url = url.replace("https:/", "https://");

		return url;
				
	}
	
	private PROTOCOLLO getProtocollo(ApiEntity api, boolean collaudo) {

		if(collaudo) {
			return Optional.ofNullable(api.getCollaudo())
					.map(c -> c.getProtocollo())
					.orElseGet(() -> Optional.ofNullable(api.getProduzione())
							.map(p -> p.getProtocollo())
							.orElse(null));
		} else {
			return Optional.ofNullable(api.getProduzione())
					.map(b -> b.getProtocollo())
					.orElseGet(() -> Optional.ofNullable(api.getCollaudo())
							.map(c -> c.getProtocollo())
							.orElse(null));
		}

	}

	private String getNome(SoggettoEntity soggetto) {
		
		return Optional.ofNullable(soggetto)
				.map(s -> {
					return Optional.ofNullable(s.getNomeGateway()).orElse(s.getNome());
				}).orElse("");

	}

	
	private String getNome(ApiEntity api, boolean collaudo) {
		if(collaudo) {
			return Optional.of(api)
					.map(a -> {
						return Optional.ofNullable(a.getCollaudo())
							.map(b -> b.getNomeGateway())
							.orElse(a.getNome());
					}).orElse("");
		} else {
			return Optional.of(api)
					.map(a -> {
						return Optional.ofNullable(a.getProduzione())
						.map(b -> b.getNomeGateway())
							.orElse(a.getNome());
					}).orElse("");
		}
	}

	private Integer getVersione(ApiEntity api, boolean collaudo) {
		if(collaudo) {
			return Optional.of(api)
					.map(a -> {
						return Optional.ofNullable(a.getCollaudo())
							.map(b -> b.getVersioneGateway())
							.orElse(a.getVersione());
					}).orElse(api.getVersione());
		} else {
			return Optional.of(api)
					.map(a -> {
						return Optional.ofNullable(a.getProduzione())
						.map(b -> b.getVersioneGateway())
							.orElse(a.getVersione());
					}).orElse(api.getVersione());
		}
	}

	/** Un override di template/prefix e` considerato impostato solo se non vuoto. */
	private static boolean hasValore(String valore) {
		return valore != null && !valore.isBlank();
	}

	/**
	 * Valori della URL predefinita forniti dai profili dell'API per il dominio del servizio e il suo
	 * tipo (intermediato = fruizione). Se i profili non concordano (configurazione cambiata dopo il
	 * salvataggio dell'API) si usano quelli del primo profilo nell'ordine della configurazione.
	 */
	private UrlInvocazioneProfiloResolver.Valori getValoriProfili(ApiEntity api) {

		Set<String> profili = api.getAuthType().stream()
				.map(AuthTypeEntity::getProfilo)
				.collect(Collectors.toSet());

		UrlInvocazioneProfiloResolver.Esito esito = UrlInvocazioneProfiloResolver.risolvi(
				this.configurazione.getUrlInvocazioneProfili(), profili,
				api.getServizio().getDominio().getNome(), api.getServizio().isFruizione());

		if(esito.isDiscordante()) {
			this.logger.warn("URL di invocazione dell'API [{} v{}]: i profili [{}] e [{}] indicano valori diversi per il dominio [{}], si usano quelli di [{}]",
					api.getNome(), api.getVersione(), esito.profilo(), esito.profiloDiscordante(),
					api.getServizio().getDominio().getNome(), esito.profilo());
		}

		return esito.valori();
	}

	private String getPrefix(ApiEntity api, boolean collaudo, UrlInvocazioneProfiloResolver.Valori valoriProfili) {
		
		if(collaudo) {
			return Optional.ofNullable(api.getCollaudo())
			        .map(a -> a.getUrlPrefix())
			        .or(() -> Optional.ofNullable(api.getServizio().getUrlPrefixCollaudo()))
			        .or(() -> Optional.ofNullable(valoriProfili.urlPrefixCollaudo()))
			        .or(() -> Optional.ofNullable(api.getServizio().getDominio().getUrlPrefixCollaudo()))
			        .or(() -> Optional.ofNullable(api.getSoggetto().getUrlPrefixCollaudo()))
			        .orElse(this.configurazione.getDefaultUrlPrefixCollaudo());
		} else {
			return Optional.ofNullable(api.getProduzione())
			        .map(a -> a.getUrlPrefix())
			        .or(() -> Optional.ofNullable(api.getServizio().getUrlPrefixProduzione()))
			        .or(() -> Optional.ofNullable(valoriProfili.urlPrefixProduzione()))
			        .or(() -> Optional.ofNullable(api.getServizio().getDominio().getUrlPrefixProduzione()))
			        .or(() -> Optional.ofNullable(api.getSoggetto().getUrlPrefixProduzione()))
			        .orElse(this.configurazione.getDefaultUrlPrefixProduzione());
		}
	}

	public byte[] getEServiceApi(ApiEntity api) throws Exception {
		return mapToZip(getApiFiles(api, "", true));
	}

	private ReferentItemType getReferentItem(UtenteEntity referent, String tipo, ServizioEntity servizioContesto) {
		ReferentItemType ref = new ReferentItemType();

		// Issue 137/140: Formato compatto per visualizzazione referenti nel PDF
		// Ogni referente viene mostrato su una singola riga: "<tipo referente> - <nome> <cognome> - <organizzazione>"
		// Il codice precedente popolava tutti i campi separatamente, causando una visualizzazione multi-riga
		StringBuilder sb = new StringBuilder();
		sb.append(tipo);
		sb.append(" - ");
		sb.append(referent.getNome()).append(" ").append(referent.getCognome());
		String nomeOrgReferente = nomeOrganizzazioneReferenteNelContesto(referent, servizioContesto);
		if (nomeOrgReferente != null) {
			sb.append(" - ").append(nomeOrgReferente);
		}
		// Usa solo il campo nome per la visualizzazione compatta
		ref.setNome(sb.toString());

		return ref;
	}

	/**
	 * Restituisce il nome dell'organizzazione del referente nel contesto del servizio indicato.
	 * Cerca tra le associazioni utenti_organizzazioni del referente quella corrispondente
	 * all'organizzazione del soggetto referente del dominio del servizio. Se non presente,
	 * ricade sulla prima associazione del referente (best effort per casi legacy).
	 */
	private String nomeOrganizzazioneReferenteNelContesto(UtenteEntity referent, ServizioEntity servizio) {
		if (referent.getUtenteOrganizzazioni() == null || referent.getUtenteOrganizzazioni().isEmpty()) {
			return null;
		}

		// Identifica l'organizzazione del servizio (via dominio.soggettoReferente.organizzazione)
		Long idOrgServizio = null;
		if (servizio != null && servizio.getDominio() != null
				&& servizio.getDominio().getSoggettoReferente() != null
				&& servizio.getDominio().getSoggettoReferente().getOrganizzazione() != null) {
			idOrgServizio = servizio.getDominio().getSoggettoReferente().getOrganizzazione().getId();
		}

		// Cerca tra le associazioni del referente quella sull'organizzazione del servizio
		if (idOrgServizio != null) {
			for (org.govway.catalogo.core.orm.entity.UtenteOrganizzazioneEntity assoc : referent.getUtenteOrganizzazioni()) {
				if (assoc.getOrganizzazione() != null
						&& idOrgServizio.equals(assoc.getOrganizzazione().getId())) {
					return assoc.getOrganizzazione().getNome();
				}
			}
		}

		// Fallback: prima associazione del referente
		org.govway.catalogo.core.orm.entity.UtenteOrganizzazioneEntity prima =
				referent.getUtenteOrganizzazioni().iterator().next();
		if (prima.getOrganizzazione() != null) {
			return prima.getOrganizzazione().getNome();
		}
		return null;
	}

}
