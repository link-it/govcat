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
import { Router, ActivatedRoute, RouterModule } from '@angular/router';
import { AbstractControl, UntypedFormControl, UntypedFormGroup, Validators } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';

import { ConfigService, Tools, YesnoDialogBsComponent, COMPONENTS_IMPORTS } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { AuthenticationService } from '@app/services/authentication.service';
import { CustomValidators } from '@linkit/validators';

import { Dominio } from './dominio';
import { ROTTA_MIEI_DOMINI } from '../miei-domini/miei-domini';
import { registroRisorsaVisibile, vedeOperazioniAltrui } from '@app/views/registro-operazioni/registro-operazioni';

import { concat, Observable, of, Subject } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, filter, map, switchMap, tap } from 'rxjs/operators';
import { UtilService } from '@app/services/utils.service';

import { DominioCreateUpdateRequest } from './dominio-create-update';
import { dominioExistsValidator } from './dominio-exists.validator';

import { CommonModule } from '@angular/common';
import { HasPermissionDirective } from '@app/directives/has-permission/has-permission.directive';
import { TrimOnBlurDirective } from '@app/directives/trim-on-blur/trim-on-blur.directive';
import { NavigaDirective } from '@app/directives/naviga/naviga.directive';

@Component({
  selector: 'app-dominio-details',
  templateUrl: 'dominio-details.component.html',
  styleUrls: ['dominio-details.component.scss'],
  standalone: true,
  imports: [
    NavigaDirective,
    CommonModule,
    ...COMPONENTS_IMPORTS,
    RouterModule,
    HasPermissionDirective,
    TrimOnBlurDirective
  ]
})
export class DominioDetailsComponent implements OnInit, OnChanges, AfterContentChecked {
  static readonly Name = 'DominioDetailsComponent';
  readonly model: string = 'domini';

  @Input() id: number | null = null;
  @Input() dominio: any = null;
  @Input() config: any = null;

  @Output() close: EventEmitter<any> = new EventEmitter<any>();
  @Output() save: EventEmitter<any> = new EventEmitter<any>();

  appConfig: any;

  hasTab: boolean = true;
  tabs: any[] = [
    { label: 'Details', icon: 'details', link: 'details', enabled: true }
  ];
  _currentTab: string = 'details';

  _isDetails = true;

  _editable: boolean = false;
  _deleteable: boolean = false;
  _isEdit = false;
  _closeEdit = true;
  _isNew = false;
  /** Link al registro delle operazioni dell'oggetto. */
  _registroVisibile = false;
  _formGroup: UntypedFormGroup = new UntypedFormGroup({});
  _dominio: Dominio = new Dominio({});

  serviceProviders: any = null;

  organizzazioni$!: Observable<any[]>;
  organizzazioniInput$ = new Subject<string>();
  organizzazioniLoading: boolean = false;

  /** Soggetti referenti dell'organizzazione scelta: opzioni del soggetto referente. */
  _soggettiOrganizzazione: any[] = [];
  /** Altri soggetti selezionabili: soggetti referenti dell'organizzazione scelta, escluso il referente. */
  _altriSoggetti: any[] = [];
  /** Organizzazione scelta nel form, da cui si scelgono i soggetti. */
  _organizzazioneReferente: string | null = null;

  minLengthTerm = 1;

  _spin: boolean = true;
  desktop: boolean = false;

  _useRoute: boolean = true;

  breadcrumbs: any[] = [];

  _error: boolean = false;
  _errorMsg: string = '';

  _modalConfirmRef!: BsModalRef;

  _dominioPlaceHolder: string = './assets/images/logo-placeholder.png';
  _organizationLogoPlaceholder: string = './assets/images/organization-placeholder.png';
  _dominioLogoPlaceholder: string = './assets/images/dominio-placeholder.png';

  _organizations: any[] = [];
  _selectedDominio: any = null;

  _visibilitaEnum: any;

  readonly _urlFields: { name: string, label: string }[] = [
    { name: 'url_invocazione', label: 'APP.DOMINI.LABEL.UrlInvocazione' },
    { name: 'url_prefix_collaudo', label: 'APP.DOMINI.LABEL.UrlPrefixCollaudo' },
    { name: 'url_prefix_produzione', label: 'APP.DOMINI.LABEL.UrlPrefixProduzione' }
  ];

  anagrafiche: any;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly configService: ConfigService,
    public tools: Tools,
    public apiService: OpenAPIService,
    private readonly utils: UtilService,
    private readonly translate: TranslateService,
    private readonly modalService: BsModalService,
    private readonly authenticationService: AuthenticationService
  ) {}

  /**
   * Issue 229 evolutiva multi-org/domini — true quando il
   * componente e` montato sotto la route
   * `/organizzazione-manage/:id/domini/...`. In quel caso il
   * breadcrumb e la navigazione di ritorno puntano alla pagina
   * di gestione organizzazione (tab Domini) invece che alla
   * lista globale `/domini`.
   */
  _fromOrgManage: boolean = false;

  /** Aperto da "I miei domini" (`data.fromReferente`): il referente modifica il dominio, senza eliminarlo. */
  _fromReferente: boolean = false;
  /** Referenti (tipo `referente`) del dominio, per i permessi del referente. */
  _referentiDominio: any[] = [];

  /** Vero se l'utente puo` editare il dominio (mostra/abilita
      bottone "Modifica" e "Referenti"). Default su `hasPermission`
      (gestore/coordinatore via config BE). In contesto org-manage
      consentito anche all'`amministratore_organizzazione` della
      propria org (puo` gestire i domini di sua competenza pur
      senza il permesso BE globale sul menu `domini`). */
  get _canEditDominio(): boolean {
    if (this.authenticationService.hasPermission('domini', 'edit')) { return true; }
    if (this.authenticationService.isSolaLettura()) { return false; }
    if (this._isAmministratoreDaGestione) { return true; }
    if (this._fromReferente) {
      return this.authenticationService.canEditDominioReferente(this.dominio, this._referentiDominio);
    }
    return false;
  }

  /** Con il catalogo in sola lettura i referenti restano consultabili da chi potrebbe gestire il dominio. */
  get _canVedereReferenti(): boolean {
    if (this._canEditDominio) { return true; }
    return this.authenticationService.isSolaLettura()
      && (this.authenticationService.hasPermission('domini', 'view') || this._isAmministratoreDaGestione || this._fromReferente);
  }

  private get _isAmministratoreDaGestione(): boolean {
    return this._fromOrgManage && this.authenticationService.getCurrentOrganizationRole() === 'amministratore_organizzazione';
  }

  /** Eliminazione esclusa per il referente (resta ad amministratore e gestore). */
  get _canDeleteDominio(): boolean {
    return !this._fromReferente;
  }

  /** Voce "Elimina" del menu Altre azioni. */
  get _eliminaVisibile(): boolean {
    return this._canVedereReferenti && this._canDeleteDominio && this.authenticationService.hasPermission('domini', 'delete');
  }
  /** Id dell'organizzazione di contesto (parent route) quando
   *  `_fromOrgManage = true`. Vuoto altrimenti. */
  _orgManageId: string | null = null;

  /** Audit del dominio: nella gestione organizzazione resta nel suo contesto (breadcrumb dell'organizzazione). */
  get rottaRegistro(): any[] {
    return (this._fromOrgManage && this._orgManageId)
      ? ['/organizzazione-manage', this._orgManageId, 'domini', this.id, 'audit']
      : ['/domini', this.id, 'registro-operazioni'];
  }

  ngOnInit() {
    this._registroVisibile = registroRisorsaVisibile(this.authenticationService, 'dominio');
    this.appConfig = this.configService.getConfiguration();

    this._visibilitaEnum = ['privato', 'pubblico', 'riservato'];

    this.anagrafiche = this.utils.getAnagrafiche(['classi-utente']);

    // Issue 229 evolutiva multi-org/domini — leggiamo dal route
    // data il flag `fromOrgManage` (settato dalle child route
    // sotto `organizzazione-manage`). Le route nuove usano
    // `:idDominio` come param per il dominio (per non collidere
    // con `:id` che resta l'org di contesto); la legacy usa `:id`.
    this._fromOrgManage = !!this.route.snapshot.data?.['fromOrgManage'];
    this._fromReferente = !!this.route.snapshot.data?.['fromReferente'];
    // Nella gestione organizzazione il dominio è già raggiungibile: basta vedere le operazioni altrui
    if (this._fromOrgManage) { this._registroVisibile = vedeOperazioniAltrui(this.authenticationService); }

    this.route.params.subscribe(params => {
      if (this._fromOrgManage) {
        this._orgManageId = params['id'] || null;
      }
      const dominioParam = this._fromOrgManage
        ? params['idDominio']
        : params['id'];
      if (dominioParam && dominioParam !== 'new') {
        this.id = dominioParam;
        this._initBreadcrumb();
        this._isDetails = true;
        this.configService.getConfig(this.model).subscribe(
          (config: any) => {
            this.config = config;
            this._loadAll();
          }
        );
      } else {
        this._initBreadcrumb();
        this._initForm({ ...this._dominio });
        this._isNew = true;
        this._isEdit = true;
        this._spin = false;
      }
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes.id) {
      this.id = changes.id.currentValue;
      this._loadAll();
    }
    if (changes.dominio) {
      const dominio = changes.dominio.currentValue;
      this.dominio = dominio.source;
      this.id = this.dominio.id;
    }
  }

  ngAfterContentChecked(): void {
    this.desktop = (window.innerWidth >= 992);
  }

  _loadAll() {
    this._loadDominio();
  }

  _hasControlError(name: string) {
    return !!(this.f[name] && this.f[name].errors && this.f[name].touched);
  }

  get f(): { [key: string]: AbstractControl } {
    return this._formGroup.controls;
  }

  _initForm(data: any = null) {
    data.descrizione ? null : data.descrizione = '';
    if (data) {
      let _group: any = {};
      Object.keys(data).forEach((key) => {
        let value = '';
        switch (key) {
          case 'nome':
            value = data[key] ? data[key] : null;
            // Issue #271 — validatore async che verifica se esiste
            // gia` un altro dominio con lo stesso nome (anche su
            // organizzazioni diverse, non visibili all'AMM_ORG).
            // In edit mode `originalName = value` per non segnalare
            // errore quando il nome non viene modificato.
            _group[key] = new UntypedFormControl(value, [
              Validators.required,
              CustomValidators.notOnlyWhitespace,
              Validators.maxLength(255)
            ], [
              dominioExistsValidator(this.apiService, value || '')
            ]);
            break;
          case 'visibilita':
            value = data[key] ? data[key] : null;
            _group[key] = new UntypedFormControl(value, [Validators.required]);
            break;
          case 'classi': {
            const classi = (data[key] ? data[key] : []);
            _group[key] = new UntypedFormControl(classi.map((classe: any) => classe.id_classe_utente), [Validators.required]);
            break;
          }
          case 'soggetto_referente':
            value = data[key]?.id_soggetto ? data[key].id_soggetto : null;
            _group[key] = new UntypedFormControl(value, [Validators.required]);
            break;
          case 'soggetti': {
            const _idReferente = data.soggetto_referente?.id_soggetto;
            const _altri = (data[key] || []).filter((s: any) => s.id_soggetto !== _idReferente);
            _group[key] = new UntypedFormControl(_altri.map((s: any) => s.id_soggetto), []);
            break;
          }
          case 'descrizione':
            value = data[key] ? data[key] : null;
            _group[key] = new UntypedFormControl(value, [
              Validators.maxLength(255)
            ]);
            break;
          case 'deprecato':
          case 'skip_collaudo':
          case 'multi_adesione':
          case 'adesione_disabilitata':
            value = data[key] ? data[key] : false;
            _group[key] = new UntypedFormControl(value, []);
              break;
          default:
            value = data[key] ? data[key] : null;
            _group[key] = new UntypedFormControl(value, []);
            break;
        }
      });
      const _organizzazione = this._organizzazioneIniziale(data);
      _group['organizzazione'] = new UntypedFormControl(
        { value: _organizzazione?.id_organizzazione || null, disabled: this._organizzazioneFissa },
        [Validators.required]
      );
      this._formGroup = new UntypedFormGroup(_group);

      this._formGroup.get('visibilita')?.valueChanges.subscribe((value: any) => {
        this.checkClassiState(value, true);
      });

      this._enableDisableSkipCollaudo(data.soggetto_referente);
      this.checkClassiState(data.visibilita);
      this._bindAdesioneFlagsExclusion();
      this._organizzazioneReferente = _organizzazione?.id_organizzazione || null;
      this._initOrganizzazioniSelect(_organizzazione ? [_organizzazione] : []);
      this._loadSoggettiOrganizzazione();
    }
  }

  /** Solo gestore e coordinatore scelgono l'organizzazione; gli altri restano nella propria. */
  get _organizzazioneFissa(): boolean {
    return !(this.authenticationService.isGestore() || this.authenticationService.isCoordinatore());
  }

  /** Organizzazione proposta: quella del soggetto referente, per un nuovo dominio quella di sessione se fissa. */
  _organizzazioneIniziale(data: any): any {
    if (data?.soggetto_referente?.organizzazione) { return data.soggetto_referente.organizzazione; }
    return this._organizzazioneFissa ? this.authenticationService.getCurrentOrganization() : null;
  }

  /** Carica i soggetti referenti dell'organizzazione scelta. */
  _loadSoggettiOrganizzazione() {
    if (!this._isEdit && !this._isNew) { return; }
    if (!this._organizzazioneReferente) {
      this._soggettiOrganizzazione = [];
      this._altriSoggetti = [];
      return;
    }
    const _options: any = { params: { referente: true, id_organizzazione: this._organizzazioneReferente, size: 100 } };
    this.apiService.getList('soggetti', _options).subscribe({
      next: (resp: any) => {
        this._soggettiOrganizzazione = resp?.content || [];
        this._proponiSoggettoUnico();
        this._aggiornaAltriSoggetti();
      },
      error: () => {
        this._soggettiOrganizzazione = [];
        this._altriSoggetti = [];
      }
    });
  }

  /** Con un solo soggetto nell'organizzazione il referente è quello: si propone se non è già scelto. */
  _proponiSoggettoUnico() {
    const _referente = this._formGroup.get('soggetto_referente');
    if (this._soggettiOrganizzazione.length !== 1 || !_referente || _referente.value) { return; }
    const _unico = this._soggettiOrganizzazione[0];
    _referente.setValue(_unico.id_soggetto);
    this.onChangeSoggetto(_unico);
  }

  /**
   * "Altri soggetti": in modifica nascosto quando l'organizzazione scelta ha un solo soggetto,
   * in vista quando il dominio non ha altri soggetti.
   */
  get _altriSoggettiVisibili(): boolean {
    if (!this._isEdit) { return this._altriSoggettiDominio.length > 0; }
    return !this._organizzazioneReferente || this._soggettiOrganizzazione.length !== 1;
  }

  /** Altri soggetti selezionabili: i soggetti dell'organizzazione tranne il referente. */
  _aggiornaAltriSoggetti(idReferente: string | null = this._formGroup.get('soggetto_referente')?.value || null) {
    this._altriSoggetti = this._soggettiOrganizzazione.filter((s: any) => s.id_soggetto !== idReferente);
  }

  /** Altri soggetti del dominio in vista: tutti tranne il referente (default). */
  get _altriSoggettiDominio(): any[] {
    const _idReferente = this.dominio?.soggetto_referente?.id_soggetto;
    return (this.dominio?.soggetti || []).filter((s: any) => s.id_soggetto !== _idReferente);
  }

  /** "Adesione disabilitata" e' prevista solo se la configurazione consente servizi non sottoscrivibili. */
  get _consentiNonSottoscrivibile(): boolean {
    return !!Tools.Configurazione?.servizio?.consenti_non_sottoscrivibile;
  }

  /** "Adesione disabilitata" e "Multi adesione" si escludono a vicenda, come nei form servizio. */
  private _bindAdesioneFlagsExclusion() {
    const _disabilitata = this._formGroup.get('adesione_disabilitata');
    const _multi = this._formGroup.get('multi_adesione');
    if (!_disabilitata || !_multi) { return; }
    if (!this._consentiNonSottoscrivibile) { _disabilitata.setValue(false); }
    _disabilitata.valueChanges.subscribe((value: boolean) => { if (value && _multi.value) { _multi.setValue(false); } });
    _multi.valueChanges.subscribe((value: boolean) => { if (value && _disabilitata.value) { _disabilitata.setValue(false); } });
  }

  private checkClassiState(value: string, resetValue: boolean = false){
    const classiControl = this._formGroup.get('classi');
    if (!classiControl) return;

    if (resetValue) classiControl.setValue([]);

    if ('riservato' === value) {
      classiControl.setValidators([Validators.required]);
    } else {
      classiControl.clearValidators();
    }
    classiControl.updateValueAndValidity();
    this._formGroup.updateValueAndValidity();
  }

  _onServiceLoaded(event: any, field: string) {
    this._selectedDominio = event.target.dominios[0];
  }

  __onSave(body: any) {
    this._error = false;
    this._spin = true;
    
    const _body = {...body};
    _body.adesione_disabilitata = this._consentiNonSottoscrivibile ? !!body.adesione_disabilitata : false;
    _body.multi_adesione = !!body.multi_adesione;
    _body.id_soggetto_referente = body.soggetto_referente;
    delete _body.soggetto_referente;
    _body.id_soggetti = body.soggetti?.length ? body.soggetti : null;
    delete _body.soggetti;
    delete _body.organizzazione;
    this._removeNullProperties(_body);

    console.log('POST: ', _body)

    this.apiService.saveElement(this.model, _body).subscribe({
      next: (response: any) => {
        this.dominio = new Dominio({ ...response });
        this._dominio = new Dominio({ ...response });
        this.id = this.dominio.id_dominio;
        this._initBreadcrumb();

        this._spin = false;
        this._isEdit = false;
        this._isNew = false;
        // Issue 229 evolutiva multi-org/domini — dopo POST,
        // navigare al dettaglio mantenendo il contesto
        // (org-manage o globale).
        if (this._fromOrgManage && this._orgManageId) {
          this.router.navigate(['organizzazione-manage', this._orgManageId, 'domini', this.id], { replaceUrl: true });
        } else {
          this.router.navigate([this.model, this.id], { replaceUrl: true });
        }
      },
      error: (error: any) => {
        this._error = true;
        console.error('__onSave', error);
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._spin = false;
      }
    });
  }

  __onUpdate(id: number, body: any) {

    const _body: DominioCreateUpdateRequest = {
      nome: body.nome,
      visibilita: body.visibilita,
      classi: body.classi,
      id_soggetto_referente: body.soggetto_referente,
      id_soggetti: body.soggetti || [],
      descrizione: body.descrizione,
      tag: body.tag || null,
      deprecato: body.deprecato,
      url_invocazione: body.url_invocazione || null,
      url_prefix_collaudo: body.url_prefix_collaudo || null,
      url_prefix_produzione: body.url_prefix_produzione || null,
      skip_collaudo: body.skip_collaudo || false,
      multi_adesione: !!body.multi_adesione,
      adesione_disabilitata: this._consentiNonSottoscrivibile ? !!body.adesione_disabilitata : false,
    };

    this.apiService.putElement(this.model, id, _body).subscribe({
        next: (response: any) => {
          this._isEdit = !this._closeEdit;
          this.dominio = new Dominio({ ...response });
          this._dominio = new Dominio({ ...response });
          this.id = this.dominio.id;
          this.save.emit({ id: this.id, payment: response, update: true });
        },
        error: (error: any) => {
          this._error = true;
          this._errorMsg = this.utils.GetErrorMsg(error);
        }
    });
  }

  _onSubmit(form: any, close: boolean = true) {
    if (this._isEdit && this._formGroup.valid) {
      this._closeEdit = close;
      if (this._isNew) {
        this.__onSave(form);
      } else if (this._cambiaOrganizzazione()) {
        this._confermaCambioOrganizzazione(() => this.__onUpdate(this.dominio.id_dominio, form));
      } else {
        this.__onUpdate(this.dominio.id_dominio, form);
      }
    }
  }

  /** Vero se il nuovo soggetto referente sposta il dominio in un'altra organizzazione. */
  _cambiaOrganizzazione(): boolean {
    const _attuale = this.dominio?.soggetto_referente?.organizzazione?.id_organizzazione;
    return !!_attuale && !!this._organizzazioneReferente && (_attuale !== this._organizzazioneReferente);
  }

  _confermaCambioOrganizzazione(onConfirm: () => void) {
    const initialState = {
      title: this.translate.instant('APP.TITLE.Attention'),
      messages: [
        this.translate.instant('APP.DOMINI.MESSAGE.ConfirmChangeOrganization')
      ],
      cancelText: this.translate.instant('APP.BUTTON.Cancel'),
      confirmText: this.translate.instant('APP.BUTTON.Confirm'),
      confirmColor: 'confirm'
    };
    this._modalConfirmRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: initialState
    });
    this._modalConfirmRef.content.onClose.subscribe((response: any) => {
      if (response) { onConfirm(); }
    });
  }

  _deleteDominio() {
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
          this.apiService.deleteElement(this.model, this.dominio.id_dominio).subscribe({
            next: (response) => {
              // Dopo delete si torna alla lista d'origine (sezione
              // Domini della gestione organizzazione o lista globale).
              if (this._fromOrgManage && this._orgManageId) {
                this.router.navigate(['organizzazione-manage', this._orgManageId, 'domini']);
              } else {
                this.router.navigate([this.model]);
              }
            },
            error: (error) => {
              this._error = true;
              this._errorMsg = this.utils.GetErrorMsg(error);
            }
          });
        }
      }
    );
  }

  _downloadAction(event: any) {
    // Dummy
  }

  _loadDominio() {
    if (this.id) {
      this._spin = true;
      this.dominio = null;

      this.apiService.getDetails(this.model, this.id).subscribe({
        next: (response: any) => {
          this.dominio = response;
          this._dominio = new Dominio({ ...response });
          this._initBreadcrumb();

          this._enableDisableSkipCollaudo(this.dominio.soggetto_referente);
      
          this._initForm({...this.dominio});
          this._loadReferentiDominio();

          this._spin = false;
        },
        error: (error: any) => {
          Tools.OnError(error);
          this._spin = false;
        }
      });
    }
  }

  /** Solo da "I miei domini": i referenti del dominio decidono se il referente in sessione può modificarlo. */
  _loadReferentiDominio() {
    if (!this._fromReferente || !this.id) { return; }
    const _options: any = { params: { tipo_referente: 'referente', size: 100 } };
    this.apiService.getDetails(this.model, this.id, 'referenti', _options).subscribe({
      next: (response: any) => { this._referentiDominio = response?.content || []; },
      error: () => { this._referentiDominio = []; }
    });
  }

  _initOrganizzazioniSelect(defaultValue: any[] = []) {
    this.organizzazioni$ = concat(
      of(defaultValue),
      this.organizzazioniInput$.pipe(
        filter((term: string) => term !== null && term.length >= this.minLengthTerm),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.organizzazioniLoading = true),
        switchMap((term: string) => this.getOrganizzazioni(term).pipe(
          catchError(() => of([])),
          tap(() => this.organizzazioniLoading = false)
        ))
      )
    );
  }

  /** Organizzazioni con soggetti referenti. */
  getOrganizzazioni(term: string | null = null): Observable<any[]> {
    const _options: any = { params: { q: term, referente: true } };
    return this.apiService.getList('organizzazioni', _options).pipe(map((resp: any) => resp?.content || []));
  }

  /** Skip attivo non disattivabile: lo usano servizi o adesioni del dominio. */
  get skipCollaudoVincolato(): boolean {
    return !!this.dominio?.vincola_skip_collaudo && !!this.dominio?.skip_collaudo;
  }

  _enableDisableSkipCollaudo(soggetto: any) {
    if (soggetto?.skip_collaudo) {
      // Il vincolo impedisce solo di disattivare uno skip già attivo
      if (this.skipCollaudoVincolato) {
        this._formGroup.get('skip_collaudo')?.disable();
      } else {
        this._formGroup.get('skip_collaudo')?.enable();
      }
    } else {
      this._formGroup.get('skip_collaudo')?.disable();
    }
  }

  /** Cambio di organizzazione: soggetto referente e altri soggetti vanno scelti di nuovo. */
  onChangeOrganizzazione(event: any) {
    const _organizzazione = event?.id_organizzazione || null;
    if (_organizzazione === this._organizzazioneReferente) { return; }
    this._organizzazioneReferente = _organizzazione;
    this._formGroup.get('soggetto_referente')?.setValue(null);
    this._formGroup.get('soggetti')?.setValue([]);
    this._enableDisableSkipCollaudo(null);
    this._soggettiOrganizzazione = [];
    this._altriSoggetti = [];
    this._loadSoggettiOrganizzazione();
  }

  /** Cambio del soggetto referente: gli altri soggetti restano, tranne il nuovo referente. */
  onChangeSoggetto(event: any) {
    this._enableDisableSkipCollaudo(event);
    const _idReferente = event?.id_soggetto || null;
    const _altri = this._formGroup.get('soggetti');
    if (_idReferente) {
      _altri?.setValue((_altri.value || []).filter((id: string) => id !== _idReferente));
    }
    this._aggiornaAltriSoggetti(_idReferente);
  }

  _initBreadcrumb() {
    let _title: string;
    if (this.dominio) {
      _title = this.dominio.nome;
    } else if (this.id) {
      _title = `${this.id}`;
    } else {
      _title = this.translate.instant('APP.TITLE.New');
    }
    if (this._fromOrgManage && this._orgManageId) {
      // Dominio aperto dalla gestione organizzazione: il breadcrumb
      // riporta alla sezione Domini invece che alla lista globale.
      this.breadcrumbs = [
        { label: 'APP.ORGANIZATION_MANAGE.Title', url: '', type: 'title', iconBs: 'buildings' },
        { label: 'APP.ORGANIZATION_MANAGE.TabDomini', url: `/organizzazione-manage/${this._orgManageId}/domini`, type: 'link' },
        { label: `${_title}`, url: '', type: 'title' }
      ];
      return;
    }
    if (this._fromReferente) {
      this.breadcrumbs = [
        { label: 'APP.MIEI_DOMINI.Title', url: ROTTA_MIEI_DOMINI, type: 'link', iconBs: 'diagram-3' },
        { label: `${_title}`, url: '', type: 'title' }
      ];
      return;
    }
    this.breadcrumbs = [
      { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
      { label: 'APP.LABEL.Domain', url: '/domini', type: 'link' },
      { label: `${_title}`, url: '', type: 'title' }
    ];
  }

  _clickTab(tab: string) {
    this._currentTab = tab;
  }

  _dummyAction(event: any, param: any) {
    console.log(event, param);
  }

  _editDominio() {
    this._isEdit = true;
    this._initForm({ ...this._dominio });
    this._error = false;
  }

  _onClose() {
    this.close.emit({ id: this.id, dominio: this._dominio });
  }

  _onSave() {
    this.save.emit({ id: this.id, dominio: this._dominio });
  }

  _onCancelEdit() {
    this._isEdit = false;
    this._error = false;
    this._errorMsg = '';
    if (this._isNew) {
      if (this._useRoute) {
        // Annullata la creazione: si rientra al contesto d'origine.
        if (this._fromOrgManage && this._orgManageId) {
          this.router.navigate(['organizzazione-manage', this._orgManageId, 'domini']);
        } else {
          this.router.navigate([this.model]);
        }
      } else {
        this.close.emit({ id: this.id, dominio: null });
      }
    } else {
      this._dominio = new Dominio({ ...this.dominio });
    }
  }

  onBreadcrumb(event: any) {
    if (this._useRoute) {
      // Un URL con query param va navigato per intero: `router.navigate([url])`
      // lo tratterebbe come segmento del path.
      const url: string = event?.url || '';
      if (url.includes('?')) {
        this.router.navigateByUrl(url);
      } else {
        this.router.navigate([url]);
      }
    } else {
      this._onClose();
    }
  }

  _removeNullProperties(obj: any) {
    Object.keys(obj).forEach((k: string) => {
      if (obj[k] == null) {
        delete obj[k];
      }
    });
  }

  _isVisibilita(type: string) {
    return (this.f['visibilita'] && this.f['visibilita'].value === type);
  }
}
