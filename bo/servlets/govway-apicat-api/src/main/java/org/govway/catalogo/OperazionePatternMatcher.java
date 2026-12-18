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
package org.govway.catalogo;

import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Confronto di un'operazione HTTP con un pattern nel formato "METHOD PATH" (es. "GET /servizi/**"),
 * usato dagli interceptor che filtrano le operazioni (modalita` vetrina e sola lettura).
 *
 * Nel path sono ammessi i wildcard:
 * - * : un singolo segmento di path (non attraversa /)
 * - ** : qualsiasi numero di segmenti (attraversa /)
 */
public final class OperazionePatternMatcher {

	private static final Logger log = LoggerFactory.getLogger(OperazionePatternMatcher.class);

	private OperazionePatternMatcher() {
	}

	/**
	 * Verifica se un'operazione (METHOD + PATH) corrisponde a un pattern nel formato "METHOD PATH".
	 *
	 * @param method Metodo HTTP della richiesta (es. GET, POST)
	 * @param path Path della richiesta (es. /servizi/123)
	 * @param operationPattern Pattern nel formato "METHOD PATH" (es. "GET /servizi/**")
	 * @return true se l'operazione corrisponde al pattern
	 */
	public static boolean matchesOperationPattern(String method, String path, String operationPattern) {
		if (operationPattern == null || operationPattern.trim().isEmpty()) {
			return false;
		}

		// Split dell'entry in METHOD e PATH pattern
		String[] parts = operationPattern.trim().split("\\s+", 2);
		if (parts.length != 2) {
			log.warn("Pattern di operazione malformato (deve essere 'METHOD PATH'): {}", operationPattern);
			return false;
		}

		String allowedMethod = parts[0];
		String pathPattern = parts[1];

		// Verifica che il metodo corrisponda (case insensitive)
		if (!method.equalsIgnoreCase(allowedMethod)) {
			return false;
		}

		// Verifica che il path corrisponda al pattern
		return matchesPattern(path, pathPattern);
	}

	/**
	 * Verifica se un path corrisponde a un pattern con wildcard.
	 *
	 * @param path Path da verificare (es. /servizi/123/grant)
	 * @param pattern Pattern con wildcard (es. /servizi/*&#47;grant o /servizi/**)
	 * @return true se il path corrisponde al pattern
	 */
	public static boolean matchesPattern(String path, String pattern) {
		// Escape dei caratteri speciali regex nel pattern (tranne * che gestiamo noi)
		String regex = pattern
				.replace(".", "\\.")
				.replace("+", "\\+")
				.replace("?", "\\?")
				.replace("(", "\\(")
				.replace(")", "\\)")
				.replace("[", "\\[")
				.replace("]", "\\]")
				.replace("{", "\\{")
				.replace("}", "\\}")
				.replace("^", "\\^")
				.replace("$", "\\$")
				.replace("|", "\\|");

		// Sostituisci ** con un placeholder temporaneo per evitare conflitti con *
		regex = regex.replace("**", "___DOUBLE_STAR___");

		// Sostituisci * con [^/]+ (uno o più caratteri che non sono /)
		regex = regex.replace("*", "[^/]+");

		// Sostituisci il placeholder ** con .* (qualsiasi carattere incluso /)
		regex = regex.replace("___DOUBLE_STAR___", ".*");

		// Aggiungi anchor per match esatto
		regex = "^" + regex + "$";

		return Pattern.matches(regex, path);
	}
}
