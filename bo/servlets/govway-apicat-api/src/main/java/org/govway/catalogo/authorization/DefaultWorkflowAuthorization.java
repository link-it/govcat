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
package org.govway.catalogo.authorization;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.govway.catalogo.exception.InternalException;
import org.govway.catalogo.exception.NotAuthorizedException;
import org.govway.catalogo.exception.BadRequestException;
import org.govway.catalogo.exception.ErrorCode;
import org.govway.catalogo.servlets.model.Campo;
import org.govway.catalogo.servlets.model.ConfigurazioneCambioStato;
import org.govway.catalogo.servlets.model.ConfigurazioneClasseDato;
import org.govway.catalogo.servlets.model.ConfigurazioneRuolo;
import org.govway.catalogo.servlets.model.ConfigurazioneStato;
import org.govway.catalogo.servlets.model.ConfigurazioneWorkflow;
import org.govway.catalogo.servlets.model.EntitaComplessaError;
import org.govway.catalogo.servlets.model.Grant;
import org.govway.catalogo.servlets.model.GrantType;
import org.govway.catalogo.servlets.model.Ruolo;
import org.govway.catalogo.servlets.model.Sottotipo;
import org.govway.catalogo.servlets.model.ConfigurazioneDatoSempreModificabile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class DefaultWorkflowAuthorization<CREATE,UPDATE,ENTITY> extends DefaultAuthorization<CREATE, UPDATE, ENTITY> implements IWorkflowAuthorization<CREATE,UPDATE,ENTITY> {

	private Logger logger = LoggerFactory.getLogger(DefaultWorkflowAuthorization.class);
	
	public DefaultWorkflowAuthorization(EntitaEnum entita) {
		super(entita);
	}
	
	@Override
	public void authorizeCambioStato(ENTITY entity, String statoFinale) {
		
		ConfigurazioneWorkflow workflow = getWorkflow(entity);
		String statoIniziale = getStato(entity);
		if(!workflow.getStati().contains(statoFinale)) {
			throw new NotAuthorizedException(ErrorCode.AUT_403);
		}
		if(!workflow.getStati().contains(statoIniziale)) {
			throw new NotAuthorizedException(ErrorCode.AUT_403);
		}
		

		if(workflow.getStatoArchiviato()!=null && workflow.getStatoArchiviato().equals(statoFinale)) {
			// lo stato archiviato è per definizione raggiungibile da tutti gli stati del workflow
			return;
		} else if(workflow.getStatoArchiviato()!=null && workflow.getStatoArchiviato().equals(statoIniziale)) {
			// dallo stato archiviato si può tornare solo allo stato precedente
			String statoPrecedente = getStatoPrecedente(entity);
			if(!statoFinale.equals(statoPrecedente)) {
				throw new BadRequestException(ErrorCode.WFL_400_TRANSITION,
						Map.of("statoAttuale", statoIniziale, "statoDesiderato", statoFinale));
			}
		} else {

			List<ConfigurazioneCambioStato> lstStatoPartenza = workflow.getCambiStato().stream()
					.filter(cs -> cs.getStatoAttuale().equals(statoIniziale)).collect(Collectors.toList());

			if(lstStatoPartenza.isEmpty()) {
				throw new NotAuthorizedException(ErrorCode.AUT_403);
			}

			List<ConfigurazioneStato> lstStatiArrivo = new ArrayList<>();
			// Profili che hanno fatto scartare una transizione altrimenti valida: servono solo
			// a distinguere l'errore restituito quando non resta alcuno stato di arrivo
			Set<String> profiliNonAbilitati = new TreeSet<>();
			for(ConfigurazioneCambioStato confCambioStato: lstStatoPartenza) {
				addStato(entity, confCambioStato.getStatoSuccessivo(), statoFinale, lstStatiArrivo, profiliNonAbilitati);
				addStato(entity, confCambioStato.getStatoPrecedente(), statoFinale,  lstStatiArrivo, profiliNonAbilitati);

				for(ConfigurazioneStato ulteriore: confCambioStato.getStatiUlteriori()) {
					addStato(entity, ulteriore, statoFinale, lstStatiArrivo, profiliNonAbilitati);
				}
			}

			if(lstStatiArrivo.isEmpty()) {
				if(!profiliNonAbilitati.isEmpty()) {
					throw new BadRequestException(ErrorCode.WFL_400_PROFILO,
							Map.of("statoAttuale", statoIniziale, "statoDesiderato", statoFinale,
									"profili", String.join(", ", profiliNonAbilitati)));
				}
				throw new BadRequestException(ErrorCode.WFL_400_TRANSITION,
						Map.of("statoAttuale", statoIniziale, "statoDesiderato", statoFinale));
			}


		}
		
	}
	
	public void authorizeUtenteCambioStato(ENTITY entity, String statoIniziale, String statoFinale) {

		this.checkPermessiUtente(entity, statoIniziale, statoFinale, true);
		this.checkCampiObbligatori(entity, statoFinale);
	}
	
	@Override
	public void authorizeModifica(ENTITY entity, List<ConfigurazioneClasseDato> classiDato) {
		
		this.logger.debug("authorizeModifica: " + entity.getClass() + " classiDato: " + classiDato + " ...");
		this.logger.debug("Check Campi Obbligatori");
		this.checkCampiObbligatori(entity, this.getStato(entity));
		this.logger.debug("Check Campi Non Modificabili");
		this.checkCampiNonModificabili(entity, classiDato);
		this.logger.debug("authorizeModifica: " + entity.getClass() + " classiDato: " + classiDato + " OK");
		
	}

	/**
	 * Verifica solo che l'utente possa modificare le classi di dato indicate nello stato corrente
	 * (grant per ruolo), senza i controlli sui campi obbligatori: consente di autorizzare la
	 * richiesta prima di validarne il contenuto.
	 */
	public void authorizeModificaDati(ENTITY entity, List<ConfigurazioneClasseDato> classiDato) {
		this.checkCampiNonModificabili(entity, classiDato);
	}

	private void addStato(ENTITY entity, ConfigurazioneStato stato, String statoFinale,
			List<ConfigurazioneStato> lstStati, Set<String> profiliNonAbilitati) {
		if(stato != null && stato.getNome().equals(statoFinale)) {
			List<String> nonAbilitati = getProfiliNonAbilitati(entity, stato);
			if(nonAbilitati.isEmpty()) {
				lstStati.add(stato);
			} else {
				this.logger.debug("Transizione verso lo stato {} scartata: profili non abilitati {}", statoFinale, nonAbilitati);
				profiliNonAbilitati.addAll(nonAbilitati);
			}
		}
	}

	/**
	 * Restituisce i profili che impediscono la transizione verso lo stato indicato, ovvero i
	 * profili richiesti dall'entita' che non compaiono nella lista {@code profili} dello stato
	 * di arrivo. Una lista vuota significa che la transizione e' abilitata.
	 *
	 * L'implementazione di default non applica alcun vincolo sui profili: le sottoclassi che
	 * gestiscono un'entita' con dei profili associati possono ridefinire il metodo.
	 *
	 * @param entity entita' di cui si sta valutando il cambio stato
	 * @param stato configurazione dello stato di arrivo della transizione
	 * @return i profili non abilitati, lista vuota se la transizione e' consentita
	 */
	protected List<String> getProfiliNonAbilitati(ENTITY entity, ConfigurazioneStato stato) {
		return List.of();
	}
	
	public void checkCampiObbligatori(ENTITY entity, String stato) {
		
		ConfigurazioneWorkflow workflow = getWorkflow(entity);
		
		if(stato.equals(workflow.getStatoArchiviato())) {
			return;
		}
		
		ConfigurazioneCambioStato configurazioneStato = getStato(entity, stato);
		checkCampiObbligatori(configurazioneStato.getDatiObbligatori(), entity, stato);
		
	}
	
	private void checkPermessiUtente(ENTITY entity, String statoIniziale, String statoFinale, boolean cambioStato) {
		
		Grant grant = this.getGrant(entity);
		ConfigurazioneWorkflow workflow = getWorkflow(entity);
		if(this.coreAuthorization.isAdmin()) {
			this.logger.debug("Utente admin");
			return;
		}
		
		this.logger.debug("Grant: " + grant);
		this.logger.debug("Stato iniziale: " + statoIniziale);
		this.logger.debug("Stato finale: " + statoFinale);
		
		String errore = cambioStato ? "transitare nello stato": "operare nello stato";
		String erroreGrant = grant.getRuoli().isEmpty() ? "": " con grant "+grant.getRuoli();
		
		String stato = cambioStato ? statoFinale: statoIniziale;
		
		List<ConfigurazioneCambioStato> cambiStato = workflow.getCambiStato().stream()
		.filter(c -> c.getStatoAttuale().equals(statoIniziale)).collect(Collectors.toList());
		
		for(ConfigurazioneCambioStato c: cambiStato) {
			if(c.getStatoSuccessivo() != null && c.getStatoSuccessivo().getNome().equals(stato) && compatibile(c.getStatoSuccessivo().getRuoliAbilitati(), grant, cambioStato)) {
				return;
			}
			if(c.getStatoPrecedente() != null && c.getStatoPrecedente().getNome().equals(stato)  && compatibile(c.getStatoPrecedente().getRuoliAbilitati(), grant, cambioStato)) {
				return;
			}
			if(c.getStatiUlteriori() != null && !c.getStatiUlteriori().isEmpty()) {
				for(ConfigurazioneStato ulteriore: c.getStatiUlteriori()) {
					if(ulteriore.getNome().equals(stato) && compatibile(ulteriore.getRuoliAbilitati(), grant, cambioStato)) {
						return;
					}
				}
			}
			if(workflow.getStatoArchiviato() != null && workflow.getStatoArchiviato().equals(stato)) {
				if(c.getRuoliAbilitatiStatoArchiviato() != null && !c.getRuoliAbilitatiStatoArchiviato().isEmpty()) {
					if(compatibile(c.getRuoliAbilitatiStatoArchiviato(), grant, cambioStato)) {
						return;
					}
				}
			}
		}
		
		throw new NotAuthorizedException(ErrorCode.AUT_403);

		
	}
	
	private boolean compatibile(List<ConfigurazioneRuolo> ruoliAbilitati, Grant grant, boolean cambioStato) {

		List<Boolean> lstPermessi = new ArrayList<>();
		
		if(grant.getRuoli().contains(Ruolo.REFERENTE_SUPERIORE)) {
			lstPermessi.add(ruoliAbilitati.contains(ConfigurazioneRuolo.REFERENTE_SUPERIORE));
		}

		if(grant.getRuoli().contains(Ruolo.REFERENTE)) {
			lstPermessi.add(ruoliAbilitati.contains(ConfigurazioneRuolo.REFERENTE));			
		}
		
		if(!cambioStato) {
			if(grant.getRuoli().contains(Ruolo.REFERENTE_TECNICO_SUPERIORE)) {
				lstPermessi.add(ruoliAbilitati.contains(ConfigurazioneRuolo.REFERENTE_SUPERIORE));
			}

			if(grant.getRuoli().contains(Ruolo.REFERENTE_TECNICO)) {
				lstPermessi.add(ruoliAbilitati.contains(ConfigurazioneRuolo.REFERENTE));
			}
			
		}

		if(grant.getRuoli().contains(Ruolo.RICHIEDENTE)) {
			lstPermessi.add(ruoliAbilitati.contains(ConfigurazioneRuolo.RICHIEDENTE));			
		}
		
		if(lstPermessi.size() > 0) {
			boolean compatibile = false;
			for(Boolean permesso: lstPermessi) {
				compatibile = compatibile || permesso;
			}
			return compatibile;
		}
		return false;
		
	}

	private void checkCampiNonModificabili(ENTITY entity, List<ConfigurazioneClasseDato> classiDato) {
		
		if(this.coreAuthorization.isAdmin()) {
			return;
		}

		String stato = getStato(entity);
		ConfigurazioneWorkflow workflow = getWorkflow(entity);
		if(stato.equals(workflow.getStatoArchiviato())) {
			return;
		}
		
		checkCampiNonModificabili(entity, classiDato, stato);
		
	}

	private ConfigurazioneCambioStato getStato(ENTITY entity, String stato) {
		
		ConfigurazioneWorkflow workflow = getWorkflow(entity);		
		String statoPartenza;
		if(workflow.getStatoArchiviato()!=null && workflow.getStatoArchiviato().equals(stato)) {
			statoPartenza = getStatoPrecedente(entity);
		} else {
			statoPartenza = stato;
		}
		List<ConfigurazioneCambioStato> lstStatoPartenza = workflow.getCambiStato().stream()
				.filter(cs -> cs.getStatoAttuale().equals(statoPartenza)).collect(Collectors.toList());

		if(lstStatoPartenza.size() != 1) {
			throw new InternalException(ErrorCode.SYS_500_CONFIG);
		}
		
		ConfigurazioneCambioStato statoSuccessivo = lstStatoPartenza.get(0);
		return statoSuccessivo;
	}

	protected void checkCampiNonModificabili(ENTITY entity, List<ConfigurazioneClasseDato> datiModificati, String stato) {
		List<String> lst = new ArrayList<>();
		
		Grant grant = getGrant(entity);
		
		this.logger.info("Stato: " + stato);
		this.logger.info("Grant: " + grant);
		this.logger.info("Dati modificati: " + datiModificati);
		
		for(ConfigurazioneClasseDato datoModificato: datiModificati) {
			if(!canModify(grant, datoModificato)) {
				lst.add(datoModificato.toString());
			}
		}

		if(!lst.isEmpty()) {
			// Il grant dipende dai ruoli dell'utente nello stato corrente: e` un diniego di autorizzazione (403)
			throw new NotAuthorizedException(ErrorCode.WFL_403_DATA_NOT_MODIFIABLE, Map.of("dati", String.join(", ", lst)));
		}
	}

	private boolean canModify(Grant grant, ConfigurazioneClasseDato datoModificato) {
		GrantType gt = null;
		switch(datoModificato) {
		case COLLAUDO:
		case COLLAUDO_PDND:
		case COLLAUDO_CONFIGURATO: gt = grant.getCollaudo();
			break;
		case GENERICO: gt = grant.getGenerico();
		break;
		case IDENTIFICATIVO: gt = grant.getIdentificativo();
		break;
		case PRODUZIONE:
		case PRODUZIONE_PDND:
		case PRODUZIONE_CONFIGURATO:  gt = grant.getProduzione();
		break;
		case REFERENTI:  gt = grant.getReferenti();
		break;
		case SPECIFICA:  gt = grant.getSpecifica();
		break;
		case API:  gt = grant.getApi();
		break;
		case COMUNICAZIONI:  gt = grant.getComunicazioni();
		break;
		}

		if(gt==null) {
			return false;
		} else {
			return gt.equals(GrantType.SCRITTURA);
		}
	}

	protected GrantType getGrantType(ConfigurazioneClasseDato classe, List<Ruolo> lst, ENTITY entity) {

		if(lst.size()  == 0) {
			return GrantType.NESSUNO;
		}

		if(lst.contains(Ruolo.GESTORE)) {
			return GrantType.SCRITTURA;
		}

		// Verifica se il dato è sempre modificabile per i ruoli dell'utente
		if(isDatoSempreModificabile(classe, lst)) {
			return GrantType.SCRITTURA;
		}

		ConfigurazioneCambioStato stato = this.getStato(entity, this.getStatoEquivalente(classe, entity));

		if(classe.equals(ConfigurazioneClasseDato.COMUNICAZIONI)) {
			// Le comunicazioni non seguono l'avanzamento del workflow: chi ha un ruolo sull'entita' puo'
			// comunicare in ogni stato, compresi quelli senza stato successivo. Restano bloccabili per
			// stato tramite i dati non modificabili.
			return stato.getDatiNonModificabili() != null && stato.getDatiNonModificabili().contains(classe) ?
					GrantType.LETTURA : GrantType.SCRITTURA;
		}

		boolean isRuoloAbilitato = false;

		List<ConfigurazioneRuolo> lstConfRuoli = lst.stream()
					.map(DefaultWorkflowAuthorization::toConfigurazioneRuolo)
					.collect(Collectors.toList());

		if(stato.getStatoSuccessivo() != null) {
			for(ConfigurazioneRuolo r: stato.getStatoSuccessivo().getRuoliAbilitati()) {
				if(lstConfRuoli.contains(r)) {
					isRuoloAbilitato = true;
				}
			}
		}

		if(stato.getDatiNonModificabili() != null && stato.getDatiNonModificabili().contains(classe) ||
				!isRuoloAbilitato) {
			return GrantType.LETTURA;
		} else {
			return GrantType.SCRITTURA;
		}

	}

	/**
	 * Ruolo della configurazione corrispondente a un ruolo dell'utente sull'entità: i ruoli tecnici valgono
	 * come i corrispondenti ruoli non tecnici.
	 */
	protected static ConfigurazioneRuolo toConfigurazioneRuolo(Ruolo r) {
		switch(r) {
		case GESTORE: return ConfigurazioneRuolo.GESTORE;
		case REFERENTE_TECNICO:
		case REFERENTE: return ConfigurazioneRuolo.REFERENTE;
		case REFERENTE_TECNICO_SUPERIORE:
		case REFERENTE_SUPERIORE: return ConfigurazioneRuolo.REFERENTE_SUPERIORE;
		case RICHIEDENTE: return ConfigurazioneRuolo.RICHIEDENTE;
		}
		return null;
	}

	/**
	 * Verifica se la classe di dato è configurata come sempre modificabile per almeno uno dei ruoli dell'utente.
	 * @param classe la classe di dato da verificare
	 * @param ruoliUtente i ruoli dell'utente sull'entità
	 * @return true se il dato è sempre modificabile per l'utente
	 */
	private boolean isDatoSempreModificabile(ConfigurazioneClasseDato classe, List<Ruolo> ruoliUtente) {
		List<ConfigurazioneDatoSempreModificabile> datiSempreModificabili = getDatiSempreModificabili();

		if(datiSempreModificabili == null || datiSempreModificabili.isEmpty()) {
			return false;
		}

		// Converti i ruoli dell'utente in ConfigurazioneRuolo
		List<ConfigurazioneRuolo> lstConfRuoli = ruoliUtente.stream()
				.map(DefaultWorkflowAuthorization::toConfigurazioneRuolo)
				.filter(r -> r != null)
				.collect(Collectors.toList());

		// Cerca se esiste una configurazione per questa classe di dato
		for(ConfigurazioneDatoSempreModificabile config : datiSempreModificabili) {
			if(config.getClasseDato().equals(classe)) {
				// Verifica se almeno uno dei ruoli dell'utente è nella lista dei ruoli abilitati
				if(config.getRuoli() != null) {
					for(ConfigurazioneRuolo ruoloAbilitato : config.getRuoli()) {
						if(lstConfRuoli.contains(ruoloAbilitato)) {
							return true;
						}
					}
				}
			}
		}

		return false;
	}

	protected abstract ConfigurazioneWorkflow getWorkflow(ENTITY entity);

	private String getStatoEquivalente(ConfigurazioneClasseDato classe, ENTITY entity) {
		
		String statoCorrente = getStato(entity);
		
		if(classe.equals(ConfigurazioneClasseDato.PRODUZIONE) && (statoCorrente.contains("collaudo"))) {
			return "bozza";
		} else {
			return statoCorrente;
		}
	}

	public Grant getGrant(ENTITY entity) {

		Grant grant = new Grant();

		List<Ruolo> lst = this.getRuoli(entity);
		grant.setRuoli(lst);

		grant.setIdentificativo(this.getGrantType(ConfigurazioneClasseDato.IDENTIFICATIVO, lst, entity));
		grant.setReferenti(this.getGrantType(ConfigurazioneClasseDato.REFERENTI, lst, entity));
		grant.setSpecifica(this.getGrantType(ConfigurazioneClasseDato.SPECIFICA, lst, entity));
		grant.setGenerico(this.getGrantType(ConfigurazioneClasseDato.GENERICO, lst, entity));
		grant.setCollaudo(this.getGrantType(ConfigurazioneClasseDato.COLLAUDO, lst, entity));
		grant.setProduzione(this.getGrantType(ConfigurazioneClasseDato.PRODUZIONE, lst, entity));
		grant.setApi(this.getGrantType(ConfigurazioneClasseDato.API, lst, entity));
		grant.setComunicazioni(this.getGrantType(ConfigurazioneClasseDato.COMUNICAZIONI, lst, entity));

		return grant;
	}
	
	protected void addCampi(String nomeCampo, EntitaComplessaError errore) {
		addCampi(nomeCampo, errore, false);
	}

	protected void addCampi(String nomeCampo, EntitaComplessaError errore, boolean custom) {
		Campo campo = new Campo();
		campo.setNomeCampo(nomeCampo);
		campo.setCustom(custom);
		errore.addCampiItem(campo);
	}

	protected EntitaComplessaError getErrore(Map<String, EntitaComplessaError> errori) {
		return getErrore(errori, null, new HashMap<>());
	}

	protected EntitaComplessaError getErrore(Map<String, EntitaComplessaError> errori, List<Sottotipo> sottotipo, Map<String, String> params) {
		String kParams = params.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" - "));
		String k = sottotipo != null ? sottotipo.stream().map(s -> s.getTipo() + " " + s.getIdentificativo()).collect(Collectors.joining(".")) + kParams: kParams;
		return errori.entrySet().stream()
				.filter(e -> e.getKey().equals(k))
				.map(e -> e.getValue())
				.findAny().orElseGet(() -> {
					EntitaComplessaError e = new EntitaComplessaError();
					e.setSottotipo(sottotipo);
					e.setParams(params);
					errori.put(kParams, e);
					return e;
				});
	}

	/**
	 * Indica se un gruppo di proprieta' custom e' visibile all'utente in sessione in base ai
	 * {@code ruoli_abilitati} del gruppo, con la stessa semantica applicata dal frontend: lista
	 * assente -> visibile a tutti; lista vuota -> nessun ruolo abilitato; altrimenti serve almeno
	 * un ruolo dell'utente sull'entita' in comune con la lista.
	 *
	 * Usato nel controllo dei campi obbligatori: le proprieta' required di un gruppo non visibile
	 * non vengono richieste all'utente, che non potrebbe compilarle. Restano obbligatorie per
	 * chiunque abbia un ruolo abilitato sul gruppo.
	 *
	 * @param ruoliAbilitati ruoli abilitati configurati sul gruppo
	 * @param entity entita' su cui calcolare i ruoli dell'utente in sessione
	 * @return true se il gruppo e' visibile all'utente
	 */
	protected boolean isGruppoProprietaCustomVisibile(List<Ruolo> ruoliAbilitati, ENTITY entity) {
		if(ruoliAbilitati == null) {
			return true;
		}
		if(ruoliAbilitati.isEmpty()) {
			return false;
		}
		return this.getRuoli(entity).stream().anyMatch(ruoliAbilitati::contains);
	}

	/**
	 * Un gruppo di proprieta' custom e' scrivibile solo da chi lo vede in base ai
	 * {@code ruoli_abilitati} (vedi {@link #isGruppoProprietaCustomVisibile(List, Object)}).
	 *
	 * @param nomeGruppo nome del gruppo che si vuole scrivere
	 * @param ruoliAbilitati ruoli abilitati configurati sul gruppo
	 * @param entity entita' su cui calcolare i ruoli dell'utente in sessione
	 */
	protected void authorizeModificaGruppoProprietaCustom(String nomeGruppo, List<Ruolo> ruoliAbilitati, ENTITY entity) {
		if(!isGruppoProprietaCustomVisibile(ruoliAbilitati, entity)) {
			throw new NotAuthorizedException(ErrorCode.AUT_403_GRUPPO_RUOLI_ABILITATI, Map.of("gruppo", nomeGruppo));
		}
	}

	protected abstract List<Ruolo> getRuoli(ENTITY entity);

	/**
	 * Ruoli dell'utente in sessione sull'entita` (gli stessi del grant), senza calcolare i permessi
	 * sulle classi di dato: usati dal registro di audit (Issue 411).
	 */
	public List<Ruolo> getRuoliUtenteSessione(ENTITY entity) {
		return getRuoli(entity);
	}

	protected abstract void checkCampiObbligatori(List<ConfigurazioneClasseDato> datiObbligatori, ENTITY entity, String stato);

	public abstract String getStato(ENTITY entity);
	public abstract String getStatoPrecedente(ENTITY entity);

	/**
	 * Restituisce la lista dei dati sempre modificabili dalla configurazione.
	 * Le sottoclassi devono implementare questo metodo per restituire la configurazione
	 * specifica dell'entità (adesione o servizio).
	 * @return la lista dei dati sempre modificabili, può essere null o vuota
	 */
	protected abstract List<ConfigurazioneDatoSempreModificabile> getDatiSempreModificabili();

}
