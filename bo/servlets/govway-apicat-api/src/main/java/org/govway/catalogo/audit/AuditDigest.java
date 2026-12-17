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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Digest dei contenuti binari e dei file riportati nei contenuti del registro di audit (Issue 411),
 * al posto del contenuto stesso: {@code {"dimensione": <byte>, "algoritmo": "SHA-256", "digest":
 * "<hex minuscolo>"}}. L'algoritmo e` scritto in ogni valore, cosi` le righe salvate restano
 * verificabili anche dopo un cambio di configurazione.
 *
 * L'algoritmo si sceglie con {@code audit.digest.algoritmo} (default SHA-256) tra quelli delle
 * famiglie SHA-2 e SHA-3: MD5 e SHA-1 non sono ammessi perche` non resistenti alle collisioni. Un
 * valore non ammesso o non disponibile nella JVM blocca l'avvio.
 */
@Component
public final class AuditDigest {

	static final String DIMENSIONE = "dimensione";
	static final String ALGORITMO = "algoritmo";
	static final String DIGEST = "digest";

	/** Algoritmi ammessi, con il nome standard della JCA. */
	static final List<String> AMMESSI = List.of("SHA-256", "SHA-384", "SHA-512", "SHA-512/256",
			"SHA3-256", "SHA3-384", "SHA3-512");

	static final String ALGORITMO_PREDEFINITO = "SHA-256";

	/** Digest con l'algoritmo predefinito, per gli usi fuori da Spring (test). */
	static final AuditDigest PREDEFINITO = new AuditDigest(ALGORITMO_PREDEFINITO);

	private final String algoritmo;

	/**
	 * @param algoritmo nome dell'algoritmo, senza distinzione tra maiuscole e minuscole
	 * @throws IllegalArgumentException se l'algoritmo non e` ammesso o non e` disponibile nella JVM
	 */
	public AuditDigest(@Value("${audit.digest.algoritmo:" + ALGORITMO_PREDEFINITO + "}") String algoritmo) {
		String richiesto = algoritmo != null ? algoritmo.trim() : "";
		this.algoritmo = AMMESSI.stream().filter(a -> a.equalsIgnoreCase(richiesto)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Valore di audit.digest.algoritmo non ammesso: '"
						+ richiesto + "'; valori ammessi: " + String.join(", ", AMMESSI)));
		try {
			MessageDigest.getInstance(this.algoritmo);
		} catch(NoSuchAlgorithmException e) {
			throw new IllegalArgumentException("Algoritmo " + this.algoritmo
					+ " indicato in audit.digest.algoritmo non disponibile nella JVM", e);
		}
	}

	String getAlgoritmo() {
		return this.algoritmo;
	}

	/** Rappresentazione di un contenuto binario o di un file al posto del contenuto stesso. */
	Map<String, Object> contenutoFile(byte[] contenuto) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put(DIMENSIONE, (long) contenuto.length);
		m.put(ALGORITMO, this.algoritmo);
		m.put(DIGEST, digest(contenuto));
		return m;
	}

	/** Digest di un contenuto in esadecimale minuscolo. */
	String digest(byte[] contenuto) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance(this.algoritmo).digest(contenuto));
		} catch(NoSuchAlgorithmException e) {
			// verificato alla creazione
			throw new IllegalStateException(e);
		}
	}
}
