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
 */
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

import { Tools, EventType, ConfigService, EventsManagerService, LocalStorageService } from '@linkit/components';
import { OAuthService } from 'angular-oauth2-oidc';
import { PermessiService } from '@services/permessi.service';
import { OrganizationContextService } from '@services/organization-context.service';
import { ItemOrganizzazione } from '../model/itemOrganizzazione';
import { Grant, RightsEnum } from '../model/grant';
import { RuoloOrganizzazioneEnum } from '../model/ruoloOrganizzazioneEnum';
import { GrantRole, expandTecnicoGrants, expandContextualGrants } from './grant-roles.const';

import { firstValueFrom } from 'rxjs';
import * as _ from 'lodash';

export interface CustomPropertyRequirement {
  now: boolean;
  nextState: string | null;
  fromState: string | null;
}

export const AUTH_CONST: any = {
  storageSession: 'GWAC_SESSION'
};

export const LOGOUT_VOLONTARIO_KEY = 'GWAC_LOGOUT_VOLONTARIO';

export const CLASSES: any = {
  servizio: {
    identificativo: {
      type: 'internal',
      fields: [
        { field: 'nome', view: true, edit: false, create: false, delete: false },
        { field: 'versione', view: true, edit: false, create: false, delete: false },
        { field: 'dominio', view: true, edit: false, create: false, delete: false },
        { field: 'id_dominio', view: true, edit: false, create: false, delete: false },
        { field: 'visibilita', view: true, edit: false, create: false, delete: false },
        { field: 'multi_adesione', view: true, edit: false, create: false, delete: false },
      ]
    },
    generico: { // I dati generici sono sempre modificabili
      type: 'internal',
        fields: [
        { field: 'gruppo', view: true, edit: true, create: true, delete: true },
        { field: 'descrizione_sintetica', view: true, edit: true, create: true, delete: true },
        { field: 'descrizione', view: true, edit: true, create: true, delete: true },
        { field: 'immagine', view: true, edit: true, create: true, delete: true },
        { field: 'tags', view: true, edit: true, create: true, delete: true },
        { field: 'tassonomie', view: true, edit: true, create: true, delete: true },
        { field: 'termini_ricerca', view: true, edit: true, create: true, delete: true },
        { field: 'note', view: true, edit: true, create: true, delete: true },
        { field: 'allegati', view: true, edit: true, create: true, delete: true },
      ]
    },
    specifica: {
      type: 'external',
      fields: [
        { field: 'allegati', view: true, edit: true, create: true, delete: true },
      ],
    },
    referenti: {
      type: 'external',
      fields: [
        { field: GrantRole.Referente, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteTecnico, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteSuperiore, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteTecnicoSuperiore, view: true, edit: true, create: true, delete: true },
      ]
    }
  },
  api: {
    api: {
      type: 'external',
      fields: [
        { field: 'nome', view: true, edit: false, create: false, delete: false },
        { field: 'versione', view: true, edit: false, create: false, delete: false },
        { field: 'ruolo', view: true, edit: false, create: false, delete: false },
      ]
    },
    identificativo: {
      type: 'external',
      fields: [
        { field: 'nome', view: true, edit: false, create: false, delete: false },
        { field: 'ruolo', view: true, edit: false, create: false, delete: false },
        { field: 'versione', view: true, edit: false, create: false, delete: false },
        { field: 'protocollo', view: true, edit: false, create: false, delete: false },
      ]
    },
    specifica: {
      type: 'external',
      fields: [
        { field: 'allegati', view: true, edit: true, create: true, delete: true },
        { field: 'profilo', view: true, edit: true, create: true, delete: true },
        { field: 'resources', view: true, edit: true, create: true, delete: true },
        { field: 'note', view: true, edit: true, create: true, delete: true },
      ]
    },
    generico: {
      type: 'external',
      fields: [
        { field: 'descrizione', view: true, edit: true, create: true, delete: true },
        { field: 'codice_asset', view: true, edit: true, create: true, delete: true },
        { field: 'allegati', view: true, edit: true, create: true, delete: true },
      ]
    },
    dati_erogazione: {
      type: 'external',
      fields: [
        { field: 'url_collaudo', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrlCollaudo', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrl', view: true, edit: true, create: true, delete: true },
        { field: 'url_produzione', view: false, edit: false, create: false, delete: false },
      ]
    },
    collaudo: {
      type: 'external',
      fields: [
        { field: 'collaudo', view: true, edit: true, create: true, delete: true },
        { field: 'url_collaudo', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrlCollaudo', view: true, edit: true, create: true, delete: true },
      ]
    },
    collaudo_configurato: {
      type: 'external',
      fields: [
        { field: 'url_collaudo', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrlCollaudo', view: true, edit: true, create: true, delete: true },
      ]
    },
    produzione: {
      type: 'external',
      fields: [
        { field: 'produzione', view: true, edit: true, create: true, delete: true },
        { field: 'url_produzione', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrl', view: true, edit: true, create: true, delete: true },
      ]
    },
    produzione_configurato: {
      type: 'external',
      fields: [
        { field: 'url_produzione', view: true, edit: true, create: true, delete: true },
        { field: 'baseUrl', view: true, edit: true, create: true, delete: true },
      ]
    }
  },
  adesione: {
    identificativo: {
      type: 'internal',
      fields: [
        { field: 'id_servizio', view: true, edit: false, create: false, delete: false },
        { field: 'servizio', view: true, edit: false, create: false, delete: false },
        { field: 'servizio_nome', view: true, edit: false, create: false, delete: false },
        { field: 'id_organizzazione', view: true, edit: false, create: false, delete: false },
        { field: 'organizzazione', view: true, edit: false, create: false, delete: false },
        { field: 'organizzazione_nome', view: true, edit: false, create: false, delete: false },
        { field: 'id_soggetto', view: true, edit: false, create: false, delete: false },
        { field: 'soggetto', view: true, edit: false, create: false, delete: false },
        { field: 'soggetto_nome', view: true, edit: false, create: false, delete: false },
        { field: 'identificativo', view: true, edit: false, create: false, delete: false },
        { field: 'servizio_nome', view: true, edit: false, create: false, delete: false },
      ]
    },
    generico: { // I dati generici sono sempre modificabili
      type: 'internal',
        fields: [
          { field: 'id_logico', view: true, edit: false, create: false, delete: false },
          { field: 'identificativo', view: true, edit: false, create: false, delete: false },
        ]
    },
    referenti: {
      type: 'external',
      fields: [
        { field: GrantRole.Referente, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteTecnico, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteSuperiore, view: true, edit: true, create: true, delete: true },
        { field: GrantRole.ReferenteTecnicoSuperiore, view: true, edit: true, create: true, delete: true },
      ]
    },
    specifica: {
      type: 'external',
      fields: [
        { field: 'allegati', view: true, edit: true, create: true, delete: true },
      ],
    },
    collaudo: {
      type: 'external',
      fields: [
        { field: 'configurazione_collaudo', view: true, edit: true, create: true, delete: true },
      ],
    },
    collaudo_configurato: {
      type: 'external',
      fields: [
        { field: 'configurazione_collaudo', view: true, edit: true, create: true, delete: true },
      ],
    },
    produzione: {
      type: 'external',
      fields: [
        { field: 'configurazione_produzione', view: true, edit: true, create: true, delete: true },
      ],
    },
    produzione_configurato: {
      type: 'external',
      fields: [
        { field: 'configurazione_produzione', view: true, edit: true, create: true, delete: true },
      ],
    }
  }
};

@Injectable({
  providedIn: 'root'
})
export class AuthenticationService {

  private currentSession: any = null;

  config: any = null;
  appConfig: any = null;
  backdoorOAuth: boolean = false;
  anonymousAccess: boolean = false;

  API_PROFILE: string = '/profile';
  API_UTENTI: string = '/utenti';
  API_LOGOUT: string = '/logout';

  private readonly http = inject(HttpClient);
  private readonly configService = inject(ConfigService);
  private readonly eventsManagerService = inject(EventsManagerService);
  private readonly oauthService = inject(OAuthService);
  private readonly permessiService = inject(PermessiService);
  private readonly organizationContextService = inject(OrganizationContextService);
  private readonly localStorageService = inject(LocalStorageService);

  constructor() {
    this.config = this.configService.getConfiguration();
    this.appConfig = this.configService.getAppConfig();
    const _oauthConfig = this.appConfig.AUTH_SETTINGS?.OAUTH;
    this.backdoorOAuth = _oauthConfig?.BackdoorOAuth || false;
    this.anonymousAccess = this.appConfig.ANONYMOUS_ACCESS || false;

    if (this.appConfig?.GOVAPI?.LOGOUT_URL) {
      this.API_LOGOUT = this.appConfig.GOVAPI.LOGOUT_URL;
    }

    this.reloadSession();
  }

  login(username: string, password: string) {
    const _basiAuth = `${username}:${password}`;
    let httpHeaders = new HttpHeaders();
    httpHeaders = httpHeaders.set("Authorization", "Basic " + btoa(_basiAuth));

    const httpOptions = {
      headers: httpHeaders,
      withCredentials: true
    };

    let url = `${this.appConfig.GOVAPI['HOST']}${this.API_PROFILE}`;

    return this.http.get(url, httpOptions);
  }

  oauthLogin() {
    this.oauthService.initCodeFlow();
  }

  /** `ruoli_referente` di `GET /profilo/ruoli` (non legati all'organizzazione in sessione). */
  private _ruoliReferente: string[] = [];

  setRuoliReferente(ruoli: string[] | null | undefined) {
    this._ruoliReferente = Array.isArray(ruoli) ? [...ruoli] : [];
  }

  getRuoliReferente(): string[] {
    return [...this._ruoliReferente];
  }

  /** Referente (non tecnico) di almeno un dominio. */
  isReferenteDominio(): boolean {
    return this._ruoliReferente.includes('referente_dominio');
  }

  /**
   * Voce "I miei domini": referente di dominio, tranne l'amministratore dell'organizzazione corrente
   * (gestisce i domini da "Gestisci").
   */
  canVedereMieiDomini(): boolean {
    return !this.isAnonymous() && this.isReferenteDominio() && !this.isAmministratoreOrganizzazione();
  }

  /**
   * Chiude la sessione. Con `volontario` (logout chiesto dall'utente) segna il logout in sessionStorage
   * prima del redirect all'IdP: al ritorno la pagina di login non riavvia l'accesso automatico.
   * Ritorna true se e` stato avviato il redirect all'end_session dell'IdP.
   */
  logout(volontario: boolean = false): boolean {
    this._ruoliReferente = [];
    if (volontario) {
      try { sessionStorage.setItem(LOGOUT_VOLONTARIO_KEY, '1'); } catch { /* storage non disponibile */ }
    }
    localStorage.removeItem(AUTH_CONST.storageSession);
    // Preferenze della lista servizi legate all'utente (es. "I miei servizi")
    this.localStorageService.remove('SERVIZI');
    this.organizationContextService.clear();

    // Check if there's an access token to revoke (even if expired)
    const hasAccessToken = !!this.oauthService.getAccessToken();
    const redirectIdp = hasAccessToken && !!this.oauthService.logoutUrl;

    if (hasAccessToken) {
      // Check if revocation endpoint is configured in app config or loaded from discovery document
      const oauthConfig = this.appConfig.AUTH_SETTINGS?.OAUTH;
      const configRevocationEndpoint = oauthConfig?.RevocationEndpoint;
      // Also check if loaded from discovery document (when using Issuer)
      const discoveryRevocationEndpoint = (this.oauthService as any).revocationEndpoint;
      const revocationEndpoint = configRevocationEndpoint || discoveryRevocationEndpoint;

      if (revocationEndpoint) {
        // ignoreCorsIssues=true: se la XHR di revoca viene bloccata (status 0,
        // tipico di Firefox con Total Cookie Protection) non fa reject ma
        // prosegue verso logOut() con redirect. Il fallback usa logOut() SENZA
        // `true` per redirigere comunque all'end_session_endpoint: solo il
        // redirect front-channel (top-level, cookie first-party) termina la
        // sessione SSO su tutti i browser.
        this.oauthService.revokeTokenAndLogout({}, true).catch(() => {
          this.oauthService.logOut();
        });
      } else {
        // Nessun revocation endpoint: logout front-channel diretto.
        this.oauthService.logOut();
      }
    }
    return redirectIdp;
  }

  isLogoutVolontario(): boolean {
    try { return sessionStorage.getItem(LOGOUT_VOLONTARIO_KEY) === '1'; } catch { return false; }
  }

  clearLogoutVolontario() {
    try { sessionStorage.removeItem(LOGOUT_VOLONTARIO_KEY); } catch { /* storage non disponibile */ }
  }

  setCurrentSession(data: any) {
    const session = btoa(encodeURI(JSON.stringify(data)));
    localStorage.setItem(AUTH_CONST.storageSession, session);
  }

  getCurrentSession() {
    const storage = localStorage.getItem(AUTH_CONST.storageSession);
    if (storage) {
      const currentSession = JSON.parse(decodeURI(atob(storage)));
      return currentSession;
    }
    return null;
  }

  reloadSession() {
    this.currentSession = this.getCurrentSession();
    if (this.currentSession?.utente) {
      this.organizationContextService.initFromUser(this.currentSession.utente);
    } else {
      this.organizationContextService.clear();
    }
    this.eventsManagerService.broadcast(EventType.SESSION_UPDATE, this.currentSession);
    return this.currentSession;
  }

  /**
   * Carica `/profilo` e scrive la sessione nel localStorage.
   * Chiamato dall'`APP_INITIALIZER` (vedi `app.config.ts`) per
   * garantire che i guard sincroni (`DashboardGuard`,
   * `OrganizationSelectionGuard`, ...) trovino la sessione gia`
   * popolata prima del primo routing.
   *
   * Casi di skip:
   *  - utente non autenticato (nessun access token OAuth valido);
   *  - `appConfig.GOVAPI.HOST` non disponibile (config malformata).
   *
   * Errori HTTP vengono ignorati silenziosamente: l'app boota
   * comunque, i guard scattano in modalita` "anonimo" come prima,
   * e `GpLayoutComponent.loadProfile()` rieffettuera` il tentativo.
   * Senza questo preload, in incognito la prima activation del
   * `DashboardGuard` non trovava la sessione e dirottava a
   * `/servizi` (race condition con il `loadProfile` async del
   * layout).
   */
  async loadAndStoreProfile(): Promise<void> {
    if (!this.isAuthLogged()) { return; }
    if (!this.appConfig?.GOVAPI?.HOST) { return; }
    try {
      const url = `${this.appConfig.GOVAPI.HOST}/profilo`;
      const profile: any = await firstValueFrom(this.http.get(url));
      if (profile) {
        this.setCurrentSession(profile);
        this.reloadSession();
      }
    } catch (err) {
      console.warn('APP_INITIALIZER /profilo preload failed:', err);
    }
  }

  isAuthLogged() {
    const hasIdToken = this.oauthService.hasValidIdToken();
    const hasAccessToken = this.oauthService.hasValidAccessToken();
    return (hasIdToken && hasAccessToken);
  }

  isLogged() {
    if (!this.backdoorOAuth && !this.anonymousAccess) {
      return this.isAuthLogged();
    } else {
      return true;
    }
  }

  getSettings() {
    const session = this.getCurrentSession();
    return session?.settings || null;
  }

  saveSettings(settings: any) {
    const utente = this.getUser();
    if (utente) {
      let session = this.getCurrentSession();
      let _settings = { ...session.settings, ...settings };
      if (_.isEmpty(settings)) {
        // Default settings
        _settings = {
          version: '0.1',
          servizi: {
            view: 'card',
    
            viewBoxed: false,
            showImage: true,
            showEmptyImage: false,
            fillBox: true,
            showMasonry: false,
          
            editSingleColumn: false,
            showMarkdown: true,
            showPresentation: true,
            showTechnicalReferent: false
          }
        };
      }

      let httpHeaders = new HttpHeaders();
      
      const httpOptions = {
        headers: httpHeaders,
      };
      
      let url = `${this.appConfig.GOVAPI['HOST']}${this.API_UTENTI}/${utente.id_utente}/settings`;

      this.http.put(url, _settings, httpOptions).subscribe({
        next: (response: any) => {
          session = this.getCurrentSession();
          session.settings = response;
          this.setCurrentSession(session);
        },
        error: (error: any) => {
          console.log('settings error', error);
        }
      });
    }
  }

  getUser() {
    const session = this.getCurrentSession();
    return session?.utente || null;
  }

  getUserName() {
    const session = this.getCurrentSession();
    return session?.utente ? `${session?.utente.nome} ${session?.utente.cognome}` : 'sconosciuto';
  }

  isAnonymous() {
    const session = this.getCurrentSession();
    return !session?.utente;
  }

  getRole() {
    const user = this.getUser();
    return user?.ruolo ?? null;
  }

  /** Issue 250: true se l'utente corrente ha ruolo PDND admin
   *  (da GET /profilo -> utente.ruolo_pdnd). Il BE normalizza a
   *  `nessuno`, quindi il confronto con `admin` e` sufficiente. */
  isPdndAdmin(): boolean {
    return this.getUser()?.ruolo_pdnd === 'admin';
  }

  /** Issue 250 (evolutiva): true se l'installazione usa l'integrazione PDND
   *  v3. Fonte: `generale.pdnd_version` della configurazione remota; valori
   *  `v1` | `v3`, con campo assente = `v1`. Le funzionalita` PDND admin
   *  (ruolo_pdnd, approvazione fruitori) sono abilitate solo con v3. */
  isPdndV3(): boolean {
    return Tools.Configurazione?.generale?.pdnd_version === 'v3';
  }

  hasRole(roles: string[]) {
    const role = this.getRole();
    if (role) {
      return roles.includes(role);
    }
    return false;
  }

  /**
   * Opzione del catalogo in sola lettura: vale `generale.sola_lettura` del config remoto
   * se presente, altrimenti `AppConfig.SolaLettura`.
   */
  isCatalogoSolaLettura(configurazione: any = Tools.Configurazione): boolean {
    const _remoto = configurazione?.generale?.sola_lettura;
    if (typeof _remoto === 'boolean') {
      return _remoto;
    }
    return this.appConfig?.SolaLettura === true;
  }

  /** Catalogo in sola lettura per l'utente corrente: si applica a tutti tranne il gestore. */
  isSolaLettura(configurazione: any = Tools.Configurazione): boolean {
    return this.isCatalogoSolaLettura(configurazione) && !this.isGestore();
  }

  isAdmin() {
    if (this.currentSession) {
      return (this.currentSession.roles.includes('apicat_adm'));
    } else {
      return false;
    }
  }

  hasPermission(value: string, grant = 'view') {
    let hasPermission = false;
    const { canRead, canWrite } = this.verificacanPermessiMenuAmministrazione(value);
    switch (grant) {
      case 'view':
        hasPermission = canRead;
        break;
      case 'create':
      case 'edit':
      case 'delete':
        hasPermission = canWrite;
        break;
    }

    return this.isGestore() || hasPermission;
  }

  // Gestione Grant

  _getConfigModule(module: string) {
    return Tools.Configurazione ? Tools.Configurazione[module] : null;
  }

  _getWorkflow(module: string) {
    return this._getConfigModule(module)?.workflow || null;
  }

  _getWorkflowCambiStato(module: string, state: string) {
    return this._getWorkflow(module)?.cambi_stato.find((item: any) => { return item.stato_attuale === state }) || null;
  }

  isGestore(grant: string[] = []) {
    let _isGestore = (grant.includes(GrantRole.Gestore));
    if (!_isGestore) {
      const _user: any = this.getUser();
      _isGestore = (_user?.ruolo === GrantRole.Gestore);
    }
    return _isGestore;
  }

  isCoordinatore(grant: string[] = []) {
    let _isCoordinator = (grant.includes(GrantRole.Coordinatore));
    if (!_isCoordinator) {
      const _user: any = this.getUser();
      _isCoordinator = (_user?.ruolo === GrantRole.Coordinatore);
    }
    return _isCoordinator;
  }

  /**
   * Organizzazione di sessione corrente (multi-org). Wrap su
   * `OrganizationContextService` per evitare che i consumer dipendano
   * direttamente dal service del contesto.
   */
  getCurrentOrganization(): ItemOrganizzazione | null {
    return this.organizationContextService.getCurrentOrganization();
  }

  getCurrentOrganizationRole(): RuoloOrganizzazioneEnum | null {
    return this.organizationContextService.getCurrentRole();
  }

  /**
   * Vero se l'utente e' amministratore dell'organizzazione indicata
   * (o di quella di sessione, se `idOrganizzazione` non e' fornito).
   * Sui gestori la verifica passa sempre.
   */
  isAmministratoreOrganizzazione(idOrganizzazione?: string): boolean {
    if (this.isGestore()) { return true; }
    return this._hasOrgRole(RuoloOrganizzazioneEnum.AmministratoreOrganizzazione, idOrganizzazione);
  }

  /**
   * Vero se l'utente e' operatore API dell'organizzazione indicata
   * (o di quella di sessione, se `idOrganizzazione` non e' fornito).
   */
  isOperatoreApi(idOrganizzazione?: string): boolean {
    if (this.isGestore()) { return true; }
    return this._hasOrgRole(RuoloOrganizzazioneEnum.OperatoreApi, idOrganizzazione);
  }

  private _hasOrgRole(ruolo: RuoloOrganizzazioneEnum, idOrganizzazione?: string): boolean {
    const utente: any = this.getUser();
    const organizzazioni: any[] = utente?.organizzazioni || [];
    if (!organizzazioni.length) { return false; }
    const targetId = idOrganizzazione || this.getCurrentOrganization()?.id_organizzazione;
    if (!targetId) { return false; }
    const match = organizzazioni.find((o: any) => o?.organizzazione?.id_organizzazione === targetId);
    return match?.ruolo_organizzazione === ruolo;
  }

  canAdd(module: string, state: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (state) {
      const _wfcs = this._getWorkflowCambiStato(module, state);
      // Le classi `api` e `comunicazioni` hanno permessi propri: vedi `canManageApi` e `canSendComunicazioni`.
      const _dnm = (_wfcs?.dati_non_modificabili || []).filter((c: string) => c !== 'api' && c !== 'comunicazioni');

      return (_dnm.length === 0);
    }
    return false;
  }

  /**
   * Invio di comunicazioni (e relativi allegati) su servizi e adesioni. Senza il campo
   * `comunicazioni` nel grant (backend non aggiornato) vale `fallback`.
   */
  canSendComunicazioni(grant: Grant | null, fallback: boolean): boolean {
    if (this.isGestore(grant?.ruoli || [])) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (!grant?.comunicazioni) { return fallback; }
    return grant.comunicazioni === RightsEnum.Scrittura;
  }

  /** Creazione, eliminazione e modifica dell'identificativo delle API del servizio. */
  canManageApi(grant: Grant | null) {
    if (this.isGestore(grant?.ruoli || [])) { return true; }
    if (this.isSolaLettura()) { return false; }
    return grant?.api === RightsEnum.Scrittura;
  }

  canEdit(module: string, submodule: string, state: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (!state) { return false; }
    if (state === 'archiviato') { return false; }

    // Stakeholder bypass: i referenti (servizio/dominio/adesione, inclusi
    // tecnici e l'amministratore dell'organizzazione erogatrice, che ha
    // `referente_superiore`) possono entrare in edit mode indipendentemente
    // da `stato_successivo.ruoli_abilitati` (che governa solo le transizioni
    // di workflow). Il ruolo nell'organizzazione di sessione non basta:
    // servono i ruoli del grant. I `dati_non_modificabili` restano applicati
    // per campo via `canEditField`.
    const stakeholders = [
      GrantRole.Referente, GrantRole.ReferenteTecnico,
      GrantRole.ReferenteSuperiore, GrantRole.ReferenteTecnicoSuperiore,
      'referente_servizio', 'referente_tecnico_servizio',
      'referente_dominio', 'referente_tecnico_dominio',
      'referente_adesione', 'referente_tecnico_adesione',
      'utente_organizzazione'
    ];
    if (grant.some((r: string) => stakeholders.includes(r))) { return true; }

    // Fallback workflow-based (es. richiedente): edit consentito
    // solo se l'utente puo` transizionare allo `stato_successivo` e
    // i dati non sono frozen lato modulo.
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _ssra = (_wfcs?.stato_successivo) ? _wfcs.stato_successivo.ruoli_abilitati : [];
    const _dnm = (_wfcs?.dati_non_modificabili) ? _wfcs.dati_non_modificabili : [];

    let _can: boolean = true;
    Object.keys(CLASSES[submodule] || []).forEach((key: string) => {
      if ((CLASSES[submodule][key].type === 'internal') && _dnm.includes(key)) {
        _can = false;
      }
    });

    const _grant = expandContextualGrants(grant, module);
    const _intersection = _.intersection(_grant, _ssra);
    return _can && (_intersection.length > 0);
  }

  canManagement(module: string, submodule: string, state: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }

    const _grantManagement: string[] = [
      GrantRole.Gestore,
      GrantRole.Referente,
      GrantRole.ReferenteTecnico,
      GrantRole.ReferenteSuperiore,
      GrantRole.ReferenteTecnicoSuperiore,
      GrantRole.Richiedente,
    ];

    const _intersection = _.intersection(grant, _grantManagement);
    return (_intersection.length > 0);
  }

  canManagementComunicazioni(module: string, submodule: string, state: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }

    const _grantManagement: string[] = [
      GrantRole.Gestore,
      GrantRole.Referente,
      GrantRole.ReferenteTecnico,
      GrantRole.ReferenteSuperiore,
      GrantRole.ReferenteTecnicoSuperiore,
      GrantRole.Richiedente,
    ];

    const _intersection = _.intersection(grant, _grantManagement);
    return (_intersection.length > 0) && !this.isAnonymous();
  }

  canEditField(module: string, submodule: string, state: string, field: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (state) {
      const _wfcs = this._getWorkflowCambiStato(module, state);
      const _ssra = (_wfcs?.stato_successivo) ? _wfcs.stato_successivo.ruoli_abilitati : [];
      const _dnm = (_wfcs?.dati_non_modificabili) ? _wfcs.dati_non_modificabili : [];

      if (_dnm.length > 0) {
        const _fields: string[] = [];
        _dnm.forEach((item: string) => {
          if (CLASSES[submodule][item]) {
            (CLASSES[submodule][item].fields || []).forEach((f: any) => {
              _fields.push(f.field);
            });
          }
        });
        if ((_.indexOf(_fields, field) !== -1)) {
          return false;
        }
      }

      const _grant = expandTecnicoGrants(grant);

      const _intersection = _.intersection(_grant, _ssra);
      return (_intersection.length > 0);
    }
    return false;
  }

  canChangeStatus(module: string, state: string, type: string, grant: string[] = [], currentStatus: string = '', requiredProfiles: string[] = []) {
    if (this.isSolaLettura()) { return false; }
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _entry = _wfcs?.[type];
    let _ss: string[] = [];
    let _profili: string[] | undefined | null;
    if (type === 'stati_ulteriori') {
      // `stati_ulteriori` e` un array (o assente per stati terminali);
      // serve null-check prima del `.find` per evitare TypeError quando
      // la chiave manca nella configurazione workflow (es. stato
      // `pubblicato_produzione`).
      if (Array.isArray(_entry)) {
        const _item = _entry.find((item: any) => item.nome === currentStatus);
        _ss = _item?.ruoli_abilitati || [];
        _profili = _item?.profili;
      }
    } else if (_entry) {
      _ss = _entry.ruoli_abilitati || [];
      _profili = _entry.profili;
    }
    // Espande le grants per-contesto al modulo corrente: in
    // particolare per `adesione` ref_servizio/ref_dominio vengono
    // mappati anche a `referente_superiore` (e tech variants), cosi`
    // il referente del servizio dell'adesione puo` cambiare stato
    // come ref_dominio.
    const _grant = expandContextualGrants(grant || [], module);
    const _intersection = _.intersection(_grant, _ss);
    return (_intersection.length > 0) && this._profilesAllowed(_profili, requiredProfiles);
  }

  /**
   * Gate "profili" sullo stato di ARRIVO di una transizione (campo opzionale
   * `profili` in ConfigurazioneStato). Vincolo di APPLICABILITA` della
   * transizione (non di autorizzazione utente), quindi vale per tutti, gestore
   * incluso: la transizione e` consentita solo se TUTTI i profili richiesti
   * (profili dei client richiesti dall'adesione) sono nella lista (AND).
   * - `profili` assente/vuoto  -> stato non vincolato (nessuna installazione cambia).
   * - `requiredProfiles` vuoto -> adesione senza client richiesti -> non vincolata.
   */
  private _profilesAllowed(allowed: string[] | undefined | null, requiredProfiles: string[] = []): boolean {
    if (!allowed || allowed.length === 0) { return true; }
    if (!requiredProfiles || requiredProfiles.length === 0) { return true; }
    return requiredProfiles.every((p) => allowed.includes(p));
  }

  /**
   * Profili dei client richiesti dell'entita` (adesione), usati per il gate
   * `profili` sulle transizioni (Issue #322): `entity.client_richiesti[].profilo`
   * deduplicati (falsy esclusi). Entita`/moduli senza `client_richiesti` -> `[]`
   * -> nessun vincolo.
   */
  getRequiredProfiles(entity: any): string[] {
    const _richiesti = entity?.client_richiesti || [];
    return [...new Set(_richiesti.map((c: any) => c?.profilo).filter(Boolean))] as string[];
  }

  /**
   * Verifica il solo gate "profili" della transizione (senza i ruoli), per i
   * punti in cui il gestore bypassa `canChangeStatus` ma il vincolo profili
   * deve comunque applicarsi.
   */
  isTransitionAllowedForProfiles(module: string, state: string, type: string, requiredProfiles: string[] = [], currentStatus: string = ''): boolean {
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _entry = _wfcs?.[type];
    let _profili: string[] | undefined | null;
    if (type === 'stati_ulteriori') {
      if (Array.isArray(_entry)) {
        _profili = _entry.find((item: any) => item.nome === currentStatus)?.profili;
      }
    } else if (_entry) {
      _profili = _entry.profili;
    }
    return this._profilesAllowed(_profili, requiredProfiles);
  }

  canArchiviare(module: string, state: string, grant: string[] = []): boolean {
    // Se è gestore, può sempre archiviare
    if (this.isGestore(grant)) { return true; }
    if (this.isSolaLettura()) { return false; }

    // Altrimenti verifica la configurazione
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _ruoliArchiviazione = _wfcs?.ruoli_abilitati_stato_archiviato || [];

    if (_ruoliArchiviazione.length === 0) {
      return false; // Se non configurato, solo gestore può archiviare
    }

    const _intersection = _.intersection(grant, _ruoliArchiviazione);
    return (_intersection.length > 0);
  }

  canJoin(module: string, state: string, usePackage: boolean = false) {
    const configModule = usePackage ? 'package' : module;
    const _sac = (module === 'adesione') ? this._getConfigModule(module).stati_scheda_adesione : this._getConfigModule(configModule).stati_adesione_consentita;
    return (_.indexOf(_sac, state) !== -1);
  }

  /**
   * Tipologie di allegato (`generico`, `specifica`) che l'utente puo` aggiungere al servizio o alle sue API:
   * il grant del BE indica per ciascuna classe se e` in scrittura (stato, ruoli e dati sempre modificabili).
   */
  tipologieAllegatoScrivibili(grant: Grant | null | undefined): string[] {
    const _tipologie: string[] = ['generico', 'specifica'];
    if (this.isGestore(grant?.ruoli || [])) { return _tipologie; }
    if (this.isSolaLettura()) { return []; }
    return _tipologie.filter((t: string) => (grant as any)?.[t] === RightsEnum.Scrittura);
  }

  canTypeAttachment(module: string, state: string, type: string, grant: string[] = []) {
    if (this.isGestore(grant)) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (state && type) {
      const _wfcs = this._getWorkflowCambiStato(module, state);
      const _dnm = (_wfcs?.dati_non_modificabili) ? _wfcs.dati_non_modificabili : [];
      return (_.indexOf(_dnm, type) === -1 );
    }
    return false;
  }

  _removeDNM(module: string, state: string, body: any, grant: string[] = []) {
    if (this.isGestore(grant)) { return body; }
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _dnm = (_wfcs?.dati_non_modificabili) ? _wfcs.dati_non_modificabili : [];
    _dnm.forEach((key: string) => {
      switch (key) {
        case 'specifica':
          delete body['dati_specifica'];
          break;
        case 'collaudo':
          delete body['configurazione_collaudo'];
          break;
        case 'produzione':
          delete body['configurazione_produzione'];
          break;
        case 'generico':
          delete body['dati_generici'];
          break;
        default:
          delete body[key];
          break;
      };
    });
    return body;
  }

  _getClassesMandatory(module: string, submodule: string, state: string) {
    const _wfcs = this._getWorkflowCambiStato(module, state);
    return (_wfcs?.dati_obbligatori) ? _wfcs.dati_obbligatori : [];
  }

  /** Classi delle proprieta' custom verificate dal BE per le classi obbligatorie di uno stato. */
  _getCustomPropertyMandatoryClasses(module: string, state: string): string[] {
    const _classi = new Set<string>(this._getClassesMandatory(module, module, state));
    if (_classi.has('collaudo_configurato')) { _classi.add('collaudo'); }
    if (_classi.has('produzione_configurato')) { _classi.add('produzione'); }
    return [..._classi];
  }

  /**
   * Transizioni coerenti con `skip_collaudo`: se attivo si nascondono quelle verso il collaudo
   * (solo quando esiste l'alternativa `*_senza_collaudo`), altrimenti quelle `*_senza_collaudo`.
   */
  isTransitionVisibleForSkipCollaudo(cambioStato: any, nome: string, skipCollaudo: boolean): boolean {
    if (!nome) { return true; }
    const _isSenzaCollaudo = nome.includes('senza_collaudo');
    if (!skipCollaudo) { return !_isSenzaCollaudo; }
    if (_isSenzaCollaudo || !nome.includes('collaudo')) { return true; }
    const _nomi: string[] = [cambioStato?.stato_successivo?.nome, ...(cambioStato?.stati_ulteriori || []).map((s: any) => s?.nome)];
    return !_nomi.some((n: string) => n?.includes('senza_collaudo'));
  }

  /** Stato raggiunto dalla transizione principale, coerente con `skip_collaudo`. */
  _getNextWorkflowState(module: string, state: string, skipCollaudo: boolean = false): string | null {
    const _wfcs = this._getWorkflowCambiStato(module, state);
    const _next: string | null = _wfcs?.stato_successivo?.nome || null;
    if (!skipCollaudo || _next?.includes('senza_collaudo')) { return _next; }
    const _senzaCollaudo = (_wfcs?.stati_ulteriori || []).find((s: any) => s?.nome?.includes('senza_collaudo'));
    return _senzaCollaudo?.nome || _next;
  }

  /**
   * Obbligatorieta' di una proprieta' custom rispetto al workflow: `now` se la sua classe dato e'
   * obbligatoria nello stato attuale, altrimenti il primo stato successivo in cui lo diventa
   * (`nextState` se e' il prossimo passaggio, `fromState` se e' piu' avanti).
   */
  getCustomPropertyRequirement(module: string, state: string, classeDato: string, required: boolean, skipCollaudo: boolean = false): CustomPropertyRequirement {
    const _req: CustomPropertyRequirement = { now: false, nextState: null, fromState: null };
    if (!required || !state || !classeDato) { return _req; }
    if (this._getCustomPropertyMandatoryClasses(module, state).includes(classeDato)) {
      _req.now = true;
      return _req;
    }
    const _visited = new Set<string>([state]);
    let _state = this._getNextWorkflowState(module, state, skipCollaudo);
    let _isNext = true;
    while (_state && !_visited.has(_state)) {
      if (this._getCustomPropertyMandatoryClasses(module, _state).includes(classeDato)) {
        if (_isNext) { _req.nextState = _state; } else { _req.fromState = _state; }
        break;
      }
      _visited.add(_state);
      _isNext = false;
      _state = this._getNextWorkflowState(module, _state, skipCollaudo);
    }
    return _req;
  }

  _getClassesNotModifiable(module: string, submodule: string, state: string) {
    const _wfcs = this._getWorkflowCambiStato(module, state);
    return (_wfcs?.dati_non_modificabili) ? _wfcs.dati_non_modificabili : [];
  }

  _isDatoSempreModificabile(module: string, classeDato: string, grant: string[] = []): boolean {
    if (this.isSolaLettura()) { return false; }
    const _config = this._getConfigModule(module);
    const _datiSempreModificabili = _config?.dati_sempre_modificabili || [];
    const _entry = _datiSempreModificabili.find((item: any) => item.classe_dato === classeDato);
    if (_entry) {
      // Mappa ruoli specifici per contesto ai ruoli generici della
      // configurazione (vedi `expandContextualGrants`). Per module
      // `adesione` aggiunge anche `referente_superiore` ai referenti
      // servizio/dominio (e tech variants), cosi` la save dei custom
      // properties di adesione e` consentita anche al ref_servizio.
      const _grant = expandContextualGrants(grant, module);
      return _.intersection(_grant, _entry.ruoli).length > 0;
    }
    return false;
  }

  _getFieldsMandatory(module: string, submodule: string, state: string) {
    const _do = this._getClassesMandatory(module, submodule, state);

    const _fields: string[] = [];
    if (_do.length > 0) {
      _do.forEach((item: string) => {
        if (CLASSES[submodule][item]) {
          (CLASSES[submodule][item].fields || []).forEach((f: any) => {
            _fields.push(f.field);
          });
        }
      });
    }
    return _fields;
  }

  _getFieldsNotModifiable(module: string, submodule: string, state: string) {
    const _dnm = this._getClassesNotModifiable(module, submodule, state);

    const _fields: string[] = [];
    if (_dnm.length > 0) {
      _dnm.forEach((item: string) => {
        if (CLASSES[submodule][item]) {
          (CLASSES[submodule][item].fields || []).forEach((f: any) => {
            _fields.push(f.field);
          });
        }
      });
    }
    return _fields;
  }

  canDownloadSchedaAdesione(state: string) {
    const _sac = this._getConfigModule('adesione').stati_scheda_adesione;
    return (_.indexOf(_sac, state) !== -1);
  }

  canMonitoraggio(grant: string[] = [], monitoraggio: any = this._getConfigModule('monitoraggio')) {
    if (!monitoraggio) {
      return false;
    }
    const _ruoliAbilitati = monitoraggio.ruoli_abilitati;
    const _grant = expandTecnicoGrants(grant);
    const _intersection = _.intersection(_grant, _ruoliAbilitati);
    return monitoraggio.abilitato && !!_intersection.length;
  }

  /**
   * Note del servizio nella vetrina (`servizio.note_vetrina`): solo se abilitate e ai ruoli elencati,
   * con i ruoli tecnici equiparati ai non tecnici. Il gestore e` ammesso solo se elencato.
   */
  canVedereNoteVetrina(grant: string[] = [], servizio: any = this._getConfigModule('servizio')): boolean {
    const _conf = servizio?.note_vetrina;
    if (!_conf?.abilitato) {
      return false;
    }
    return _.intersection(expandTecnicoGrants(grant || []), _conf.ruoli_abilitati || []).length > 0;
  }

  // Verifica permessi menu amministrazione

  verificacanPermessiMenuAmministrazione(menu: string, configurazione: any = Tools.Configurazione): { canRead: boolean; canWrite: boolean } {
    const ruoli = this._effectiveRoles();
    const permessi = configurazione ? (configurazione['amministrazione'] || {}) : {};

    const _permessi = this.permessiService.verificaPermessi(ruoli, menu, permessi);
    return this.isSolaLettura() ? { ..._permessi, canWrite: false } : _permessi;
  }

  /**
   * Ruoli "effettivi" dell'utente per la valutazione dei permessi UI:
   * il ruolo principale (`gestore`/`coordinatore`/`utente_organizzazione`/...)
   * affiancato dal ruolo per-org dell'organizzazione di sessione corrente
   * (`amministratore_organizzazione` o `operatore_api`). Cosi' la
   * `PermessiService.verificaPermessi` puo' matchare le voci di menu
   * configurate per i nuovi ruoli senza richiedere un consumer specifico.
   */
  private _effectiveRoles(): string[] {
    const utente: any = this.getUser();
    const roles: string[] = [];
    if (utente?.ruolo) { roles.push(utente.ruolo); }
    const orgRole = this.getCurrentOrganizationRole();
    if (orgRole) { roles.push(orgRole); }
    return roles;
  }

  /**
   * Vero se l'utente puo' creare un servizio: gestore/coordinatore
   * passano sempre; gli utenti per-org (amministratore organizzazione
   * o operatore API) possono creare un servizio sulla propria
   * organizzazione indipendentemente dal flag `referente` dell'org
   * (il ruolo per-org gia' implica la competenza operativa).
   */
  canCreateServizio(): boolean {
    if (this.isGestore()) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (this.isCoordinatore()) { return true; }
    return !!this.getCurrentOrganizationRole();
  }

  /**
   * Vero se l'utente puo' creare un'adesione: gestore/coordinatore
   * passano sempre; gli utenti per-org solo se l'organizzazione di
   * sessione ha il flag `aderente`.
   */
  canCreateAdesione(): boolean {
    if (this.isGestore()) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (this.isCoordinatore()) { return true; }
    const role = this.getCurrentOrganizationRole();
    if (!role) { return false; }
    return !!this.getCurrentOrganization()?.aderente;
  }

  /**
   * Vero se l'utente puo' aggiungere e rimuovere i referenti del dominio:
   * gestore e coordinatore; con l'organizzazione del dominio in sessione,
   * l'amministratore dell'organizzazione oppure il referente (non tecnico)
   * del dominio con ruolo operatore API o amministratore.
   * `referenti` e' l'elenco di `GET /domini/{id}/referenti`.
   */
  canManageReferentiDominio(dominio: any, referenti: any[] = []): boolean {
    if (this.isGestore()) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (this.isCoordinatore()) { return true; }
    const idOrgDominio = dominio?.soggetto_referente?.organizzazione?.id_organizzazione;
    const idOrgSessione = this.getCurrentOrganization()?.id_organizzazione;
    if (!idOrgDominio || idOrgDominio !== idOrgSessione) { return false; }
    const role = this.getCurrentOrganizationRole();
    if (role === RuoloOrganizzazioneEnum.AmministratoreOrganizzazione) { return true; }
    if (role !== RuoloOrganizzazioneEnum.OperatoreApi) { return false; }
    const idUtente = this.getUser()?.id_utente;
    return !!idUtente && (referenti || []).some((r: any) => r?.tipo === 'referente' && r?.utente?.id_utente === idUtente);
  }

  /**
   * Il referente (non tecnico) modifica il dominio: org di sessione = org del dominio, ruolo in
   * sessione operatore API o amministratore e presente tra i referenti con `tipo = referente`.
   */
  canEditDominioReferente(dominio: any, referenti: any[] = []): boolean {
    if (this.isSolaLettura()) { return false; }
    const idOrgDominio = dominio?.soggetto_referente?.organizzazione?.id_organizzazione;
    const idOrgSessione = this.getCurrentOrganization()?.id_organizzazione;
    if (!idOrgDominio || idOrgDominio !== idOrgSessione) { return false; }
    const role = this.getCurrentOrganizationRole();
    if (role !== RuoloOrganizzazioneEnum.OperatoreApi && role !== RuoloOrganizzazioneEnum.AmministratoreOrganizzazione) { return false; }
    const idUtente = this.getUser()?.id_utente;
    return !!idUtente && (referenti || []).some((r: any) => r?.tipo === 'referente' && r?.utente?.id_utente === idUtente);
  }

  /**
   * Rimozione di un referente del dominio: gestore, coordinatore e amministratore dell'org del dominio
   * in sessione rimuovono chiunque; il referente solo i referenti tecnici (mai i referenti, sé stesso compreso).
   */
  canRemoveReferenteDominio(dominio: any, referenti: any[] = [], riga: any): boolean {
    if (this.isGestore()) { return true; }
    if (this.isSolaLettura()) { return false; }
    if (this.isCoordinatore()) { return true; }
    const idOrgDominio = dominio?.soggetto_referente?.organizzazione?.id_organizzazione;
    const idOrgSessione = this.getCurrentOrganization()?.id_organizzazione;
    if (!idOrgDominio || idOrgDominio !== idOrgSessione) { return false; }
    if (this.getCurrentOrganizationRole() === RuoloOrganizzazioneEnum.AmministratoreOrganizzazione) { return true; }
    return riga?.tipo === 'referente_tecnico' && this.canManageReferentiDominio(dominio, referenti);
  }

  hasMenuAmministrazione(): boolean {
    const permessi = Tools.Configurazione ? (Tools.Configurazione['amministrazione'] || {}) : {};
    return (Object.keys(permessi).length > 0);
  }
}
