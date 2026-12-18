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

import org.hibernate.jpa.SpecHints;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Timeout di default delle query JPA del batch (Issue 500), come per le API: alla scadenza il
 * driver annulla la query sul database. Vale per la singola query, non per la transazione,
 * quindi non conta il tempo delle chiamate a GovWay. 0 disattiva il limite.
 */
@Configuration
public class QueryTimeoutConfig {

	@Bean
	public HibernatePropertiesCustomizer queryTimeoutCustomizer(@Value("${db.query.timeout_secondi:300}") int timeoutSecondi) {
		return hibernateProperties -> {
			// Un valore configurato esplicitamente tra le spring.jpa.properties prevale
			if(timeoutSecondi > 0) {
				hibernateProperties.putIfAbsent(SpecHints.HINT_SPEC_QUERY_TIMEOUT, timeoutSecondi * 1000);
			}
		};
	}
}
