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

import java.util.Date;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

import org.govway.catalogo.core.dao.repositories.AuditOperazioneRepository;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/**
 * Registro di audit delle operazioni (Issue 411).
 */
@Service
public class AuditService extends AbstractService {

	private static final Logger logger = LoggerFactory.getLogger(AuditService.class);

	@Autowired
	private AuditOperazioneRepository auditOperazioneRepo;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	/**
	 * Registra un'operazione in una transazione propria, con un EntityManager dedicato: la
	 * scrittura non partecipa alla transazione della richiesta (resta anche se questa va in
	 * rollback) e non provoca il flush di entita` della richiesta rimaste nel contesto di
	 * persistenza (open-in-view).
	 *
	 * Un errore non viene propagato: l'operazione dell'utente e` gia` conclusa e non deve fallire
	 * per il registro. La riga persa viene scritta per intero nel log ERROR.
	 *
	 * @return true se la riga e` stata registrata
	 */
	public boolean registra(AuditOperazioneEntity operazione) {
		EntityManager em = null;
		EntityTransaction tx = null;
		try {
			em = this.entityManagerFactory.createEntityManager();
			tx = em.getTransaction();
			tx.begin();
			em.persist(AuditOperazioneUtils.normalizza(operazione));
			tx.commit();
			return true;
		} catch(Exception e) {
			logger.error("Registrazione dell'operazione nel registro di audit non riuscita: " + operazione, e);
			if(tx != null && tx.isActive()) {
				try {
					tx.rollback();
				} catch(Exception er) {
					logger.error("Rollback della registrazione di audit non riuscito: " + er.getMessage(), er);
				}
			}
			return false;
		} finally {
			if(em != null && em.isOpen()) {
				em.close();
			}
		}
	}

	public Page<AuditOperazioneEntity> findAll(Specification<AuditOperazioneEntity> spec, Pageable pageable) {
		return this.auditOperazioneRepo.findAll(spec, pageable);
	}

	public Optional<AuditOperazioneEntity> findOne(Specification<AuditOperazioneEntity> spec) {
		return this.auditOperazioneRepo.findOne(spec);
	}

	/**
	 * Cancella le righe registrate prima della data indicata, un blocco alla volta, ciascuno nella
	 * propria transazione: una pulizia lunga non tiene lock estesi e non riempie la memoria.
	 *
	 * @return numero di righe cancellate
	 */
	public long eliminaPrecedenti(Date limite, int dimensioneBlocco) {
		Pageable blocco = PageRequest.of(0, dimensioneBlocco);
		long cancellate = 0;
		List<Long> ids;
		do {
			ids = this.runTransaction(() -> {
				List<Long> lst = this.auditOperazioneRepo.findIdByDataBefore(limite, blocco);
				if(!lst.isEmpty()) {
					this.auditOperazioneRepo.deleteAllByIdInBatch(lst);
				}
				return lst;
			});
			cancellate += ids.size();
		} while(ids.size() == dimensioneBlocco);
		return cancellate;
	}
}
