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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.govway.catalogo.audit.AuditContesto.Raccolta;
import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity.ESITO;
import org.govway.catalogo.servlets.model.AnalisiContenutiAuditEnum;
import org.govway.catalogo.servlets.model.Configurazione;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Analisi dei contenuti delle operazioni del registro di audit (Issue 411), secondo la modalita`
 * configurata in {@code audit.analisi_contenuti} di configurazione.json:
 * <ul>
 * <li>diff: le modifiche nette applicate al database da un'operazione conclusa con successo
 * (vedi {@link AuditModifiche});</li>
 * <li>payload: la richiesta cosi` come ricevuta, parametri della query e body JSON, con i file in
 * base64 sostituiti da dimensione e digest ({"dimensione", "algoritmo", "digest"}, vedi
 * {@link AuditDigest}) e i valori riservati
 * mascherati;</li>
 * <li>disabled: nulla.</li>
 * </ul>
 * La modalita` e` riportata nel JSON salvato, cosi` ogni riga si legge con quella in vigore al
 * momento dell'operazione.
 */
@Component
public class AuditContenuti {

	private static final Logger logger = LoggerFactory.getLogger(AuditContenuti.class);

	/** Campi con il contenuto di un file in base64 (documenti, specifiche, immagini). */
	static final Set<String> CAMPI_FILE = Set.of("content", "document", "immagine");

	/** Dimensione massima del JSON dei contenuti: oltre si salva la sola dimensione del payload. */
	static final int MAX_DIMENSIONE = 256 * 1024;

	private static final ObjectMapper JSON = new ObjectMapper()
			.registerModule(new JavaTimeModule())
			.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
			.setSerializationInclusion(JsonInclude.Include.NON_NULL);

	/** Lettura del body ricevuto: numeri decimali senza perdita di precisione, niente dopo il JSON. */
	private static final ObjectReader LETTURA = new ObjectMapper()
			.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
			.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
			.configure(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false)
			.reader();

	@Autowired
	private ObjectProvider<Configurazione> configurazione;

	/** Digest dei file e dei body binari; il predefinito se l'istanza non e` creata da Spring. */
	@Autowired
	private AuditDigest digest = AuditDigest.PREDEFINITO;

	/** Modalita` in vigore: disabled se la configurazione non la indica. */
	public AnalisiContenutiAuditEnum getModalita() {
		Configurazione c = this.configurazione.getIfUnique();
		if(c == null || c.getAudit() == null || c.getAudit().getAnalisiContenuti() == null) {
			return AnalisiContenutiAuditEnum.DISABLED;
		}
		return c.getAudit().getAnalisiContenuti();
	}

	/**
	 * Body della richiesta cosi` come ricevuto, ripulito: file in base64 sostituiti dalla dimensione,
	 * valori riservati mascherati, testi lunghi troncati. Un body che non e` JSON e` riportato come
	 * testo (troncato) o, se binario, con dimensione e digest come i file.
	 *
	 * @return nullo per un body vuoto
	 */
	JsonNode toPayload(byte[] body) {
		if(body == null || body.length == 0) {
			return null;
		}
		try {
			return ripulisci(LETTURA.readTree(body), null);
		} catch(IOException e) {
			String testo = AuditModifiche.testo(body);
			return testo != null ? TextNode.valueOf(AuditModifiche.tronca(testo)) : contenutoFile(body);
		}
	}

	/**
	 * Contenuti da salvare nella riga, nulli se non c'e` nulla da riportare.
	 */
	String crea(Raccolta raccolta, HttpServletRequest request, ESITO esito) {
		try {
			Map<String, Object> contenuti = switch(raccolta.getModalita()) {
				case DIFF -> esito == ESITO.OK ? diff(raccolta) : null;
				case PAYLOAD -> payload(raccolta, request);
				default -> null;
			};
			return contenuti != null ? serializza(contenuti) : null;
		} catch(Exception e) {
			logger.warn("Contenuti dell'operazione di audit non registrati: {}", e.getMessage());
			logger.debug(e.getMessage(), e);
			return null;
		}
	}

	private static Map<String, Object> diff(Raccolta raccolta) {
		AuditModifiche modifiche = raccolta.getModifiche().orElse(null);
		if(modifiche == null || modifiche.isVuota()) {
			return null;
		}
		boolean[] troncato = { false };
		List<Map<String, Object>> lst = modifiche.getModifiche(troncato);
		if(lst.isEmpty()) {
			return null;
		}
		Map<String, Object> m = intestazione(AnalisiContenutiAuditEnum.DIFF);
		m.put("modifiche", lst);
		if(troncato[0]) {
			m.put("troncato", true);
		}
		return m;
	}

	private static Map<String, Object> payload(Raccolta raccolta, HttpServletRequest request) {
		Map<String, Object> parametri = parametri(request);
		JsonNode payload = raccolta.getPayload();
		if(parametri.isEmpty() && (payload == null || payload.isNull())) {
			return null;
		}
		Map<String, Object> m = intestazione(AnalisiContenutiAuditEnum.PAYLOAD);
		if(!parametri.isEmpty()) {
			m.put("parametri", parametri);
		}
		if(payload != null && !payload.isNull()) {
			m.put("payload", payload);
		}
		return m;
	}

	/** Parametri della query string, con i valori riservati mascherati. */
	private static Map<String, Object> parametri(HttpServletRequest request) {
		Map<String, Object> parametri = new LinkedHashMap<>();
		if(request.getQueryString() == null) {
			return parametri;
		}
		request.getParameterMap().forEach((nome, valori) -> {
			if(valori == null || valori.length == 0) {
				return;
			}
			List<String> lst = List.of(valori).stream()
					.map(v -> AuditModifiche.RISERVATO.matcher(nome).matches() ? AuditModifiche.MASCHERATO : AuditModifiche.tronca(v))
					.toList();
			parametri.put(nome, lst.size() == 1 ? lst.get(0) : lst);
		});
		return parametri;
	}

	private static Map<String, Object> intestazione(AnalisiContenutiAuditEnum modalita) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("modalita", modalita.getValue());
		return m;
	}

	/** JSON dei contenuti; oltre la dimensione massima il payload e` sostituito dalla sua dimensione. */
	private static String serializza(Map<String, Object> contenuti) throws Exception {
		String json = JSON.writeValueAsString(contenuti);
		if(json.length() <= MAX_DIMENSIONE || !contenuti.containsKey("payload")) {
			return json;
		}
		int dimensione = JSON.writeValueAsString(contenuti.get("payload")).getBytes(StandardCharsets.UTF_8).length;
		contenuti.put("payload", "[payload di " + dimensione + " byte omesso]");
		contenuti.put("troncato", true);
		return JSON.writeValueAsString(contenuti);
	}

	/**
	 * Copia ripulita di un nodo: i campi con un file in base64 diventano {"dimensione": N,
	 * "algoritmo": "...", "digest": "..."}, quelli riservati "******", i testi oltre la lunghezza massima sono troncati; i
	 * campi nulli inviati restano.
	 *
	 * @param nome nome del campo che contiene il nodo, nullo per la radice e gli elementi di un array
	 */
	JsonNode ripulisci(JsonNode nodo, String nome) {
		if(nodo == null) {
			return null;
		}
		if(nome != null && !nodo.isNull() && AuditModifiche.RISERVATO.matcher(nome).matches()) {
			return TextNode.valueOf(AuditModifiche.MASCHERATO);
		}
		if(nodo.isTextual()) {
			String testo = nodo.asText();
			if(nome != null && CAMPI_FILE.contains(nome)) {
				return contenutoFile(testo);
			}
			return testo.length() > AuditModifiche.MAX_LUNGHEZZA_TESTO ? TextNode.valueOf(AuditModifiche.tronca(testo)) : nodo;
		}
		if(nodo.isObject()) {
			ObjectNode copia = JsonNodeFactory.instance.objectNode();
			boolean riservata = isProprietaRiservata(nodo);
			for(Iterator<Map.Entry<String, JsonNode>> it = nodo.fields(); it.hasNext();) {
				Map.Entry<String, JsonNode> campo = it.next();
				JsonNode valore = riservata && "valore".equals(campo.getKey()) && !campo.getValue().isNull()
						? TextNode.valueOf(AuditModifiche.MASCHERATO) : ripulisci(campo.getValue(), campo.getKey());
				copia.set(campo.getKey(), valore);
			}
			return copia;
		}
		if(nodo.isArray()) {
			ArrayNode copia = JsonNodeFactory.instance.arrayNode();
			nodo.forEach(e -> copia.add(ripulisci(e, null)));
			return copia;
		}
		return nodo;
	}

	/** Proprieta` nome/valore (es. proprieta` custom) con un nome riservato: il valore va mascherato. */
	private static boolean isProprietaRiservata(JsonNode nodo) {
		JsonNode nome = nodo.get("nome");
		return nome != null && nome.isTextual() && nodo.has("valore") && AuditModifiche.RISERVATO.matcher(nome.asText()).matches();
	}

	/**
	 * Contenuto di un file in base64 sostituito da {"dimensione": N, "algoritmo": "...", "digest": "..."}, calcolati sui
	 * byte decodificati come li salva l'API (quindi uguali a quelli della modalita` diff e del file
	 * scaricato); se non e` base64 valido, "[contenuto di N byte omesso]" con la dimensione stimata.
	 */
	private JsonNode contenutoFile(String base64) {
		byte[] contenuto;
		try {
			contenuto = Base64.getDecoder().decode(base64.trim());
		} catch(IllegalArgumentException e) {
			return TextNode.valueOf("[contenuto di " + dimensioneBase64(base64) + " byte omesso]");
		}
		return contenutoFile(contenuto);
	}

	/** Contenuto binario sostituito da {"dimensione": N, "algoritmo": "...", "digest": "..."}, come nella modalita` diff. */
	private JsonNode contenutoFile(byte[] contenuto) {
		return JSON.valueToTree(this.digest.contenutoFile(contenuto));
	}

	private static long dimensioneBase64(String base64) {
		String s = base64.trim();
		int padding = s.endsWith("==") ? 2 : s.endsWith("=") ? 1 : 0;
		return Math.max(0, (long) s.length() * 3 / 4 - padding);
	}
}
