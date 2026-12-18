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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.DocumentoEntity;
import org.govway.catalogo.core.orm.entity.EstensioneApiEntity;
import org.govway.catalogo.core.orm.entity.EstensioneClientEntity;
import org.govway.catalogo.core.orm.entity.GruppoEntity;
import org.govway.catalogo.core.orm.entity.NotificaEntity;
import org.govway.catalogo.core.orm.entity.ServizioEntity;
import org.junit.jupiter.api.Test;

/**
 * Modifiche nette della modalita` diff dell'analisi dei contenuti del registro di audit (Issue 411).
 */
class AuditModificheTest {

	/** Nessun campo e` una collezione o un riferimento, salvo quelli indicati. */
	private static AuditModifiche.Tipi tipi(Set<Integer> entita) {
		return new AuditModifiche.Tipi() {
			@Override
			public boolean isCollezione(int i) {
				return false;
			}

			@Override
			public boolean isEntita(int i) {
				return entita.contains(i);
			}
		};
	}

	private static final String[] PROPRIETA_SERVIZIO = { "idServizio", "nome", "versione", "descrizione", "dataUltimaModifica" };

	private static ServizioEntity servizio() {
		ServizioEntity s = new ServizioEntity();
		s.setId(1L);
		s.setIdServizio("srv-1");
		s.setNome("Anagrafe");
		s.setVersione("1");
		return s;
	}

	private static List<Map<String, Object>> modifiche(AuditModifiche m) {
		return m.getModifiche(new boolean[1]);
	}

	@Test
	void modificaConIlSoloCampoCambiatoSenzaUltimaModifica() {
		AuditModifiche m = new AuditModifiche();
		m.modifica(servizio(), 1L, new Object[] { "srv-1", "Anagrafe", "1", "nuova", new java.util.Date() },
				new Object[] { "srv-1", "Anagrafe", "1", "vecchia", null }, PROPRIETA_SERVIZIO, tipi(Set.of()));

		List<Map<String, Object>> lst = modifiche(m);
		assertEquals(1, lst.size());
		assertEquals("servizio", lst.get(0).get("entita"));
		assertEquals("srv-1", lst.get(0).get("id"));
		assertEquals("Anagrafe v1", lst.get(0).get("descrizione"));
		assertEquals("modifica", lst.get(0).get("azione"));
		assertEquals(List.of(Map.of("campo", "descrizione", "prima", "vecchia", "dopo", "nuova")), lst.get(0).get("campi"));
	}

	@Test
	void campoTornatoAlValoreInizialeNonRiportato() {
		AuditModifiche m = new AuditModifiche();
		m.modifica(servizio(), 1L, new Object[] { "srv-1", "Anagrafe", "1", "nuova", null },
				new Object[] { "srv-1", "Anagrafe", "1", "vecchia", null }, PROPRIETA_SERVIZIO, tipi(Set.of()));
		m.modifica(servizio(), 1L, new Object[] { "srv-1", "Anagrafe", "1", "vecchia", null },
				new Object[] { "srv-1", "Anagrafe", "1", "nuova", null }, PROPRIETA_SERVIZIO, tipi(Set.of()));

		assertTrue(modifiche(m).isEmpty());
	}

	@Test
	void creazioneSeguitaDallEliminazioneNonRiportata() {
		AuditModifiche m = new AuditModifiche();
		Object[] stato = { "srv-1", "Anagrafe", "1", null, null };
		m.creazione(servizio(), 1L, stato, PROPRIETA_SERVIZIO, tipi(Set.of()));
		m.eliminazione(servizio(), 1L, stato, PROPRIETA_SERVIZIO, tipi(Set.of()));

		assertTrue(modifiche(m).isEmpty());
	}

	@Test
	void eliminazioneConIValoriPrimaDellaRichiesta() {
		AuditModifiche m = new AuditModifiche();
		m.modifica(servizio(), 1L, new Object[] { "srv-1", "Anagrafe", "1", "nuova", null },
				new Object[] { "srv-1", "Anagrafe", "1", "vecchia", null }, PROPRIETA_SERVIZIO, tipi(Set.of()));
		m.eliminazione(servizio(), 1L, new Object[] { "srv-1", "Anagrafe", "1", "nuova", null }, PROPRIETA_SERVIZIO, tipi(Set.of()));

		Map<String, Object> e = modifiche(m).get(0);
		assertEquals("eliminazione", e.get("azione"));
		assertTrue(((List<?>) e.get("campi")).contains(Map.of("campo", "descrizione", "prima", "vecchia")), e.toString());
	}

	/** Estensioni riscritte a ogni salvataggio: eliminate e ricreate uguali non sono una modifica. */
	@Test
	void ricreazioneIdenticaNonRiportataQuellaDiversaSi() {
		ApiEntity api = new ApiEntity();
		api.setId(5L);
		api.setNome("Anagrafe API");
		api.setVersione(2);
		String[] proprieta = { "nome", "gruppo", "valore", "api" };
		AuditModifiche m = new AuditModifiche();
		m.eliminazione(estensione(10L, "url"), 10L, new Object[] { "url", "PDNDCollaudo", "a", api }, proprieta, tipi(Set.of(3)));
		m.creazione(estensione(11L, "url"), 11L, new Object[] { "url", "PDNDCollaudo", "a", api }, proprieta, tipi(Set.of(3)));
		m.eliminazione(estensione(12L, "audience"), 12L, new Object[] { "audience", "PDNDCollaudo", "x", api }, proprieta, tipi(Set.of(3)));
		m.creazione(estensione(13L, "audience"), 13L, new Object[] { "audience", "PDNDCollaudo", "y", api }, proprieta, tipi(Set.of(3)));

		List<Map<String, Object>> lst = modifiche(m);
		assertEquals(2, lst.size(), lst.toString());
		assertEquals("eliminazione", lst.get(0).get("azione"));
		assertEquals("creazione", lst.get(1).get("azione"));
		assertTrue(((List<?>) lst.get(1).get("campi")).contains(Map.of("campo", "valore", "dopo", "y")), lst.toString());
		assertTrue(((List<?>) lst.get(1).get("campi")).contains(Map.of("campo", "api", "dopo", "Anagrafe API v2")), lst.toString());
	}

	@Test
	void valoriRiservatiMascherati() {
		EstensioneClientEntity password = new EstensioneClientEntity();
		password.setId(1L);
		password.setNome("password");
		password.setValore("segreta");
		AuditModifiche m = new AuditModifiche();
		m.creazione(password, 1L, new Object[] { "password", "segreta" }, new String[] { "nome", "valore" }, tipi(Set.of()));
		m.creazione(servizio(), 2L, new Object[] { "s3cr3t" }, new String[] { "clientSecret" }, tipi(Set.of()));

		String json = modifiche(m).toString();
		assertFalse(json.contains("segreta"), json);
		assertFalse(json.contains("s3cr3t"), json);
		assertTrue(json.contains(AuditModifiche.MASCHERATO), json);
	}

	@Test
	void collezioneConGliElementiAggiuntiERimossi() {
		GruppoEntity g1 = gruppo(1L, "Sanita`");
		GruppoEntity g2 = gruppo(2L, "Tributi");
		GruppoEntity g3 = gruppo(3L, "Nuovo");
		AuditModifiche m = new AuditModifiche();
		m.collezione(servizio(), 1L, "gruppi", List.of(g1, g2), List.of(g1, g3));

		Map<String, Object> s = modifiche(m).get(0);
		assertEquals("servizio", s.get("entita"));
		assertEquals("srv-1", s.get("id"));
		assertEquals(List.of(Map.of("campo", "gruppi", "aggiunti", List.of("Nuovo"), "rimossi", List.of("Tributi"))), s.get("campi"));
	}

	@Test
	void elementoCreatoNellaRichiestaNonRipetutoNellaCollezione() {
		GruppoEntity nuovo = gruppo(3L, "Nuovo");
		AuditModifiche m = new AuditModifiche();
		m.creazione(nuovo, 3L, new Object[] { "Nuovo" }, new String[] { "nome" }, tipi(Set.of()));
		m.collezione(servizio(), 1L, "gruppi", List.of(), List.of(nuovo));

		List<Map<String, Object>> lst = modifiche(m);
		assertEquals(1, lst.size(), lst.toString());
		assertEquals("gruppo", lst.get(0).get("entita"));
	}

	@Test
	void oltreIlMassimoLeModificheSonoTroncate() {
		AuditModifiche m = new AuditModifiche();
		for(long i = 0; i <= AuditModifiche.MAX_MODIFICHE; i++) {
			m.creazione(gruppo(i, "g" + i), i, new Object[] { "g" + i }, new String[] { "nome" }, tipi(Set.of()));
		}
		boolean[] troncato = { false };

		assertEquals(AuditModifiche.MAX_MODIFICHE, m.getModifiche(troncato).size());
		assertTrue(troncato[0]);
	}

	@Test
	void entitaTecnicheNonTracciate() {
		assertFalse(AuditModifiche.isTracciata(new AuditOperazioneEntity()));
		assertFalse(AuditModifiche.isTracciata(new NotificaEntity()));
		assertTrue(AuditModifiche.isTracciata(servizio()));
	}

	@Test
	void nomiInSnakeCase() {
		assertEquals("package", AuditModifiche.toSnakeCase("_package"));
		assertEquals("data_ultima_modifica", AuditModifiche.toSnakeCase("dataUltimaModifica"));
		assertEquals("estensione_api", AuditModifiche.toSnakeCase("EstensioneApi"));
	}

	/** Testi salvati come byte (descrizione dell'API, risorse dei profili) riportati come testo. */
	@Test
	void testoSalvatoComeByteRiportatoComeTesto() {
		ApiEntity api = new ApiEntity();
		api.setId(5L);
		api.setIdApi("api-5");
		AuditModifiche m = new AuditModifiche();
		m.modifica(api, 5L, new Object[] { "Anagrafe nazionale".getBytes(StandardCharsets.UTF_8), "GET /a,POST /b".getBytes(StandardCharsets.UTF_8) },
				new Object[] { "Anagrafe".getBytes(StandardCharsets.UTF_8), null }, new String[] { "descrizione", "resources" }, tipi(Set.of()));

		assertEquals(List.of(Map.of("campo", "descrizione", "prima", "Anagrafe", "dopo", "Anagrafe nazionale"),
				Map.of("campo", "resources", "dopo", "GET /a,POST /b")), modifiche(m).get(0).get("campi"));
	}

	/** Contenuti binari e file (anche se testuali) riportati con dimensione e digest (SHA-256 predefinito). */
	@Test
	void contenutiBinariEFileConLaSolaDimensione() {
		DocumentoEntity documento = new DocumentoEntity();
		documento.setId(7L);
		documento.setFilename("spec.yaml");
		AuditModifiche m = new AuditModifiche();
		m.creazione(documento, 7L, new Object[] { "spec.yaml", "openapi: 3.0.0".getBytes(StandardCharsets.UTF_8) },
				new String[] { "filename", "rawData" }, tipi(Set.of()));
		m.creazione(servizio(), 1L, new Object[] { new byte[] { (byte) 0x89, 'P', 'N', 'G' }, new byte[] { 'a', 0, 'b' } },
				new String[] { "immagine", "altro" }, tipi(Set.of()));

		List<Map<String, Object>> lst = modifiche(m);
		assertTrue(((List<?>) lst.get(0).get("campi")).contains(Map.of("campo", "raw_data", "dopo",
				file(14, "e02589bb1d473868dcf7b3aa04606ea7f19b148b307abc35f62cc83860ad2a1a"))), lst.toString());
		assertEquals(List.of(Map.of("campo", "immagine", "dopo", file(4, "0f4636c78f65d3639ece5a064b5ae753e3408614a14fb18ab4d7540d2c248543")),
				Map.of("campo", "altro", "dopo", file(3, "59b271ae1bbcb1d31d41929817f4b16fb439eb4f31520b5ad1d5ce98920a7138"))),
				lst.get(1).get("campi"));
	}

	/**
	 * Il confronto e` sui valori originali: cambi che si leggono uguali (mascherati, troncati) restano; un binario
	 * della stessa dimensione si distingue dal digest.
	 */
	@Test
	void cambiConLaStessaRappresentazioneRiportati() {
		String lungo = "x".repeat(AuditModifiche.MAX_LUNGHEZZA_TESTO + 10);
		ApiEntity api = new ApiEntity();
		api.setId(5L);
		AuditModifiche m = new AuditModifiche();
		m.modifica(api, 5L, new Object[] { new byte[] { 1, 2 }, "nuova", lungo + "b" },
				new Object[] { new byte[] { 1, 3 }, "vecchia", lungo + "a" }, new String[] { "immagine", "password", "note" }, tipi(Set.of()));

		List<?> campi = (List<?>) modifiche(m).get(0).get("campi");
		assertEquals(3, campi.size(), campi.toString());
		assertEquals(Map.of("campo", "immagine",
				"prima", file(2, "c79b932e1e1da3c0e098e5ad2c422937eb904a76cf61d83975a74a68fbb04b99"),
				"dopo", file(2, "a12871fee210fb8619291eaea194581cbd2531e4b23759d225f6806923f63222")), campi.get(0));
		assertEquals(Map.of("campo", "password", "prima", AuditModifiche.MASCHERATO, "dopo", AuditModifiche.MASCHERATO), campi.get(1));
	}

	/** Un byte[] uguale in un'altra istanza non e` una modifica, ne' lo e` un riferimento alla stessa entita` in un'altra istanza. */
	@Test
	void valoriUgualiNonRiportati() {
		ApiEntity api = new ApiEntity();
		api.setId(5L);
		AuditModifiche m = new AuditModifiche();
		m.modifica(api, 5L, new Object[] { "abc".getBytes(StandardCharsets.UTF_8), servizio() },
				new Object[] { "abc".getBytes(StandardCharsets.UTF_8), servizio() }, new String[] { "descrizione", "servizio" }, tipi(Set.of(1)));

		assertTrue(modifiche(m).isEmpty());
	}

	/** Estensione riservata eliminata e ricreata con un valore diverso: e` una modifica anche se mascherata. */
	@Test
	void ricreazioneConValoreRiservatoDiversoRiportata() {
		String[] proprieta = { "nome", "valore" };
		AuditModifiche m = new AuditModifiche();
		m.eliminazione(estensioneClient(10L, "password"), 10L, new Object[] { "password", "vecchia" }, proprieta, tipi(Set.of()));
		m.creazione(estensioneClient(11L, "password"), 11L, new Object[] { "password", "nuova" }, proprieta, tipi(Set.of()));

		assertEquals(2, modifiche(m).size());
	}

	/** Rappresentazione attesa di un contenuto binario o di un file. */
	/** Il digest usa l'algoritmo configurato, riportato nel valore. */
	@Test
	void digestConAlgoritmoConfigurato() {
		DocumentoEntity documento = new DocumentoEntity();
		documento.setId(7L);
		AuditModifiche m = new AuditModifiche(new AuditDigest("SHA-512"));
		m.creazione(documento, 7L, new Object[] { "openapi: 3.0.0".getBytes(StandardCharsets.UTF_8) },
				new String[] { "rawData" }, tipi(Set.of()));

		assertEquals(List.of(Map.of("campo", "raw_data", "dopo", Map.of("dimensione", 14L, "algoritmo", "SHA-512", "digest",
				"55fd000d33ee1cbc1bcda54a91840345704b7ebd35a644e7bc23e440c83a9326bade6f0011e5f83e7830b2360742b0bd0117dccb78d90143079c7c6f45330079"))),
				modifiche(m).get(0).get("campi"));
	}

	private static Map<String, Object> file(long dimensione, String sha256) {
		return Map.of("dimensione", dimensione, "algoritmo", "SHA-256", "digest", sha256);
	}

	private static EstensioneClientEntity estensioneClient(Long id, String nome) {
		EstensioneClientEntity e = new EstensioneClientEntity();
		e.setId(id);
		e.setNome(nome);
		return e;
	}

	private static EstensioneApiEntity estensione(Long id, String nome) {
		EstensioneApiEntity e = new EstensioneApiEntity();
		e.setId(id);
		e.setNome(nome);
		return e;
	}

	private static GruppoEntity gruppo(Long id, String nome) {
		GruppoEntity g = new GruppoEntity();
		g.setId(id);
		g.setNome(nome);
		return g;
	}
}
