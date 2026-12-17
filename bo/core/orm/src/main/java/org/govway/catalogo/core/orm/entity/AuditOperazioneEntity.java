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
package org.govway.catalogo.core.orm.entity;

import java.util.Date;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Registro di audit delle operazioni (Issue 411): chi ha fatto cosa, quando, con quale ruolo e
 * con quale esito.
 *
 * Le righe sono una fotografia al momento dell'operazione: non hanno chiavi esterne verso utenti,
 * organizzazioni, servizi o adesioni, cosi` restano consultabili anche dopo la cancellazione delle
 * entita` a cui si riferiscono (la cancellazione di un'adesione o di un servizio elimina in cascata
 * il suo storico). Gli identificativi sono quelli pubblici (UUID) delle entita`.
 *
 * Non va confuso con l'audit ModI/PDND delle transazioni GovWay esposto dal monitoraggio (Issue 404).
 */
@Getter
@Setter
@ToString
@Entity
@Table(name = "audit_operazioni", indexes = {
		@Index(name = "idx_audit_operazioni_data", columnList = "data"),
		@Index(name = "idx_audit_operazioni_utente", columnList = "id_utente"),
		@Index(name = "idx_audit_operazioni_risorsa", columnList = "tipo_risorsa,id_risorsa"),
		@Index(name = "idx_audit_operazioni_servizio", columnList = "id_servizio"),
		@Index(name = "idx_audit_operazioni_adesione", columnList = "id_adesione"),
		@Index(name = "idx_audit_operazioni_org", columnList = "id_organizzazione"),
		@Index(name = "idx_audit_operazioni_org_erog", columnList = "id_organizzazione_erogatrice"),
		@Index(name = "idx_audit_operazioni_org_ader", columnList = "id_organizzazione_aderente")
})
public class AuditOperazioneEntity {

	/** Canale su cui e` avvenuta l'operazione. */
	public enum AMBITO {
		/** API del catalogo (/api/v1). */
		CATALOGO,
		/** Operazioni verso la PDND (/pdnd/v1 o letture PDND fatte dalle API del catalogo). */
		PDND,
		/** Transazioni, statistiche e verifiche lette da GovWay (/monitor/v1). */
		MONITORAGGIO,
		/** Configurazione di GovWay eseguita dal batch. */
		CONFIGURAZIONE_GOVWAY
	}

	public enum TIPO_OPERAZIONE { LETTURA, SCRITTURA }

	public enum ESITO { OK, KO }

	@Id
	@Column(name = "id")
	@GeneratedValue(generator = "seq_audit_operazioni", strategy = GenerationType.SEQUENCE)
	@SequenceGenerator(name = "seq_audit_operazioni", sequenceName = "seq_audit_operazioni", allocationSize = 1)
	private Long id;

	@Column(name = "id_operazione", nullable = false, unique = true)
	private String idOperazione;

	@Column(name = "data", nullable = false)
	private Date data;

	/** Durata dell'operazione in millisecondi. */
	@Column(name = "durata")
	private Long durata;

	@Enumerated(EnumType.STRING)
	@Column(name = "origine", nullable = false)
	private OrigineOperazione origine;

	@Enumerated(EnumType.STRING)
	@Column(name = "ambito", nullable = false)
	private AMBITO ambito;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_operazione", nullable = false)
	private TIPO_OPERAZIONE tipoOperazione;

	/** Operazione eseguita: operationId dell'API invocata, oppure l'operazione del batch. */
	@Column(name = "operazione", nullable = false)
	private String operazione;

	@Column(name = "metodo_http")
	private String metodoHttp;

	@Column(name = "path", length = 4000)
	private String path;

	/** Query string della richiesta come ricevuta, con i valori dei parametri riservati mascherati. */
	@Column(name = "query", length = 4000)
	private String query;

	@Column(name = "ambiente")
	private String ambiente;

	// ---- risorsa -------------------------------------------------------------------------

	/** Tipo della risorsa indicata dalla richiesta (es. adesioni, servizi, agreements). */
	@Column(name = "tipo_risorsa")
	private String tipoRisorsa;

	@Column(name = "id_risorsa")
	private String idRisorsa;

	/**
	 * Nome della risorsa al momento dell'operazione: della risorsa indicata da tipo e id (es. nome e
	 * versione del servizio, dell'API, nome del dominio) o, per PDND e monitoraggio, dell'API coinvolta.
	 */
	@Column(name = "descrizione_risorsa", length = 1024)
	private String descrizioneRisorsa;

	/** Servizio coinvolto (anche per le operazioni sulle sue API e sulle sue adesioni). */
	@Column(name = "id_servizio")
	private String idServizio;

	@Column(name = "id_adesione")
	private String idAdesione;

	/** API coinvolta: API modificata, API dell'e-service PDND o API indicata nei filtri del monitoraggio. */
	@Column(name = "id_api")
	private String idApi;

	/** Organizzazione erogatrice del servizio coinvolto. */
	@Column(name = "id_organizzazione_erogatrice")
	private String idOrganizzazioneErogatrice;

	/** Organizzazione aderente dell'adesione coinvolta. */
	@Column(name = "id_organizzazione_aderente")
	private String idOrganizzazioneAderente;

	// ---- chi ---------------------------------------------------------------------------

	/** Utente che ha eseguito l'operazione o, per il batch, per conto del quale e` stata eseguita. */
	@Column(name = "id_utente")
	private String idUtente;

	@Column(name = "principal")
	private String principal;

	/** Ruolo globale dell'utente (es. AMMINISTRATORE). */
	@Column(name = "ruolo")
	private String ruolo;

	@Column(name = "ruolo_pdnd")
	private String ruoloPdnd;

	/** Organizzazione di sessione (header X-Organization-Context o unica organizzazione dell'utente). */
	@Column(name = "id_organizzazione")
	private String idOrganizzazione;

	@Column(name = "nome_organizzazione")
	private String nomeOrganizzazione;

	@Column(name = "ruolo_organizzazione")
	private String ruoloOrganizzazione;

	/** Ruoli dell'utente sul servizio o sull'adesione coinvolti, separati da virgola (es. gestore,referente). */
	@Column(name = "ruoli_risorsa", length = 1024)
	private String ruoliRisorsa;

	// ---- autenticazione (il token non viene mai salvato) --------------------------------

	@Column(name = "modalita_autenticazione")
	private String modalitaAutenticazione;

	@Column(name = "token_issuer", length = 1024)
	private String tokenIssuer;

	@Column(name = "token_subject")
	private String tokenSubject;

	/** Identificativo del token (claim jti). */
	@Column(name = "token_id")
	private String tokenId;

	/** Client a cui e` stato rilasciato il token (claim azp). */
	@Column(name = "token_client")
	private String tokenClient;

	// ---- esito -------------------------------------------------------------------------

	@Enumerated(EnumType.STRING)
	@Column(name = "esito", nullable = false)
	private ESITO esito;

	@Column(name = "stato_http")
	private Integer statoHttp;

	/** Codice dell'errore (ErrorCode del catalogo o esito del batch). */
	@Column(name = "codice_errore")
	private String codiceErrore;

	/** Dettaglio sintetico in JSON (es. cambi di stato, quote prima/dopo, operazioni PDND invocate). */
	@JdbcTypeCode(SqlTypes.LONG32VARCHAR)
	@Column(name = "dettaglio")
	private String dettaglio;

	/**
	 * Contenuti dell'operazione in JSON, secondo la modalita` di analisi configurata
	 * (audit.analisi_contenuti): le modifiche applicate al database (diff) o il payload della
	 * richiesta (payload). La modalita` e` riportata nel JSON stesso; nullo se l'analisi e`
	 * disabilitata o non c'e` nulla da riportare.
	 */
	@JdbcTypeCode(SqlTypes.LONG32VARCHAR)
	@Column(name = "contenuti")
	private String contenuti;
}
