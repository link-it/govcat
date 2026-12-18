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

import java.io.File;
import java.util.Collections;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Sceglie la configurazione di logging applicata da Spring Boot, impostando {@code logging.config}
 * PRIMA che venga inizializzato il logging system.
 *
 * Se il file log4j2 esterno esiste viene usato quello, cosi' da poter modificare
 * livelli/appender/pattern senza ricostruire la WAR. Il path e' configurabile tramite la property
 * {@value #PATH_PROPERTY}; senza valore si cerca {@value #DEFAULT_PATH} e, se assente, il file con
 * il nome usato fino alla 2.5.1 ({@value #LEGACY_DEFAULT_PATH}). Se nessun file esiste si usa la
 * configurazione inclusa nella WAR ({@value #WAR_CONFIG}), con priorita' minima: un
 * {@code logging.config} indicato nelle properties dell'applicazione prevale.
 *
 * La configurazione della WAR non si chiama log4j2.xml perche' log4j non la carichi da solo
 * all'avvio della webapp, prima di Spring Boot: con i path fissati al build scriverebbe in
 * directory che possono non esistere (Issue 509). In quella fase log4j usa la propria
 * configurazione di default (solo errori, in console).
 *
 * Un eventuale {@code -Dlogging.config} esplicito impostato dall'operatore viene rispettato.
 */
public class ExternalLog4j2EnvironmentPostProcessor implements EnvironmentPostProcessor {

	static final String PATH_PROPERTY = "org.govway.catalogo.web.log4j2.path";
	static final String DEFAULT_PATH = "/var/govcat/conf/log4j2-govcat-web.xml";
	static final String LEGACY_DEFAULT_PATH = "/var/govcat/conf/govcat-web-log4j2.xml";
	static final String WAR_CONFIG = "classpath:/log4j2-govcat-web.xml";

	static final String LOGGING_CONFIG_PROPERTY = "logging.config";
	private static final String EXTERNAL_SOURCE_NAME = "govcatExternalLog4j2Config";
	private static final String WAR_SOURCE_NAME = "govcatWarLog4j2Config";

	private final String defaultPath;
	private final String legacyDefaultPath;

	public ExternalLog4j2EnvironmentPostProcessor() {
		this(DEFAULT_PATH, LEGACY_DEFAULT_PATH);
	}

	ExternalLog4j2EnvironmentPostProcessor(String defaultPath, String legacyDefaultPath) {
		this.defaultPath = defaultPath;
		this.legacyDefaultPath = legacyDefaultPath;
	}

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		// Se l'operatore ha forzato esplicitamente -Dlogging.config, lo rispettiamo e non interveniamo.
		if (System.getProperty(LOGGING_CONFIG_PROPERTY) != null) {
			return;
		}

		File externalFile = findExternalFile(environment);
		if (externalFile != null) {
			environment.getPropertySources().addFirst(new MapPropertySource(EXTERNAL_SOURCE_NAME,
					Collections.singletonMap(LOGGING_CONFIG_PROPERTY, "file:" + externalFile.getAbsolutePath())));
		} else {
			environment.getPropertySources().addLast(new MapPropertySource(WAR_SOURCE_NAME,
					Collections.singletonMap(LOGGING_CONFIG_PROPERTY, WAR_CONFIG)));
		}
	}

	private File findExternalFile(ConfigurableEnvironment environment) {
		String configuredPath = environment.getProperty(PATH_PROPERTY);
		if (configuredPath != null) {
			return existingFile(configuredPath);
		}
		File externalFile = existingFile(this.defaultPath);
		return externalFile != null ? externalFile : existingFile(this.legacyDefaultPath);
	}

	private static File existingFile(String path) {
		File file = new File(path);
		return file.isFile() ? file : null;
	}

}
