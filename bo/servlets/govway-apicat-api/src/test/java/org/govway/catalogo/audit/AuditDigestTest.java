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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Digest dei contenuti binari e dei file del registro di audit (Issue 411).
 */
class AuditDigestTest {

	private static final byte[] ABCD = "ABCD".getBytes(StandardCharsets.UTF_8);

	@Test
	void predefinitoSha256() {
		assertEquals(Map.of("dimensione", 4L, "algoritmo", "SHA-256", "digest",
				"e12e115acf4552b2568b55e93cbd39394c4ef81c82447fafc997882a02d23677"),
				AuditDigest.PREDEFINITO.contenutoFile(ABCD));
	}

	/** Il nome si accetta senza distinzione tra maiuscole e minuscole e si riporta con quello standard. */
	@Test
	void algoritmoConfiguratoConNomeStandard() {
		AuditDigest digest = new AuditDigest(" sha-512/256 ");

		assertEquals("SHA-512/256", digest.getAlgoritmo());
		assertEquals("3b93c542fd9a4807570a06862544edbc6996125c60bab2ea80257f1279b163b7", digest.digest(ABCD));
		assertEquals("49ec55bd83fcd67838e3d385ce831669e3f815a7f44b7aa5f8d52b5d42354c46d89c8b9d06e47a797ae4fbd22291be15bcc35b07735c4a6f92357f93d5a33d9b",
				new AuditDigest("SHA-512").digest(ABCD));
	}

	/** Tutti gli algoritmi ammessi sono disponibili nella JVM. */
	@Test
	void ammessiDisponibili() {
		AuditDigest.AMMESSI.forEach(a -> assertDoesNotThrow(() -> new AuditDigest(a), a));
	}

	/** Algoritmi deboli, sconosciuti o assenti bloccano l'avvio con l'elenco dei valori ammessi. */
	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "MD5", "SHA-1", "SHA1", "SHA256", "PIPPO" })
	void algoritmoNonAmmesso(String algoritmo) {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new AuditDigest(algoritmo));
		assertTrue(e.getMessage().contains("audit.digest.algoritmo") && e.getMessage().contains("SHA3-512"), e.getMessage());
	}
}
