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

import java.util.List;
import java.util.UUID;

import org.govway.catalogo.PdndMockV3ControllerProduzione;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.api.GatewayApi;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AgreementEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.AttributeEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.CertifiedAttributes;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ClientEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ConsumerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.EServiceTemplateEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.KeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerDelegationEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerKeyEvents;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.ProducerKeychainEvents;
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
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Tenant;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.Tenants;
import org.govway.catalogo.servlets.pdnd.v3.mockserver.model.VerifiedAttribute;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;

@PdndMockV3ControllerProduzione
public class PDNDControllerMockV3Produzione implements GatewayApi {

	private PDNDMockServerV3 server;

	public PDNDControllerMockV3Produzione() {
		this.server = new PDNDMockServerV3("produzione");
	}

	/**
	 * Riporta accordi e finalita' del mock allo stato iniziale, senza riavviare l'applicazione.
	 * Operazione propria del mock, non prevista dall'API PDND.
	 */
	@PostMapping("/_reset")
	public ResponseEntity<Void> reset() {
		this.server.reset();
		return ResponseEntity.noContent().build();
	}

	@Override
	public ResponseEntity<Problem> getStatus() {
		return this.server.getStatus();
	}

	@Override
	public ResponseEntity<CertifiedAttribute> createCertifiedAttribute(CertifiedAttributeSeed certifiedAttributeSeed) {
		return this.server.createCertifiedAttribute(certifiedAttributeSeed);
	}

	@Override
	public ResponseEntity<Agreement> getAgreement(UUID agreementId) {
		return this.server.getAgreement(agreementId);
	}

	@Override
	public ResponseEntity<Agreement> approveAgreement(UUID agreementId) {
		return this.server.approveAgreement(agreementId);
	}

	@Override
	public ResponseEntity<Agreement> rejectAgreement(UUID agreementId, AgreementRejection agreementRejection) {
		return this.server.rejectAgreement(agreementId, agreementRejection);
	}

	@Override
	public ResponseEntity<Agreement> suspendAgreement(UUID agreementId) {
		return this.server.suspendAgreement(agreementId);
	}

	@Override
	public ResponseEntity<Agreement> unsuspendAgreement(UUID agreementId) {
		return this.server.unsuspendAgreement(agreementId);
	}

	@Override
	public ResponseEntity<Purpose> approvePurpose(UUID purposeId) {
		return this.server.approvePurpose(purposeId);
	}

	@Override
	public ResponseEntity<Purpose> rejectPurpose(UUID purposeId, PurposeRejection purposeRejection) {
		return this.server.rejectPurpose(purposeId, purposeRejection);
	}

	@Override
	public ResponseEntity<Purpose> suspendPurpose(UUID purposeId) {
		return this.server.suspendPurpose(purposeId);
	}

	@Override
	public ResponseEntity<Purpose> unsuspendPurpose(UUID purposeId) {
		return this.server.unsuspendPurpose(purposeId);
	}

	@Override
	public ResponseEntity<Agreements> getAgreements(Integer offset, Integer limit, List<AgreementState> states,
			List<UUID> producerIds, List<UUID> consumerIds, List<UUID> descriptorIds, List<UUID> eserviceIds) {
		return this.server.getAgreements(offset, limit, states, producerIds, consumerIds, descriptorIds, eserviceIds);
	}

	@Override
	public ResponseEntity<Purposes> getAgreementPurposes(UUID agreementId, Integer limit, Integer offset) {
		return this.server.getAgreementPurposes(agreementId, limit, offset);
	}

	@Override
	public ResponseEntity<Purpose> getPurpose(UUID purposeId) {
		return this.server.getPurpose(purposeId);
	}

	@Override
	public ResponseEntity<Agreement> getPurposeAgreement(UUID purposeId) {
		return this.server.getPurposeAgreement(purposeId);
	}

	@Override
	public ResponseEntity<CertifiedAttribute> getCertifiedAttribute(UUID attributeId) {
		return this.server.getCertifiedAttribute(attributeId);
	}

	@Override
	public ResponseEntity<DeclaredAttribute> getDeclaredAttribute(UUID attributeId) {
		return this.server.getDeclaredAttribute(attributeId);
	}

	@Override
	public ResponseEntity<VerifiedAttribute> getVerifiedAttribute(UUID attributeId) {
		return this.server.getVerifiedAttribute(attributeId);
	}

	@Override
	public ResponseEntity<Client> getClient(UUID clientId) {
		return this.server.getClient(clientId);
	}

	@Override
	public ResponseEntity<EService> getEService(UUID eserviceId) {
		return this.server.getEService(eserviceId);
	}

	@Override
	public ResponseEntity<EServices> getEServices(Integer offset, Integer limit, List<UUID> producerIds,
			List<UUID> templateIds, String name, EServiceTechnology technology, EServiceMode mode,
			Boolean isSignalHubEnabled, Boolean isConsumerDelegable, Boolean isClientAccessDelegable) {
		return this.server.getEServices(offset, limit, producerIds, templateIds, name, technology, mode,
				isSignalHubEnabled, isConsumerDelegable, isClientAccessDelegable);
	}

	@Override
	public ResponseEntity<EServiceDescriptor> getEServiceDescriptor(UUID eserviceId, UUID descriptorId) {
		return this.server.getEServiceDescriptor(eserviceId, descriptorId);
	}

	@Override
	public ResponseEntity<EServiceDescriptors> getEServiceDescriptors(UUID eserviceId, Integer offset, Integer limit,
			EServiceDescriptorState state) {
		return this.server.getEServiceDescriptors(eserviceId, offset, limit, state);
	}

	@Override
	public ResponseEntity<Documents> getEServiceDescriptorDocuments(UUID eserviceId, UUID descriptorId, Integer offset,
			Integer limit) {
		return this.server.getEServiceDescriptorDocuments(eserviceId, descriptorId, offset, limit);
	}

	@Override
	public ResponseEntity<Resource> downloadEServiceDescriptorDocument(UUID eserviceId, UUID descriptorId,
			UUID documentId) {
		return this.server.downloadEServiceDescriptorDocument(eserviceId, descriptorId, documentId);
	}

	@Override
	public ResponseEntity<Resource> downloadEServiceDescriptorInterface(UUID eserviceId, UUID descriptorId) {
		return this.server.downloadEServiceDescriptorInterface(eserviceId, descriptorId);
	}

	@Override
	public ResponseEntity<EServiceDescriptorCertifiedAttributes> getEServiceDescriptorCertifiedAttributes(
			UUID eserviceId, UUID descriptorId, Integer offset, Integer limit) {
		return this.server.getEServiceDescriptorCertifiedAttributes(eserviceId, descriptorId, offset, limit);
	}

	@Override
	public ResponseEntity<EServiceDescriptorDeclaredAttributes> getEServiceDescriptorDeclaredAttributes(UUID eserviceId,
			UUID descriptorId, Integer offset, Integer limit) {
		return this.server.getEServiceDescriptorDeclaredAttributes(eserviceId, descriptorId, offset, limit);
	}

	@Override
	public ResponseEntity<EServiceDescriptorVerifiedAttributes> getEServiceDescriptorVerifiedAttributes(UUID eserviceId,
			UUID descriptorId, Integer offset, Integer limit) {
		return this.server.getEServiceDescriptorVerifiedAttributes(eserviceId, descriptorId, offset, limit);
	}

	@Override
	public ResponseEntity<Key> getJWKByKid(String kid) {
		return this.server.getJWKByKid(kid);
	}

	@Override
	public ResponseEntity<Tenant> getTenant(UUID tenantId) {
		return this.server.getTenant(tenantId);
	}

	@Override
	public ResponseEntity<Tenants> getTenants(Integer offset, Integer limit, String ipACode, String taxCode) {
		return this.server.getTenants(offset, limit, ipACode, taxCode);
	}

	@Override
	public ResponseEntity<TenantCertifiedAttributes> getTenantCertifiedAttributes(UUID tenantId, Integer offset,
			Integer limit) {
		return this.server.getTenantCertifiedAttributes(tenantId, offset, limit);
	}

	@Override
	public ResponseEntity<TenantDeclaredAttributes> getTenantDeclaredAttributes(UUID tenantId, Integer offset,
			Integer limit, UUID delegationId) {
		return this.server.getTenantDeclaredAttributes(tenantId, offset, limit, delegationId);
	}

	@Override
	public ResponseEntity<TenantVerifiedAttributes> getTenantVerifiedAttributes(UUID tenantId, Integer offset,
			Integer limit) {
		return this.server.getTenantVerifiedAttributes(tenantId, offset, limit);
	}

	@Override
	public ResponseEntity<TenantVerifiedAttributeVerifiers> getTenantVerifiedAttributeVerifiers(UUID tenantId,
			UUID attributeId, Integer offset, Integer limit) {
		return this.server.getTenantVerifiedAttributeVerifiers(tenantId, attributeId, offset, limit);
	}

	@Override
	public ResponseEntity<TenantCertifiedAttribute> assignTenantCertifiedAttribute(UUID tenantId,
			TenantCertifiedAttributeSeed tenantCertifiedAttributeSeed) {
		return this.server.assignTenantCertifiedAttribute(tenantId, tenantCertifiedAttributeSeed);
	}

	@Override
	public ResponseEntity<TenantCertifiedAttribute> revokeTenantCertifiedAttribute(UUID tenantId, UUID attributeId) {
		return this.server.revokeTenantCertifiedAttribute(tenantId, attributeId);
	}

	@Override
	public ResponseEntity<CertifiedAttributes> getCertifiedAttributes(Integer offset, Integer limit) {
		return this.server.getCertifiedAttributes(offset, limit);
	}

	@Override
	public ResponseEntity<EServiceEvents> getEServicesEvents(Integer limit, UUID delegationId, UUID lastEventId) {
		return this.server.getEServicesEvents(limit, delegationId, lastEventId);
	}

	@Override
	public ResponseEntity<KeyEvents> getKeyEvents(Integer limit, UUID lastEventId) {
		return this.server.getKeyEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<AgreementEvents> getAgreementsEvents(Integer limit, UUID lastEventId, UUID delegationId) {
		return this.server.getAgreementsEvents(limit, lastEventId, delegationId);
	}

	@Override
	public ResponseEntity<PurposeEvents> getPurposeEvents(Integer limit, UUID lastEventId, UUID delegationId) {
		return this.server.getPurposeEvents(limit, lastEventId, delegationId);
	}

	@Override
	public ResponseEntity<TenantEvents> getTenantEvents(Integer limit, UUID lastEventId) {
		return this.server.getTenantEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<AttributeEvents> getAttributesEvents(Integer limit, UUID lastEventId) {
		return this.server.getAttributesEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<ClientEvents> getClientEvents(Integer limit, UUID lastEventId) {
		return this.server.getClientEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<ProducerKeyEvents> getProducerKeyEvents(Integer limit, UUID lastEventId) {
		return this.server.getProducerKeyEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<ProducerKeychainEvents> getProducerKeychainEvents(Integer limit, UUID lastEventId) {
		return this.server.getProducerKeychainEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<ConsumerDelegationEvents> getConsumerDelegationEvents(Integer limit, UUID lastEventId) {
		return this.server.getConsumerDelegationEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<ProducerDelegationEvents> getProducerDelegationEvents(Integer limit, UUID lastEventId) {
		return this.server.getProducerDelegationEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<EServiceTemplateEvents> getEServiceTemplateEvents(Integer limit, UUID lastEventId) {
		return this.server.getEServiceTemplateEvents(limit, lastEventId);
	}

	@Override
	public ResponseEntity<PurposeTemplateEvents> getPurposeTemplateEvents(Integer limit, UUID lastEventId) {
		return this.server.getPurposeTemplateEvents(limit, lastEventId);
	}
}
