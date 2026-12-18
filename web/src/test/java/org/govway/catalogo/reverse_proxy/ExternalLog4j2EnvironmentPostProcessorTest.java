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
package org.govway.catalogo.reverse_proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * Scelta della configurazione di logging (Issue 509): file esterno con il nome nuovo, poi con il
 * nome usato fino alla 2.5.1, altrimenti la configurazione inclusa nella WAR.
 */
class ExternalLog4j2EnvironmentPostProcessorTest {

	private static final String LOGGING_CONFIG = ExternalLog4j2EnvironmentPostProcessor.LOGGING_CONFIG_PROPERTY;

	@TempDir
	Path dir;

	private Path defaultPath;
	private Path legacyPath;

	private StandardEnvironment process(Map<String, Object> properties) {
		this.defaultPath = this.dir.resolve("log4j2-nuovo.xml");
		this.legacyPath = this.dir.resolve("log4j2-vecchio.xml");
		StandardEnvironment environment = new StandardEnvironment();
		environment.getPropertySources().addFirst(new MapPropertySource("test", properties));
		new ExternalLog4j2EnvironmentPostProcessor(this.defaultPath.toString(), this.legacyPath.toString())
				.postProcessEnvironment(environment, null);
		return environment;
	}

	private static String fileConfig(Path path) {
		return "file:" + path.toFile().getAbsolutePath();
	}

	private void create(String name) throws IOException {
		Files.writeString(this.dir.resolve(name), "<Configuration/>");
	}

	@Test
	void senzaFileEsterniUsaLaConfigurazioneDellaWar() {
		StandardEnvironment environment = process(Map.of());
		assertEquals(ExternalLog4j2EnvironmentPostProcessor.WAR_CONFIG, environment.getProperty(LOGGING_CONFIG));
		assertEquals("classpath:/log4j2-govcat-web.xml", ExternalLog4j2EnvironmentPostProcessor.WAR_CONFIG);
	}

	@Test
	void laConfigurazioneDellaWarNonPrevaleSuQuellaIndicataNelleProperties() {
		StandardEnvironment environment = process(Map.of(LOGGING_CONFIG, "classpath:altro.xml"));
		assertEquals("classpath:altro.xml", environment.getProperty(LOGGING_CONFIG));
	}

	@Test
	void usaIlFileEsternoConIlNomeNuovo() throws IOException {
		create("log4j2-nuovo.xml");
		create("log4j2-vecchio.xml");
		StandardEnvironment environment = process(Map.of());
		assertEquals(fileConfig(this.defaultPath), environment.getProperty(LOGGING_CONFIG));
	}

	@Test
	void senzaIlNomeNuovoUsaIlFileEsternoConIlNomePrecedente() throws IOException {
		create("log4j2-vecchio.xml");
		StandardEnvironment environment = process(Map.of());
		assertEquals(fileConfig(this.legacyPath), environment.getProperty(LOGGING_CONFIG));
	}

	@Test
	void ilFileEsternoPrevaleSuQuelloIndicatoNelleProperties() throws IOException {
		create("log4j2-nuovo.xml");
		StandardEnvironment environment = process(Map.of(LOGGING_CONFIG, "classpath:altro.xml"));
		assertEquals(fileConfig(this.defaultPath), environment.getProperty(LOGGING_CONFIG));
	}

	@Test
	void usaIlPercorsoIndicatoNellaProperty() throws IOException {
		create("log4j2-nuovo.xml");
		create("personalizzato.xml");
		StandardEnvironment environment = process(Map.of(ExternalLog4j2EnvironmentPostProcessor.PATH_PROPERTY,
				this.dir.resolve("personalizzato.xml").toString()));
		assertEquals(fileConfig(this.dir.resolve("personalizzato.xml")), environment.getProperty(LOGGING_CONFIG));
	}

	@Test
	void conIlPercorsoIndicatoInesistenteNonCercaIDefault() throws IOException {
		create("log4j2-nuovo.xml");
		create("log4j2-vecchio.xml");
		StandardEnvironment environment = process(Map.of(ExternalLog4j2EnvironmentPostProcessor.PATH_PROPERTY,
				this.dir.resolve("assente.xml").toString()));
		assertEquals(ExternalLog4j2EnvironmentPostProcessor.WAR_CONFIG, environment.getProperty(LOGGING_CONFIG));
	}

}
