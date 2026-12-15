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
package configuratore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Caricamento della configurazione del configuratore: default dal classpath del batch,
 * sovrascritti dal file esterno passato al costruttore o, in sua assenza, da quello indicato
 * dalla property localProperties dei default.
 */
class ConfigurazioneExecutorPropertiesTest {

	private static final String CHIAVE = "configuratore.ConfigurazioneScenario.ignoreConflict";

	@TempDir
	Path tempDir;

	private static Properties defaults() throws IOException {
		Properties properties = new Properties();
		try (var is = ConfigurazioneExecutor.class.getResourceAsStream(ConfigurazioneExecutor.RISORSA_PROPERTIES_DEFAULT)) {
			assertNotNull(is, "i default del configuratore devono essere nel classpath del batch");
			properties.load(is);
		}
		return properties;
	}

	private Path fileEsterno(String contenuto) throws IOException {
		Path file = this.tempDir.resolve("govcat-configuratore.properties");
		Files.writeString(file, contenuto);
		return file;
	}

	@Test
	@DisplayName("il file esterno passato sovrascrive i default chiave per chiave")
	void fileEsternoSovrascriveDefault() throws IOException {
		Path file = fileEsterno(CHIAVE + "=false\nchiave.nuova=valore\n");

		Properties properties = ConfigurazioneExecutor.caricaProperties(file.toString());

		assertEquals("false", properties.getProperty(CHIAVE));
		assertEquals("valore", properties.getProperty("chiave.nuova"));
		assertEquals(defaults().getProperty("configuratore.ConfigurazioneExecutor.keycloak.collaudo.realm"),
				properties.getProperty("configuratore.ConfigurazioneExecutor.keycloak.collaudo.realm"));
	}

	@Test
	@DisplayName("il percorso passato con spazi viene ripulito")
	void percorsoConSpazi() throws IOException {
		Path file = fileEsterno(CHIAVE + "=false\n");

		Properties properties = ConfigurazioneExecutor.caricaProperties("  " + file + "  ");

		assertEquals("false", properties.getProperty(CHIAVE));
	}

	@Test
	@DisplayName("un file esterno non esistente lascia i default")
	void fileEsternoNonEsistente() throws IOException {
		Properties properties = ConfigurazioneExecutor.caricaProperties(this.tempDir.resolve("assente.properties").toString());

		assertEquals(defaults(), properties);
	}

	@Test
	@DisplayName("senza percorso passato vale la property localProperties dei default")
	void senzaPercorsoValeLocalProperties() throws IOException {
		Properties defaults = defaults();
		String percorsoDefault = defaults.getProperty(ConfigurazioneExecutor.PROPERTY_LOCAL_PROPERTIES);

		assertNotNull(percorsoDefault);
		if (Files.exists(Path.of(percorsoDefault))) {
			return; // ambiente con il file installato: il confronto con i soli default non e' significativo
		}

		assertEquals(defaults, ConfigurazioneExecutor.caricaProperties(null));
		assertEquals(defaults, ConfigurazioneExecutor.caricaProperties("   "));
	}
}
