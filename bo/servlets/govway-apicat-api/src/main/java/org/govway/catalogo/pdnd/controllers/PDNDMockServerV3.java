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
package org.govway.catalogo.pdnd.controllers;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import org.apache.commons.io.IOUtils;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ConflictException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.NotFoundException;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementEvent;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AttributeEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.CertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ClientEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ConsumerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceEvent;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceTemplateEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.KeyEvent;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.KeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Pagination;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerKeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerKeychainEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeEvent;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeTemplateEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantCertifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantCertifiedAttributeSeed;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantCertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantDeclaredAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantVerifiedAttributeVerifiers;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.TenantVerifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Agreement;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Agreements;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.CertifiedAttribute;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.CertifiedAttributeSeed;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Client;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.DeclaredAttribute;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Document;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Documents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EService;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptor;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptorCertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptorDeclaredAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptorState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptorVerifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceDescriptors;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceMode;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceTechnology;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServices;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Key;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Problem;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Purpose;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeRejection;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Purposes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeVersionState;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.PurposeVersion;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Tenant;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Tenants;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.VerifiedAttribute;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Simulazione delle operazioni PDND v3 utilizzate da GovCat, analoga a {@link PDNDMockServer}
 * per l'API v1: i dati simulati sono letti dai file json presenti in {@code /pdnd/mock/v3/<ambiente>}.
 *
 * Gli oggetti sono restituiti in base al loro identificativo: un identificativo sconosciuto
 * ottiene un 404, come nella PDND. Le collezioni sono paginate con {@code offset} e {@code limit}
 * e applicano i filtri principali dell'API.
 *
 * Accordi e finalita' hanno uno stato in memoria, separato per ogni istanza (e quindi per
 * ambiente): approvazione, rifiuto, sospensione e riattivazione lo modificano secondo le regole
 * della PDND e le letture successive lo riflettono. Lo stato iniziale e' quello dei file e viene
 * ripristinato da {@link #reset()} o dal riavvio dell'applicazione.
 *
 * Come nel mock v1, gli identificativi che iniziano per {@code eeeee400}, {@code eeeee404} e
 * {@code eeeee500} consentono di simulare rispettivamente un errore 400, 404 e 500.
 */
public class PDNDMockServerV3 {

	private Logger logger = LoggerFactory.getLogger(PDNDMockServerV3.class);

	private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

	private String prefix = "/pdnd/mock/v3";
	private String environment;

	/** Cartella delle risorse scaricabili, nominate come il file che rappresentano. */
	private static final String CARTELLA_FILE = "files/";

	/** Delimitatore del multipart con cui la PDND restituisce i file di un descrittore. */
	private static final String BOUNDARY = "GovCatMockPdndV3";

	/** Interfaccia simulata del descrittore, che la PDND restituisce senza metadati propri. */
	private static final String NOME_INTERFACCIA = "interface.yaml";
	private static final String CONTENT_TYPE_INTERFACCIA = "application/yaml";
	private static final String NOME_INTERFACCIA_SOAP = "interface.wsdl";
	private static final String CONTENT_TYPE_INTERFACCIA_SOAP = "application/wsdl+xml";

	private static final String ORIGINE_IPA = "IPA";

	/** Dimensione della pagina quando la richiesta non la indica. */
	private static final int LIMITE_PREDEFINITO = 50;

	/** File con gli elenchi privi di un modello di collezione nell'API v3. */
	private static final String FILE_CLIENTS = "Clients.json";
	private static final String FILE_KEYS = "Keys.json";

	/** Risposte lette dai file: non vanno mai modificate, perche' condivise tra le richieste. */
	private Map<String, Object> files = new ConcurrentHashMap<>();

	/** Stato corrente di accordi e finalita', protetto da {@link #stato}. */
	private final Object stato = new Object();
	private final Map<UUID, Agreement> accordi = new LinkedHashMap<>();
	private final Map<UUID, Purpose> finalita = new LinkedHashMap<>();

	public PDNDMockServerV3(String environment) {
		this.environment = environment;
		reset();
	}

	private String getPrefix() {
		return prefix + "/" + environment + "/";
	}

	/**
	 * Riporta accordi e finalita' allo stato iniziale dei dati simulati.
	 */
	public void reset() {
		synchronized(this.stato) {
			this.accordi.clear();
			for(Agreement accordo: elenco(readMockResponse(Agreements.class).getResults())) {
				this.accordi.put(accordo.getId(), copia(accordo, Agreement.class));
			}

			this.finalita.clear();
			for(Purpose purpose: elenco(readMockResponse(Purposes.class).getResults())) {
				this.finalita.put(purpose.getId(), copia(purpose, Purpose.class));
			}
		}
		this.logger.info("Stato del mock PDND v3 [{}] riportato ai dati iniziali", this.environment);
	}

	// ==================== lettura dei dati simulati ====================

	private <T> T readMockResponse(Class<T> valueType) {
		return valueType.cast(readMockResponse(valueType.getSimpleName() + ".json", MAPPER.constructType(valueType)));
	}

	/** Risposta simulata specifica di un oggetto, ad esempio i descrittori di un e-service. */
	private <T> T readMockResponse(Class<T> valueType, String suffisso) {
		return valueType.cast(readMockResponse(valueType.getSimpleName() + "_" + suffisso + ".json",
				MAPPER.constructType(valueType)));
	}

	/** Elenco simulato di oggetti per cui l'API v3 non prevede un modello di collezione. */
	@SuppressWarnings("unchecked")
	private <T> List<T> readMockList(String key, Class<T> valueType) {
		return (List<T>) readMockResponse(key,
				MAPPER.getTypeFactory().constructCollectionType(List.class, valueType));
	}

	private Object readMockResponse(String key, JavaType valueType) {
		try {
			this.logger.debug("Cerco key: " + key);
			if(!files.containsKey(key)) {
				this.logger.debug("Key non trovata: " + key);
				try(InputStream is = PDNDMockServerV3.class.getResourceAsStream(getPrefix() + key)) {
					if(is != null) {
						// il modello v3 utilizza OffsetDateTime: senza il modulo dedicato le date
						// presenti nelle risposte simulate non sarebbero leggibili
						Object obj = MAPPER.readValue(IOUtils.toByteArray(is), valueType);
						files.put(key, obj);
						this.logger.debug("Key aggiunta: " + key);
					} else {
						this.logger.debug("Risorsa "+getPrefix()+key+" non trovata");
					}
				} catch (Exception e) {
					this.logger.error("Errore durante la lettura della risorsa: " + e.getMessage(), e);
				}
			}

			if(files.containsKey(key)) {
				this.logger.debug("Restituisco il file: " + key);
				return files.get(key);
			} else {
				this.logger.debug("File "+key+" non trovato. Restituisco BadRequest");
				throw new BadRequestException(ErrorCode.GEN_400);
			}
		} catch(RuntimeException e) {
			this.logger.error("Errore durante la getMockResponse: " + e.getMessage(), e);
			throw e;
		}
	}

	private void checkInput(String id) {
		if(id == null) return;

		if(id.startsWith("eeeee400")) {
			throw new BadRequestException(ErrorCode.GEN_400);
		}

		if(id.startsWith("eeeee404")) {
			throw new NotFoundException(ErrorCode.GEN_404, Map.of("risorsa", id));
		}

		if(id.startsWith("eeeee500")) {
			throw new InternalException(ErrorCode.SYS_500);
		}
	}

	private void checkInput(UUID id) {
		if(id == null) return;
		checkInput(id.toString());
	}

	private static <T> List<T> elenco(List<T> elementi) {
		return elementi != null ? elementi : List.of();
	}

	private static <T, K> Optional<T> cerca(List<T> elementi, Function<T, K> chiave, K valore) {
		return elenco(elementi).stream().filter(e -> Objects.equals(chiave.apply(e), valore)).findFirst();
	}

	private static NotFoundException nonTrovato(String risorsa, Object id) {
		return new NotFoundException(ErrorCode.GEN_404, Map.of("risorsa", risorsa + " [" + id + "]"));
	}

	/** Un filtro non valorizzato non esclude alcun elemento. */
	private static <T> boolean ammesso(List<T> filtro, T valore) {
		return filtro == null || filtro.isEmpty() || filtro.contains(valore);
	}

	private static <T> boolean ammesso(T filtro, T valore) {
		return filtro == null || filtro.equals(valore);
	}

	private static boolean isVero(Boolean valore) {
		return Boolean.TRUE.equals(valore);
	}

	private static OffsetDateTime adesso() {
		return OffsetDateTime.now(ZoneOffset.UTC);
	}

	/**
	 * Copia un oggetto prima di restituirlo o di modificarlo: i dati letti dai file e lo stato
	 * corrente non devono essere alterati dai chiamanti, ne' esposti a modifiche concorrenti.
	 */
	private static <T> T copia(T risposta, Class<T> valueType) {
		return MAPPER.convertValue(risposta, valueType);
	}

	// ==================== paginazione ====================

	/**
	 * Pagina richiesta di una collezione, come la restituisce la PDND: un offset oltre la fine
	 * produce una pagina vuota.
	 */
	private static <T> List<T> pagina(List<T> elementi, Integer offset, Integer limit) {
		int inizio = offset != null ? offset : 0;
		int dimensione = limit != null ? limit : LIMITE_PREDEFINITO;
		if(inizio < 0 || dimensione < 1) {
			throw new BadRequestException(ErrorCode.GEN_400_REQUEST);
		}

		if(inizio >= elementi.size()) {
			return new ArrayList<>();
		}
		return new ArrayList<>(elementi.subList(inizio, Math.min(elementi.size(), inizio + dimensione)));
	}

	private static Pagination paginazione(Integer offset, Integer limit, int totale) {
		Pagination paginazione = new Pagination();
		paginazione.setOffset(offset != null ? offset : 0);
		paginazione.setLimit(limit != null ? limit : LIMITE_PREDEFINITO);
		paginazione.setTotalCount(totale);
		return paginazione;
	}

	// ==================== oggetti simulati per identificativo ====================

	private EService eservice(UUID eserviceId) {
		return cerca(readMockResponse(EServices.class).getResults(), EService::getId, eserviceId)
				.orElseThrow(() -> nonTrovato("e-service", eserviceId));
	}

	private List<EServiceDescriptor> descrittori(UUID eserviceId) {
		eservice(eserviceId);
		return elenco(readMockResponse(EServiceDescriptors.class, eserviceId.toString()).getResults());
	}

	private EServiceDescriptor descrittore(UUID eserviceId, UUID descriptorId) {
		return cerca(descrittori(eserviceId), EServiceDescriptor::getId, descriptorId)
				.orElseThrow(() -> nonTrovato("descrittore", descriptorId));
	}

	private Tenant tenant(UUID tenantId) {
		return cerca(readMockResponse(Tenants.class).getResults(), Tenant::getId, tenantId)
				.orElseThrow(() -> nonTrovato("tenant", tenantId));
	}

	/** Da invocare con il lock dello stato. */
	private Agreement accordo(UUID agreementId) {
		Agreement accordo = this.accordi.get(agreementId);
		if(accordo == null) {
			throw nonTrovato("accordo", agreementId);
		}
		return accordo;
	}

	/** Da invocare con il lock dello stato. */
	private Purpose finalita(UUID purposeId) {
		Purpose purpose = this.finalita.get(purposeId);
		if(purpose == null) {
			throw nonTrovato("finalita'", purposeId);
		}
		return purpose;
	}

	private static ConflictException statoNonAmmesso(String dettagli) {
		return new ConflictException(ErrorCode.GEN_409_STATE, Map.of("dettagli", dettagli));
	}

	// ==================== operazioni ====================

	public ResponseEntity<Problem> getStatus() {
		return ResponseEntity.ok(readMockResponse(Problem.class));
	}

	public ResponseEntity<CertifiedAttribute> createCertifiedAttribute(CertifiedAttributeSeed certifiedAttributeSeed) {
		return ResponseEntity.ok(readMockResponse(CertifiedAttribute.class));
	}

	public ResponseEntity<Agreement> getAgreement(UUID agreementId) {
		checkInput(agreementId);
		synchronized(this.stato) {
			return ResponseEntity.ok(copia(accordo(agreementId), Agreement.class));
		}
	}

	public ResponseEntity<Agreements> getAgreements(Integer offset, Integer limit, List<AgreementState> states,
			List<UUID> producerIds, List<UUID> consumerIds, List<UUID> descriptorIds, List<UUID> eserviceIds) {
		List<Agreement> filtrati = new ArrayList<>();
		synchronized(this.stato) {
			for(Agreement accordo: this.accordi.values()) {
				if(ammesso(states, accordo.getState()) && ammesso(producerIds, accordo.getProducerId())
						&& ammesso(consumerIds, accordo.getConsumerId())
						&& ammesso(descriptorIds, accordo.getDescriptorId())
						&& ammesso(eserviceIds, accordo.getEserviceId())) {
					filtrati.add(copia(accordo, Agreement.class));
				}
			}
		}

		return ResponseEntity.ok(new Agreements().results(pagina(filtrati, offset, limit))
				.pagination(paginazione(offset, limit, filtrati.size())));
	}

	/**
	 * Applica un'operazione del ciclo di vita all'accordo e restituisce lo stato risultante.
	 * L'operazione verifica lo stato prima di modificarlo: se non e' ammessa l'accordo resta invariato.
	 */
	private ResponseEntity<Agreement> aggiornaAccordo(UUID agreementId, Consumer<Agreement> operazione) {
		checkInput(agreementId);
		synchronized(this.stato) {
			Agreement accordo = accordo(agreementId);
			operazione.accept(accordo);
			accordo.setUpdatedAt(adesso());
			return ResponseEntity.ok(copia(accordo, Agreement.class));
		}
	}

	public ResponseEntity<Agreement> approveAgreement(UUID agreementId) {
		return aggiornaAccordo(agreementId, accordo -> {
			if(!AgreementState.PENDING.equals(accordo.getState())) {
				throw statoNonAmmesso("l'accordo [" + agreementId + "] e' in stato " + accordo.getState()
						+ ": solo un accordo PENDING puo' essere approvato");
			}
			accordo.setState(AgreementState.ACTIVE);
		});
	}

	public ResponseEntity<Agreement> rejectAgreement(UUID agreementId, AgreementRejection agreementRejection) {
		return aggiornaAccordo(agreementId, accordo -> {
			if(!AgreementState.PENDING.equals(accordo.getState())) {
				throw statoNonAmmesso("l'accordo [" + agreementId + "] e' in stato " + accordo.getState()
						+ ": solo un accordo PENDING puo' essere rifiutato");
			}
			accordo.setState(AgreementState.REJECTED);
			accordo.setRejectionReason(agreementRejection != null ? agreementRejection.getReason() : null);
		});
	}

	/**
	 * Sospensione dell'erogatore: ammessa su un accordo attivo o sospeso da altri.
	 */
	public ResponseEntity<Agreement> suspendAgreement(UUID agreementId) {
		return aggiornaAccordo(agreementId, accordo -> {
			boolean attivo = AgreementState.ACTIVE.equals(accordo.getState());
			boolean sospesoDaAltri = AgreementState.SUSPENDED.equals(accordo.getState())
					&& !isVero(accordo.isSuspendedByProducer());
			if(!attivo && !sospesoDaAltri) {
				throw statoNonAmmesso("l'accordo [" + agreementId + "] e' in stato " + accordo.getState()
						+ (isVero(accordo.isSuspendedByProducer()) ? " ed e' gia' sospeso dall'erogatore" : "")
						+ ": solo un accordo ACTIVE o SUSPENDED da altri puo' essere sospeso dall'erogatore");
			}
			accordo.setState(AgreementState.SUSPENDED);
			accordo.setSuspendedByProducer(true);
			if(attivo) {
				accordo.setSuspendedAt(adesso());
			}
		});
	}

	/**
	 * Revoca la sola sospensione dell'erogatore: l'accordo torna attivo unicamente se non e'
	 * sospeso anche dal fruitore o dalla piattaforma, come avviene nella PDND.
	 */
	public ResponseEntity<Agreement> unsuspendAgreement(UUID agreementId) {
		return aggiornaAccordo(agreementId, accordo -> {
			if(!AgreementState.SUSPENDED.equals(accordo.getState()) || !isVero(accordo.isSuspendedByProducer())) {
				throw statoNonAmmesso("l'accordo [" + agreementId + "] e' in stato " + accordo.getState()
						+ ": solo un accordo sospeso dall'erogatore puo' essere riattivato dall'erogatore");
			}
			accordo.setSuspendedByProducer(false);

			if(!isVero(accordo.isSuspendedByConsumer()) && !isVero(accordo.isSuspendedByPlatform())) {
				accordo.setState(AgreementState.ACTIVE);
				accordo.setSuspendedAt(null);
			}
		});
	}

	/**
	 * Applica un'operazione del ciclo di vita alla finalita' e restituisce lo stato risultante.
	 * L'operazione verifica lo stato prima di modificarlo: se non e' ammessa la finalita' resta invariata.
	 */
	private ResponseEntity<Purpose> aggiornaFinalita(UUID purposeId, Consumer<Purpose> operazione) {
		checkInput(purposeId);
		synchronized(this.stato) {
			Purpose purpose = finalita(purposeId);
			operazione.accept(purpose);
			purpose.setUpdatedAt(adesso());
			return ResponseEntity.ok(copia(purpose, Purpose.class));
		}
	}

	private static PurposeVersion versioneInAttesa(UUID purposeId, Purpose purpose, String operazione) {
		PurposeVersion inAttesa = purpose.getWaitingForApprovalVersion();
		if(inAttesa == null) {
			throw statoNonAmmesso("la finalita' [" + purposeId + "] non ha una versione in attesa di approvazione da "
					+ operazione);
		}
		return inAttesa;
	}

	/**
	 * Approvare significa attivare la versione in attesa, che prende il posto di quella corrente
	 * (archiviata dalla PDND): se la finalita' e' sospesa, la nuova versione resta sospesa.
	 */
	public ResponseEntity<Purpose> approvePurpose(UUID purposeId) {
		return aggiornaFinalita(purposeId, purpose -> {
			PurposeVersion inAttesa = versioneInAttesa(purposeId, purpose, "approvare");

			OffsetDateTime adesso = adesso();
			boolean sospesa = isVero(purpose.isSuspendedByProducer()) || isVero(purpose.isSuspendedByConsumer());
			inAttesa.setState(sospesa ? PurposeVersionState.SUSPENDED : PurposeVersionState.ACTIVE);
			inAttesa.setUpdatedAt(adesso);
			if(inAttesa.getFirstActivationAt() == null) {
				inAttesa.setFirstActivationAt(adesso);
			}
			if(sospesa) {
				inAttesa.setSuspendedAt(adesso);
			}
			purpose.setCurrentVersion(inAttesa);
			purpose.setWaitingForApprovalVersion(null);
		});
	}

	/**
	 * Rifiuta la versione in attesa di approvazione: senza una versione corrente la finalita'
	 * resta con la sola versione rifiutata, altrimenti mantiene lo stato della corrente, come
	 * avviene nella PDND.
	 */
	public ResponseEntity<Purpose> rejectPurpose(UUID purposeId, PurposeRejection purposeRejection) {
		return aggiornaFinalita(purposeId, purpose -> {
			PurposeVersion inAttesa = versioneInAttesa(purposeId, purpose, "rifiutare");

			inAttesa.setState(PurposeVersionState.REJECTED);
			inAttesa.setRejectionReason(purposeRejection != null ? purposeRejection.getRejectionReason() : null);
			inAttesa.setUpdatedAt(adesso());
			purpose.setRejectedVersion(inAttesa);
			purpose.setWaitingForApprovalVersion(null);
		});
	}

	/**
	 * Sospensione dell'erogatore: agisce sulla versione corrente, attiva o sospesa dal fruitore.
	 */
	public ResponseEntity<Purpose> suspendPurpose(UUID purposeId) {
		return aggiornaFinalita(purposeId, purpose -> {
			PurposeVersion corrente = purpose.getCurrentVersion();
			PurposeVersionState statoCorrente = corrente != null ? corrente.getState() : null;
			boolean attiva = PurposeVersionState.ACTIVE.equals(statoCorrente);
			boolean sospesaDaAltri = PurposeVersionState.SUSPENDED.equals(statoCorrente)
					&& !isVero(purpose.isSuspendedByProducer());
			if(!attiva && !sospesaDaAltri) {
				throw statoNonAmmesso("la finalita' [" + purposeId + "] ha la versione corrente in stato "
						+ statoCorrente
						+ (isVero(purpose.isSuspendedByProducer()) ? " ed e' gia' sospesa dall'erogatore" : "")
						+ ": solo una finalita' ACTIVE o SUSPENDED dal fruitore puo' essere sospesa dall'erogatore");
			}
			purpose.setSuspendedByProducer(true);
			corrente.setState(PurposeVersionState.SUSPENDED);
			corrente.setUpdatedAt(adesso());
			if(attiva) {
				corrente.setSuspendedAt(adesso());
			}
		});
	}

	/**
	 * Revoca la sola sospensione dell'erogatore: la finalita' torna attiva unicamente se non e'
	 * sospesa anche dal fruitore, come avviene nella PDND.
	 */
	public ResponseEntity<Purpose> unsuspendPurpose(UUID purposeId) {
		return aggiornaFinalita(purposeId, purpose -> {
			PurposeVersion corrente = purpose.getCurrentVersion();
			if(corrente == null || !PurposeVersionState.SUSPENDED.equals(corrente.getState())
					|| !isVero(purpose.isSuspendedByProducer())) {
				throw statoNonAmmesso("la finalita' [" + purposeId + "] non e' sospesa dall'erogatore");
			}
			purpose.setSuspendedByProducer(false);
			corrente.setUpdatedAt(adesso());

			if(!isVero(purpose.isSuspendedByConsumer())) {
				corrente.setState(PurposeVersionState.ACTIVE);
				corrente.setSuspendedAt(null);
			}
		});
	}

	/**
	 * Finalita' dell'accordo: quelle dello stesso fruitore sullo stesso e-service.
	 */
	public ResponseEntity<Purposes> getAgreementPurposes(UUID agreementId, Integer limit, Integer offset) {
		checkInput(agreementId);

		List<Purpose> filtrate = new ArrayList<>();
		synchronized(this.stato) {
			Agreement accordo = accordo(agreementId);
			for(Purpose purpose: this.finalita.values()) {
				if(Objects.equals(purpose.getConsumerId(), accordo.getConsumerId())
						&& Objects.equals(purpose.getEserviceId(), accordo.getEserviceId())) {
					filtrate.add(copia(purpose, Purpose.class));
				}
			}
		}

		return ResponseEntity.ok(new Purposes().results(pagina(filtrate, offset, limit))
				.pagination(paginazione(offset, limit, filtrate.size())));
	}

	public ResponseEntity<Purpose> getPurpose(UUID purposeId) {
		checkInput(purposeId);
		synchronized(this.stato) {
			return ResponseEntity.ok(copia(finalita(purposeId), Purpose.class));
		}
	}

	/**
	 * L'accordo di una finalita' e' quello, attivo o sospeso, che lega il suo fruitore
	 * all'e-service, come nella PDND.
	 */
	public ResponseEntity<Agreement> getPurposeAgreement(UUID purposeId) {
		checkInput(purposeId);

		synchronized(this.stato) {
			Purpose purpose = finalita(purposeId);
			Predicate<Agreement> stessoFruitore = a -> Objects.equals(a.getConsumerId(), purpose.getConsumerId())
					&& Objects.equals(a.getEserviceId(), purpose.getEserviceId());

			return this.accordi.values().stream()
					.filter(stessoFruitore)
					.filter(a -> AgreementState.ACTIVE.equals(a.getState())
							|| AgreementState.SUSPENDED.equals(a.getState()))
					.min(Comparator.comparing(a -> AgreementState.ACTIVE.equals(a.getState()) ? 0 : 1))
					.map(a -> ResponseEntity.ok(copia(a, Agreement.class)))
					.orElseThrow(() -> nonTrovato("accordo della finalita'", purposeId));
		}
	}

	public ResponseEntity<CertifiedAttribute> getCertifiedAttribute(UUID attributeId) {
		checkInput(attributeId);
		return ResponseEntity.ok(cerca(readMockResponse(CertifiedAttributes.class).getResults(),
				CertifiedAttribute::getId, attributeId)
				.orElseThrow(() -> nonTrovato("attributo certificato", attributeId)));
	}

	public ResponseEntity<DeclaredAttribute> getDeclaredAttribute(UUID attributeId) {
		checkInput(attributeId);
		DeclaredAttribute attributo = readMockResponse(DeclaredAttribute.class);
		if(!Objects.equals(attributo.getId(), attributeId)) {
			throw nonTrovato("attributo dichiarato", attributeId);
		}
		return ResponseEntity.ok(attributo);
	}

	public ResponseEntity<VerifiedAttribute> getVerifiedAttribute(UUID attributeId) {
		checkInput(attributeId);
		VerifiedAttribute attributo = readMockResponse(VerifiedAttribute.class);
		if(!Objects.equals(attributo.getId(), attributeId)) {
			throw nonTrovato("attributo verificato", attributeId);
		}
		return ResponseEntity.ok(attributo);
	}

	public ResponseEntity<Client> getClient(UUID clientId) {
		checkInput(clientId);
		return ResponseEntity.ok(cerca(readMockList(FILE_CLIENTS, Client.class), Client::getId, clientId)
				.orElseThrow(() -> nonTrovato("client", clientId)));
	}

	public ResponseEntity<EService> getEService(UUID eserviceId) {
		checkInput(eserviceId);
		return ResponseEntity.ok(eservice(eserviceId));
	}

	public ResponseEntity<EServices> getEServices(Integer offset, Integer limit, List<UUID> producerIds,
			List<UUID> templateIds, String name, EServiceTechnology technology, EServiceMode mode,
			Boolean isSignalHubEnabled, Boolean isConsumerDelegable, Boolean isClientAccessDelegable) {
		String nome = name != null ? name.toLowerCase(Locale.ROOT) : null;

		List<EService> filtrati = elenco(readMockResponse(EServices.class).getResults()).stream()
				.filter(e -> ammesso(producerIds, e.getProducerId()))
				.filter(e -> ammesso(templateIds, e.getTemplateId()))
				.filter(e -> nome == null || (e.getName() != null && e.getName().toLowerCase(Locale.ROOT).contains(nome)))
				.filter(e -> ammesso(technology, e.getTechnology()))
				.filter(e -> ammesso(mode, e.getMode()))
				.filter(e -> ammesso(isSignalHubEnabled, e.isIsSignalHubEnabled()))
				.filter(e -> ammesso(isConsumerDelegable, e.isIsConsumerDelegable()))
				.filter(e -> ammesso(isClientAccessDelegable, e.isIsClientAccessDelegable()))
				.toList();

		return ResponseEntity.ok(new EServices().results(pagina(filtrati, offset, limit))
				.pagination(paginazione(offset, limit, filtrati.size())));
	}

	public ResponseEntity<EServiceDescriptor> getEServiceDescriptor(UUID eserviceId, UUID descriptorId) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		return ResponseEntity.ok(descrittore(eserviceId, descriptorId));
	}

	public ResponseEntity<EServiceDescriptors> getEServiceDescriptors(UUID eserviceId, Integer offset, Integer limit,
			EServiceDescriptorState state) {
		checkInput(eserviceId);

		List<EServiceDescriptor> filtrati = descrittori(eserviceId).stream()
				.filter(d -> ammesso(state, d.getState()))
				.toList();

		return ResponseEntity.ok(new EServiceDescriptors().results(pagina(filtrati, offset, limit))
				.pagination(paginazione(offset, limit, filtrati.size())));
	}

	/*
	 * Documenti e attributi richiesti sono gli stessi per tutti i descrittori simulati, che
	 * devono comunque esistere.
	 */

	public ResponseEntity<Documents> getEServiceDescriptorDocuments(UUID eserviceId, UUID descriptorId, Integer offset,
			Integer limit) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		descrittore(eserviceId, descriptorId);

		List<Document> documenti = elenco(readMockResponse(Documents.class).getResults());
		return ResponseEntity.ok(new Documents().results(pagina(documenti, offset, limit))
				.pagination(paginazione(offset, limit, documenti.size())));
	}

	public ResponseEntity<Resource> downloadEServiceDescriptorDocument(UUID eserviceId, UUID descriptorId,
			UUID documentId) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		checkInput(documentId);
		descrittore(eserviceId, descriptorId);

		Document documento = cerca(readMockResponse(Documents.class).getResults(), Document::getId, documentId)
				.orElseThrow(() -> nonTrovato("documento", documentId));

		return toMultipart(documento.getId(), documento.getName(), documento.getPrettyName(),
				documento.getContentType());
	}

	/** L'interfaccia simulata dipende dalla tecnologia dell'e-service: OpenAPI per REST, WSDL per SOAP. */
	public ResponseEntity<Resource> downloadEServiceDescriptorInterface(UUID eserviceId, UUID descriptorId) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		descrittore(eserviceId, descriptorId);

		if(EServiceTechnology.SOAP.equals(eservice(eserviceId).getTechnology())) {
			return toMultipart(descriptorId, NOME_INTERFACCIA_SOAP, null, CONTENT_TYPE_INTERFACCIA_SOAP);
		}
		return toMultipart(descriptorId, NOME_INTERFACCIA, null, CONTENT_TYPE_INTERFACCIA);
	}

	/**
	 * Compone la risposta prevista dalla specifica PDND per il download di un file: un multipart
	 * che trasporta il contenuto insieme ai suoi metadati.
	 */
	private ResponseEntity<Resource> toMultipart(UUID id, String nome, String prettyName, String contentType) {
		if(nome == null) {
			throw new NotFoundException(ErrorCode.GEN_404);
		}
		byte[] contenuto = leggiFile(nome);

		// i dati simulati potrebbero non riportare il content type: si ricade su quello generico
		String tipo = contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM_VALUE;

		ByteArrayOutputStream multipart = new ByteArrayOutputStream();
		try {
			scriviFile(multipart, nome, tipo, contenuto);
			scriviCampo(multipart, "filename", nome);
			scriviCampo(multipart, "contentType", tipo);
			if(id != null) {
				scriviCampo(multipart, "id", id.toString());
			}
			if(prettyName != null) {
				scriviCampo(multipart, "prettyName", prettyName);
			}
			multipart.write(("--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));
		} catch(IOException e) {
			this.logger.error("Errore durante la composizione del multipart: " + e.getMessage(), e);
			throw new InternalException(ErrorCode.SYS_500);
		}

		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(
						MediaType.MULTIPART_FORM_DATA_VALUE + "; boundary=" + BOUNDARY))
				.body(new ByteArrayResource(multipart.toByteArray()));
	}

	/** Parte che trasporta il contenuto del file, con nome e tipo. */
	private void scriviFile(ByteArrayOutputStream multipart, String nomeFile, String contentType, byte[] contenuto)
			throws IOException {
		String intestazione = "Content-Disposition: form-data; name=\"file\"; filename=\"" + nomeFile + "\"\r\n"
				+ "Content-Type: " + contentType + "\r\n";
		scriviParte(multipart, intestazione, contenuto);
	}

	/** Parte testuale che trasporta uno dei metadati del file. */
	private void scriviCampo(ByteArrayOutputStream multipart, String nomeParte, String valore) throws IOException {
		String intestazione = "Content-Disposition: form-data; name=\"" + nomeParte + "\"\r\n";
		scriviParte(multipart, intestazione, valore.getBytes(StandardCharsets.UTF_8));
	}

	private void scriviParte(ByteArrayOutputStream multipart, String intestazione, byte[] contenuto) throws IOException {
		multipart.write(("--" + BOUNDARY + "\r\n" + intestazione + "\r\n").getBytes(StandardCharsets.UTF_8));
		multipart.write(contenuto);
		multipart.write("\r\n".getBytes(StandardCharsets.UTF_8));
	}

	/** Il contenuto dei file simulati e' una risorsa nominata come il file stesso. */
	private byte[] leggiFile(String nome) {
		if(nome == null || nome.contains("/") || nome.contains("\\")) {
			throw new NotFoundException(ErrorCode.GEN_404);
		}

		try(InputStream is = PDNDMockServerV3.class.getResourceAsStream(getPrefix() + CARTELLA_FILE + nome)) {
			if(is == null) {
				this.logger.debug("Risorsa " + getPrefix() + CARTELLA_FILE + nome + " non trovata");
				throw new NotFoundException(ErrorCode.GEN_404);
			}

			return IOUtils.toByteArray(is);
		} catch(IOException e) {
			this.logger.error("Errore durante la lettura del file simulato [" + nome + "]: " + e.getMessage(), e);
			throw new InternalException(ErrorCode.SYS_500);
		}
	}


	public ResponseEntity<EServiceDescriptorCertifiedAttributes> getEServiceDescriptorCertifiedAttributes(
			UUID eserviceId, UUID descriptorId, Integer offset, Integer limit) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		descrittore(eserviceId, descriptorId);

		var attributi = elenco(readMockResponse(EServiceDescriptorCertifiedAttributes.class).getResults());
		return ResponseEntity.ok(new EServiceDescriptorCertifiedAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<EServiceDescriptorDeclaredAttributes> getEServiceDescriptorDeclaredAttributes(
			UUID eserviceId, UUID descriptorId, Integer offset, Integer limit) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		descrittore(eserviceId, descriptorId);

		var attributi = elenco(readMockResponse(EServiceDescriptorDeclaredAttributes.class).getResults());
		return ResponseEntity.ok(new EServiceDescriptorDeclaredAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<EServiceDescriptorVerifiedAttributes> getEServiceDescriptorVerifiedAttributes(
			UUID eserviceId, UUID descriptorId, Integer offset, Integer limit) {
		checkInput(eserviceId);
		checkInput(descriptorId);
		descrittore(eserviceId, descriptorId);

		var attributi = elenco(readMockResponse(EServiceDescriptorVerifiedAttributes.class).getResults());
		return ResponseEntity.ok(new EServiceDescriptorVerifiedAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<Key> getJWKByKid(String kid) {
		checkInput(kid);
		return ResponseEntity.ok(readMockList(FILE_KEYS, Key.class).stream()
				.filter(k -> k.getJwk() != null && Objects.equals(k.getJwk().getKid(), kid))
				.findFirst()
				.orElseThrow(() -> nonTrovato("chiave", kid)));
	}

	public ResponseEntity<Tenant> getTenant(UUID tenantId) {
		checkInput(tenantId);
		return ResponseEntity.ok(tenant(tenantId));
	}

	/**
	 * Ricerca per codice IPA o per codice fiscale: i tenant simulati sono tutti censiti
	 * sull'IPA, quindi la ricerca per codice fiscale considera i soli identificativi di altra origine.
	 */
	public ResponseEntity<Tenants> getTenants(Integer offset, Integer limit, String ipACode, String taxCode) {
		checkInput(ipACode);
		checkInput(taxCode);

		List<Tenant> filtrati = elenco(readMockResponse(Tenants.class).getResults()).stream()
				.filter(t -> ipACode == null || (t.getExternalId() != null
						&& ORIGINE_IPA.equalsIgnoreCase(t.getExternalId().getOrigin())
						&& ipACode.equals(t.getExternalId().getValue())))
				.filter(t -> taxCode == null || (t.getExternalId() != null
						&& !ORIGINE_IPA.equalsIgnoreCase(t.getExternalId().getOrigin())
						&& taxCode.equals(t.getExternalId().getValue())))
				.toList();

		return ResponseEntity.ok(new Tenants().results(pagina(filtrati, offset, limit))
				.pagination(paginazione(offset, limit, filtrati.size())));
	}

	// ==================== attributi assegnati al tenant ====================

	/*
	 * Gli attributi assegnati sono gli stessi per tutti i tenant simulati, che devono comunque esistere.
	 */

	public ResponseEntity<TenantCertifiedAttributes> getTenantCertifiedAttributes(UUID tenantId, Integer offset,
			Integer limit) {
		checkInput(tenantId);
		tenant(tenantId);

		var attributi = elenco(readMockResponse(TenantCertifiedAttributes.class).getResults());
		return ResponseEntity.ok(new TenantCertifiedAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<TenantDeclaredAttributes> getTenantDeclaredAttributes(UUID tenantId, Integer offset,
			Integer limit, UUID delegationId) {
		checkInput(tenantId);
		tenant(tenantId);

		var attributi = elenco(readMockResponse(TenantDeclaredAttributes.class).getResults());
		return ResponseEntity.ok(new TenantDeclaredAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<TenantVerifiedAttributes> getTenantVerifiedAttributes(UUID tenantId, Integer offset,
			Integer limit) {
		checkInput(tenantId);
		tenant(tenantId);

		var attributi = elenco(readMockResponse(TenantVerifiedAttributes.class).getResults());
		return ResponseEntity.ok(new TenantVerifiedAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	public ResponseEntity<TenantVerifiedAttributeVerifiers> getTenantVerifiedAttributeVerifiers(UUID tenantId,
			UUID attributeId, Integer offset, Integer limit) {
		checkInput(tenantId);
		checkInput(attributeId);
		tenant(tenantId);

		var verificatori = elenco(readMockResponse(TenantVerifiedAttributeVerifiers.class).getResults());
		return ResponseEntity.ok(new TenantVerifiedAttributeVerifiers().results(pagina(verificatori, offset, limit))
				.pagination(paginazione(offset, limit, verificatori.size())));
	}

	public ResponseEntity<TenantCertifiedAttribute> assignTenantCertifiedAttribute(UUID tenantId,
			TenantCertifiedAttributeSeed tenantCertifiedAttributeSeed) {
		checkInput(tenantId);
		tenant(tenantId);
		return ResponseEntity.ok(readMockResponse(TenantCertifiedAttribute.class));
	}

	public ResponseEntity<TenantCertifiedAttribute> revokeTenantCertifiedAttribute(UUID tenantId, UUID attributeId) {
		checkInput(tenantId);
		checkInput(attributeId);
		tenant(tenantId);
		return ResponseEntity.ok(readMockResponse(TenantCertifiedAttribute.class));
	}

	public ResponseEntity<CertifiedAttributes> getCertifiedAttributes(Integer offset, Integer limit) {
		List<CertifiedAttribute> attributi = elenco(readMockResponse(CertifiedAttributes.class).getResults());
		return ResponseEntity.ok(new CertifiedAttributes().results(pagina(attributi, offset, limit))
				.pagination(paginazione(offset, limit, attributi.size())));
	}

	// ==================== eventi ====================

	/**
	 * Restituisce gli eventi successivi a quello indicato, come fa l'API PDND: consente di
	 * verificare la ripresa incrementale della lettura.
	 */
	private <T> List<T> daUltimoEvento(List<T> eventi, Function<T, UUID> idEvento, UUID lastEventId,
			Integer limit) {
		if(eventi == null || eventi.isEmpty()) {
			return List.of();
		}

		int inizio = 0;
		if(lastEventId != null) {
			for(int i = 0; i < eventi.size(); i++) {
				if(lastEventId.equals(idEvento.apply(eventi.get(i)))) {
					inizio = i + 1;
					break;
				}
			}
		}

		int fine = limit != null && limit > 0 ? Math.min(eventi.size(), inizio + limit) : eventi.size();

		return inizio >= eventi.size() ? List.of() : new ArrayList<>(eventi.subList(inizio, fine));
	}

	public ResponseEntity<EServiceEvents> getEServicesEvents(Integer limit, UUID delegationId, UUID lastEventId) {
		EServiceEvents response = new EServiceEvents();
		response.setEvents(daUltimoEvento(readMockResponse(EServiceEvents.class).getEvents(),
				EServiceEvent::getId, lastEventId, limit));
		return ResponseEntity.ok(response);
	}

	public ResponseEntity<KeyEvents> getKeyEvents(Integer limit, UUID lastEventId) {
		KeyEvents response = new KeyEvents();
		response.setEvents(daUltimoEvento(readMockResponse(KeyEvents.class).getEvents(),
				KeyEvent::getId, lastEventId, limit));
		return ResponseEntity.ok(response);
	}

	public ResponseEntity<AgreementEvents> getAgreementsEvents(Integer limit, UUID lastEventId, UUID delegationId) {
		AgreementEvents response = new AgreementEvents();
		response.setEvents(daUltimoEvento(readMockResponse(AgreementEvents.class).getEvents(),
				AgreementEvent::getId, lastEventId, limit));
		return ResponseEntity.ok(response);
	}

	public ResponseEntity<PurposeEvents> getPurposeEvents(Integer limit, UUID lastEventId, UUID delegationId) {
		PurposeEvents response = new PurposeEvents();
		response.setEvents(daUltimoEvento(readMockResponse(PurposeEvents.class).getEvents(),
				PurposeEvent::getId, lastEventId, limit));
		return ResponseEntity.ok(response);
	}

	/*
	 * Per i flussi rimanenti il mock non simula alcun evento: le risposte vuote sono
	 * sufficienti a verificare l'aggregazione del flusso unico.
	 */

	public ResponseEntity<TenantEvents> getTenantEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new TenantEvents().events(List.of()));
	}

	public ResponseEntity<AttributeEvents> getAttributesEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new AttributeEvents().events(List.of()));
	}

	public ResponseEntity<ClientEvents> getClientEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new ClientEvents().events(List.of()));
	}

	public ResponseEntity<ProducerKeyEvents> getProducerKeyEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new ProducerKeyEvents().events(List.of()));
	}

	public ResponseEntity<ProducerKeychainEvents> getProducerKeychainEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new ProducerKeychainEvents().events(List.of()));
	}

	public ResponseEntity<ConsumerDelegationEvents> getConsumerDelegationEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new ConsumerDelegationEvents().events(List.of()));
	}

	public ResponseEntity<ProducerDelegationEvents> getProducerDelegationEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new ProducerDelegationEvents().events(List.of()));
	}

	public ResponseEntity<EServiceTemplateEvents> getEServiceTemplateEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new EServiceTemplateEvents().events(List.of()));
	}

	public ResponseEntity<PurposeTemplateEvents> getPurposeTemplateEvents(Integer limit, UUID lastEventId) {
		return ResponseEntity.ok(new PurposeTemplateEvents().events(List.of()));
	}
}
