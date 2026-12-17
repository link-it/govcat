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
import { AfterContentChecked, Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges } from '@angular/core';
import { Router, ActivatedRoute } from '@angular/router';
import { AbstractControl, FormControl, FormGroup, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';
import { MarkdownModule } from 'ngx-markdown';

import { COMPONENTS_IMPORTS, Tools, ConfigService, FieldClass, YesnoDialogBsComponent } from '@linkit/components';
import { APP_COMPONENTS_IMPORTS } from '@app/components/components-imports';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { CustomValidators } from '@linkit/validators';

import { Utente, Ruolo, RuoloOrganizzazione, RuoloPdnd, Stato } from './utente';
import { AuthenticationService } from '@app/services/authentication.service';

import { concat, Observable, of, Subject, throwError } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, filter, map, switchMap, tap } from 'rxjs/operators';
import * as _ from 'lodash';
import { TrimOnBlurDirective } from '@app/directives/trim-on-blur/trim-on-blur.directive';
import { UtenteOrganizzazioneDialogComponent, UtenteOrganizzazioneDialogMode } from '@app/views/organizzazioni/organizzazione-details/organizzazione-utenti-list/utente-organizzazione-dialog.component';
import { RuoloOrganizzazioneEnum } from '@app/model/ruoloOrganizzazioneEnum';
import { StatoChipComponent } from '@app/components/vetrina';
import { registroRisorsaVisibile, vedeOperazioniAltrui } from '@app/views/registro-operazioni/registro-operazioni';
import { NavigaDirective } from '@app/directives/naviga/naviga.directive';

@Component({
  selector: 'app-utente-details',
  templateUrl: 'utente-details.component.html',
  styleUrls: ['utente-details.component.scss'],
  standalone: true,
  imports: [
    NavigaDirective,
    CommonModule,
    ...COMPONENTS_IMPORTS,
    ...APP_COMPONENTS_IMPORTS,
    TrimOnBlurDirective,
    MarkdownModule,
    StatoChipComponent
  ]
})
export class UtenteDetailsComponent implements OnInit, OnChanges, AfterContentChecked {
  static readonly Name = 'UtenteDetailsComponent';
  readonly model: string = 'utenti';

  @Input() id: number | null = null;
  @Input() utente: any = null;
  @Input() config: any = null;

  @Output() close: EventEmitter<any> = new EventEmitter<any>();
  @Output() save: EventEmitter<any> = new EventEmitter<any>();

  _title: string = '';

  appConfig: any;

  hasTab: boolean = true;
  tabs: any[] = [
    { label: 'Details', icon: 'details', link: 'details', enabled: true }
  ];
  _currentTab: string = 'details';

  _informazioni: FieldClass[] = [];

  _isDetails = true;

  _isEdit = false;
  _closeEdit = true;
  _isNew = false;
  /** Link al registro delle operazioni dell'oggetto. */
  _registroVisibile = false;
  _formGroup: FormGroup = new FormGroup({});
  _utente: Utente = new Utente({});

  _authorizations: any[] = [];

  utenteProviders: any = null;

  // anagrafiche: any = null;

  _spin: boolean = true;
  desktop: boolean = false;

  _useRoute: boolean = true;

  breadcrumbs: any[] = [
    { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
    { label: 'APP.TITLE.Users', url: '/utenti', type: 'link' },
    { label: `...`, url: '', type: 'title' }
  ];

  _error: boolean = false;
  _errorMsg: string = '';

  _modalConfirmRef!: BsModalRef;

  _classi_utente: any[] = [];
  _statoArr: any[] = [];
  _ruoloArr: any[] = [];
  _ruoloPdndArr: any[] = Object.values(RuoloPdnd);

  classiUtente$!: Observable<any[]>;
  classiUtenteInput$ = new Subject<string>();
  classiUtenteLoading: boolean = false;
  selectedClassiUtente: any;

  organizzazioni$!: Observable<any[]>;
  organizzazioniInput$ = new Subject<string>();
  organizzazioniLoading: boolean = false;
  selectedOrganizzazione: any;

  // Issue 350: autocompletamento "Azienda esterna" (GET /aziende-esterne,
  // array di stringhe). Con `[addTag]` resta possibile inserire un nome nuovo
  // (il BE lo crea via findOrCreate).
  aziendeEsterne$!: Observable<any[]>;
  aziendeEsterneInput$ = new Subject<string>();
  aziendeEsterneLoading: boolean = false;

  _fromDashboard: boolean = false;
  /** Membership evolutiva 2026-06-11: la rotta
   *  `organizzazione-manage/:id/utenti/:uid` viene risolta dal
   *  router con `data.fromOrgManage = true` e param `uid`.
   *  Adattiamo breadcrumb e back per tornare alla sezione
   *  Utenti dell'org-manage, con il filtro d'origine. */
  _fromOrgManage: boolean = false;
  _fromOrgManageIdOrg: string = '';
  _fromOrgManageFiltro: string = '';

  /** Audit dell'utente: nella gestione organizzazione resta nel suo contesto (breadcrumb dell'organizzazione). */
  get rottaRegistro(): any[] {
    return (this._fromOrgManage && this._fromOrgManageIdOrg)
      ? ['/organizzazione-manage', this._fromOrgManageIdOrg, 'utenti', this.id, 'audit']
      : ['/utenti', this.id, 'registro-operazioni'];
  }
  _dashboardSection: string = '';

  minLengthTerm = 1;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly translate: TranslateService,
    private readonly modalService: BsModalService,
    private readonly configService: ConfigService,
    public tools: Tools,
    private readonly apiService: OpenAPIService,
    private readonly utils: UtilService,
    private readonly authenticationService: AuthenticationService
  ) {
    this.appConfig = this.configService.getConfiguration();
  }

  /**
   * Issue 229 evolutiva 2/3 — ruolo che l'approvatore vuole
   * assegnare all'utente sull'organizzazione di destinazione
   * (pending). Default `null` ("Nessun ruolo"): l'approvatore
   * deve scegliere esplicitamente fra
   * `amministratore_organizzazione`, `operatore_api` o lasciare
   * l'utente senza ruolo organizzazione. L'AMM_ORG e` invece
   * vincolato a `operatore_api` per policy (decisione
   * context-aware, selettore nascosto).
   *
   * Valori ammessi nel `<select>`:
   * - `''` (empty string) -> nessun ruolo, viene trasformato in
   *   `ruolo_organizzazione: null` nel payload;
   * - `'amministratore_organizzazione'` / `'operatore_api'`.
   */
  _approvingRole: RuoloOrganizzazione | '' = '';

  // Opzioni a riferimento stabile per le ng-select con voce "nessun ruolo":
  // il valore vuoto non e' gestibile direttamente con bindValue.
  readonly _approvingRoleOptions: { value: RuoloOrganizzazione | ''; labelKey: string }[] = [
    { value: '', labelKey: 'APP.RUOLI.NessunRuolo' },
    { value: RuoloOrganizzazione.AMMINISTRATORE_ORGANIZZAZIONE, labelKey: 'APP.RUOLI.AmministratoreOrganizzazione' },
    { value: RuoloOrganizzazione.OPERATORE_API, labelKey: 'APP.RUOLI.OperatoreApi' }
  ];

  get _approvingRoleOption(): { value: RuoloOrganizzazione | ''; labelKey: string } | null {
    return this._approvingRoleOptions.find(o => o.value === this._approvingRole) ?? null;
  }
  set _approvingRoleOption(opt: { value: RuoloOrganizzazione | ''; labelKey: string } | null) {
    this._approvingRole = opt?.value ?? '';
  }

  readonly _ruoloOrgOptions: { value: RuoloOrganizzazione | null; labelKey: string }[] = [
    { value: null, labelKey: 'APP.ORGANIZATION_SWITCHER.NoRole' },
    { value: RuoloOrganizzazione.AMMINISTRATORE_ORGANIZZAZIONE, labelKey: 'APP.RUOLI.AmministratoreOrganizzazione' },
    { value: RuoloOrganizzazione.OPERATORE_API, labelKey: 'APP.RUOLI.OperatoreApi' }
  ];

  get _ruoloOrgOption(): { value: RuoloOrganizzazione | null; labelKey: string } | null {
    const value = this._formGroup?.get('ruolo_organizzazione')?.value ?? null;
    return this._ruoloOrgOptions.find(o => o.value === value) ?? null;
  }
  set _ruoloOrgOption(opt: { value: RuoloOrganizzazione | null; labelKey: string } | null) {
    this._formGroup?.get('ruolo_organizzazione')?.setValue(opt?.value ?? null);
  }

  /** True se l'utente loggato puo` scegliere fra entrambi i ruoli
   *  organizzazione (gestore o coordinatore). Falso per AMM_ORG ->
   *  selettore bloccato su `operatore_api`. */
  get _canChooseApprovingRole(): boolean {
    return this.authenticationService.isGestore()
      || this.authenticationService.isCoordinatore();
  }

  /** True se l'utente loggato puo` modificare il dettaglio
   *  dell'utente in pagina. Gestore/Coordinatore via permesso
   *  globale `utenti.edit`; AMM_ORG quando agisce dalla pagina
   *  di approvazione in `organizzazione-manage` (flag
   *  `_fromOrgManage` → la rotta e` gia` gated dal contesto
   *  org-manage). */
  get _canEditUser(): boolean {
    if (this._fromOrgManage) { return !this.authenticationService.isSolaLettura(); }
    return this.authenticationService.hasPermission('utenti', 'edit');
  }

  /** Esposto al template: true se l'utente loggato e` gestore.
   *  Usato per gating UI di hint/help text riservati al gestore. */
  get _isGestore(): boolean {
    return this.authenticationService.isGestore();
  }

  /** Issue 250: il ruolo PDND e` assegnabile solo dal gestore (richiede
   *  la configurazione di un client Interop Admin sulla PDND). Per gli
   *  altri il campo resta in sola lettura. */
  get _canEditRuoloPdnd(): boolean {
    return this.authenticationService.isGestore();
  }

  /** Issue 250 (evolutiva): il campo ruolo PDND ha senso solo con
   *  integrazione PDND v3. Con v1 (o config assente) va nascosto. */
  get _pdndV3(): boolean {
    return this.authenticationService.isPdndV3();
  }

  /** Righe della tabella "Organizzazioni" dell'utente.
   *  Combina:
   *   - `utente.organizzazioni`: associazioni approvate (con ruolo);
   *   - `utente.organizzazione_pending`: richiesta non ancora
   *     approvata (mostrata in coda con flag `_pending: true` e
   *     senza ruolo — l'approvazione avviene dalla card sopra,
   *     non da questa tabella).
   *  Dedup per `id_organizzazione`: se la pending coincide con
   *  un'org gia` associata (caso limite), non la duplichiamo. */
  get _orgRows(): any[] {
    const approved = this.utente?.organizzazioni || [];
    const pending = this.utente?.organizzazione_pending;
    if (!pending?.id_organizzazione) { return approved; }
    const already = approved.some((uo: any) =>
      String(uo?.organizzazione?.id_organizzazione) === String(pending.id_organizzazione)
    );
    if (already) { return approved; }
    return [
      ...approved,
      { organizzazione: pending, ruolo_organizzazione: null, _pending: true }
    ];
  }

  /** Nota sotto la tabella "Organizzazioni": le associazioni approvate compaiono tra gli utenti
   *  dell'organizzazione, la richiesta in attesa no e si gestisce da questa pagina. */
  get _orgHelpText(): string {
    const righe = this._orgRows;
    const approvate = righe.some((uo: any) => !uo._pending);
    const inAttesa = righe.some((uo: any) => uo._pending);
    if (approvate && inAttesa) { return 'APP.USERS.ORGANIZZAZIONI.HelpTextConRichiesta'; }
    return approvate ? 'APP.USERS.ORGANIZZAZIONI.HelpText' : 'APP.USERS.ORGANIZZAZIONI.HelpTextSoloRichiesta';
  }

  /** True se la riga della tabella "Organizzazioni" e` editabile:
   *  siamo nel contesto AMM_ORG (`_fromOrgManage`) E la riga
   *  riguarda l'organizzazione che stiamo gestendo (l'AMM_ORG puo`
   *  cambiare il ruolo solo nella propria org). Combinato con
   *  `_isEdit` nel template per nascondere la matita in view. */
  _canEditOrgRuolo(uo: any): boolean {
    if (this.authenticationService.isSolaLettura()) { return false; }
    const rowOrgId = uo?.organizzazione?.id_organizzazione;
    if (rowOrgId == null) { return false; }
    // Determina l'org gestita: prefer state interno gia` popolato
    // dal subscribe (`_fromOrgManageIdOrg`), con fallback diretto
    // sullo snapshot della rotta (`route.snapshot.params['id']`)
    // per coprire eventuali race condition con il subscribe a
    // `route.data`/`route.params`.
    const fromState = this._fromOrgManage ? this._fromOrgManageIdOrg : '';
    const fromRoute = this.route.snapshot?.data?.['fromOrgManage']
      ? this.route.snapshot?.params?.['id']
      : '';
    const managedOrgId = fromState || fromRoute;
    if (!managedOrgId) { return false; }
    return String(rowOrgId) === String(managedOrgId);
  }

  /** Apre la dialog di cambio ruolo (usata anche
   *  dalla gestione organizzazione) per la riga
   *  dell'organizzazione corrente. Al successo invoca
   *  `PUT /organizzazioni/<orgId>/utenti/<utenteId>` con il
   *  nuovo `ruolo_organizzazione`, poi ricarica l'utente per
   *  aggiornare la tabella. */
  openEditOrgRuolo(uo: any): void {
    if (!this._canEditOrgRuolo(uo) || !this.id) { return; }
    const idOrg = this._fromOrgManageIdOrg;
    const ref = this.modalService.show(UtenteOrganizzazioneDialogComponent, {
      ignoreBackdropClick: true,
      ariaLabelledBy: 'utente-org-dialog-title',
      initialState: {
        mode: 'edit' as UtenteOrganizzazioneDialogMode,
        title: 'APP.UTENTI_ORG.TITLE.Edit',
        utente: { ...uo, id_utente: this.id, nome: this.utente?.nome, cognome: this.utente?.cognome },
        ruolo: (uo?.ruolo_organizzazione ?? null) as RuoloOrganizzazioneEnum | null,
        presetIdOrganizzazione: idOrg,
        presetNomeOrganizzazione: uo?.organizzazione?.nome ?? null
      }
    });
    ref.content?.onClose.subscribe((payload: { id_utente: string; ruolo_organizzazione: RuoloOrganizzazioneEnum | null } | null) => {
      if (!payload) { return; }
      this.apiService.putElementRelated('organizzazioni', idOrg, `utenti/${this.id}`, { ruolo_organizzazione: payload.ruolo_organizzazione }).subscribe({
        next: () => this._loadAll(),
        error: (err: any) => Tools.OnError(err)
      });
    });
  }

  /** True quando il BE ha popolato `organizzazione_partenza` o, in
   *  fallback retrocompat, esiste `organizzazione` legacy (decisione
   *  fallback "usare legacy organizzazione" per la UI "da X a Y"). */
  get _orgPartenzaForUi(): { nome?: string | null } | null {
    return this.utente?.organizzazione_partenza
      ?? this.utente?.organizzazione
      ?? null;
  }

  /**
   * Restituisce l'organizzazione "principale" dell'utente: la prima
   * della lista multi-org se popolata, altrimenti fallback sul campo
   * legacy `organizzazione`. Il form admin gestisce ancora una sola
   * associazione, quindi questa shape coerente serve a popolare il
   * dropdown e il control `id_organizzazione`.
   */
  private _getPrimaryOrg(u: any): any {
    return u?.organizzazioni?.[0]?.organizzazione ?? u?.organizzazione ?? null;
  }

  /**
   * Stringa markdown gia` tradotta da renderizzare nel banner
   * di approvazione cambio org. Estratta in un getter perche` la
   * direttiva `markdown` attribute di ngx-markdown legge il
   * contenuto del tag come testo statico al bootstrap: con `@if/
   * @else` interni non vede i grassetti `**...**` (il control
   * flow Angular si espande DOPO). Usato con
   * `<markdown [data]="_pendingMessage">`.
   */
  get _pendingMessage(): string {
    const partenzaNome = this._orgPartenzaForUi?.nome;
    const destinazioneNome = this.utente?.organizzazione_pending?.nome || '--';
    const key = partenzaNome
      ? 'APP.PROFILE.ORGANIZATION.PassaggioDaA'
      : 'APP.PROFILE.ORGANIZATION.PassaggioA';
    return this.translate.instant(key, {
      partenza: partenzaNome,
      destinazione: destinazioneNome
    });
  }

  ngOnInit() {
    this._registroVisibile = registroRisorsaVisibile(this.authenticationService, 'utente');
    this._statoArr = Object.values(Stato);
    const coordinatoreAbilitato = Tools.Configurazione?.utente?.coordinatore_abilitato !== false;
    // `referente_servizio` e' deprecato in favore di `utente_organizzazione`:
    // non lo proponiamo nelle nuove creazioni / modifiche, ma lo mostriamo
    // se gia' valorizzato sull'utente caricato (retrocompat).
    const baseRoles = Object.values(Ruolo).filter(r => r !== Ruolo.REFERENTE_SERVIZIO);
    this._ruoloArr = coordinatoreAbilitato
      ? baseRoles
      : baseRoles.filter(r => r !== Ruolo.COORDINATORE);

    // Origine `fromOrgManage` (membership evolutiva): segnalata via
    // `route.data` dalla rotta `organizzazione-manage/:id/utenti/:uid`.
    // Il param org-id e` `params['id']` (parent) e l'utente-id e`
    // `params['uid']` (child).
    this.route.data.subscribe(d => {
      if (d?.['fromOrgManage']) {
        this._fromOrgManage = true;
        // Nella gestione organizzazione l'utente è già raggiungibile: basta vedere le operazioni altrui
        this._registroVisibile = vedeOperazioniAltrui(this.authenticationService);
      }
    });

    this.route.params.subscribe(params => {
      if (this._fromOrgManage) {
        this._fromOrgManageIdOrg = params['id'] || '';
      }
      const utenteId = this._fromOrgManage ? params['uid'] : params['id'];
      if (utenteId && utenteId !== 'new') {
        this.id = utenteId;
        this._isDetails = true;
        this.configService.getConfig(this.model).subscribe(
          (config: any) => {
            this.config = config;
            this._loadAll();
          }
        );
      } else {
        this._isNew = true;
        this._isEdit = true;

        this._statoArr = Object.values(Stato).filter(s => s !== Stato.NON_CONFIGURATO && s !== Stato.PENDING_UPDATE);

        this._initBreadcrumb();

        this._loadClassiUtente();
        this._initClassiUtenteSelect([]);
        this._initOrganizzazioniSelect([]);
        // Default per i nuovi utenti: nessun ruolo globale e nessuna
        // organizzazione obbligatoria. La required su `id_organizzazione`
        // viene applicata dinamicamente da `_changeRuolo()` solo se il
        // ruolo selezionato e' `utente_organizzazione`.
        this._utente.ruolo = Ruolo.NESSUN_RUOLO;
        this._initForm({ ...this._utente });
        this._changeRuolo();
        this._spin = false;
      }
    });

    this.route.queryParams.subscribe((val) => {
      if (val.from === 'dashboard') {
        this._fromDashboard = true;
        this._dashboardSection = val.section || '';
        this._initBreadcrumb();
      }
      if (this._fromOrgManage && val.filtro) {
        this._fromOrgManageFiltro = val.filtro;
        this._initBreadcrumb();
      }
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes.id) {
      this.id = changes.id.currentValue;
      this._loadAll();
    }
    if (changes.utente) {
      const utente = changes.utente.currentValue;
      this.utente = utente.source;
      this.id = this.utente.id;
    }
  }

  ngAfterContentChecked(): void {
    this.desktop = (window.innerWidth >= 992);
  }

  _loadAll() {
    this._loadUtente();
    this._loadClassiUtente();
  }

  _hasControlError(name: string) {
    return !!(this.f[name].errors && this.f[name].touched);
  }

  get f(): { [key: string]: AbstractControl } {
    return this._formGroup.controls;
  }

  _initForm(data: any = null) {
    if (data) {
      let _group: any = {};
      Object.keys(data).forEach((key) => {
        let value = '';
        switch (key) {
          case 'email_aziendale':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [
              Validators.required,
              Validators.email,
              Validators.maxLength(255)
            ]);
            break;
          case 'email':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [
              Validators.email,
              Validators.maxLength(255)
            ]);
            break;
          case 'nome':
          case 'cognome':
          case 'principal':
          case 'telefono_aziendale':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [
              Validators.required,
              CustomValidators.notOnlyWhitespace,
              Validators.maxLength(255)
            ]);
            break;
          case 'stato':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [Validators.required]);
            break;
          case 'id_organizzazione':
            // La required e' dinamica: viene applicata da `_changeRuolo()`
            // solo quando il ruolo selezionato e' `utente_organizzazione`.
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, []);
            break;
          case 'telefono':
          case 'metadati':
          case 'note':
          case 'azienda_esterna':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [
              Validators.maxLength(255)
            ]);
            break;
          default:
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, []);
            break;
        }
      });
      this._formGroup = new FormGroup(_group);

      // Issue 350: precarica il valore corrente come opzione, cosi` l'ng-select
      // dell'azienda esterna lo mostra in edit anche prima di digitare.
      this._initAziendeEsterneSelect(data?.azienda_esterna ? [data.azienda_esterna] : []);

      if(this._isEdit) {
        const primaryOrg = this._getPrimaryOrg(this._utente);
        this._formGroup.controls.id_organizzazione.patchValue(primaryOrg?.id_organizzazione)
        this._formGroup.controls.id_organizzazione.updateValueAndValidity();
        this._formGroup.updateValueAndValidity();
      }

      if (this._utente.stato === Stato.PENDING_UPDATE) {
        this._statoArr = [Stato.PENDING_UPDATE];
        this._formGroup.get('stato')?.disable();
        this._formGroup.get('id_organizzazione')?.disable();
      } else if (this._utente.stato === Stato.NON_CONFIGURATO) {
        this._statoArr = Object.values(Stato).filter(s => s !== Stato.PENDING_UPDATE);
      } else {
        this._statoArr = Object.values(Stato).filter(s => s !== Stato.NON_CONFIGURATO && s !== Stato.PENDING_UPDATE);
      }

      // Issue 250: ruolo_pdnd modificabile solo dal gestore. Per gli altri
      // il control resta nel form ma disabilitato (sola lettura): cosi` il
      // valore corrente viene comunque reinviato dal PUT full-replace
      // (getRawValue include i control disabilitati) e non viene azzerato.
      if (!this._canEditRuoloPdnd) {
        this._formGroup.get('ruolo_pdnd')?.disable();
      }
    }
  }

  __onSave(body: any) {
    this._error = false;
    this._spin = true;
    
    const _body = this._prapareData(body);

    this.apiService.saveElement(this.model, _body).subscribe({
      next: (response: any) => {
        this.utente = new Utente({ ...response });
        this._utente = new Utente({ ...response });
        this.id = this.utente.id_utente;
        this._initBreadcrumb();
        const aux: any = {
          id_classe_utente: this.utente?.classi_utente?.id_classe_utente || null,
          nome: this.utente?.classi_utente?.nome || null
        }
        this._initClassiUtenteSelect([aux]);
        const primaryOrg = this._getPrimaryOrg(this.utente);
        this._initOrganizzazioniSelect([{
          id_organizzazione: primaryOrg?.id_organizzazione || null,
          descrizione: primaryOrg?.descrizione || null,
          nome: primaryOrg?.nome || null
        }]);
        this._spin = false;
        this._isEdit = false;
        this._isNew = false;
        this.save.emit({ id: this.id, utente: response, update: false });
        this.router.navigate([this.model, this.id], { replaceUrl: true });
      },
      error: (error: any) => {
        this._error = true;
        console.log('__onSave error', error);
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._spin = false;
      }
    });
  }

  __onUpdate(id: number, body: any) {
    this._error = false;
    this._spin = true;

    const _body = this._prapareData(body);

    this.apiService.putElement(this.model, id, _body).subscribe({
      next: (response: any) => {
        this._isEdit = !this._closeEdit;
        this.utente = new Utente({ ...response });
        this._utente = new Utente({ ...response });
        this.utente.ruolo = this._checkRuolo(response);
        this._utente.ruolo = this._checkRuolo(response);
        this.id = this.utente.id;
        this._spin = false;
        this.save.emit({ id: this.id, utente: response, update: true });
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._spin = false;
      }
    });
  }

  _prapareData(body: any) {
    let _classi: any[] | null = null;
    if (body.classi_utente?.length) {
      _classi = body.classi_utente.map((item: any) => item.id_classe_utente || item);
    }
    const _newBody: any = {
      ...body,
      ruolo: (body.ruolo == Ruolo.NESSUN_RUOLO) ? null : body.ruolo,
      // Issue 250: `nessuno` e` un valore reale (mai null). Va sempre inviato
      // (PUT full-replace): se assente il BE lo riporterebbe a `nessuno`.
      // Con PDND v1 il campo e` nascosto e `admin` sarebbe rifiutato (400
      // UT.400.RUOLO.PDND.DISABLED): si forza sempre `nessuno`.
      ruolo_pdnd: this._pdndV3 ? (body.ruolo_pdnd || RuoloPdnd.NESSUNO) : RuoloPdnd.NESSUNO,
    };

    // Multi-org: la PUT sincronizza le associazioni sull'elenco inviato (assente = tutte rimosse).
    // In modifica il form non le gestisce (tabella in sola lettura): si rimandano tutte, col loro ruolo.
    // In creazione l'unica associazione viene da `id_organizzazione` + `ruolo_organizzazione`.
    if (!this._isNew) {
      _newBody.organizzazioni = (this.utente?.organizzazioni || [])
        .filter((uo: any) => !!uo?.organizzazione?.id_organizzazione)
        .map((uo: any) => ({
          id_organizzazione: uo.organizzazione.id_organizzazione,
          ruolo_organizzazione: uo.ruolo_organizzazione ?? null
        }));
    } else if (body.id_organizzazione) {
      _newBody.organizzazioni = [{
        id_organizzazione: body.id_organizzazione,
        ruolo_organizzazione: body.ruolo_organizzazione || null
      }];
    } else {
      _newBody.organizzazioni = [];
    }

    delete _newBody.organizzazione;
    delete _newBody.organizzazione_pending;
    delete _newBody.id_organizzazione;
    delete _newBody.ruolo_organizzazione;
    delete _newBody.classi_utente;

    const result = this.utils._removeEmpty(_newBody);
    result.classi_utente = _classi;
    // `_removeEmpty` elimina array vuoti: re-iniettiamo `organizzazioni`
    // solo se non vuoto, altrimenti il BE riceve null/assente (utente
    // non associato).
    if (_newBody.organizzazioni?.length) {
      result.organizzazioni = _newBody.organizzazioni;
    }
    return result;
  }

  _onSubmit(form: any, close: boolean = true) {
    if (this._isEdit && this._formGroup.valid) {
      this._closeEdit = close;
      const rawForm = this._formGroup.getRawValue();
      if (this._isNew) {
        this.__onSave(rawForm);
      } else {
        this.__onUpdate(this.utente.id_utente, rawForm);
      }
    }
  }

  _deleteUser() {
    const initialState = {
      title: this.translate.instant('APP.TITLE.Attention'),
      messages: [
        this.translate.instant('APP.MESSAGE.AreYouSure')
      ],
      cancelText: this.translate.instant('APP.BUTTON.Cancel'),
      confirmText: this.translate.instant('APP.BUTTON.Confirm'),
      confirmColor: 'danger'
    };

    this._modalConfirmRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: initialState
    });
    this._modalConfirmRef.content.onClose.subscribe(
      (response: any) => {
        if (response) {
          this.apiService.deleteElement(this.model, this.utente.id_utente).subscribe({
            next: (response: any) => {
              this.router.navigate([this.model]);
            },
            error: (error: any) => {
              this._error = true;
              this._errorMsg = this.utils.GetErrorMsg(error);
            }
          });
        }
      }
    );
  }

  _loadUtente() {
    if (this.id) {
      this.utente = null;
      this.apiService.getDetails(this.model, this.id).subscribe({
        next: (response: any) => {
          this.utente = new Utente({ ...response });
          this._utente = new Utente({ ...response });

          this.utente.ruolo = this._checkRuolo(response);
          this._utente.ruolo = this._checkRuolo(response);

          // Deriva il ruolo per-organizzazione dalla prima associazione
          // (la lista `organizzazioni` riflette il modello multi-org).
          const firstOrg = response?.organizzazioni?.[0];
          this.utente.ruolo_organizzazione = firstOrg?.ruolo_organizzazione || null;
          this._utente.ruolo_organizzazione = firstOrg?.ruolo_organizzazione || null;
          
          const aux: any = {
            id_classe_utente: this.utente.classi_utente?.id_classe_utente || null,
            nome: this.utente.classi_utente?.nome || null
          }
          this._initClassiUtenteSelect([aux]);
          const primaryOrg = this._getPrimaryOrg(this.utente);
          if (primaryOrg) {
            this._initOrganizzazioniSelect([{
              id_organizzazione: primaryOrg.id_organizzazione || null,
              descrizione: primaryOrg.descrizione || null,
              nome: primaryOrg.nome || null
            }]);
          } else {
            this._initOrganizzazioniSelect([]);
          }
          
          this._initBreadcrumb();

          this._spin = false;
          // this.__initInformazioni();
        },
        error: (error: any) => {
          Tools.OnError(error);
          this._spin = false;
        }
      });
    }
  }

  _initBreadcrumb() {
    const _title = this.utente ? `${this.utente.nome} ${this.utente.cognome}` : this.translate.instant('APP.TITLE.New');
    if (this._fromOrgManage && this._fromOrgManageIdOrg) {
      // Gestione organizzazione (sezione Utenti) → <utente>
      this.breadcrumbs = [
        {
          label: 'APP.ORGANIZATION_MANAGE.Title',
          url: `/organizzazione-manage/${this._fromOrgManageIdOrg}/utenti`,
          type: 'link',
          params: this._fromOrgManageFiltro ? { filtro: this._fromOrgManageFiltro } : {}
        },
        { label: `${_title}`, url: '', type: 'title' }
      ];
    } else if (this._fromDashboard) {
      const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
      this.breadcrumbs = [
        { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams },
        { label: `${_title}`, url: '', type: 'title' }
      ];
    } else {
      this.breadcrumbs = [
        { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
        { label: 'APP.TITLE.Users', url: '/utenti', type: 'link' },
        { label: `${_title}`, url: '', type: 'title' }
      ];
    }
  }

  _clickTab(tab: string) {
    this._currentTab = tab;
  }

  _editUser() {
    this._isEdit = true;
    this._initForm({ ...this._utente });
    const primaryOrg = this._getPrimaryOrg(this._utente);
    primaryOrg ? this._initOrganizzazioniSelect([primaryOrg]) : this._initOrganizzazioniSelect([]);
    this._error = false;
    this._changeRuolo();
  }

  _onClose() {
    this.close.emit({ id: this.id, utente: this._utente });
  }

  _onSave() {
    this.save.emit({ id: this.id, utente: this._utente });
  }

  _onCancelEdit() {
    this._isEdit = false;
    this._error = false;
    this._errorMsg = '';
    if (this._isNew) {
      if (this._useRoute) {
        this.router.navigate([this.model]);
      } else {
        this.close.emit({ id: this.id, utente: null });
      }
    } else {
      this._utente = new Utente({ ...this.utente });
    }
  }

  onBreadcrumb(event: any) {
    if (this._useRoute) {
      if (event.params) {
        this.router.navigate([event.url], { queryParams: event.params });
      } else {
        this.router.navigate([event.url], { queryParamsHandling: 'preserve' });
      }
    } else {
      this._onClose();
    }
  }

  _loadClassiUtente() {
    this.apiService.getList('classi-utente').subscribe({
      next: (response: any) => {
        this._classi_utente = response.content;
      },
      error: (error: any) => {
        Tools.OnError(error);
      }
    });
  }

  _initClassiUtenteSelect(defaultValue: any[] = []) {
    this.classiUtente$ = concat(
      of(defaultValue),
      this.classiUtenteInput$.pipe(
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.classiUtenteLoading = true),
        switchMap((term: any) => {
          return this.getClassiUtente(term).pipe(
            catchError(() => of([])), // empty list on error
            tap(() => this.classiUtenteLoading = false)
          )
        })
      )
    );
  }

  getClassiUtente(term: string | null = null): Observable<any> {
    const _options: any = { params: { q: term, referente: true } };
    return this.apiService.getList('classi-utente', _options)
      .pipe(map(resp => {
        if (resp.Error) {
          throwError(() => resp.Error);
        } else {
          const _items = resp.content.map((item: any) => {
            return item;
          });
          return _items;
        }
      })
      );
  }

  _initOrganizzazioniSelect(defaultValue: any[] = []) {
    this.organizzazioni$ = concat(
      of(defaultValue),
      this.organizzazioniInput$.pipe(
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.organizzazioniLoading = true),
        switchMap((term: any) => {
          return this.getOrganizzazioni(term).pipe(
            catchError(() => of([])), // empty list on error
            tap(() => this.organizzazioniLoading = false)
          )
        })
      )
    );
  }

  /** Issue 350: typeahead delle aziende esterne (array di stringhe). */
  _initAziendeEsterneSelect(defaultValue: string[] = []) {
    this.aziendeEsterne$ = concat(
      of(defaultValue),
      this.aziendeEsterneInput$.pipe(
        filter(res => res !== null && res.length >= this.minLengthTerm),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.aziendeEsterneLoading = true),
        switchMap((term: any) => {
          return this.getAziendeEsterne(term).pipe(
            catchError(() => of([])),
            tap(() => this.aziendeEsterneLoading = false)
          )
        })
      )
    );
  }

  /** GET /aziende-esterne -> array di nomi (stringhe). */
  getAziendeEsterne(term: string | null = null): Observable<any> {
    const _options: any = { params: { q: term } };
    return this.apiService.getList('aziende-esterne', _options)
      .pipe(map((resp: any) => Array.isArray(resp) ? resp : (resp?.content || [])));
  }

  getOrganizzazioni(term: string | null = null): Observable<any> {
    const _options: any = { params: { q: term } };
    return this.apiService.getList('organizzazioni', _options)
      .pipe(map(resp => {
        if (resp.Error) {
          throwError(() => resp.Error);
        } else {
          const _items = resp.content.map((item: any) => {
            return item;
          });
          return _items;
        }
      })
      );
  }

  _compareClassiFn(item: any, selected: any) {
    return item.id_classe_utente === selected.id_classe_utente;
  }

  /**
   * Issue 229 evolutiva 3 — rifiuto della richiesta di cambio
   * organizzazione di un altro utente. Solo
   * gestore/coordinatore/AMM_ORG sull'org pending (stesso
   * filtro di authorization del PUT di approvazione).
   *
   * `DELETE /utenti/{id}/organizzazione-pending`. Stato finale
   * BE dipende dal contesto:
   * - utente con associazioni esistenti -> `abilitato`;
   * - utente nuovo da registrazione (nessuna assoc) ->
   *   `non_configurato`.
   */
  rejectOrganizationChange() {
    if (!this.utente?.organizzazione_pending?.id_organizzazione) {
      // safety net: il bottone dovrebbe gia` essere nascosto.
      return;
    }
    const initialState = {
      title: this.translate.instant('APP.PROFILE.ORGANIZATION.RejectTitle'),
      messages: [this.translate.instant('APP.PROFILE.ORGANIZATION.RejectWarning')],
      cancelText: this.translate.instant('APP.BUTTON.Cancel'),
      confirmText: this.translate.instant('APP.PROFILE.ORGANIZATION.RejectButton'),
      confirmColor: 'danger'
    };

    this._modalConfirmRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: initialState
    });
    this._modalConfirmRef.content.onClose.subscribe(
      (response: any) => {
        if (response) {
          this._error = false;
          this._errorMsg = '';
          this._spin = true;
          this.apiService.deleteElementRelated('utenti', this.utente.id_utente, 'organizzazione-pending').subscribe({
            next: (response: any) => {
              this.utente = new Utente({ ...response });
              this._utente = new Utente({ ...response });
              this.utente.ruolo = this._checkRuolo(response);
              this._utente.ruolo = this._checkRuolo(response);
              this._initForm({ ...this._utente });
              this._changeRuolo();
              const primaryOrg = this._getPrimaryOrg(this.utente);
              this._initOrganizzazioniSelect([{
                id_organizzazione: primaryOrg?.id_organizzazione || null,
                nome: primaryOrg?.nome || null
              }]);
              this._spin = false;
              this._isEdit = false;
              this.save.emit({ id: this.id, utente: response, update: true });
            },
            error: (error: any) => {
              this._error = true;
              this._errorMsg = this.utils.GetErrorMsg(error);
              this._spin = false;
            }
          });
        }
      }
    );
  }

  approveOrganizationChange() {
    // Il BE sostituisce l'associazione solo se la richiesta ha un'organizzazione di partenza,
    // altrimenti aggiunge la nuova mantenendo le esistenti.
    const partenza = this.utente?.organizzazione_partenza;
    const hasCurrentOrg = !!this._getPrimaryOrg(this.utente);
    const warningKey = partenza
      ? 'APP.PROFILE.ORGANIZATION.ApproveWarning'
      : (hasCurrentOrg ? 'APP.PROFILE.ORGANIZATION.ApproveWarningAddOrg' : 'APP.PROFILE.ORGANIZATION.ApproveWarningFirstOrg');
    const initialState = {
      title: this.translate.instant(partenza ? 'APP.PROFILE.ORGANIZATION.ApproveTitle' : 'APP.PROFILE.ORGANIZATION.ApproveTitleAdd'),
      messages: [
        this.translate.instant(warningKey, {
          partenza: partenza?.nome || '--',
          destinazione: this.utente?.organizzazione_pending?.nome || '--'
        })
      ],
      cancelText: this.translate.instant('APP.BUTTON.Cancel'),
      confirmText: this.translate.instant('APP.PROFILE.ORGANIZATION.ApproveButton'),
      confirmColor: partenza ? 'danger' : 'confirm'
    };

    this._modalConfirmRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: initialState
    });
    this._modalConfirmRef.content.onClose.subscribe(
      (response: any) => {
        if (response) {
          this._error = false;
          this._errorMsg = '';

          // Issue 229 evolutiva 2 — il BE non archivia + ricrea piu`,
          // mantiene lo stesso id_utente. Il payload deve contenere:
          //  - lo `stato` aggiornato a `abilitato` (la transizione che
          //    approva la richiesta in `pending_update`);
          //  - una sola entry in `organizzazioni` con
          //    `id_organizzazione == organizzazione_pending` e il ruolo
          //    scelto dall'approvatore;
          //  - i campi anagrafici dal form (principal, nome, cognome,
          //    telefono*, email*, ruolo globale).
          // Le altre associazioni esistenti restano server-side (NON
          // le re-inviamo).
          // In visualizzazione il form non e` inizializzato: i dati anagrafici sono quelli salvati.
          if (!this._isEdit) { this._initForm({ ...this._utente }); }
          const formValues = this._formGroup.getRawValue();
          // Issue 229 evolutiva 3 — gestore/coordinatore possono
          // ora scegliere "Nessun ruolo" (`_approvingRole === ''`)
          // -> mappato a `null` nel payload. AMM_ORG resta forzato
          // a `operatore_api` (selettore nascosto).
          const ruoloOrgTarget: RuoloOrganizzazione | null = this._canChooseApprovingRole
            ? (this._approvingRole || null)
            : RuoloOrganizzazione.OPERATORE_API;
          const _body: any = {
            ...formValues,
            stato: Stato.ABILITATO,
            ruolo: (formValues.ruolo == Ruolo.NESSUN_RUOLO) ? null : formValues.ruolo
          };
          // Rimuoviamo i campi legacy: il BE ora ricava org/ruolo dalla
          // entry in `organizzazioni`. Senza la delete, manderemmo dati
          // ridondanti / potenzialmente in conflitto.
          delete _body.organizzazione;
          delete _body.organizzazione_pending;
          delete _body.organizzazione_partenza;
          delete _body.id_organizzazione;
          delete _body.ruolo_organizzazione;
          delete _body.organizzazioni;

          // ATTENZIONE: `_removeEmpty` (utils.service.ts:351) filtra via
          // tutti i valori di tipo `object` (incluse le array). Vedi
          // riga 355: `typeof obj[k] !== "object"`. Costruiamo quindi
          // `organizzazioni` DOPO la chiamata, altrimenti l'array
          // verrebbe stripped dal payload (questo era il bug riscontrato:
          // il payload partiva senza la key `organizzazioni`).
          const body = this.utils._removeEmpty(_body);
          body.organizzazioni = [{
            id_organizzazione: this.utente.organizzazione_pending?.id_organizzazione,
            ruolo_organizzazione: ruoloOrgTarget
          }];

          this._spin = true;
          this.apiService.putElement(this.model, this.utente.id_utente, body).subscribe({
            next: (response: any) => {
              this.utente = new Utente({ ...response });
              this._utente = new Utente({ ...response });
              this.utente.ruolo = this._checkRuolo(response);
              this._utente.ruolo = this._checkRuolo(response);
              this._initForm({ ...this._utente });
              this._changeRuolo();
              const primaryOrg = this._getPrimaryOrg(this.utente);
              this._initOrganizzazioniSelect([{
                id_organizzazione: primaryOrg?.id_organizzazione || null,
                nome: primaryOrg?.nome || null
              }]);
              this._spin = false;
              this._isEdit = false;
              this.save.emit({ id: this.id, utente: response, update: true });
            },
            error: (error: any) => {
              this._error = true;
              this._errorMsg = this.utils.GetErrorMsg(error);
              this._spin = false;
            }
          });
        }
      }
    );
  }

  /**
   * Visibilita' del campo email personale (in coerenza col profilo).
   * Pilotata dal flag `AppConfig.Profile.showEmail` (default false).
   */
  get mostraEmail(): boolean {
    return this.appConfig?.AppConfig?.Profile?.showEmail === true;
  }

  /**
   * Visibilita' del campo telefono personale (default nascosto).
   * Pilotata dal flag `AppConfig.Profile.showPhone`.
   */
  get mostraTelefono(): boolean {
    return this.appConfig?.AppConfig?.Profile?.showPhone === true;
  }

  _changeRuolo(event: Event|null = null) {
    const role = this._formGroup.get('ruolo')?.value;
    const organizationFormControl = this._formGroup.get('id_organizzazione');
    if(!organizationFormControl){
      console.warn('organizationFormControl does not exist');
      return;
    }
    // L'organizzazione e' obbligatoria solo in creazione di un
    // nuovo utente quando il ruolo selezionato e'
    // `utente_organizzazione`. In modifica di un utente esistente
    // le associazioni multi-org sono gia` gestite (eventualmente
    // come array `organizzazioni[]`) e il control del form
    // mantiene solo l'associazione "principale" come backward
    // compatibility: non va forzato required.
    if(this._isNew && role === Ruolo.UTENTE_ORGANIZZAZIONE){
      organizationFormControl.setValidators([Validators.required]);
    } else {
      organizationFormControl.clearValidators();
    }
    organizationFormControl.updateValueAndValidity();
  }

  _checkRuolo(data: any) : Ruolo | null {
    return data?.ruolo || Ruolo.NESSUN_RUOLO;
  }
}
