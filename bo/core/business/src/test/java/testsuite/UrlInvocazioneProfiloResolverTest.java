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
package testsuite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.govway.catalogo.core.business.utils.UrlInvocazioneProfiloDominio;
import org.govway.catalogo.core.business.utils.UrlInvocazioneProfiloResolver;
import org.govway.catalogo.core.business.utils.UrlInvocazioneProfiloResolver.Esito;
import org.govway.catalogo.core.business.utils.UrlInvocazioneProfiloResolver.Valori;
import org.junit.jupiter.api.Test;

class UrlInvocazioneProfiloResolverTest {

	private static final String DOMINIO = "Regione";

	private static Map<String, List<UrlInvocazioneProfiloDominio>> voci() {
		Map<String, List<UrlInvocazioneProfiloDominio>> voci = new LinkedHashMap<>();
		voci.put("A", List.of(
				new UrlInvocazioneProfiloDominio(DOMINIO, null, "#prefix#/a", "https://a-coll", "https://a-prod"),
				new UrlInvocazioneProfiloDominio(DOMINIO, true, null, "https://a-frui-coll", " ")));
		voci.put("B", List.of(new UrlInvocazioneProfiloDominio(DOMINIO, null, "#prefix#/a", "https://a-coll", "https://a-prod")));
		voci.put("C", List.of(new UrlInvocazioneProfiloDominio(DOMINIO, false, null, null, "https://c-prod")));
		voci.put("SENZA_DOMINI", List.of());
		return voci;
	}

	@Test
	void voceSpecificaPrevaleSullaGenerica() {
		Valori fruizione = UrlInvocazioneProfiloResolver.getValori(voci(), "A", DOMINIO, true);
		assertEquals(new Valori(null, "https://a-frui-coll", null), fruizione, "la stringa vuota vale come assente");

		Valori erogazione = UrlInvocazioneProfiloResolver.getValori(voci(), "A", DOMINIO, false);
		assertEquals(new Valori("#prefix#/a", "https://a-coll", "https://a-prod"), erogazione);
	}

	@Test
	void voceSpecificaNonSiApplicaAllAltroTipo() {
		assertEquals(Valori.NESSUNO, UrlInvocazioneProfiloResolver.getValori(voci(), "C", DOMINIO, true));
		assertEquals("https://c-prod", UrlInvocazioneProfiloResolver.getValori(voci(), "C", DOMINIO, false).urlPrefix(false));
	}

	@Test
	void altroDominioOProfiloSconosciutoNessunValore() {
		assertEquals(Valori.NESSUNO, UrlInvocazioneProfiloResolver.getValori(voci(), "A", "Comune", false));
		assertEquals(Valori.NESSUNO, UrlInvocazioneProfiloResolver.getValori(voci(), "X", DOMINIO, false));
	}

	@Test
	void profiliConcordi() {
		Esito esito = UrlInvocazioneProfiloResolver.risolvi(voci(), Set.of("B", "A", "X"), DOMINIO, false);

		assertFalse(esito.isDiscordante());
		assertEquals("A", esito.profilo(), "ordine della configurazione");
		assertEquals("https://a-prod", esito.valori().urlPrefix(false));
	}

	@Test
	void profiloConValoriEProfiloSenzaSonoDiscordanti() {
		Esito esito = UrlInvocazioneProfiloResolver.risolvi(voci(), Set.of("SENZA_DOMINI", "B"), DOMINIO, false);

		assertTrue(esito.isDiscordante());
		assertEquals("B", esito.profilo());
		assertEquals("SENZA_DOMINI", esito.profiloDiscordante());
		assertEquals("https://a-prod", esito.valori().urlPrefix(false), "vale il primo profilo");
	}

	@Test
	void stessiProfiliConcordiInUnTipoDiscordantiNellAltro() {
		assertFalse(UrlInvocazioneProfiloResolver.risolvi(voci(), Set.of("A", "B"), DOMINIO, false).isDiscordante());
		assertTrue(UrlInvocazioneProfiloResolver.risolvi(voci(), Set.of("A", "B"), DOMINIO, true).isDiscordante());
	}

	@Test
	void nessunProfiloConfigurato() {
		Esito esito = UrlInvocazioneProfiloResolver.risolvi(voci(), Set.of("X"), DOMINIO, false);

		assertFalse(esito.isDiscordante());
		assertNull(esito.profilo());
		assertEquals(Valori.NESSUNO, esito.valori());
	}
}
