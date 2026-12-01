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
package batch;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.govway.catalogo.core.business.utils.ProfiloGovwayResolver;
import org.govway.catalogo.core.business.utils.configurazione.ConfigurazioneReader;
import org.govway.catalogo.core.business.utils.configurazione.ConfigurazioneReader.RiferimentoProprietaCustom;
import org.govway.catalogo.core.dto.DTOAdesione;
import org.govway.catalogo.core.dto.DTOAdesioneAPI;
import org.govway.catalogo.core.dto.DTOApi;
import org.govway.catalogo.core.dto.DTOBasicClient;
import org.govway.catalogo.core.dto.DTOClient;
import org.govway.catalogo.core.dto.DTOQuotaRateLimiting;
import org.govway.catalogo.core.dto.DTOSoggetto;
import org.govway.catalogo.core.dto.HttpsClient;
import org.govway.catalogo.core.dto.HttpsPdndClient;
import org.govway.catalogo.core.dto.HttpsPdndSignClient;
import org.govway.catalogo.core.dto.HttpsSignClient;
import org.govway.catalogo.core.dto.OauthAuthorizationCodeClient;
import org.govway.catalogo.core.dto.OauthClientCredentialsClient;
import org.govway.catalogo.core.dto.PdndClient;
import org.govway.catalogo.core.dto.SignClient;
import org.govway.catalogo.core.dto.SignPdndClient;
import org.govway.catalogo.core.orm.entity.AdesioneEntity;
import org.govway.catalogo.core.orm.entity.AdesioneRateLimitingEntity;
import org.govway.catalogo.core.orm.entity.AmbienteEnum;
import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuthTypeEntity;
import org.govway.catalogo.core.orm.entity.ClientAdesioneEntity;
import org.govway.catalogo.core.orm.entity.ClientEntity;
import org.govway.catalogo.core.orm.entity.ClientEntity.AuthType;
import org.govway.catalogo.core.orm.entity.EstensioneAdesioneEntity;
import org.govway.catalogo.core.orm.entity.EstensioneApiEntity;
import org.govway.catalogo.core.orm.entity.EstensioneClientEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AdesioneDTOConverter {

	private static final Logger logger = LoggerFactory.getLogger(AdesioneDTOConverter.class);

	String configurazioneJsonPath;
	AdesioneEntity adesione;
	DTOAdesione dto;

	private List<DTOApi> api;
	private AmbienteEnum ambienteConfigurazione;
	private List<DTOClient> clients;

	private SoggettoDTOFactory soggettoDTOFactory;

	/** Reader condiviso: la configurazione viene letta e parsata una sola volta per adesione. */
	private ConfigurazioneReader confReader;

	/** profilo_govway dichiarato dai profili di autenticazione dell'adesione, nullo se non determinabile. */
	private String profiloGovwayProfili;

	/** Suffisso delle classi dato specifiche dei profili di fruizione PDND (collaudo_pdnd, produzione_pdnd). */
	private static final String SUFFISSO_CLASSE_DATO_PDND = "_pdnd";

	private static final String AUTENTICAZIONE_CERTIFICATO = "autenticazione_CERTIFICATO";
	private static final String FIRMA_CERTIFICATO = "firma_CERTIFICATO";
	private static final String CLIENT_ID = "client_id";
	private static final String USERNAME = "username";
	private static final String URL_ESPOSIZIONE = "url_esposizione";
	private static final String NOME_APPLICAZIONE = "nome_applicazione";
	private static final String HELP_DESK = "help_desk";
	
	AdesioneDTOConverter(AdesioneEntity adesione, String configurazioneJsonPath) {
		this.adesione = adesione;
		this.configurazioneJsonPath = configurazioneJsonPath;
	}

	public void setDto(DTOAdesione dto) {
		this.dto = dto;
	}

	public DTOAdesione getDto() {
		return dto;
	}
	
	public DTOAdesione converter(SoggettoDTOFactory soggettoDTOFactory) throws ProcessingException, IOException {
		this.soggettoDTOFactory = soggettoDTOFactory;
		api = new ArrayList<>();
		clients = new ArrayList<>();

		getAmbiente();
		this.profiloGovwayProfili = calcolaProfiloGovwayProfili();
		setSoggetti();
		setApiErogateAndSetClient();
		Map<String, String>  estensioni = setEstensioniAdesione(null, 0);
		dto.setAmbienteConfigurazione(org.govway.catalogo.core.dto.DTOAdesione.AmbienteEnum.valueOf(ambienteConfigurazione.toString()));
		dto.setApi(api);
		dto.setClients(clients);
		dto.setEstensioni(estensioni);
		dto.setStatoAttuale(adesione.getStato());
		return dto;
	}

	/**
	 * Soggetti GovWay della singola API (Issue 479): le API del servizio possono avere soggetti diversi del dominio.
	 * Erogazione: erogatore = soggetto dell'API. Fruizione: erogatore = ente erogatore del servizio, fruitore =
	 * soggetto dell'API. Senza soggetto sull'API valgono quelli dell'adesione.
	 */
	void setSoggettiApi(DTOApi apiDto, ApiEntity apiEntity) {
		if(apiEntity.getSoggetto() == null) {
			return;
		}

		if(adesione.getServizio().isFruizione()) {
			apiDto.setSoggetti(toDTOSoggetto(adesione.getServizio().getSoggettoErogatore()), toDTOSoggetto(apiEntity.getSoggetto()));
		} else {
			apiDto.setSoggetti(toDTOSoggetto(apiEntity.getSoggetto()), null);
		}
	}

	/**
	 * Soggetti GovWay dell'adesione, usati per le API che non indicano i propri (vedi {@link #setSoggettiApi}):
	 * il soggetto referente del dominio e` il soggetto di default.
	 */
	void setSoggetti() {
		SoggettoEntity aderente = adesione.getSoggetto();
		dto.setSoggettoAderente(toDTOSoggetto(aderente));

		if(adesione.getServizio().isFruizione()) {
			// Fruizione: erogatore GovWay = ente erogatore (provider) indicato sul servizio;
			// fruitore GovWay = soggetto interno = referente del dominio.
			SoggettoEntity erogatore = adesione.getServizio().getSoggettoErogatore();
			SoggettoEntity fruitore = adesione.getServizio().getDominio().getSoggettoReferente();
			dto.setSoggettoErogatore(toDTOSoggetto(erogatore));
			dto.setSoggettoFruitore(toDTOSoggetto(fruitore));
		} else {
			// Erogazione: erogatore = referente del dominio; nessun fruitore.
			SoggettoEntity erogatore = adesione.getServizio().getDominio().getSoggettoReferente();
			dto.setSoggettoErogatore(toDTOSoggetto(erogatore));
		}
	}

	private DTOSoggetto toDTOSoggetto(SoggettoEntity soggetto) {
		return new DTOSoggetto(
				this.soggettoDTOFactory.getNomeGateway(soggetto),
				this.soggettoDTOFactory.getTipoGateway(soggetto, this.profiloGovwayProfili),
				this.soggettoDTOFactory.isOrganizzazioneReferente(soggetto));
	}

	/**
	 * Profilo di interoperabilità GovWay dichiarato dai profili di autenticazione delle API del
	 * servizio (servizio.api.profili[].profilo_govway, Issue 354). Viene usato come default quando
	 * il soggetto non definisce il proprio tipo gateway. Se i profili ne dichiarano più di uno non
	 * equivalente il valore non è determinabile: si ritorna null e si ricade sui default della
	 * configurazione.
	 */
	private String calcolaProfiloGovwayProfili() {
		try {
			return ProfiloGovwayResolver.getProfiloGovwayProfili(adesione.getServizio().getApi(),
					getConfReader()::getProfiloGovwayProfilo, "dell'adesione " + adesione.getIdAdesione());
		} catch (IOException e) {
			logger.error("[AdesioneDTOConverter] errore nella lettura di profilo_govway dei profili dell'adesione {}", adesione.getIdAdesione(), e);
			return null;
		}
	}

	private ConfigurazioneReader getConfReader() {
		if(this.confReader == null) {
			this.confReader = new ConfigurazioneReader(configurazioneJsonPath);
		}
		return this.confReader;
	}

	void getAmbiente() throws ProcessingException {
		if (adesione.getStato().contains("collaudo")) {
			ambienteConfigurazione = AmbienteEnum.COLLAUDO;
			return;
		}
		if (adesione.getStato().contains("produzione")) {
			ambienteConfigurazione = AmbienteEnum.PRODUZIONE;
			return;
		}
		throw new ProcessingException("stato di partenza non compatibile "+ adesione.getStato());
	}


	/**
	 * Classi dato delle proprietà custom dell'adesione che vengono passate al configuratore:
	 * quelle dell'ambiente in configurazione, comprese le "_pdnd" usate dai profili di fruizione
	 * PDND per i dati del singolo adesore (finalità e quota), e quelle indipendenti dall'ambiente.
	 * Le classi dato dell'altro ambiente restano escluse.
	 */
	boolean isClasseDatoConfigurabile(String classeDato) {
		String ambiente = ambienteConfigurazione.toString().toLowerCase();

		return classeDato.equals(ambiente)
				|| classeDato.equals(ambiente + SUFFISSO_CLASSE_DATO_PDND)
				|| classeDato.equals("identificativo")
				|| classeDato.equals("specifica")
				|| classeDato.equals("generico")
				|| classeDato.equals("referenti");
	}

	public Map<String, String> setEstensioniAdesione(String api, int versione) throws IOException {
		Map<String, String> map = new HashMap<>();
		if (adesione.getEstensioni() == null) {
			return Map.of();
		}
		List<EstensioneAdesioneEntity> estensioni = adesione.getEstensioni().stream().filter(e -> ((e.getApi() == null) == (api == null))).collect(Collectors.toList());
		for (EstensioneAdesioneEntity estensione : estensioni) {
			String gruppo = estensione.getGruppo();
			ConfigurazioneReader confReader = new ConfigurazioneReader(configurazioneJsonPath);
			String classeDato = null;
			classeDato = confReader.getClasseDatoAdesione(gruppo);
			if (isClasseDatoConfigurabile(classeDato)) {

				if (api == null) {
					logger.info("nessuna api nella estensione {}",estensione.getNome());

					String valore = estensione.getValore();
					String nomeEstensione = estensione.getNome();

					map.put(gruppo + "." + nomeEstensione, valore);
				} else {
					String apiNome = estensione.getApi().getNome();
					Integer apiVersione = estensione.getApi().getVersione();
					String valore = estensione.getValore();
					String nomeEstensione = estensione.getNome();

					if (api != null && apiVersione == versione && apiNome.equals(api)) {
						map.put(gruppo + "." + nomeEstensione, valore); 
					}
				}
			}

		}
		return map;

	}

	private ClientEntity getClientFromClientAdesione(Set<ClientAdesioneEntity> set, String profilo) throws ProcessingException {
		for (ClientAdesioneEntity clientAdesione : set) {
			if (clientAdesione.getProfilo().equals(profilo) && clientAdesione.getAmbiente().toString().equals(ambienteConfigurazione.toString()))
				return clientAdesione.getClient();
		}

		logger.error("Nessus client associato alla adesione con id {} con profilo {}.",adesione.getId(), profilo);
		throw new ProcessingException("Nessus client associato alla adesione con id "+adesione.getId()+" con profilo "+profilo+".");

	}


	public void setApiErogateAndSetClient() {
		adesione.getServizio().getApi().forEach(this::processApiEntity);
	}

	private void processApiEntity(ApiEntity apiEntity) {
	    apiEntity.getAuthType().forEach(authTypeEntity -> {
	        try {
	            processAuthType(apiEntity, authTypeEntity);
	        } catch (IOException | ProcessingException e) {
	            throw new RuntimeException("Errore durante la gestione di AuthTypeEntity", e);
	        }
	    });
	}

	private void processAuthType(ApiEntity apiEntity, AuthTypeEntity authTypeEntity) throws IOException, ProcessingException {
		Map<String, String> estensioniMap;
		try {
			estensioniMap = setEstensioniAdesione(apiEntity.getNome(), apiEntity.getVersione());
		} catch (IOException e) {
			logger.error("[AdesioneDTOConverter] errore nella gestione delle estensioni adesioni");
			throw e;
		}
		String profilo = authTypeEntity.getProfilo();
		ClientEntity client;
		try {
			client = getClientFromClientAdesione(adesione.getClient(), profilo);
		} catch (ProcessingException e) {
			logger.error("[AdesioneDTOConverter] errore nella gestione del client della adesione");
			throw e;
		}
		List<DTOAdesioneAPI> adesioneList = buildAdesioneList(client, profilo, authTypeEntity, apiEntity);

		DTOApi apiDto = buildDTOApi(apiEntity, estensioniMap, adesioneList);
		setSoggettiApi(apiDto, apiEntity);
		apiDto.setRateLimiting(getRateLimiting(apiEntity));
		setFinalita(apiDto, apiEntity);
		api.add(apiDto);

		adesione.getClient().stream()
		.filter(ca -> ca.getProfilo().equals(profilo))
		.forEach(this::processClientAdesione);
	}

	private List<DTOAdesioneAPI> buildAdesioneList(ClientEntity client, String profilo, AuthTypeEntity authTypeEntity, ApiEntity apiEntity) {
		List<DTOAdesioneAPI> list = new ArrayList<>();
		if (client != null) {
			list.add(new DTOAdesioneAPI(profilo, new String(authTypeEntity.getResources()), client.getNome(), getTokenPolicy(apiEntity, profilo)));
		}
		return list;
	}

	/**
	 * Token policy GovWay da associare all'applicativo per le adesioni a questa API con questo
	 * profilo: valore della proprietà custom dell'API referenziata da proprieta_token_policy sul
	 * profilo. Nulla se il profilo non la referenzia o se l'API non la valorizza.
	 */
	private String getTokenPolicy(ApiEntity apiEntity, String profilo) {
		RiferimentoProprietaCustom riferimento;
		try {
			riferimento = getConfReader().getProprietaTokenPolicyProfilo(profilo);
		} catch (IOException e) {
			logger.error("[AdesioneDTOConverter] errore nella lettura di proprieta_token_policy del profilo {}", profilo, e);
			return null;
		}

		if (riferimento == null || apiEntity.getEstensioni() == null) {
			return null;
		}

		return apiEntity.getEstensioni().stream()
				.filter(e -> riferimento.nomeGruppo().equals(e.getGruppo()) && riferimento.nomeProprieta().equals(e.getNome()))
				.map(EstensioneApiEntity::getValore)
				.filter(v -> v != null && !v.isBlank())
				.findAny()
				.orElse(null);
	}

	/** Quote dell'aderente per l'API nell'ambiente di configurazione (Issue 446). */
	private List<DTOQuotaRateLimiting> getRateLimiting(ApiEntity apiEntity) {
		return adesione.getRateLimiting().stream()
				.filter(r -> ambienteConfigurazione.equals(r.getAmbiente()) && isStessaApi(r.getApi(), apiEntity))
				.sorted(Comparator.comparing(AdesioneRateLimitingEntity::getPeriodo))
				.map(r -> new DTOQuotaRateLimiting(DTOQuotaRateLimiting.PERIODO.valueOf(r.getPeriodo().name()), r.getQuota()))
				.toList();
	}

	/**
	 * Finalità PDND dell'aderente per l'API, dalla proprietà custom indicata in
	 * adesione.rate_limiting.finalita per l'ambiente (Issue 446): quella specifica per l'API se c'è,
	 * altrimenti quella dell'adesione. Se la chiave non è configurata il DTO non la riporta e lo
	 * scenario ricade sulla property del configuratore.
	 */
	private void setFinalita(DTOApi apiDto, ApiEntity apiEntity) {
		RiferimentoProprietaCustom riferimento;
		try {
			riferimento = getConfReader().getProprietaFinalitaAdesione(ambienteConfigurazione.toString().toLowerCase());
		} catch (IOException e) {
			logger.error("[AdesioneDTOConverter] errore nella lettura di adesione.rate_limiting.finalita", e);
			riferimento = null;
		}

		if (riferimento == null) {
			return;
		}

		RiferimentoProprietaCustom proprieta = riferimento;
		List<EstensioneAdesioneEntity> estensioni = adesione.getEstensioni() != null ? adesione.getEstensioni() : List.of();
		String finalita = estensioni.stream()
				.filter(e -> ambienteConfigurazione.equals(e.getAmbiente())
						&& proprieta.nomeGruppo().equals(e.getGruppo()) && proprieta.nomeProprieta().equals(e.getNome())
						&& e.getValore() != null && !e.getValore().isBlank())
				.filter(e -> e.getApi() == null || isStessaApi(e.getApi(), apiEntity))
				// prima quella specifica per l'API
				.sorted(Comparator.comparing(e -> e.getApi() == null))
				.map(e -> e.getValore().trim())
				.findFirst()
				.orElse(null);

		apiDto.setFinalita(true, finalita);
	}

	private static boolean isStessaApi(ApiEntity api, ApiEntity altra) {
		return api == altra || (api.getId() != null && api.getId().equals(altra.getId()));
	}

	private DTOApi buildDTOApi(ApiEntity apiEntity, Map<String, String> map, List<DTOAdesioneAPI> list) {
		String protocollo = null;
		String nome = null;
		if (ambienteConfigurazione.equals(AmbienteEnum.COLLAUDO)) {
			protocollo = apiEntity.getCollaudo().getProtocollo().toString();
			nome = apiEntity.getCollaudo().getNomeGateway() != null ? apiEntity.getCollaudo().getNomeGateway() : apiEntity.getNome();

		}
		else {
			protocollo = apiEntity.getProduzione().getProtocollo().toString();
			nome = apiEntity.getProduzione().getNomeGateway() != null ? apiEntity.getProduzione().getNomeGateway() : apiEntity.getNome();

		}
		return new DTOApi(
				nome,
				apiEntity.getVersione(),
				DTOApi.RUOLO.valueOf(apiEntity.getRuolo().toString()),
				DTOApi.PROTOCOLLO.valueOf(protocollo),
				map,
				list);
	}

	private void processClientAdesione(ClientAdesioneEntity clientAdesione) {
		Map<String, EstensioneClientEntity> estensioni = buildEstensioniMap(clientAdesione);
		AuthType authType = clientAdesione.getClient().getAuthType();
		switch (authType) {
		case HTTP_BASIC : addBasicClient(clientAdesione, estensioni);
		break;
		case HTTPS : addHttpsClient(clientAdesione, estensioni);
		break;
		case HTTPS_SIGN :
			addHttpsSignClient(clientAdesione, estensioni);
			break;
		case PDND : addPdndClient(clientAdesione, estensioni);
		break;
		case OAUTH_AUTHORIZATION_CODE : addOauthAuthorizationCodeClient(clientAdesione, estensioni);
		break;
		case OAUTH_CLIENT_CREDENTIALS : addOauthClientCredentialsClient(clientAdesione, estensioni); 
		break;
		case HTTPS_PDND : addHttpsPdndClient(clientAdesione, estensioni);            
		break;
		case HTTPS_PDND_SIGN : addHttpsPdndSignClient(clientAdesione, estensioni);            
		break;
		case SIGN_PDND : addSignPdndClient(clientAdesione, estensioni);            
		break;
		case SIGN : addSignClient(clientAdesione, estensioni);            
		break;
		default : logger.warn("AuthType non gestito: {}", authType);            
		break;
		}
	}

	private Map<String, EstensioneClientEntity> buildEstensioniMap(ClientAdesioneEntity clientAdesione) {
		return clientAdesione.getClient().getEstensioni().stream()
				.collect(Collectors.toMap(EstensioneClientEntity::getNome, e -> e));
	}

	private void addBasicClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		String username = getValue(estensioni, USERNAME);
		if (username != null) {
			clients.add(new DTOBasicClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					username));
		} else {
			logger.error("Errore nella mappa estensioni per HTTP_BASIC.");
		}
	}

	private void addHttpsClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
	    byte[] certificato = getDocumentRawData(estensioni, AUTENTICAZIONE_CERTIFICATO);
	    String tipo = getDocumentType(estensioni, AUTENTICAZIONE_CERTIFICATO);
	    if (certificato != null && tipo != null) {
	        clients.add(new HttpsClient(clientAdesione.getClient().getNome(),
	                clientAdesione.getClient().getDescrizione(),
	                "HTTPS",
	                clientAdesione.getClient().getIndirizzoIp(),
	                certificato, tipo));
	    } else {
	        logger.error("Errore nella mappa estensioni per HTTPS.");
	    }
	}

	private void addHttpsSignClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
	    
		byte[] outCertificate = getDocumentRawData(estensioni,AUTENTICAZIONE_CERTIFICATO);
		String outTipo = getDocumentType(estensioni, AUTENTICAZIONE_CERTIFICATO);
		byte[] signCertificate = getDocumentRawData(estensioni,FIRMA_CERTIFICATO);
		String signTipo = getDocumentType(estensioni, FIRMA_CERTIFICATO);

			if (outCertificate != null && outTipo != null && signCertificate != null && signTipo != null) {
	        clients.add(new HttpsSignClient(clientAdesione.getClient().getNome(), clientAdesione.getClient().getDescrizione(), "HTTPS_SIGN", clientAdesione.getClient().getIndirizzoIp(), outCertificate, outTipo, signCertificate, signTipo));
	        
	    } else {
	        logger.error("Errore nella mappa estensioni per HTTPS_SIGN.");
	    }
	}

	private String getValue(Map<String, EstensioneClientEntity> estensioni, String key) {
		return estensioni.containsKey(key) ? estensioni.get(key).getValore() : null;
	}

	private byte[] getDocumentRawData(Map<String, EstensioneClientEntity> estensioni, String key) {
		return estensioni.containsKey(key) ? estensioni.get(key).getDocumento().getRawData() : null;
	}

	private String getDocumentType(Map<String, EstensioneClientEntity> estensioni, String key) {
		return estensioni.containsKey(key) ? estensioni.get(key).getDocumento().getTipo() : null;
	}


	private void addOauthAuthorizationCodeClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		String uri = getValue(estensioni, URL_ESPOSIZIONE);
		String url = getValue(estensioni, URL_ESPOSIZIONE);
		String nomeApplicazione = getValue(estensioni, NOME_APPLICAZIONE);
		String helpDesk = getValue(estensioni, HELP_DESK);
		String clientId = getValue(estensioni, CLIENT_ID);

		if (uri != null && url != null && nomeApplicazione != null && helpDesk != null && clientId != null) {
			clients.add(new OauthAuthorizationCodeClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					clientId, uri, url, nomeApplicazione, helpDesk));
		} else {
			logger.error("Errore nella mappa estensioni per OAUTH_AUTHORIZATION_CODE.");
		}
	}



	private void addSignClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		byte[] certificate = getDocumentRawData(estensioni, FIRMA_CERTIFICATO);
		String tipo = getDocumentType(estensioni, FIRMA_CERTIFICATO);

		if (certificate != null && tipo != null) {
			clients.add(new SignClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					certificate, tipo));
		} else {
			logger.error("Errore nella mappa estensioni per SIGN.");
		}
	}


	private void addSignPdndClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		byte[] certificate = getDocumentRawData(estensioni, AUTENTICAZIONE_CERTIFICATO);
		String tipo = getDocumentType(estensioni, AUTENTICAZIONE_CERTIFICATO);
		String clientId = getValue(estensioni, CLIENT_ID);

		if (certificate != null && tipo != null && clientId != null) {
			clients.add(new SignPdndClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					certificate, tipo, UUID.fromString(clientId)));
		} else {
			logger.error("Errore nella mappa estensioni per SIGN_PDND.");
		}
	}



	private void addOauthClientCredentialsClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		String clientId = getValue(estensioni, CLIENT_ID);
		if (clientId != null) {
			clients.add(new OauthClientCredentialsClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					clientId));
		} else {
			logger.error("Errore nella mappa estensioni per OAUTH_CLIENT_CREDENTIALS.");
		}
	}


	private void addHttpsPdndSignClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		byte[] outCertificate = getDocumentRawData(estensioni, AUTENTICAZIONE_CERTIFICATO);
		String tipoOut = getDocumentType(estensioni, AUTENTICAZIONE_CERTIFICATO);
		byte[] signCertificate = getDocumentRawData(estensioni, FIRMA_CERTIFICATO);
		String tipoSign = getDocumentType(estensioni, FIRMA_CERTIFICATO);
		String clientId = getValue(estensioni, CLIENT_ID);

		if (outCertificate != null && tipoOut != null && signCertificate != null && tipoSign != null && clientId != null) {
			clients.add(new HttpsPdndSignClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					outCertificate, tipoOut, signCertificate, tipoSign, UUID.fromString(clientId)));
		} else {
			logger.error("Errore nella mappa estensioni per HTTPS_PDND_SIGN.");
		}
	}


	private void addHttpsPdndClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		byte[] certificate = getDocumentRawData(estensioni, AUTENTICAZIONE_CERTIFICATO);
		String tipo = getDocumentType(estensioni, AUTENTICAZIONE_CERTIFICATO);
		String clientId = getValue(estensioni, CLIENT_ID);

		if (certificate != null && tipo != null && clientId != null) {
			clients.add(new HttpsPdndClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					certificate, tipo, UUID.fromString(clientId)));
		} else {
			logger.error("Errore nella mappa estensioni per HTTPS_PDND.");
		}
	}

	private void addPdndClient(ClientAdesioneEntity clientAdesione, Map<String, EstensioneClientEntity> estensioni) {
		String clientId = getValue(estensioni, CLIENT_ID);
		if (clientId != null) {
			clients.add(new PdndClient(clientAdesione.getClient().getNome(),
					clientAdesione.getClient().getDescrizione(),
					clientAdesione.getClient().getAuthType().toString(),
					clientAdesione.getClient().getIndirizzoIp(),
					clientId));
		} else {
			logger.error("Errore nella mappa estensioni per PDND.");
		}
	}

	
}
