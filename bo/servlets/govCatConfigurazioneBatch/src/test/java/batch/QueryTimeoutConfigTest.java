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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.HashMap;
import java.util.Map;

import org.hibernate.jpa.SpecHints;
import org.junit.jupiter.api.Test;

/**
 * Issue 500: timeout di default delle query JPA del batch.
 */
class QueryTimeoutConfigTest {

	private Map<String, Object> applica(int timeoutSecondi, Map<String, Object> proprieta) {
		new QueryTimeoutConfig().queryTimeoutCustomizer(timeoutSecondi).customize(proprieta);
		return proprieta;
	}

	@Test
	void testTimeoutImpostatoInMillisecondi() {
		assertEquals(300000, applica(300, new HashMap<>()).get(SpecHints.HINT_SPEC_QUERY_TIMEOUT));
	}

	@Test
	void testTimeoutZeroDisattivato() {
		assertFalse(applica(0, new HashMap<>()).containsKey(SpecHints.HINT_SPEC_QUERY_TIMEOUT));
	}

	@Test
	void testValoreEsplicitoPrevale() {
		Map<String, Object> proprieta = new HashMap<>();
		proprieta.put(SpecHints.HINT_SPEC_QUERY_TIMEOUT, 1000);
		assertEquals(1000, applica(300, proprieta).get(SpecHints.HINT_SPEC_QUERY_TIMEOUT));
	}
}
