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

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Blob;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.govway.catalogo.core.orm.entity.DocumentoEntity;
import org.govway.catalogo.core.orm.entity.EmailUpdateVerificationEntity;
import org.govway.catalogo.core.orm.entity.NotificaEntity;
import org.govway.catalogo.core.orm.entity.RegistrazioneUtenteEntity;
import org.hibernate.Hibernate;
import org.hibernate.proxy.HibernateProxy;

/**
 * Modifiche applicate al database durante una richiesta, per la modalita` diff dell'analisi dei
 * contenuti del registro di audit (Issue 411). Alimentata da {@link AuditModificheInterceptor} con
 * le entita` create, modificate ed eliminate e le collezioni cambiate; produce l'elenco delle
 * modifiche nette (una creazione seguita dall'eliminazione si annulla, un campo tornato al valore
 * iniziale sparisce, un'entita` eliminata e ricreata identica, come le estensioni riscritte a ogni
 * salvataggio, non compare).
 *
 * I campi sono confrontati sui valori originali e riportati con la loro rappresentazione: un
 * campo riservato o troncato cambiato compare anche se prima e dopo si leggono uguali.
 *
 * Per non interferire con il flush, i valori vengono letti dallo stato che Hibernate passa
 * all'interceptor e dalle sole entita` collegate gia` caricate: nessun accesso provoca query.
 */
final class AuditModifiche {

	static final String CREAZIONE = "creazione";
	static final String MODIFICA = "modifica";
	static final String ELIMINAZIONE = "eliminazione";

	/** Proprieta` della rappresentazione di un contenuto binario o di un file, vedi {@link #contenutoFile(byte[])}. */
	static final String DIMENSIONE = "dimensione";
	static final String SHA256 = "sha256";

	/** Valore che sostituisce i dati riservati. */
	static final String MASCHERATO = "******";

	/** Numero massimo di entita` riportate. */
	static final int MAX_MODIFICHE = 100;
	/** Lunghezza massima dei valori testuali. */
	static final int MAX_LUNGHEZZA_TESTO = 2000;

	/** Campi e nomi di proprieta` (estensioni nome/valore) con dati riservati. */
	static final Pattern RISERVATO = Pattern.compile("(?i).*(password|secret|segreto|private|privata|codice_?verifica|otp).*");

	/** Entita` tecniche o con dati riservati non riportate. */
	private static final Set<Class<?>> ESCLUSE = Set.of(AuditOperazioneEntity.class, NotificaEntity.class,
			EmailUpdateVerificationEntity.class, RegistrazioneUtenteEntity.class);

	/** Campi non riportati: identificativo interno e chi/quando dell'ultima modifica, gia` nella riga di audit. */
	private static final Set<String> CAMPI_ESCLUSI = Set.of("id", "version", "dataUltimaModifica", "utenteUltimaModifica");

	/** Proprieta` usate, in ordine, per il nome di un'entita`. */
	private static final List<String> PROPRIETA_NOME = List.of("nome", "filename", "oggetto", "titolo", "idLogico");

	/** Campi binari con il contenuto di un file, riportati sempre con dimensione e digest anche se testuali. */
	private static final Set<String> CONTENUTI_FILE = Set.of(DocumentoEntity.class.getName() + ".rawData");

	private static final Map<String, Optional<Method>> GETTER = new ConcurrentHashMap<>();

	/** Entita` modificate, nell'ordine della prima modifica. */
	private final Map<String, Voce> voci = new LinkedHashMap<>();

	/** Entita` modificata dalla richiesta. */
	static final class Voce {
		final String entita;
		final Object chiave;
		String id;
		String descrizione;
		String azione;
		/** Campo -> valore iniziale (prima) e finale (dopo). */
		final Map<String, Campo> campi = new LinkedHashMap<>();
		/** Collezione -> elementi aggiunti e rimossi (chiave dell'elemento -> etichetta). */
		final Map<String, Map<Object, String>[]> collezioni = new LinkedHashMap<>();

		Voce(String entita, Object chiave) {
			this.entita = entita;
			this.chiave = chiave;
		}
	}

	/**
	 * Valore iniziale e finale di un campo: la rappresentazione da riportare e il valore originale
	 * su cui si fanno i confronti.
	 */
	static final class Campo {
		Object prima;
		Object dopo;
		Object primaOriginale;
		Object dopoOriginale;

		Campo(Object prima, Object primaOriginale, Object dopo, Object dopoOriginale) {
			this.prima = prima;
			this.primaOriginale = primaOriginale;
			this.dopo = dopo;
			this.dopoOriginale = dopoOriginale;
		}

		boolean isInvariato() {
			return Objects.deepEquals(this.primaOriginale, this.dopoOriginale);
		}
	}

	static boolean isTracciata(Object entita) {
		return entita != null && !ESCLUSE.contains(Hibernate.getClassLazy(entita));
	}

	void creazione(Object entita, Object id, Object[] stato, String[] proprieta, Tipi tipi) {
		Voce v = voce(entita, id);
		v.azione = CREAZIONE;
		descrivi(v, entita, stato, proprieta);
		for(int i = 0; i < proprieta.length; i++) {
			if(isCampo(proprieta[i], tipi, i) && stato[i] != null) {
				v.campi.put(proprieta[i], new Campo(null, null, valore(entita, proprieta[i], stato[i], tipi.isEntita(i)),
						originale(stato[i], tipi.isEntita(i))));
			}
		}
	}

	void modifica(Object entita, Object id, Object[] stato, Object[] precedente, String[] proprieta, Tipi tipi) {
		Voce v = voce(entita, id);
		if(v.azione == null) {
			v.azione = MODIFICA;
		}
		descrivi(v, entita, stato, proprieta);
		for(int i = 0; i < proprieta.length; i++) {
			if(!isCampo(proprieta[i], tipi, i)) {
				continue;
			}
			boolean riferimento = tipi.isEntita(i);
			Object primaOriginale = precedente != null ? originale(precedente[i], riferimento) : null;
			Object dopoOriginale = originale(stato[i], riferimento);
			Campo campo = v.campi.get(proprieta[i]);
			if(campo != null) {
				campo.dopo = valore(entita, proprieta[i], stato[i], riferimento);
				campo.dopoOriginale = dopoOriginale;
			} else if(!Objects.deepEquals(primaOriginale, dopoOriginale)) {
				Object prima = precedente != null ? valore(entita, proprieta[i], precedente[i], riferimento) : null;
				v.campi.put(proprieta[i], new Campo(prima, primaOriginale, valore(entita, proprieta[i], stato[i], riferimento), dopoOriginale));
			}
		}
	}

	void eliminazione(Object entita, Object id, Object[] stato, String[] proprieta, Tipi tipi) {
		Voce v = voce(entita, id);
		if(CREAZIONE.equals(v.azione)) {
			// creata ed eliminata nella stessa richiesta: nessuna modifica
			this.voci.remove(chiave(entita, id));
			return;
		}
		v.azione = ELIMINAZIONE;
		descrivi(v, entita, stato, proprieta);
		for(int i = 0; i < proprieta.length; i++) {
			if(isCampo(proprieta[i], tipi, i)) {
				Campo campo = v.campi.get(proprieta[i]);
				// prima: il valore all'inizio della richiesta, se il campo era gia` stato modificato
				Object prima = campo != null ? campo.prima : valore(entita, proprieta[i], stato[i], tipi.isEntita(i));
				Object primaOriginale = campo != null ? campo.primaOriginale : originale(stato[i], tipi.isEntita(i));
				if(prima != null) {
					v.campi.put(proprieta[i], new Campo(prima, primaOriginale, null, null));
				} else {
					v.campi.remove(proprieta[i]);
				}
			}
		}
	}

	/**
	 * Collezione cambiata (es. gruppi di un servizio).
	 *
	 * @param precedenti elementi prima della modifica (vuoto per una collezione nuova)
	 * @param attuali elementi dopo la modifica (vuoto per una collezione eliminata)
	 */
	@SuppressWarnings("unchecked")
	void collezione(Object proprietario, Object idProprietario, String proprieta, Collection<?> precedenti, Collection<?> attuali) {
		Map<Object, String> prima = elementi(precedenti);
		Map<Object, String> dopo = elementi(attuali);
		Map<Object, String> aggiunti = new LinkedHashMap<>(dopo);
		prima.keySet().forEach(aggiunti::remove);
		Map<Object, String> rimossi = new LinkedHashMap<>(prima);
		dopo.keySet().forEach(rimossi::remove);
		if(aggiunti.isEmpty() && rimossi.isEmpty()) {
			return;
		}
		Voce v = voce(proprietario, idProprietario);
		if(v.azione == null) {
			v.azione = MODIFICA;
		}
		if(v.id == null) {
			Object e = Hibernate.unproxy(proprietario);
			Object uuid = leggi(e, "id" + nomeEntita(e));
			v.id = uuid != null ? uuid.toString() : String.valueOf(idProprietario);
			v.descrizione = descrizione(p -> leggi(e, p));
		}
		Map<Object, String>[] cambi = v.collezioni.computeIfAbsent(proprieta, k -> new Map[] { new LinkedHashMap<>(), new LinkedHashMap<>() });
		aggiunti.forEach((k, e) -> { if(cambi[1].remove(k) == null) { cambi[0].put(k, e); } });
		rimossi.forEach((k, e) -> { if(cambi[0].remove(k) == null) { cambi[1].put(k, e); } });
	}

	/**
	 * Modifiche nette nell'ordine della prima modifica, al piu` {@link #MAX_MODIFICHE}.
	 *
	 * @param troncato riceve true se le modifiche erano di piu`
	 */
	List<Map<String, Object>> getModifiche(boolean[] troncato) {
		List<Voce> nette = new ArrayList<>(this.voci.values());
		eliminaRicreazioni(nette);
		Set<Object> createOEliminate = new LinkedHashSet<>();
		nette.stream().filter(v -> !MODIFICA.equals(v.azione)).forEach(v -> createOEliminate.add(v.chiave));

		List<Map<String, Object>> lst = new ArrayList<>();
		for(Voce v: nette) {
			Map<String, Object> m = toMappa(v, createOEliminate);
			if(m == null) {
				continue;
			}
			if(lst.size() == MAX_MODIFICHE) {
				troncato[0] = true;
				break;
			}
			lst.add(m);
		}
		return lst;
	}

	boolean isVuota() {
		return this.voci.isEmpty();
	}

	private Map<String, Object> toMappa(Voce v, Set<Object> createOEliminate) {
		List<Map<String, Object>> campi = new ArrayList<>();
		v.campi.forEach((nome, campo) -> {
			if(MODIFICA.equals(v.azione) && campo.isInvariato()) {
				return; // tornato al valore iniziale
			}
			Map<String, Object> c = new LinkedHashMap<>();
			c.put("campo", toSnakeCase(nome));
			putSeValorizzato(c, "prima", campo.prima);
			putSeValorizzato(c, "dopo", campo.dopo);
			campi.add(c);
		});
		v.collezioni.forEach((nome, cambi) -> {
			// gli elementi creati o eliminati dalla richiesta compaiono gia` come entita`
			List<String> aggiunti = cambi[0].entrySet().stream().filter(e -> !createOEliminate.contains(e.getKey())).map(Map.Entry::getValue).toList();
			List<String> rimossi = cambi[1].entrySet().stream().filter(e -> !createOEliminate.contains(e.getKey())).map(Map.Entry::getValue).toList();
			if(aggiunti.isEmpty() && rimossi.isEmpty()) {
				return;
			}
			Map<String, Object> c = new LinkedHashMap<>();
			c.put("campo", toSnakeCase(nome));
			putSeValorizzato(c, "aggiunti", aggiunti);
			putSeValorizzato(c, "rimossi", rimossi);
			campi.add(c);
		});
		if(MODIFICA.equals(v.azione) && campi.isEmpty()) {
			return null;
		}
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("entita", v.entita);
		putSeValorizzato(m, "id", v.id);
		putSeValorizzato(m, "descrizione", v.descrizione);
		m.put("azione", v.azione);
		putSeValorizzato(m, "campi", campi);
		return m;
	}

	/**
	 * Un'entita` eliminata e ricreata con gli stessi valori (es. le estensioni di un'API riscritte a
	 * ogni salvataggio) non e` una modifica: la coppia viene tolta.
	 */
	private static void eliminaRicreazioni(List<Voce> voci) {
		Map<Voce, Boolean> annullate = new IdentityHashMap<>();
		for(Voce creata: voci) {
			if(!CREAZIONE.equals(creata.azione)) {
				continue;
			}
			for(Voce eliminata: voci) {
				if(ELIMINAZIONE.equals(eliminata.azione) && !annullate.containsKey(eliminata)
						&& creata.entita.equals(eliminata.entita) && stessiValori(creata, eliminata)) {
					annullate.put(creata, true);
					annullate.put(eliminata, true);
					break;
				}
			}
		}
		voci.removeIf(annullate::containsKey);
	}

	private static boolean stessiValori(Voce creata, Voce eliminata) {
		if(!creata.campi.keySet().equals(eliminata.campi.keySet())) {
			return false;
		}
		return creata.campi.entrySet().stream()
				.allMatch(e -> Objects.deepEquals(e.getValue().dopoOriginale, eliminata.campi.get(e.getKey()).primaOriginale));
	}

	private Voce voce(Object entita, Object id) {
		return this.voci.computeIfAbsent(chiave(entita, id), k -> new Voce(toSnakeCase(nomeEntita(entita)), k));
	}

	private static String chiave(Object entita, Object id) {
		Class<?> classe = Hibernate.getClassLazy(entita);
		return classe.getName() + "#" + (id != null ? id : "@" + System.identityHashCode(Hibernate.unproxy(entita)));
	}

	/** Identificativo (uuid se l'entita` ne ha uno) e nome dell'entita`, dallo stato passato da Hibernate. */
	private static void descrivi(Voce v, Object entita, Object[] stato, String[] proprieta) {
		Map<String, Object> valori = new LinkedHashMap<>();
		for(int i = 0; i < proprieta.length; i++) {
			valori.put(proprieta[i], stato[i]);
		}
		String uuid = "id" + nomeEntita(entita);
		Object id = valori.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(uuid) && e.getValue() instanceof String)
				.map(Map.Entry::getValue).findFirst().orElse(null);
		if(id != null) {
			v.id = id.toString();
		} else if(v.id == null) {
			Object interno = idInterno(entita);
			v.id = interno != null ? interno.toString() : null;
		}
		String descrizione = descrizione(valori::get);
		if(descrizione != null) {
			v.descrizione = descrizione;
		}
	}

	/** Nome di un'entita`: nome (con versione o cognome), nome del file, oggetto, titolo o identificativo logico. */
	private static String descrizione(java.util.function.Function<String, Object> valore) {
		for(String p: PROPRIETA_NOME) {
			Object nome = valore.apply(p);
			if(nome instanceof String s && !s.isBlank()) {
				if("nome".equals(p)) {
					Object versione = valore.apply("versione");
					if(versione instanceof String || versione instanceof Number) {
						return s + " v" + versione;
					}
					if(valore.apply("cognome") instanceof String cognome) {
						return s + " " + cognome;
					}
				}
				return s;
			}
		}
		return null;
	}

	/**
	 * Valore di un campo da riportare: testo, numero o booleano; un'entita` collegata e` riportata
	 * con il suo nome (o identificativo), un testo salvato come byte come testo, un contenuto binario
	 * o un file con {@link #contenutoFile(byte[]) dimensione e digest SHA-256}, un dato riservato
	 * mascherato.
	 */
	private static Object valore(Object entita, String proprieta, Object valore, boolean riferimento) {
		if(valore == null) {
			return null;
		}
		if(RISERVATO.matcher(proprieta).matches() || ("valore".equals(proprieta) && isProprietaRiservata(entita))) {
			return MASCHERATO;
		}
		if(riferimento) {
			return etichetta(valore);
		}
		if(valore instanceof byte[] b) {
			// testo salvato come byte (es. descrizione dell'API, risorse dei profili) o contenuto binario
			String testo = CONTENUTI_FILE.contains(Hibernate.getClassLazy(entita).getName() + "." + proprieta) ? null : testo(b);
			return testo != null ? tronca(testo) : contenutoFile(b);
		}
		if(valore instanceof Blob blob) {
			try {
				Map<String, Object> m = new LinkedHashMap<>();
				m.put(DIMENSIONE, blob.length());
				return m;
			} catch(Exception e) {
				return "[contenuto binario]";
			}
		}
		if(valore instanceof Number || valore instanceof Boolean) {
			return valore;
		}
		if(valore instanceof Enum<?> e) {
			return e.name();
		}
		if(valore instanceof Date d) {
			return d.toInstant().toString();
		}
		if(valore instanceof TemporalAccessor) {
			return valore.toString();
		}
		return tronca(valore.toString());
	}

	/**
	 * Valore originale di un campo, per i confronti: per un'entita` collegata il suo identificativo
	 * (proxy ed entita` caricata coincidono), o l'entita` stessa se non ancora salvata.
	 */
	private static Object originale(Object valore, boolean riferimento) {
		if(!riferimento || valore == null) {
			return valore;
		}
		Object id = idInterno(valore);
		return id != null ? id : Hibernate.unproxy(valore);
	}

	/** Contenuto come testo se e` UTF-8 valido senza caratteri di controllo (a parte tab e a capo), altrimenti nullo. */
	static String testo(byte[] contenuto) {
		String testo;
		try {
			testo = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(contenuto)).toString();
		} catch(CharacterCodingException e) {
			return null;
		}
		boolean controllo = testo.chars().anyMatch(c -> (c < 0x20 && c != '\t' && c != '\n' && c != '\r') || c == 0x7F);
		return controllo ? null : testo;
	}

	/**
	 * Rappresentazione di un contenuto binario o di un file al posto del contenuto stesso:
	 * {@code {"dimensione": <byte>, "sha256": "<hex minuscolo>"}}. Il digest identifica il file
	 * senza riportarlo e si verifica con gli strumenti standard (es. sha256sum).
	 */
	static Map<String, Object> contenutoFile(byte[] contenuto) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put(DIMENSIONE, (long) contenuto.length);
		m.put(SHA256, sha256(contenuto));
		return m;
	}

	/** Digest SHA-256 di un contenuto in esadecimale minuscolo. */
	static String sha256(byte[] contenuto) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenuto));
		} catch(NoSuchAlgorithmException e) {
			// SHA-256 e` obbligatorio in ogni JVM
			throw new IllegalStateException(e);
		}
	}

	/** Estensioni nome/valore (es. password di un client HTTP basic): il valore va mascherato. */
	private static boolean isProprietaRiservata(Object entita) {
		Object nome = leggi(entita, "nome");
		return nome instanceof String s && RISERVATO.matcher(s).matches();
	}

	static String tronca(String s) {
		return s.length() > MAX_LUNGHEZZA_TESTO ? s.substring(0, MAX_LUNGHEZZA_TESTO) + "... [troncato]" : s;
	}

	/** Elementi di una collezione: chiave (classe e id per le entita`, valore altrimenti) -> etichetta. */
	private static Map<Object, String> elementi(Collection<?> elementi) {
		Map<Object, String> m = new LinkedHashMap<>();
		if(elementi == null) {
			return m;
		}
		for(Iterator<?> it = elementi.iterator(); it.hasNext();) {
			Object e = it.next();
			if(e == null || !isTracciata(e)) {
				continue;
			}
			if(isEntita(e)) {
				m.put(chiave(e, idInterno(e)), etichetta(e));
			} else {
				m.put(e, tronca(String.valueOf(e)));
			}
		}
		return m;
	}

	/** Etichetta di un'entita` collegata: il suo nome o, se non ne ha o non e` caricata, l'identificativo. */
	static String etichetta(Object entita) {
		if(!Hibernate.isInitialized(entita)) {
			return nomeEntita(entita) + " #" + idInterno(entita);
		}
		Object e = Hibernate.unproxy(entita);
		String descrizione = descrizione(p -> leggi(e, p));
		if(descrizione != null) {
			return descrizione;
		}
		Object uuid = leggi(e, "id" + nomeEntita(e));
		return uuid != null ? uuid.toString() : nomeEntita(e) + " #" + idInterno(e);
	}

	private static boolean isEntita(Object o) {
		return o instanceof HibernateProxy || Hibernate.getClassLazy(o).isAnnotationPresent(jakarta.persistence.Entity.class);
	}

	private static Object idInterno(Object entita) {
		if(entita instanceof HibernateProxy proxy) {
			return proxy.getHibernateLazyInitializer().getIdentifier();
		}
		return leggi(entita, "id");
	}

	/** Nome dell'entita` senza il suffisso Entity (es. ServizioEntity -> Servizio). */
	static String nomeEntita(Object entita) {
		String nome = Hibernate.getClassLazy(entita).getSimpleName();
		return nome.endsWith("Entity") ? nome.substring(0, nome.length() - "Entity".length()) : nome;
	}

	/** Proprieta` semplice letta con il getter, nulla se l'entita` non la prevede. */
	private static Object leggi(Object entita, String proprieta) {
		Class<?> classe = entita.getClass();
		Optional<Method> getter = GETTER.computeIfAbsent(classe.getName() + "." + proprieta, k -> trovaGetter(classe, proprieta));
		if(getter.isEmpty()) {
			return null;
		}
		try {
			return getter.get().invoke(entita);
		} catch(Exception e) {
			return null;
		}
	}

	private static Optional<Method> trovaGetter(Class<?> classe, String proprieta) {
		String suffisso = Character.toUpperCase(proprieta.charAt(0)) + proprieta.substring(1);
		for(String prefisso: List.of("get", "is")) {
			try {
				Method m = classe.getMethod(prefisso + suffisso);
				if(m.getParameterCount() == 0) {
					return Optional.of(m);
				}
			} catch(NoSuchMethodException e) {
				// proprieta` non prevista
			}
		}
		return Optional.empty();
	}

	private static boolean isCampo(String proprieta, Tipi tipi, int i) {
		return !tipi.isCollezione(i) && !CAMPI_ESCLUSI.contains(proprieta);
	}

	/** camelCase -> snake_case, senza underscore iniziali (es. _package -> package). */
	static String toSnakeCase(String nome) {
		String s = nome.replaceAll("^_+", "");
		return s.replaceAll("([a-z0-9])([A-Z])", "$1_$2").replaceAll("([A-Z])([A-Z][a-z])", "$1_$2").toLowerCase();
	}

	private static void putSeValorizzato(Map<String, Object> m, String chiave, Object valore) {
		if(valore == null || (valore instanceof Collection<?> c && c.isEmpty())) {
			return;
		}
		m.put(chiave, valore);
	}

	/** Natura dei campi di un'entita`, dai tipi di Hibernate. */
	interface Tipi {
		boolean isCollezione(int i);
		boolean isEntita(int i);
	}
}
