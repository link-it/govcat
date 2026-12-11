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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.hibernate.Hibernate;
import org.hibernate.Interceptor;
import org.hibernate.collection.spi.PersistentCollection;
import org.hibernate.type.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Interceptor di Hibernate che, nella modalita` diff dell'analisi dei contenuti (Issue 411),
 * raccoglie le modifiche applicate al database dalla richiesta HTTP corrente: entita` create,
 * modificate ed eliminate e collezioni cambiate, vedi {@link AuditModifiche}.
 *
 * E` registrato sulla session factory (un'istanza condivisa da tutte le sessioni, senza stato): le
 * modifiche finiscono nella raccolta della richiesta del thread corrente. Fuori da una richiesta
 * tracciata, o con un'altra modalita` di analisi, non fa nulla. Non modifica mai lo stato delle
 * entita` e non propaga eccezioni: un errore di raccolta non deve far fallire il salvataggio.
 */
public class AuditModificheInterceptor implements Interceptor {

	private static final Logger logger = LoggerFactory.getLogger(AuditModificheInterceptor.class);

	@Override
	public boolean onPersist(Object entity, Object id, Object[] state, String[] propertyNames, Type[] types) {
		raccogli(entity, m -> m.creazione(entity, id, state, propertyNames, tipi(types)));
		return false;
	}

	@Override
	public boolean onFlushDirty(Object entity, Object id, Object[] currentState, Object[] previousState,
			String[] propertyNames, Type[] types) {
		raccogli(entity, m -> m.modifica(entity, id, currentState, previousState, propertyNames, tipi(types)));
		return false;
	}

	@Override
	public void onRemove(Object entity, Object id, Object[] state, String[] propertyNames, Type[] types) {
		raccogli(entity, m -> m.eliminazione(entity, id, state, propertyNames, tipi(types)));
	}

	@Override
	public void onCollectionRecreate(Object collection, Object key) {
		raccogliCollezione(collection, key, false, true);
	}

	@Override
	public void onCollectionRemove(Object collection, Object key) {
		raccogliCollezione(collection, key, true, false);
	}

	@Override
	public void onCollectionUpdate(Object collection, Object key) {
		raccogliCollezione(collection, key, true, true);
	}

	private static void raccogli(Object entity, java.util.function.Consumer<AuditModifiche> azione) {
		try {
			Optional<AuditModifiche> modifiche = AuditContesto.getModificheCorrenti();
			if(modifiche.isPresent() && AuditModifiche.isTracciata(entity)) {
				azione.accept(modifiche.get());
			}
		} catch(RuntimeException e) {
			logger.warn("Modifica dell'entita` {} non raccolta per il registro di audit: {}", entity.getClass().getSimpleName(), e.getMessage());
			logger.debug(e.getMessage(), e);
		}
	}

	/**
	 * @param conPrecedenti la collezione esisteva gia`: gli elementi precedenti sono nello snapshot
	 * @param conAttuali la collezione esiste ancora: gli elementi attuali sono quelli in memoria
	 */
	private static void raccogliCollezione(Object collection, Object key, boolean conPrecedenti, boolean conAttuali) {
		if(!(collection instanceof PersistentCollection<?> pc) || !Hibernate.isInitialized(pc) || pc.getOwner() == null) {
			return;
		}
		Object proprietario = pc.getOwner();
		raccogli(proprietario, m -> {
			String ruolo = pc.getRole();
			String proprieta = ruolo != null ? ruolo.substring(ruolo.lastIndexOf('.') + 1) : "?";
			Collection<?> precedenti = conPrecedenti ? toCollection(pc.getStoredSnapshot()) : List.of();
			Collection<?> attuali = conAttuali ? toCollection(pc.getValue()) : List.of();
			m.collezione(proprietario, key, proprieta, precedenti, attuali);
		});
	}

	/** Elementi di una collezione o dello snapshot di Hibernate (lista, set o mappa elemento -> elemento). */
	private static Collection<?> toCollection(Object valore) {
		if(valore instanceof Map<?, ?> mappa) {
			return mappa.values();
		}
		if(valore instanceof Collection<?> c) {
			return c;
		}
		return List.of();
	}

	private static AuditModifiche.Tipi tipi(Type[] types) {
		return new AuditModifiche.Tipi() {
			@Override
			public boolean isCollezione(int i) {
				return types[i].isCollectionType();
			}

			@Override
			public boolean isEntita(int i) {
				return types[i].isEntityType();
			}
		};
	}
}
