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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.govway.catalogo.core.configurazione.ConfigurazioneAdesioneInput;
import org.govway.catalogo.core.configurazione.DummyConfigurazioneExecutor;
import org.govway.catalogo.core.configurazione.EsitoConfigurazioneAdesione;
import org.govway.catalogo.core.configurazione.IConfigurazioneExecutor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Istanziazione dell'executor della configurazione automatica: il percorso del file esterno del
 * configuratore arriva agli executor che lo accettano, gli altri restano istanziabili come prima.
 */
class ConfigurazioneItemProcessorExecutorTest {

	public static class ExecutorConPercorso implements IConfigurazioneExecutor {
		final String percorso;

		public ExecutorConPercorso(String percorso) {
			this.percorso = percorso;
		}

		@Override
		public EsitoConfigurazioneAdesione configura(ConfigurazioneAdesioneInput adesione) {
			return null;
		}
	}

	@Test
	@DisplayName("l'executor con costruttore String riceve il percorso")
	void executorConPercorso() throws Exception {
		IConfigurazioneExecutor executor = ConfigurazioneItemProcessor.istanziaExecutor(
				ExecutorConPercorso.class.getName(), "/conf/govcat-configuratore.properties");

		assertEquals("/conf/govcat-configuratore.properties", assertInstanceOf(ExecutorConPercorso.class, executor).percorso);
	}

	@Test
	@DisplayName("il percorso assente arriva vuoto all'executor")
	void executorConPercorsoAssente() throws Exception {
		IConfigurazioneExecutor executor = ConfigurazioneItemProcessor.istanziaExecutor(ExecutorConPercorso.class.getName(), null);

		assertNull(assertInstanceOf(ExecutorConPercorso.class, executor).percorso);
	}

	@Test
	@DisplayName("l'executor con il solo costruttore senza argomenti resta istanziabile")
	void executorSenzaArgomenti() throws Exception {
		IConfigurazioneExecutor executor = ConfigurazioneItemProcessor.istanziaExecutor(
				DummyConfigurazioneExecutor.class.getName(), "/conf/govcat-configuratore.properties");

		assertInstanceOf(DummyConfigurazioneExecutor.class, executor);
	}

	@Test
	@DisplayName("una classe che non implementa IConfigurazioneExecutor e' rifiutata")
	void classeNonExecutor() {
		assertThrows(Exception.class, () -> ConfigurazioneItemProcessor.istanziaExecutor(String.class.getName(), null));
	}
}
