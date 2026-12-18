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
import { AfterContentChecked, Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, ViewChild } from '@angular/core';
import { Router, ActivatedRoute, RouterModule } from '@angular/router';
import { AbstractControl, FormControl, FormGroup, Validators } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';

import { COMPONENTS_IMPORTS, ConfigService, Tools, EventsManagerService, EventType, YesnoDialogBsComponent } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { AuthenticationService } from '@app/services/authentication.service';
import { UtilService, Certificato } from '@app/services/utils.service';
import { CustomValidators } from '@linkit/validators';

import { concat, Observable, of, Subject, throwError } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, filter, map, switchMap, tap } from 'rxjs/operators';

import { Client, PeriodEnum, Soggetto } from './client';

import { DatiSpecItem, CommonName, DoubleCert, Datispecifici } from './clientUpdate';

import {
    AuthType,
    CertificateMode,
    ClientDialogInput,
    FormConfig,
    Scenario,
    computeFormConfig,
} from '@app/views/adesioni/adesione-configurazione-wizard/adesione-lista-clients/client-dialog-state';
import {
    ClientAuthFormComponent,
    ClientAuthFormInput,
} from '@app/components/client-auth-form/client-auth-form.component';

const fake_stato = [ 'nuovo', 'configurato'];
const fake_ambiente = [ 'collaudo', 'produzione'];

import * as _ from 'lodash';
declare const saveAs: any;

import { CommonModule } from '@angular/common';
import { ErrorViewComponent } from '@app/components/error-view/error-view.component';
import { registroRisorsaVisibile } from '@app/views/registro-operazioni/registro-operazioni';
import { NavigaDirective } from '@app/directives/naviga/naviga.directive';

@Component({
  selector: 'app-client-details',
  templateUrl: 'client-details.component.html',
  styleUrls: ['client-details.component.scss'],
  standalone: true,
  imports: [
    NavigaDirective,
    CommonModule,
    ...COMPONENTS_IMPORTS,
    RouterModule,
    ErrorViewComponent,
    ClientAuthFormComponent,
  ]
})
export class ClientDetailsComponent implements OnInit, OnChanges, AfterContentChecked {
  static readonly Name = 'ClientDetailsComponent';
  readonly model: string = 'client';

  @Input() id: number | null = null;
  @Input() client: any = null;
  @Input() config: any = null;

  @Output() close: EventEmitter<any> = new EventEmitter<any>();
  @Output() save: EventEmitter<any> = new EventEmitter<any>();

  @ViewChild('cambiaStatoTemplate') cambiaStatoTemplate!: any;

  _title: string = '';

  appConfig: any;

  hasTab: boolean = true;
  tabs: any[] = [
    { label: 'Details', icon: 'details', link: 'details', enabled: true }
  ];
  _currentTab: string = 'details';

  _isDetails = true;

  _isEdit = false;
  _closeEdit = true;
  _isNew = false;
  /** Link al registro delle operazioni dell'oggetto. */
  _registroVisibile = false;
  _formGroup: FormGroup = new FormGroup({});
  _client: Client = new Client({});

  _statoFormGroup: FormGroup = new FormGroup({});

  _descrittoreCtrl: FormControl = new FormControl('', [Validators.required]);
  _descrittoreCtrl_generato_CSR: FormControl = new FormControl('', [Validators.required]);
  _descrittoreCtrl_module: FormControl = new FormControl('', [Validators.required]);

  _descrittoreCtrl_firma: FormControl = new FormControl('', [Validators.required]);
  _descrittoreCtrl_generato_firma: FormControl = new FormControl('', [Validators.required]);
  _descrittoreCtrl_generato_CSR_firma: FormControl = new FormControl('', [Validators.required]);
  _descrittoreCtrl_module_firma: FormControl = new FormControl('', [Validators.required]);

  _authorizations: any[] = [];

  userProviders: any = null;

  _spin: boolean = true;
  desktop: boolean = false;

  _useRoute: boolean = true;

  breadcrumbs: any[] = [];

  _error: boolean = false;
  _errorMsg: string = '';
  _errors: any[] = [];
  _fromStatus: string = '';
  _toStatus: string = '';

  _modalConfirmRef!: BsModalRef;
  _modalCambiaStatoRef!: BsModalRef;

  _tipoCertificatoEnum: Array<any> = [];
  _statoEnum: Array<any> = [];
  _ambienteEnum: Array<any> = [];
  _authTypeEnum: Array<any> = [];

  /**
   * FormConfig derivata — fonte di verita' per visibilita'/enabled/required
   * di tutti i campi auth-related. Rivalutata via `_recomputeFormConfig()`
   * dopo ogni cambio di auth_type / tipo_certificato[_firma] / stato.
   *
   * Le flag storiche `_is*` sono ora getter che leggono `_formConfig`.
   */
  _formConfig: FormConfig = computeFormConfig({
      scenario: { kind: 'new' },
      authType: 'no_dati',
      certAuth: { kind: 'none' },
      certSign: { kind: 'none' },
      isModifiable: true,
      credentialsMode: 'toggle',
      riusoObbligatorio: false,
      clientsRiusoCount: 0,
      showIpFruizione: false,
      showRateLimiting: false,
      showFinalita: false,
      authTypeEditable: false,
      statoNuovo: false,
  });

  get _isFornito(): boolean { return this._formConfig.certAuth.mode.kind === 'fornito'; }
  get _isRichiesto_cn(): boolean { return this._formConfig.certAuth.mode.kind === 'richiesto_cn'; }
  get _isRichiesto_csr(): boolean { return this._formConfig.certAuth.mode.kind === 'richiesto_csr'; }
  _ip_richiesto: boolean = false;
  get _show_erogazione_ip_fruizione(): boolean { return this._formConfig.fields.ip_fruizione.visible; }
  get _show_erogazione_rate_limiting(): boolean { return this._formConfig.fields.rate_limiting.visible; }
  get _show_erogazione_finalita(): boolean { return this._formConfig.fields.finalita.visible; }

  _downloading: boolean = false;
  _deleting: boolean = false;

  _tipoAllegati: string = '';
  
  _certificato_generato: any = {};
  _certificato_generato_firma: any = {};
  _certificato_generato_csr: any = {};
  _certificato_generato_csr_firma: any = {};

  _richiesta: any = {};
  _modulo_richiesta: any = {};
  _certificato_fornito: any = {};
  _certificato_fornito_firma: any = {};
  
  get _isFornito_firma(): boolean { return this._formConfig.certSign.mode.kind === 'fornito'; }
  get _isRichiesto_cn_firma(): boolean { return this._formConfig.certSign.mode.kind === 'richiesto_cn'; }
  get _isRichiesto_csr_firma(): boolean { return this._formConfig.certSign.mode.kind === 'richiesto_csr'; }

  _certificato_csr: any = {};
  _certificato_csr_firma: any = {};
  _modulo_richiesta_csr: any = {};
  _modulo_richiesta_csr_firma: any = {};

  _isAnyCertificateUpdated: boolean = false;

  _auth_type: any = null;

  get _isNoDati(): boolean { return this._formConfig.authType === 'no_dati'; }
  get _isIndirizzoIP(): boolean { return this._formConfig.authType === 'indirizzo_ip'; }
  get _isHttpBasic(): boolean { return this._formConfig.authType === 'http_basic'; }
  get _isOauthAuthCode(): boolean { return this._formConfig.authType === 'oauth_authorization_code'; }
  get _isOauthClientCredentials(): boolean { return this._formConfig.authType === 'oauth_client_credentials'; }
  get _isHttps(): boolean { return this._formConfig.authType === 'https'; }
  get _isHttpsSign(): boolean { return this._formConfig.authType === 'https_sign'; }
  get _isPdnd(): boolean { return this._formConfig.authType === 'pdnd'; }
  get _isHttpsPdnd(): boolean { return this._formConfig.authType === 'https_pdnd'; }
  get _isHttpsPdndSign(): boolean { return this._formConfig.authType === 'https_pdnd_sign'; }
  get _isSign(): boolean { return this._formConfig.authType === 'sign'; }
  get _isSignPdnd(): boolean { return this._formConfig.authType === 'sign_pdnd'; }

  organizzazioni$!: Observable<any[]>;
  organizzazioniInput$ = new Subject<string>();
  organizzazioniLoading: boolean = false;

  soggetti$!: Observable<any[]>;
  soggettiInput$ = new Subject<string>();
  soggettiLoading: boolean = false;
  
  minLengthTerm = 1;

  _isStato_nuovo: boolean = false;

  _hideSoggettoDropdown: boolean = true;
  _elencoSoggetti: any[] = [];

  _isClientUsedInSomeAdesioni: boolean = false;

  ratePeriods: any[] = [
    {'value': PeriodEnum.Giorno, 'label': 'APP.LABEL.Giorno'},
    {'value': PeriodEnum.Ora, 'label': 'APP.LABEL.Ora'},
    {'value': PeriodEnum.Minuti, 'label': 'APP.LABEL.Minuto'}
  ];

  _fromDashboard: boolean = false;
  _dashboardSection: string = '';
  /** Origine "adesione": il client e` stato aperto dal wizard
   * adesione (link `goToClient`). Permette di ricostruire il
   * breadcrumb fino al servizio/adesione di provenienza. */
  _fromAdesione: boolean = false;
  _fromAdesioneIdAdesione: string = '';
  _fromAdesioneIdServizio: string = '';

  /** Stato di caricamento per il recupero on-demand del secret
      via `GET /client/{id}/client-secret`. */
  _secretLoading: boolean = false;

  debugMandatoryFields: boolean = false;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly translate: TranslateService,
    private readonly modalService: BsModalService,
    private readonly configService: ConfigService,
    public tools: Tools,
    private readonly apiService: OpenAPIService,
    private readonly authenticationService: AuthenticationService,
    private readonly utils: UtilService,
    private readonly eventsManagerService: EventsManagerService
  ) { }

  ngOnInit() {
    this._registroVisibile = registroRisorsaVisibile(this.authenticationService, 'client');
    this.appConfig = this.configService.getConfiguration();

    this._statoEnum = fake_stato;
    this._ambienteEnum = fake_ambiente;
    if (Tools.Configurazione) {
      this._loadAuthTypes();
    }

    this.route.params.subscribe(params => {
      if (params['id'] && params['id'] !== 'new') {
        this.id = params['id'];
        this._initBreadcrumb();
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

        this._initBreadcrumb();
        this._initSoggettiSelect([]);
        this._initOrganizzazioniSelect([]);
        this._initForm({ ...this._client });

        this._spin = false;
      }
    });

    this.route.queryParams.subscribe((val) => {
      if (val.from === 'dashboard') {
        this._fromDashboard = true;
        this._dashboardSection = val.section || '';
        this._initBreadcrumb();
      } else if (val.from === 'adesione') {
        this._fromAdesione = true;
        this._fromAdesioneIdAdesione = val.id_adesione || '';
        this._fromAdesioneIdServizio = val.id_servizio || '';
        this._initBreadcrumb();
      }
    });

    this.eventsManagerService.on(EventType.PROFILE_UPDATE, (action: any) => {
      this._loadAuthTypes();
      this.initTipiCertificato();
    });
  }

  /** Catalogo in sola lettura per l'utente corrente. */
  get _solaLettura(): boolean {
    return this.authenticationService.isSolaLettura();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes.id) {
      this.id = changes.id.currentValue;
      this._loadAll();
    }
    if (changes.user) {
      const user = changes.user.currentValue;
      this.client = user.source;
      this.id = this.client.id;
    }
  }

  ngAfterContentChecked(): void {
    this.desktop = (window.innerWidth >= 992);
  }

  _loadAll() {
    this._loadClient();
  }

  _hasControlError(name: string) {
    return !!(this.f[name].errors && this.f[name].touched);
  }

  get f(): { [key: string]: AbstractControl } {
    return this._formGroup.controls;
  }

  get fRate(): { [key: string]: AbstractControl } {
    return (this._formGroup.get('rate_limiting') as FormGroup).controls;
  }

  _hasRateControlError(name: string) {
    return (this.fRate[name].errors && this.fRate[name].touched);
  }

  _initForm(data: any = null) {
    if (data) {
      // Le flag `_isFornito`/`_isRichiesto_*` sono ora getter derivati da
      // `_formConfig`. Invece di preimpostarle via l'ex `_checkTipoCertificato`
      // leggiamo direttamente da `data.dati_specifici` per decidere i rami
      // di patching, poi chiamiamo `_recomputeFormConfig()` alla fine per
      // allineare `_formConfig` (e quindi le flag) al form appena costruito.
      const dsAuthType = data.dati_specifici?.auth_type as string | null | undefined;
      const dsTipoCert = data.dati_specifici?.certificato_autenticazione?.tipo_certificato as string | null | undefined;
      const dsTipoCertFirma = data.dati_specifici?.certificato_firma?.tipo_certificato as string | null | undefined;
      const authTypeRequiresAuthCert = (dsAuthType === 'https' || dsAuthType === 'https_pdnd' || dsAuthType === 'https_sign' || dsAuthType === 'https_pdnd_sign');
      const authTypeRequiresSignCert = (dsAuthType === 'https_sign' || dsAuthType === 'https_pdnd_sign' || dsAuthType === 'sign' || dsAuthType === 'sign_pdnd');
      const isFornitoInit = authTypeRequiresAuthCert && dsTipoCert === 'fornito';
      const isRichiestoCnInit = authTypeRequiresAuthCert && dsTipoCert === 'richiesto_cn';
      const isRichiestoCsrInit = authTypeRequiresAuthCert && dsTipoCert === 'richiesto_csr';
      const isFornitoFirmaInit = authTypeRequiresSignCert && dsTipoCertFirma === 'fornito';
      const isRichiestoCnFirmaInit = authTypeRequiresSignCert && dsTipoCertFirma === 'richiesto_cn';
      const isRichiestoCsrFirmaInit = authTypeRequiresSignCert && dsTipoCertFirma === 'richiesto_csr';
      const isHttpBasicInit = dsAuthType === 'http_basic';
      const isPdndFamilyInit = dsAuthType === 'pdnd' || dsAuthType === 'https_pdnd' || dsAuthType === 'https_pdnd_sign' || dsAuthType === 'sign_pdnd' || dsAuthType === 'oauth_client_credentials';
      const isOauthAuthCodeInit = dsAuthType === 'oauth_authorization_code';

      let _group: any = {};
      Object.keys(data).forEach((key) => {
        let value = '';
        switch (key) {
          case 'auth_type':
            value = data.dati_specifici?.auth_type ? data.dati_specifici?.auth_type : null;
            _group[key] = new FormControl({ value: value, disabled: true }, []);
            break;
          case 'finalita':
            value = data.dati_specifici?.finalita || null;
            _group[key] = new FormControl(value, [Validators.pattern(/^[0-9A-F]{8}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{12}$/i)]);
            break;
          case 'nome':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [Validators.required, CustomValidators.notOnlyWhitespace]);
            break;
          case 'ambiente':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [Validators.required]);
            break;
          case 'tipo_certificato':
          case 'tipo_certificato_firma':
            // Client class dichiara queste property come `Array<any> = []`
            // ma semanticamente sono stringhe ('fornito' / 'richiesto_cn' /
            // 'richiesto_csr'). Inizializziamo a null per evitare che l'
            // ng-select del componente condiviso riceva `[]` come valore
            // iniziale (non matcha alcuna opzione e non emette (change)).
            _group[key] = new FormControl(null, []);
            break;
          default:
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, []);
            break;
        }
      });

      _group['rate_limiting'] = new FormGroup({
        quota: new FormControl({value: data?.rate_limiting?.quota || null, disabled: false}),
        periodo: new FormControl({value: data?.rate_limiting?.periodo || PeriodEnum.Giorno, disabled: false}),
      }),

      this._formGroup = new FormGroup(_group);

      const controls = this._formGroup.controls;

      (controls.stato.value == 'nuovo') ? this._isStato_nuovo = true : this._isStato_nuovo = false;

      if (!this._isNew) {
        controls.id_organizzazione.patchValue(data.soggetto.organizzazione.id_organizzazione)
        controls.id_soggetto.patchValue(data.soggetto.id_soggetto)
      }

      if (isFornitoInit) {
        controls.tipo_certificato.patchValue('fornito');
        data ? this._certificato_fornito = data.dati_specifici.certificato_autenticazione.certificato : this._certificato_fornito = null;
        this._descrittoreCtrl.patchValue(data.dati_specifici.certificato_autenticazione.certificato);
        controls.cert_fornito_filename.patchValue(data.dati_specifici.certificato_autenticazione.certificato.filename);
        controls.cert_fornito_filename.setValidators(Validators.required);
      }

      if (isRichiestoCnInit) {
        controls.tipo_certificato.patchValue('richiesto_cn');
        data.dati_specifici.certificato_autenticazione?.cn ? controls.cn.patchValue(data.dati_specifici.certificato_autenticazione.cn) : controls.cn.patchValue('') ;
        controls.cn.setValidators(Validators.required);
        if (data.dati_specifici.certificato_autenticazione.certificato){
          data ? this._certificato_generato = data.dati_specifici.certificato_autenticazione.certificato : this._certificato_generato = null;
          this._descrittoreCtrl.patchValue(data.dati_specifici.certificato_autenticazione.certificato);
          controls.cert_generato_filename.patchValue(data.dati_specifici.certificato_autenticazione.certificato.filename);
        }
        if (!this._isStato_nuovo) {
          controls.cert_generato_filename.setValidators(Validators.required);
        }
      }

      if (isRichiestoCsrInit) {
        controls.tipo_certificato.patchValue('richiesto_csr');
        data ? this._certificato_csr = data.dati_specifici.certificato_autenticazione.richiesta : this._certificato_csr = null;
        data ? this._modulo_richiesta_csr = data.dati_specifici.certificato_autenticazione.modulo_richiesta : this._modulo_richiesta_csr = null;
        
        this._descrittoreCtrl.patchValue(data.dati_specifici.certificato_autenticazione.richiesta);
        controls.csr_modulo_ric_filename.patchValue(data.dati_specifici.certificato_autenticazione.richiesta.filename);
        controls.csr_modulo_ric_filename.setValidators(Validators.required);
        
        this._descrittoreCtrl_module.patchValue(data.dati_specifici.certificato_autenticazione.modulo_richiesta);
        controls.csr_richiesta_filename.patchValue(data.dati_specifici.certificato_autenticazione.modulo_richiesta.filename)
        controls.csr_richiesta_filename.setValidators(Validators.required);

        // ------- new CSR --------
        if (data.dati_specifici.certificato_autenticazione.certificato){
          data ? this._certificato_generato_csr = data.dati_specifici.certificato_autenticazione.certificato : this._certificato_generato_csr = null;
          this._descrittoreCtrl_generato_CSR.patchValue(data.dati_specifici.certificato_autenticazione.certificato);
          controls.cert_generato_csr_filename.patchValue(data.dati_specifici.certificato_autenticazione.certificato.filename);
        }
        if (!this._isStato_nuovo) {
          controls.cert_generato_csr_filename.setValidators(Validators.required);
        }
        // ------------------------
      }

      if (isFornitoFirmaInit) {
        controls.tipo_certificato_firma.patchValue('fornito');
        data ? this._certificato_fornito_firma = data.dati_specifici.certificato_firma.certificato : this._certificato_fornito_firma = null;
        this._descrittoreCtrl_firma.patchValue(data.dati_specifici.certificato_firma.certificato);
        controls.cert_fornito_filename_firma.patchValue(data.dati_specifici.certificato_firma.certificato.filename);
        controls.cert_fornito_filename_firma.setValidators(Validators.required);
      }

      if (isRichiestoCnFirmaInit) {
        controls.tipo_certificato_firma.patchValue('richiesto_cn');
        data.dati_specifici.certificato_firma?.cn ? controls.cn_firma.patchValue(data.dati_specifici.certificato_firma.cn) : controls.cn_firma.patchValue('') ;
        controls.cn_firma.setValidators(Validators.required);

        if (data.dati_specifici.certificato_firma.certificato) {
          data ? this._certificato_generato_firma = data.dati_specifici.certificato_firma.certificato : this._certificato_generato_firma = null;
          this._descrittoreCtrl_generato_firma.patchValue(data.dati_specifici.certificato_firma.certificato);
          controls.cert_generato_filename_firma.patchValue(data.dati_specifici.certificato_firma.certificato.filename);
        }
        if (!this._isStato_nuovo) {
          controls.cert_generato_filename_firma.setValidators(Validators.required);
        }
      }

      if (isRichiestoCsrFirmaInit) {
        controls.tipo_certificato_firma.patchValue('richiesto_csr');
        data ? this._certificato_csr_firma = data.dati_specifici.certificato_firma.richiesta : this._certificato_csr_firma = null;
        data ? this._modulo_richiesta_csr_firma = data.dati_specifici.certificato_firma.modulo_richiesta : this._modulo_richiesta_csr_firma = null;
      
        this._descrittoreCtrl_firma.patchValue(data.dati_specifici.certificato_firma.richiesta);
        controls.csr_modulo_ric_filename_firma.patchValue(data.dati_specifici.certificato_firma.richiesta.filename);
        controls.csr_modulo_ric_filename_firma.setValidators(Validators.required);
        
        this._descrittoreCtrl_module_firma.patchValue(data.dati_specifici.certificato_firma.modulo_richiesta);
        controls.csr_richiesta_filename_firma.patchValue(data.dati_specifici.certificato_firma.modulo_richiesta.filename)
        controls.csr_richiesta_filename_firma.setValidators(Validators.required);

        // ------- new CSR --------
        if (data.dati_specifici.certificato_firma.certificato){
          data ? this._certificato_generato_csr_firma = data.dati_specifici.certificato_firma.certificato : this._certificato_generato_csr_firma = null;
          this._descrittoreCtrl_generato_CSR_firma.patchValue(data.dati_specifici.certificato_firma.certificato);
          controls.cert_generato_csr_filename_firma.patchValue(data.dati_specifici.certificato_firma.certificato.filename);
        }
        if (!this._isStato_nuovo) {
          controls.cert_generato_csr_filename_firma.setValidators(Validators.required);
        }
        // ------------------------
      }

      if (isHttpBasicInit) {
        controls.username.patchValue(data.dati_specifici.username)
        if (!this._isStato_nuovo) {
          controls.username.setValidators(Validators.required);
        }
      }

      if (isPdndFamilyInit) {
        controls.client_id.patchValue(data.dati_specifici.client_id)
      }

      // oauth_client_credentials: il `secret` non e` in `dati_specifici`,
      // viene recuperato on-demand via `GET /client/{id}/client-secret`
      // quando l'utente clicca "mostra". Il control resta disabilitato
      // (read-only) con valore iniziale null.
      if (dsAuthType === 'oauth_client_credentials' && controls.secret) {
        controls.secret.disable({ emitEvent: false });
      }

      if (isOauthAuthCodeInit) {
        controls.url_redirezione.patchValue(data.dati_specifici.url_redirezione)
        controls.url_redirezione.setValidators(Validators.required);
        controls.url_esposizione.patchValue(data.dati_specifici.url_esposizione)
        controls.url_esposizione.setValidators(Validators.required);
        controls.help_desk.patchValue(data.dati_specifici.help_desk)
        controls.help_desk.setValidators(Validators.required);
        controls.nome_applicazione_portale.patchValue(data.dati_specifici.nome_applicazione_portale)
        controls.nome_applicazione_portale.setValidators(Validators.required);

        controls.client_id.patchValue(data.dati_specifici.client_id)
        // controls.client_id.setValidators(Validators.required);
      }
  
      controls.id_organizzazione.setValidators(Validators.required);
      if (this._isNew) {
        controls.id_soggetto.setValidators(Validators.required);

        controls.auth_type.enable();
        controls.auth_type.setValidators(Validators.required);
        controls.auth_type.updateValueAndValidity();

        controls.stato.setValidators(Validators.required);
        controls.stato.updateValueAndValidity();
      } else {
        controls.auth_type.setValidators(Validators.required);
        controls.auth_type.disable();
        controls.auth_type.updateValueAndValidity();
        controls.stato.disable();
        controls.stato.updateValueAndValidity();
      }

      this._descrittoreCtrl.updateValueAndValidity();
      this._descrittoreCtrl_generato_CSR.updateValueAndValidity();
      this._descrittoreCtrl_module.updateValueAndValidity();

      this._descrittoreCtrl_firma.updateValueAndValidity();
      this._descrittoreCtrl_generato_firma.updateValueAndValidity();
      this._descrittoreCtrl_generato_CSR_firma.updateValueAndValidity();
      this._descrittoreCtrl_module_firma.updateValueAndValidity();

      if (this._isClientUsedInSomeAdesioni) {
        controls.id_organizzazione.disable();
        controls.id_organizzazione.updateValueAndValidity();

        controls.ambiente.clearValidators();
        controls.ambiente.disable();
        controls.ambiente.updateValueAndValidity();
      }
      
      controls.id_soggetto.disable();
      this._checkSoggetto(controls.id_organizzazione.value);

      this._onChangeStato();

      this._formGroup.updateValueAndValidity();

      // Allinea `_formConfig` al form appena costruito: da qui in poi
      // le flag getter (`_isHttps`, `_isFornito`, ...) riflettono lo stato.
      this._recomputeFormConfig();

      this._showMandatoryFields(controls);

      this.initTipiCertificato();
    }
  }

  _showMandatoryFields(data: any) {
    if (this.debugMandatoryFields) {
      console.group('Mandatory fields')
      let _nessuno: boolean = true;
      Object.keys(data).forEach((key, index) => {
        if (data[key].hasValidator(Validators.required)) {
          console.log(index + ') ', key)
          _nessuno = false
        }
        
      });
      (_nessuno == true) ? console.log('NESSUN CAMPO OBBLIGATORIO') : null;
      console.groupEnd()
    }
  }

  __onSave(body: any) {
    this._error = false;
    this._spin = true;

    let _payload:any = this._prepareDataToSend(body);

    const _DVLP_invia: boolean = true;

    if (_DVLP_invia) {
      this.apiService.saveElement(this.model, _payload).subscribe({
        next: (response: any) => {
          const _rateLimiting = response.dati_specifici?.rate_limiting || null;
          const _finalita = response.dati_specifici?.finalita || null;
          this.client = { ...response, rate_limiting: _rateLimiting, finalita: _finalita };
          this._client = new Client({ ...response, rate_limiting: _rateLimiting, finalita: _finalita });

          this.id = this.client.id_client;
          this._initBreadcrumb();
          this._isEdit = false;
          this._isNew = false;
          this.router.navigate([this.model, this.id], { replaceUrl: true });
          this._spin = false;
        },
        error: (error: any) => {
          this._error = true;
          this._errorMsg = this.utils.GetErrorMsg(error);
          this._spin = false;
        }
      });
    }
  }

  __onUpdate(id: number, body: any) {
    this._error = false;
    this._isAnyCertificateUpdated = false;

    let _payload:any = this._prepareDataToSend(body);

    const _DVLP_invia: boolean = true;

    if (_DVLP_invia) {
      this.apiService.putElement(this.model, id, _payload).subscribe({
        next: (response: any) => {
          this._isEdit = !this._closeEdit;
          const _rateLimiting = response.dati_specifici?.rate_limiting || null;
          const _finalita = response.dati_specifici?.finalita || null;
          this.client = { ...response, rate_limiting: _rateLimiting, finalita: _finalita };
          this._client = new Client({ ...response, rate_limiting: _rateLimiting, finalita: _finalita });

          // Re-init del form con i dati freschi: riporta la scena allo
          // stato view (disabilita FormControl via `_recomputeFormConfig`)
          // e allinea i valori alla risposta del server.
          if (!this._isEdit) {
            this._initForm({ ...this._client });
          }

          this._isAnyCertificateUpdated ? this._loadAll() : null;
          this.save.emit({ id: this.id, payment: response, update: true });
        },
        error: (error: any) => {
          this._error = true;
          this._errorMsg = this.utils.GetErrorMsg(error);
        }
      });
    }
  }

  _prepareDataToSend(body: any) : any {
    const _body: any = {...body};

    let temp_cert: any;
    let temp_cert_modulo: any;
    let temp_cert_generato: any = null;
    let temp_datiSpecItem: DatiSpecItem;
    let temp_commonName: CommonName;
    let temp_doubleCert: DoubleCert;

    const _payload:any = {};
    // const auth_type: any = this._auth_type || null;
    let auth_type: any = null;

    if (!this._isNew) {
      _payload.id_soggetto = _body.id_soggetto;
      auth_type = this._formGroup.getRawValue().auth_type || this._auth_type;
    } else {
      auth_type = this._formGroup.controls.auth_type.value;
      _payload.id_soggetto = this._formGroup.getRawValue().id_soggetto;
      _payload.id_organizzazione = _body.id_organizzazione
    }

    let _bodyDatispecifici: Datispecifici = {
      auth_type: auth_type
    };

    if (this._show_erogazione_rate_limiting && _body.rate_limiting.quota) {
      _bodyDatispecifici.rate_limiting = _body.rate_limiting;
    }
    if (this._show_erogazione_finalita && _body.finalita) {
      _bodyDatispecifici.finalita = _body.finalita;
    }

    _payload.nome = _body.nome;
    _payload.stato = _body.stato;
    _payload.ambiente = this._formGroup.getRawValue().ambiente;;
    _payload.dati_specifici = _bodyDatispecifici;
    _payload.indirizzo_ip = _body?.indirizzo_ip || null;
    _payload.descrizione = _body?.descrizione || null;
  
    this._removeNullProperties(_body);

    if (_body.tipo_certificato == 'fornito') {
      
      temp_cert = {
        'tipo_documento': this._checkTipoDocumento(this._certificato_fornito),
        'content_type': _body.cert_fornito_content_type,
        'content': _body.cert_fornito_content,
        'filename': _body.cert_fornito_filename,
        'uuid': this._certificato_fornito?.uuid || null
      }
      
      this._chekIfCertificateHasUpdated(temp_cert);
      
      temp_datiSpecItem = {
        'tipo_certificato': _body.tipo_certificato,
        'certificato': temp_cert
      }

      this._removeNullProperties(temp_cert);

      _bodyDatispecifici.certificato_autenticazione = temp_datiSpecItem;
    }

    if (_body.tipo_certificato == 'richiesto_cn') {
      if (!this._isCertificatoEmpty(this._certificato_generato)) {
        temp_cert = {
          'tipo_documento': this._checkTipoDocumento(this._certificato_generato),
          'content_type': _body.cert_generato_content_type,
          'content': _body.cert_generato_content,
          'filename': _body.cert_generato_filename,
          'uuid': this._certificato_generato?.uuid || null
        }
        this._chekIfCertificateHasUpdated(temp_cert);
        temp_commonName = {
          'tipo_certificato': _body.tipo_certificato,
          'cn': _body.cn,
          'certificato': temp_cert
        }
        this._removeNullProperties(temp_cert);

      } else {

        temp_commonName = {
          'tipo_certificato': _body.tipo_certificato,
          'cn': _body.cn,
        }
      }

      _bodyDatispecifici.certificato_autenticazione = temp_commonName;
    }

    if (_body.tipo_certificato == 'richiesto_csr') {
      temp_cert = {
        'tipo_documento': this._checkTipoDocumento(this._richiesta),
        'content_type': _body.csr_richiesta_content_type,
        'content': _body.csr_richiesta_content,
        'filename': _body.csr_richiesta_filename,
        'uuid': this._richiesta?.uuid || null
      }
      this._chekIfCertificateHasUpdated(temp_cert);

      temp_cert_modulo = {
        'tipo_documento': this._checkTipoDocumento(this._modulo_richiesta),
        'content_type': _body.csr_modulo_ric_content_type,
        'content': _body.csr_modulo_ric_content,
        'filename': _body.csr_modulo_ric_filename,
        'uuid': this._modulo_richiesta?.uuid || null
      }
      this._chekIfCertificateHasUpdated(temp_cert_modulo);

      if (!this._isCertificatoEmpty(this._certificato_generato_csr)) {
        temp_cert_generato = {
          'tipo_documento': this._checkTipoDocumento(this._certificato_generato_csr),
          'content_type': _body.cert_generato_csr_content_type,
          'content': _body.cert_generato_csr_content,
          'filename': _body.cert_generato_csr_filename,
          'uuid': this._certificato_generato_csr?.uuid || null
        }
        this._chekIfCertificateHasUpdated(temp_cert_generato);
      }

      temp_doubleCert = {
        'tipo_certificato': _body.tipo_certificato,
        'richiesta': temp_cert,
        'modulo_richiesta': temp_cert_modulo
        // 'certificato': temp_cert_generato
      }

      if (temp_cert_generato) {
        temp_doubleCert.certificato = temp_cert_generato
        this._removeNullProperties(temp_cert_generato);
      }

      this._removeNullProperties(temp_cert);
      this._removeNullProperties(temp_cert_modulo);

      _bodyDatispecifici.certificato_autenticazione = temp_doubleCert;
    }

    if (_body.tipo_certificato_firma == 'fornito') {
      temp_cert = {
        'tipo_documento': this._checkTipoDocumento(this._certificato_fornito_firma),
        'content_type': _body.cert_fornito_content_type_firma,
        'content': _body.cert_fornito_content_firma,
        'filename': _body.cert_fornito_filename_firma,
        'uuid': this._certificato_fornito_firma?.uuid || null
      }

      this._chekIfCertificateHasUpdated(temp_cert);

      temp_datiSpecItem = {
        'tipo_certificato': _body.tipo_certificato_firma,
        'certificato': temp_cert
      }

      this._removeNullProperties(temp_cert);

      _bodyDatispecifici.certificato_firma = temp_datiSpecItem;
    }

    if (_body.tipo_certificato_firma == 'richiesto_cn') {

      if (!this._isCertificatoEmpty(this._certificato_generato_firma)) {
        temp_cert = {
          'tipo_documento': this._checkTipoDocumento(this._certificato_generato_firma),
          'content_type': _body.cert_generato_content_type_firma,
          'content': _body.cert_generato_content_firma,
          'filename': _body.cert_generato_filename_firma,
          'uuid': this._certificato_generato_firma?.uuid || null
        }
        this._chekIfCertificateHasUpdated(temp_cert);
        temp_commonName = {
          'tipo_certificato': _body.tipo_certificato_firma,
          'cn': _body.cn_firma,
          'certificato': temp_cert
        }
        this._removeNullProperties(temp_cert);
      } else {

        temp_commonName = {
          'tipo_certificato': _body.tipo_certificato_firma,
          'cn': _body.cn_firma
        }
      }

      _bodyDatispecifici.certificato_firma = temp_commonName;
    }

    if (_body.tipo_certificato_firma == 'richiesto_csr') {
      temp_cert = {
        'tipo_documento': this._checkTipoDocumento(this._certificato_csr_firma),
        'content_type': _body.csr_richiesta_content_type_firma,
        'content': _body.csr_richiesta_content_firma,
        'filename': _body.csr_richiesta_filename_firma,
        'uuid': this._certificato_csr_firma?.uuid || null
      }      
      this._chekIfCertificateHasUpdated(temp_cert);
      temp_cert_modulo = {
        'tipo_documento': this._checkTipoDocumento(this._modulo_richiesta_csr_firma),
        'content_type': _body.csr_modulo_ric_content_type_firma,
        'content': _body.csr_modulo_ric_content_firma,
        'filename': _body.csr_modulo_ric_filename_firma,
        'uuid': this._modulo_richiesta_csr_firma?.uuid || null
      }
      this._chekIfCertificateHasUpdated(temp_cert_modulo);

      if (!this._isCertificatoEmpty(this._certificato_generato_csr_firma)) {
        temp_cert_generato = {
          'tipo_documento': this._checkTipoDocumento(this._certificato_generato_csr_firma),
          'content_type': _body.cert_generato_csr_content_type_firma,
          'content': _body.cert_generato_csr_content_firma,
          'filename': _body.cert_generato_csr_filename_firma,
          'uuid': this._certificato_generato_csr_firma?.uuid || null
        }
        this._chekIfCertificateHasUpdated(temp_cert_generato);
      }

      temp_doubleCert = {
        'tipo_certificato': _body.tipo_certificato_firma,
        'richiesta': temp_cert,
        'modulo_richiesta': temp_cert_modulo
        // 'certificato': temp_cert_generato
      }

      if (temp_cert_generato) { 
        temp_doubleCert.certificato = temp_cert_generato
        this._removeNullProperties(temp_cert_generato);
      }

      this._removeNullProperties(temp_cert);
      this._removeNullProperties(temp_cert_modulo);
      _bodyDatispecifici.certificato_firma = temp_doubleCert;
    }

    if (this._isHttpBasic && _body.username) {
      _bodyDatispecifici.username = _body.username;
    }

    if (this._isPdnd || this._isHttpsPdnd || this._isHttpsPdndSign || this._isSignPdnd) {
      _bodyDatispecifici.client_id = _body.client_id;
    }

    if (this._isOauthClientCredentials) {
      _bodyDatispecifici.client_id = _body.client_id;
    }

    if (this._isOauthAuthCode) {
      _bodyDatispecifici.url_redirezione = _body.url_redirezione;
      _bodyDatispecifici.url_esposizione = _body.url_esposizione;
      _bodyDatispecifici.help_desk = _body.help_desk;
      _bodyDatispecifici.nome_applicazione_portale = _body.nome_applicazione_portale;
      _bodyDatispecifici.client_id = _body.client_id;
    }

    this._removeNullProperties(_payload);

    return _payload;
  }

  _isCertificatoEmpty(cert: any) : boolean {
    if (cert == null) { return true; }
    return Object.keys(cert).length === 0;
  }

  _chekIfCertificateHasUpdated(temp: any) {
    if (temp.content) {
      temp.uuid = null;
      temp.tipo_documento = 'nuovo';
      this._isAnyCertificateUpdated = true;
    }
  }

  _removeNullProperties(obj: any) {
    Object.keys(obj).forEach((k: string) => {
        obj[k] == null ? delete obj[k] : null;
      })
  }

  _checkTipoDocumento(document: any): string{
    let _isNuovo: boolean;
    let _tipoDoc: string = '';
    const _docNew: string = 'nuovo';
    const _docUuid: string = 'uuid';
    (document?.uuid) ? _isNuovo = false : _isNuovo = true;
    (_isNuovo) ? _tipoDoc = _docNew : _tipoDoc = _docUuid;
    return _tipoDoc;
  }

  _onSubmit(form: any, close: boolean = true) {
    if (this._isEdit && this._formGroup.valid) {
      this._closeEdit = close;
      if (this._isNew) {
        this.__onSave(form);
      } else {
        this.__onUpdate(form.id_client, form);
      }
    }
  }

  _deleteClient() {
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
          this.apiService.deleteElement(this.model, this.client.id_client).subscribe({
            next: (response) => {
              this.router.navigate([this.model]);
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

  _loadClient() {
    if (this.id) {
      this.client = null;
      this.apiService.getDetails(this.model, this.id).subscribe({
        next: (response: any) => {
          const _rateLimiting = response.dati_specifici?.rate_limiting || null;
          const _finalita = response.dati_specifici?.finalita || null;
          this.client = { ...response, rate_limiting: _rateLimiting, finalita: _finalita };
          this._client = new Client({ ...response, rate_limiting: _rateLimiting, finalita: _finalita });

          this._initForm({ ...this._client });

          this._auth_type = response.dati_specifici.auth_type;

          this._onChangeAuthType(this.client.dati_specifici?.auth_type);

          const _cert_auth: any = {...response.dati_specifici.certificato_autenticazione};
          const _cert_firma: any = {...response.dati_specifici.certificato_firma};

          this._certificato_fornito = this._isFornito ? {...response.dati_specifici.certificato_autenticazione.certificato} : null;

          if (this._isRichiesto_cn) {
            this._certificato_generato = _cert_auth.certificato ? {..._cert_auth.certificato} : null;
          }

          if (this._isRichiesto_csr) {
            this._certificato_csr = {..._cert_auth.richiesta};
            this._modulo_richiesta_csr = {..._cert_auth.modulo_richiesta};
            this._certificato_generato_csr = {..._cert_auth.certificato};
          }

          this._certificato_fornito_firma = this._isFornito_firma ? {...response.dati_specifici.certificato_firma.certificato} : null;

          if (this._isRichiesto_cn_firma) {
            this._certificato_generato_firma = _cert_firma.certificato ? {..._cert_firma.certificato} : null;
          }

          if (this._isRichiesto_csr_firma) {
            this._certificato_csr_firma = {..._cert_firma.richiesta};
            this._modulo_richiesta_csr_firma = {..._cert_firma.modulo_richiesta};
            this._certificato_generato_csr_firma = {..._cert_firma.certificato};
          }

          (_cert_auth.richiesta?.uuid) ? this._richiesta = {..._cert_auth.richiesta} : this._richiesta = null;
          (_cert_auth.modulo_richiesta?.uuid) ? this._modulo_richiesta = {..._cert_auth.modulo_richiesta} : this._modulo_richiesta = null;

          const _options: any = { params: { id_organizzazione: this.client.soggetto.organizzazione.id_organizzazione } };
          this.apiService.getList('soggetti', _options).subscribe({
              next: (res: any ) => {
                this._spin = true;
                this._hideSoggettoDropdown = (res.content.length <= 1);
                this._elencoSoggetti = [...res.content];
                this._spin = false;
              },
              error: (error: any) => {
                Tools.OnError(error);
                this._spin = false;
              }
            });

          this._spin = false;
          this._initBreadcrumb();
        },
        error: (error: any) => {
          Tools.OnError(error);
          this._spin = false;
        }
      });
    }
  }

  _initBreadcrumb() {
    const _title = this.client ? `${this.client.nome}` : this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New');
    if (this._fromDashboard) {
      const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
      this.breadcrumbs = [
        { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams },
        { label: `${_title}`, url: '', type: 'title' }
      ];
    } else if (this._fromAdesione) {
      // Provenienza wizard adesione: ricostruiamo il path
      // Servizi > Adesione (se passato `id_servizio`) oppure
      // Adesioni > Adesione, prima del segmento Client.
      const _crumbs: any[] = [];
      if (this._fromAdesioneIdServizio) {
        _crumbs.push({ label: 'APP.TITLE.Servizi', url: '/servizi', type: 'link' });
        if (this._fromAdesioneIdAdesione) {
          _crumbs.push({ label: 'APP.TITLE.Adesione', url: `/servizi/${this._fromAdesioneIdServizio}/adesioni/${this._fromAdesioneIdAdesione}`, type: 'link' });
        }
      } else if (this._fromAdesioneIdAdesione) {
        _crumbs.push({ label: 'APP.TITLE.Adesioni', url: '/adesioni', type: 'link' });
        _crumbs.push({ label: 'APP.TITLE.Adesione', url: `/adesioni/${this._fromAdesioneIdAdesione}`, type: 'link' });
      }
      _crumbs.push({ label: `${_title}`, url: '', type: 'title' });
      this.breadcrumbs = _crumbs;
    } else {
      this.breadcrumbs = [
        { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
        { label: 'APP.TITLE.Client', url: '/client', type: 'link' },
        { label: `${_title}`, url: '', type: 'title' }
      ];
    }
  }

  _clickTab(tab: string) {
    this._currentTab = tab;
  }

  _editClient() {
    this._initSoggettiSelect([this._client.soggetto]);
    this._initOrganizzazioniSelect([this._client.soggetto?.organizzazione]);

    const _options: any = { params: { id_client: this.client.id_client } };
    this.apiService.getList('adesioni', _options).subscribe({
      next: (results) => {
        this._isClientUsedInSomeAdesioni = (results.content.length > 0)
        // `_isEdit = true` va settato PRIMA di `_initForm`: altrimenti
        // `_recomputeFormConfig` chiamata internamente legge `_isEdit=false`
        // e applica lo scenario readonly, disabilitando tutte le
        // FormControl del form condiviso.
        this._isEdit = true;
        this._initForm({ ...this._client });
        this._error = false;
      },
      error: (err) => {console.log(err)}
    });
  }

  _onClose() {
    this.close.emit({ id: this.id, user: this._client });
  }

  _onSave() {
    this.save.emit({ id: this.id, user: this._client });
  }

  _onCancelEdit() {
    this._isEdit = false;
    if (this._isNew) {
      if (this._useRoute) {
        this.router.navigate([this.model]);
      } else {
        this.close.emit({ id: this.id, user: null });
      }
    } else {
      this._client = new Client({ ...this.client });
      this._initForm({ ...this._client });
    }
    this._error = false;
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

  _resetDescrittori() {
    this._descrittoreCtrl.setValue('');
    this._descrittoreCtrl_generato_CSR.setValue('');
    this._descrittoreCtrl_module.setValue('');
  }

  _resetDescrittoriFirma() {
    this._descrittoreCtrl_firma.setValue('');
    this._descrittoreCtrl_generato_firma.setValue('');
    this._descrittoreCtrl_generato_CSR_firma.setValue('');
    this._descrittoreCtrl_module_firma.setValue('');
  }

  _resetCertificatoGenerato(controls: any) {
    controls.cert_generato_filename.setValue(null);
    controls.cert_generato_filename.clearValidators();
    controls.cert_generato_filename.updateValueAndValidity();
    controls.cert_generato_content.setValue(null);
    controls.cert_generato_content.clearValidators();
    controls.cert_generato_content.updateValueAndValidity();
  }

  _resetUploadCertificateComponents(controls: any) {
    controls.cert_fornito_filename.setValue(null);
    controls.cert_fornito_filename.clearValidators();
    controls.cert_fornito_filename.updateValueAndValidity();
    controls.cert_fornito_content.setValue(null);
    controls.cert_fornito_content.clearValidators();
    controls.cert_fornito_content.updateValueAndValidity();

    this._resetCertificatoGenerato(controls);

    controls.cn.setValue(null);
    controls.cn.clearValidators();
    controls.cn.updateValueAndValidity();

    controls.csr_richiesta_content.setValue(null);
    controls.csr_richiesta_content.clearValidators();
    controls.csr_richiesta_content.updateValueAndValidity();
    controls.csr_modulo_ric_content.setValue(null);
    controls.csr_modulo_ric_content.clearValidators();
    controls.csr_modulo_ric_content.updateValueAndValidity();

    this._resetDescrittori();

    this._formGroup.updateValueAndValidity()
  }

  _resetCertificatoGeneratoFirma(controls: any) {
    controls.cert_generato_filename_firma.setValue(null);
    controls.cert_generato_filename_firma.clearValidators();
    controls.cert_generato_filename_firma.updateValueAndValidity();
    controls.cert_generato_content_firma.setValue(null);
    controls.cert_generato_content_firma.clearValidators();
    controls.cert_generato_content_firma.updateValueAndValidity();
  }

  _resetUploadCertificateComponentsFirma(controls: any) {
    controls.cert_fornito_filename_firma.setValue(null);
    controls.cert_fornito_filename_firma.clearValidators();
    controls.cert_fornito_filename_firma.updateValueAndValidity();
    controls.cert_fornito_content_firma.setValue(null);
    controls.cert_fornito_content_firma.clearValidators();
    controls.cert_fornito_content_firma.updateValueAndValidity();

    this._resetCertificatoGeneratoFirma(controls);

    controls.cn_firma.setValue(null);
    controls.cn_firma.clearValidators();
    controls.cn_firma.updateValueAndValidity();

    controls.csr_richiesta_content_firma.setValue(null);
    controls.csr_richiesta_content_firma.clearValidators();
    controls.csr_richiesta_content_firma.updateValueAndValidity();
    controls.csr_modulo_ric_content_firma.setValue(null);
    controls.csr_modulo_ric_content_firma.clearValidators();
    controls.csr_modulo_ric_content_firma.updateValueAndValidity();

    this._resetDescrittoriFirma();

    this._formGroup.updateValueAndValidity()
  }

  _onChangeTipoCertificato(val: any) {
    const controls = this._formGroup.controls;

    this._resetUploadCertificateComponents(controls);

    // Sincronizza FormControl `tipo_certificato` col parametro (stesso
    // motivo di `_onChangeAuthType`): i getter `_isFornito`/
    // `_isRichiesto_*` leggono da `_formConfig.certAuth.mode.kind` che
    // dipende dal FormControl value.
    if (val != null && controls.tipo_certificato && controls.tipo_certificato.value !== val) {
      controls.tipo_certificato.setValue(val, { emitEvent: false });
    }

    this._recomputeFormConfig();

    switch (val) {
      case 'fornito':
        controls.cert_fornito_content.setValidators(Validators.required);
        controls.cert_fornito_content.updateValueAndValidity();
        break;
      case 'richiesto_cn':
        controls.cn.setValidators(Validators.required);
        controls.cn.updateValueAndValidity();
        if (!this._isStato_nuovo) {
          controls.cert_generato_content.setValidators(Validators.required);
          controls.cert_generato_content.updateValueAndValidity();
        }
        break;
      case 'richiesto_csr':
        controls.csr_richiesta_content.setValidators(Validators.required);
        controls.csr_modulo_ric_content.setValidators(Validators.required);
        controls.csr_richiesta_content.updateValueAndValidity();
        controls.csr_modulo_ric_content.updateValueAndValidity();
        break;
    }

    this._formGroup.updateValueAndValidity();

    this._showMandatoryFields(controls);
  }

  _onChangeTipoCertificatoFirma(val: any) {
    const controls = this._formGroup.controls;

    this._resetUploadCertificateComponentsFirma(controls);

    // Sincronizza FormControl `tipo_certificato_firma`: vedi
    // `_onChangeTipoCertificato` per il perche'.
    if (val != null && controls.tipo_certificato_firma && controls.tipo_certificato_firma.value !== val) {
      controls.tipo_certificato_firma.setValue(val, { emitEvent: false });
    }

    this._recomputeFormConfig();

    switch (val) {
      case 'fornito':
        controls.cert_fornito_content_firma.setValidators(Validators.required);
        controls.cert_fornito_content_firma.updateValueAndValidity();
        break;
      case 'richiesto_cn':
        controls.cn_firma.setValidators(Validators.required);
        controls.cn_firma.updateValueAndValidity();
        if (!this._isStato_nuovo) {
          controls.cert_generato_content_firma.setValidators(Validators.required);
          controls.cert_generato_content_firma.updateValueAndValidity();
        }
        break;
      case 'richiesto_csr':
        controls.csr_richiesta_content_firma.setValidators(Validators.required);
        controls.csr_modulo_ric_content_firma.setValidators(Validators.required);
        controls.csr_richiesta_content_firma.updateValueAndValidity();
        controls.csr_modulo_ric_content_firma.updateValueAndValidity();
        break;
    }

    this._formGroup.updateValueAndValidity();

    this._showMandatoryFields(controls);
  }

  _onChangeStato(event: any = null) {
    const controls: any = this._formGroup.controls;
    const _isNuovo = controls.stato.value == 'nuovo';
    this._isStato_nuovo = _isNuovo;
    this._recomputeFormConfig();
    if (_isNuovo) {
      if (this._isNew) { this._onChangeAuthType(null); }
      controls.username.clearValidators();
    } else {
      if (this._isHttpBasic && !this._isStato_nuovo) {
        controls.username.setValidators(Validators.required)
      }
    }
    if (this._isPdnd || this._isHttpsPdnd || this._isHttpsPdndSign || this._isSignPdnd || this._isOauthAuthCode) {
      controls.client_id.setValidators(Validators.required);
    } else {
      controls.client_id.clearValidators();
    }
    controls.username.updateValueAndValidity();
    controls.client_id.updateValueAndValidity();
  }

  _changeAmbiente(event: any) { }

  __descrittoreChange(value: any, tipo: string ) {
    const controls = this._formGroup.controls;

    switch (tipo) {
      case 'cert_generato':
        !(value) ? this._certificato_generato = null : this._certificato_generato = value;
        controls.cert_generato_filename.patchValue(value?.file);
        controls.cert_generato_content_type.patchValue(value?.type);
        controls.cert_generato_content.patchValue(value?.data);
        break;
      case 'cert_fornito':
        controls.cert_fornito_filename.patchValue(value?.file);
        controls.cert_fornito_content_type.patchValue(value?.type);
        controls.cert_fornito_content.patchValue(value?.data);
        break;
      case 'csr_modulo_richiesta':
        controls.csr_modulo_ric_filename.patchValue(value?.file);
        controls.csr_modulo_ric_content_type.patchValue(value?.type);
        controls.csr_modulo_ric_content.patchValue(value?.data);
        break;
      case 'csr_richiesta':
        controls.csr_richiesta_filename.patchValue(value?.file);
        controls.csr_richiesta_content_type.patchValue(value?.type);
        controls.csr_richiesta_content.patchValue(value?.data);
        break;
      case 'cert_generato_csr':
        !(value) ? this._certificato_generato_csr = null : this._certificato_generato_csr = value;
        controls.cert_generato_csr_filename.patchValue(value?.file);
        controls.cert_generato_csr_content_type.patchValue(value?.type);
        controls.cert_generato_csr_content.patchValue(value?.data);
        break;
    }
    
    this._formGroup.updateValueAndValidity();
    this._error = false;
    // this._errorMsg = '';
  }

  __descrittoreChangeFirma(value: any, tipo: string ) {
    const controls = this._formGroup.controls;

    switch (tipo) {
      case 'cert_generato':
        !(value) ? this._certificato_generato_firma = null : this._certificato_generato_firma = value;        
        controls.cert_generato_filename_firma.patchValue(value.file);
        controls.cert_generato_content_type_firma.patchValue(value.type);
        controls.cert_generato_content_firma.patchValue(value.data);
        break;
      case 'cert_fornito':
        controls.cert_fornito_filename_firma.patchValue(value.file);
        controls.cert_fornito_content_type_firma.patchValue(value.type);
        controls.cert_fornito_content_firma.patchValue(value.data);
        break;
      case 'csr_modulo_richiesta':
        controls.csr_modulo_ric_filename_firma.patchValue(value.file);
        controls.csr_modulo_ric_content_type_firma.patchValue(value.type);
        controls.csr_modulo_ric_content_firma.patchValue(value.data);
        break;
      case 'csr_richiesta':
        controls.csr_richiesta_filename_firma.patchValue(value.file);
        controls.csr_richiesta_content_type_firma.patchValue(value.type);
        controls.csr_richiesta_content_firma.patchValue(value.data);
        break;
      case 'cert_generato_csr_firma':
        !(value) ? this._certificato_generato_csr_firma = null : this._certificato_generato_csr_firma = value;
        controls.cert_generato_csr_filename_firma.patchValue(value?.file);
        controls.cert_generato_csr_content_type_firma.patchValue(value?.type);
        controls.cert_generato_csr_content_firma.patchValue(value?.data);
        break;
    }
    
    this._formGroup.updateValueAndValidity();
    this._error = false;
    // this._errorMsg = '';
  }

  _downloadAllegato(data: any) {
    // this.__resetError();
    this._downloading = true;

    const _partial = `${data.uuid}/download`;
    this.apiService.download(this.model, this.id, _partial).subscribe({
      next: (response: any) => {
        // const _ext = data.filename.split('/')[1];
        // let name: string = `${data.filename}.${_ext}`;
        let name: string = `${data.filename}`;
        saveAs(response.body, name);
        this._downloading = false;
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._downloading = false;
      }
    });
  }

  _onStatusChange(event: any) {
    this._spin = true;

    const _aux: any = {'stato': event};

    this.apiService.putElementRelated(this.model, this.client.id_client, 'stato', _aux).subscribe({
      next: (response: any) => {
        this.client = new Client({ ...response });
        this._client = new Client({ ...response });
        this.id = this.client.id;
        this._isEdit = false;
        this._isNew = false;

        this._loadAll();
        this._spin = false;
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._errors = Tools.filtraErroriComplessi(error.error?.errori);
        this._fromStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + this.client.stato);
        this._toStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + event);
        const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusError', {status: this._toStatus});
        Tools.showMessage(_msg, 'danger', true);
        this._spin = false;
      }
    });
  }

  closeModal(){
    this._modalCambiaStatoRef.hide();
  }

  _resetValidators() {
    const controls = this._formGroup.controls;

    controls.tipo_certificato.clearValidators();
    controls.tipo_certificato.updateValueAndValidity();
    controls.tipo_certificato_firma.clearValidators();
    controls.tipo_certificato_firma.updateValueAndValidity();

    controls.url_redirezione.clearValidators();
    controls.url_redirezione.updateValueAndValidity();
    controls.url_esposizione.clearValidators();
    controls.url_esposizione.updateValueAndValidity();
    controls.help_desk.clearValidators();
    controls.help_desk.updateValueAndValidity();
    controls.nome_applicazione_portale.clearValidators();
    controls.nome_applicazione_portale.updateValueAndValidity();
    controls.client_id.clearValidators();
    controls.client_id.updateValueAndValidity();
    controls.username.clearValidators();
    controls.username.updateValueAndValidity();
  }

  /**
   * Array tipiCertificato mappato come `{nome, valore}` usato come input
   * del componente condiviso. Aggiornato una sola volta ad ogni cambio
   * auth_type (reference stabile): se ricreato ad ogni CD cycle, ng-select
   * perde lo stato di selezione e non chiude il dropdown al click.
   */
  _tipiCertificatoMapped: Array<{ nome: string; valore: string }> = [];

  initTipiCertificato() {
    this._tipoCertificatoEnum = [];

    // Guard: il PROFILE_UPDATE puo` arrivare prima che `_formGroup`
    // sia inizializzato (`_initForm`) — in quel caso usciamo,
    // verra` chiamato di nuovo dopo l'init del form.
    const auth_type = this._formGroup?.controls?.['auth_type']?.value;
    if (auth_type === undefined) { return; }
    const authTypes: any = this.authenticationService._getConfigModule('servizio')?.api?.auth_type || [];

    const certificato: Certificato | null = this.utils.getCertificatoByAuthType(authTypes, auth_type);
    if (certificato) {
      this._tipoCertificatoEnum = this.utils.getTipiCertificatoAttivi(certificato);
    }
    this._tipiCertificatoMapped = this._tipoCertificatoEnum.map((c: string) => ({ nome: c, valore: c }));
  }

  /**
   * Costruisce il `ClientDialogInput` dal corrente stato del componente
   * (FormGroup + flags di contesto pagina). Usato da `_recomputeFormConfig()`.
   */
  private _computeDialogInput(): ClientDialogInput {
    const controls = this._formGroup?.controls;
    const authType = (controls?.auth_type?.value ?? 'no_dati') as AuthType;
    const tipoCert = controls?.tipo_certificato?.value as string | null | undefined;
    const tipoCertFirma = controls?.tipo_certificato_firma?.value as string | null | undefined;
    const stato = controls?.stato?.value as string | null | undefined;

    const scenario: Scenario = !this._isEdit
        ? { kind: 'readonly' }
        : { kind: this._isNew ? 'new' : 'edit' };

    const authTypes: any = this.authenticationService._getConfigModule('servizio')?.api?.auth_type || [];
    const configAuthType = authTypes.find((x: any) => x.type === authType);

    return {
        scenario,
        authType,
        certAuth: this._mapCertMode(tipoCert),
        certSign: this._mapCertMode(tipoCertFirma),
        isModifiable: this._isEdit,
        credentialsMode: 'toggle',
        riusoObbligatorio: false,
        clientsRiusoCount: 0,
        showIpFruizione: !!configAuthType?.indirizzi_ip,
        showRateLimiting: !!configAuthType?.rate_limiting,
        showFinalita: !!configAuthType?.finalita,
        // Tipo sempre visibile; modificabile in creazione o finche' il client e` "nuovo".
        authTypeVisible: true,
        authTypeEditable: this._isNew || (this._isEdit && this.client?.stato === 'nuovo'),
        statoNuovo: stato === 'nuovo',
    };
  }

  private _mapCertMode(value: string | null | undefined): CertificateMode {
    switch (value) {
        case 'fornito': return { kind: 'fornito' };
        case 'richiesto_cn': return { kind: 'richiesto_cn' };
        case 'richiesto_csr': return { kind: 'richiesto_csr' };
        default: return { kind: 'none' };
    }
  }

  /**
   * Normalizza un cert object al valore atteso dal componente condiviso:
   * `null` quando il cert non e' stato effettivamente caricato (manca
   * `uuid`), l'oggetto originale altrimenti. Le property `_certificato_*`
   * in client-details sono inizializzate a `{}` quando non c'e' cert
   * caricato, ma il template condiviso usa truthiness per distinguere
   * upload vs download.
   */
  private _asLoadedCert(cert: any): any {
    return (cert && cert.uuid) ? cert : null;
  }

  /**
   * Rivaluta `_formConfig` dal corrente stato del componente. Da chiamare
   * dopo ogni cambio di `auth_type`, `tipo_certificato[_firma]` o `stato`.
   * Oltre a ricalcolare `_formConfig`, sincronizza enable/disable delle
   * FormControl del shared component in base a `formConfig.fields.*.enabled`.
   */
  private _recomputeFormConfig(): void {
    this._formConfig = computeFormConfig(this._computeDialogInput());
    this._applyEnabledStateFromFormConfig();
  }

  /**
   * Allinea lo stato enable/disable delle FormControl del shared component
   * con `_formConfig.fields[key].enabled`. Necessario in view mode
   * (`_isEdit=false`) per disabilitare effettivamente i campi del form
   * condiviso (ng-select non si disabilita solo via config — serve
   * `FormControl.disable()`). Le control page-specific (id_organizzazione,
   * ambiente, stato) sono gestite altrove nel codice esistente.
   */
  private _applyEnabledStateFromFormConfig(): void {
    const controls = this._formGroup?.controls;
    if (!controls) return;
    const f = this._formConfig.fields;
    const apply = (name: string, enabled: boolean) => {
      const ctrl = controls[name];
      if (!ctrl) return;
      if (enabled && ctrl.disabled) ctrl.enable({ emitEvent: false });
      else if (!enabled && ctrl.enabled) ctrl.disable({ emitEvent: false });
    };
    apply('auth_type', f.auth_type.enabled);
    apply('tipo_certificato', f.tipo_certificato.enabled);
    apply('tipo_certificato_firma', f.tipo_certificato_firma.enabled);
    apply('nome', f.nome.enabled);
    apply('descrizione', f.descrizione.enabled);
    apply('ip_fruizione', f.ip_fruizione.enabled);
    apply('finalita', f.finalita.enabled);
    apply('client_id', f.client_id.enabled);
    apply('username', f.username.enabled);
    apply('url_redirezione', f.url_redirezione.enabled);
    apply('url_esposizione', f.url_esposizione.enabled);
    apply('help_desk', f.help_desk.enabled);
    apply('nome_applicazione_portale', f.nome_applicazione_portale.enabled);
    // Sub-field dei cert block: disabilitati quando lo scenario e' readonly
    // o quando il corrispondente tipo_certificato[_firma] e' disabilitato.
    const editable = this._formConfig.scenario.kind !== 'readonly';
    const certSubFields = [
      'cn', 'cert_fornito_filename', 'cert_fornito_content', 'cert_fornito_content_type',
      'csr_richiesta_filename', 'csr_richiesta_content', 'csr_richiesta_content_type',
      'csr_modulo_ric_filename', 'csr_modulo_ric_content', 'csr_modulo_ric_content_type',
      'cert_generato_filename', 'cert_generato_content', 'cert_generato_content_type',
      'cert_generato_csr_filename', 'cert_generato_csr_content', 'cert_generato_csr_content_type',
      'cn_firma', 'cert_fornito_filename_firma', 'cert_fornito_content_firma', 'cert_fornito_content_type_firma',
      'csr_richiesta_filename_firma', 'csr_richiesta_content_firma', 'csr_richiesta_content_type_firma',
      'csr_modulo_ric_filename_firma', 'csr_modulo_ric_content_firma', 'csr_modulo_ric_content_type_firma',
      'cert_generato_filename_firma', 'cert_generato_content_firma', 'cert_generato_content_type_firma',
      'cert_generato_csr_filename_firma', 'cert_generato_csr_content_firma', 'cert_generato_csr_content_type_firma',
    ];
    certSubFields.forEach(n => apply(n, editable));
    // rate_limiting (FormGroup): sub-controls quota/periodo.
    const rateLimiting = this._formGroup.get('rate_limiting') as FormGroup | null;
    if (rateLimiting) {
      const rateEnabled = f.rate_limiting.enabled;
      ['quota', 'periodo'].forEach(n => {
        const ctrl = rateLimiting.get(n);
        if (!ctrl) return;
        if (rateEnabled && ctrl.disabled) ctrl.enable({ emitEvent: false });
        else if (!rateEnabled && ctrl.enabled) ctrl.disable({ emitEvent: false });
      });
    }
  }

  /**
   * Input oggetto per `<app-client-auth-form>` (Issue #237 Fase 2.4).
   * Compone lo stato corrente della pagina nel contratto del componente
   * condiviso. Getter: rivalutato a ogni change-detection cycle.
   */
  get clientAuthInput(): ClientAuthFormInput {
    return {
        formGroup: this._formGroup,
        formConfig: this._formConfig,
        clientsRiuso: [],
        tipiCertificato: this._tipiCertificatoMapped,
        ratePeriods: this.ratePeriods,
        authTypes: this._authTypeEnum ?? [],
        saving: this._spin,
        error: this._error,
        errorMsg: this._errorMsg,
        // Le property `_certificato_*` in client-details sono inizializzate
        // a `{}` (oggetto vuoto) anziche' null. Il componente condiviso usa
        // `@if (input.certificatoFornito)` per mostrare il download al posto
        // dell'upload: dobbiamo normalizzare a null quando il cert non ha
        // un `uuid` (= non e' stato realmente caricato dal backend).
        certificatoFornito: this._asLoadedCert(this._certificato_fornito),
        certificatoCN: this._asLoadedCert(this._certificato_generato),
        certificatoCSR: this._asLoadedCert(this._certificato_csr),
        moduloRichiestaCSR: this._asLoadedCert(this._modulo_richiesta_csr),
        certificatoFornitoFirma: this._asLoadedCert(this._certificato_fornito_firma),
        certificatoCNFirma: this._asLoadedCert(this._certificato_generato_firma),
        certificatoCSRFirma: this._asLoadedCert(this._certificato_csr_firma),
        moduloRichiestaCSRFirma: this._asLoadedCert(this._modulo_richiesta_csr_firma),
        moduloRichiestaCSRFirmaCertificato: null,
        certificatoCertGeneratoCsr: this._asLoadedCert(this._certificato_generato_csr),
        certificatoCertGeneratoCsrFirma: this._asLoadedCert(this._certificato_generato_csr_firma),
        descrittoreCtrl: this._descrittoreCtrl,
        descrittoreCtrlCsr: this._descrittoreCtrl,
        descrittoreCtrlCsrModulo: this._descrittoreCtrl_module,
        descrittoreCtrlFirma: this._descrittoreCtrl_firma,
        descrittoreCtrlCsrFirma: this._descrittoreCtrl_firma,
        descrittoreCtrlCsrModuloFirma: this._descrittoreCtrl_module_firma,
        // Slot upload cert generato (contesto pagina): il gestore carica
        // il certificato emesso post CN/CSR.
        descrittoreCtrlCertGeneratoCsr: this._descrittoreCtrl_generato_CSR,
        descrittoreCtrlCertGeneratoCnFirma: this._descrittoreCtrl_generato_firma,
        descrittoreCtrlCertGeneratoCsrFirma: this._descrittoreCtrl_generato_CSR_firma,
        ipRichiesto: this._ip_richiesto,
        currentServiceClient: null,
        client: this.client,
        // Contesto pagina: in edit mode il cert caricato puo' essere
        // sostituito (mostra sempre dropzone invece del solo Download).
        allowCertReplace: true,
    };
  }

  /** Adapter per `(descriptorChange)` — mappa sul metodo legacy `__descrittoreChange`. */
  _onAuthDescriptorChange(event: { value: any; type: string }): void {
    const _tipo = this._formGroup.controls.tipo_certificato?.value;
    this.__descrittoreChange(event.value, this._mapDescriptorType(event.type, _tipo));
  }

  /** Adapter per `(descriptorChangeFirma)`. */
  _onAuthDescriptorChangeFirma(event: { value: any; type: string }): void {
    const _tipo = this._formGroup.controls.tipo_certificato_firma?.value;
    this.__descrittoreChangeFirma(event.value, this._mapDescriptorType(event.type, _tipo));
  }

  /**
   * Mappa il `type` emesso dal componente condiviso `client-auth-form`
   * (`cert` | `csr` | `cert_generato` | `cert_generato_csr[_firma]`) verso i
   * `tipo` attesi dagli switch `__descrittoreChange[Firma]`. Il generico `cert`
   * è ambiguo (upload del certificato "fornito" oppure del modulo di richiesta
   * nel flusso CSR): si disambigua col `tipo_certificato` corrente. Senza questa
   * mappatura il `patchValue` del contenuto certificato non avveniva (Issue 334).
   */
  private _mapDescriptorType(type: string, tipoCertificato: any): string {
    switch (type) {
      case 'csr': return 'csr_richiesta';
      case 'cert_generato': return 'cert_generato';
      case 'cert_generato_csr': return 'cert_generato_csr';
      case 'cert_generato_csr_firma': return 'cert_generato_csr_firma';
      case 'cert':
      default:
        return (tipoCertificato === 'richiesto_csr') ? 'csr_modulo_richiesta' : 'cert_fornito';
    }
  }

  /** Adapter per `(changeAuthType)` dal dropdown del componente condiviso. */
  _onAuthTypeChangeFromForm(authType: any): void {
    this._onChangeAuthType(authType);
  }

  /** Recupera on-demand il secret del client OAuth Client Credentials
      via `GET /client/{id}/client-secret`. Patch del FormControl
      `secret` e gestione dello stato di loading. */
  _fetchSecret(): void {
    if (this._secretLoading || !this.id) { return; }
    this._secretLoading = true;
    this.apiService.getDetails(this.model, this.id, 'client-secret').subscribe({
      next: (res: any) => {
        const controls: any = this._formGroup.controls;
        controls.secret?.patchValue(res?.secret ?? null);
        this._secretLoading = false;
      },
      error: (error: any) => {
        this._secretLoading = false;
        Tools.OnError(error, this.translate.instant('APP.CLIENT.MESSAGES.SecretUnavailable'));
      }
    });
  }

  /**
   * Adapter per `(changeTipoCertificato)`: il componente condiviso emette
   * l'oggetto item del ng-select (`{nome, valore}`). Estraiamo `nome`
   * tollerando sia oggetti sia stringhe per retro-compatibilita'.
   */
  _onAuthTipoCertificatoChange(event: any): void {
    const val = (event && typeof event === 'object') ? event.nome : event;
    this._onChangeTipoCertificato(val);
  }

  _onAuthTipoCertificatoFirmaChange(event: any): void {
    const val = (event && typeof event === 'object') ? event.nome : event;
    this._onChangeTipoCertificatoFirma(val);
  }

  _onChangeAuthType(auth_type: any = null) {
    this.initTipiCertificato();

    if (auth_type == null && this._isNew) {
      auth_type = this._formGroup.controls.auth_type.value;
      this._onChangeAuthType('valore_a_caso_per_resettare_le_variabili')
    }

    const controls: any = this._formGroup.controls;

    // Sincronizza il FormControl `auth_type` col parametro (utile
    // quando la chiamata arriva da codice/test e non dal (change) del
    // select). Indispensabile perche' i getter `_isHttps`/`_isPdnd`/...
    // leggono da `_formConfig.authType` che a sua volta legge dal
    // FormControl value.
    if (auth_type != null && auth_type !== 'valore_a_caso_per_resettare_le_variabili'
        && controls.auth_type && controls.auth_type.value !== auth_type) {
      controls.auth_type.setValue(auth_type, { emitEvent: false });
    }

    this._recomputeFormConfig();

    // oauth_authorization_code: i 4 campi URL vengono richiesti anche
    // fuori dal ramo `_isEdit` (es. nuovo client). La logica e' coperta
    // da `formConfig.fields.*.required` tramite `_applyValidatorsFromFormConfig`.
    if (auth_type === 'oauth_authorization_code') {
      this._applyValidatorsFromFormConfig(controls);
    }

    if (auth_type != 'valore_a_caso_per_resettare_le_variabili' && this._isEdit) {
      this._resetUploadCertificateComponents(controls);
      this._resetUploadCertificateComponentsFirma(controls);
      controls.tipo_certificato.setValue(null);
      controls.tipo_certificato.updateValueAndValidity();
      controls.tipo_certificato_firma.setValue(null);
      controls.tipo_certificato_firma.updateValueAndValidity();

      // Ricomputa dopo il reset di tipo_certificato[_firma] a null.
      this._recomputeFormConfig();

      // Setup validator guidato da formConfig (sostituisce i multipli
      // if-branches su _isHttps / _isPdnd / _isSign / ecc. che duplicavano
      // la logica gia' espressa in client-dialog-state.ts).
      this._applyValidatorsFromFormConfig(controls);

      this._showMandatoryFields(controls);
    }
  }

  /**
   * Applica `setValidators`/`clearValidators` ai `FormControl` di auth
   * leggendo `_formConfig.fields[key].required`. Sostituisce le chain di
   * `if (_isHttps || _isHttpsPdnd ...)` con un dispatch dichiarativo
   * guidato dalla funzione pura `computeFormConfig`.
   */
  private _applyValidatorsFromFormConfig(controls: any): void {
    const f = this._formConfig.fields;
    const apply = (name: string, required: boolean) => {
      if (!controls[name]) return;
      if (required) controls[name].setValidators(Validators.required);
      else controls[name].clearValidators();
      controls[name].updateValueAndValidity();
    };
    apply('tipo_certificato', f.tipo_certificato.required);
    apply('tipo_certificato_firma', f.tipo_certificato_firma.required);
    apply('client_id', f.client_id.required);
    apply('username', f.username.required);
    apply('url_redirezione', f.url_redirezione.required);
    apply('url_esposizione', f.url_esposizione.required);
    apply('help_desk', f.help_desk.required);
    apply('nome_applicazione_portale', f.nome_applicazione_portale.required);
  }

  // Nuovo array (non push): ng-select non rileva le modifiche sul posto di [items]
  // e un secondo PROFILE_UPDATE duplicherebbe i tipi.
  _loadAuthTypes() {
    this._authTypeEnum = (Tools.Configurazione?.servizio?.api?.auth_type || []).map((item: any) => item.type);
  }

  _initSoggettiSelect(defaultValue: any[] = []) {
    this.soggetti$ = concat(
      of(defaultValue),
      this.soggettiInput$.pipe(
        filter(res => res !== null),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.soggettiLoading = true),
        switchMap((term: any) => {
          // Termine vuoto: torna alla prima pagina dei soggetti dell'organizzazione.
          return this.getSoggetti(term || null).pipe(
            catchError(() => of([])), // empty list on error
            tap(() => this.soggettiLoading = false)
          )
        })
      )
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

  getSoggetti(term: string | null = null): Observable<any> {
    const id_organizzazione: any = this._formGroup.get('id_organizzazione')?.value;
    let _options: any = null;
    if (term == null) {
      _options = { params: { id_organizzazione: id_organizzazione, 'aderente': true } };
    } else {
      _options = { params: { q: term, id_organizzazione: id_organizzazione, 'aderente': true } };
    }
    return this.apiService.getList('soggetti', _options)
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

  getOrganizzazioni(term: string | null = null): Observable<any> {
    const _options: any = { params: { q: term, 'soggetto_aderente' : true } };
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

  _checkSoggetto(event: any) {  
    if (event) {
      this.getSoggetti().subscribe({
        next: (result) => {
          const controls = this._formGroup.controls;

          if (result.length === 1) {
            this._hideSoggettoDropdown = true;

            let aux: Soggetto = {
              aderente: result[0].aderente,
              id_soggetto: result[0].id_soggetto,
              nome: result[0].nome,
              organizzazione: result[0].organizzazione,
              referente: result[0].referente,
            }
            this._initSoggettiSelect([aux]);
            controls.id_soggetto.patchValue(aux.id_soggetto);
            controls.id_soggetto.disable();
            controls.id_soggetto.clearValidators();
            controls.id_soggetto.updateValueAndValidity();
          } else {
            const currentValue = controls.id_soggetto.value;
            this._elencoSoggetti = [...result];
            // La prima pagina potrebbe non contenere il soggetto corrente: lo si aggiunge
            // per mostrarne il nome; gli altri soggetti si trovano con la ricerca.
            const corrente = this._client?.soggetto;
            const iniziali = (currentValue && corrente?.id_soggetto === currentValue && !result.some((item: any) => item.id_soggetto === currentValue))
              ? [corrente, ...result]
              : result;
            this._initSoggettiSelect(iniziali);
            if (this._isClientUsedInSomeAdesioni) {
              // Client con adesioni collegate: il soggetto NON e` modificabile
              // a prescindere dal numero di soggetti dell'organizzazione (il BE
              // rifiuta con CLT.400.HAS_ADHESIONS). Campo readonly col valore
              // corrente; il gating "adesioni" prevale sul conteggio soggetti.
              controls.id_soggetto.disable();
              controls.id_soggetto.clearValidators();
              controls.id_soggetto.updateValueAndValidity();
              this._hideSoggettoDropdown = true;
            } else {
              controls.id_soggetto.enable();
              controls.id_soggetto.setValidators(Validators.required);
              controls.id_soggetto.updateValueAndValidity();
              this._hideSoggettoDropdown = false;
              setTimeout(() => controls.id_soggetto.setValue(currentValue));
            }
          }

          this._formGroup.updateValueAndValidity();
        },
        error: (err) => console.log(err)
      });
    } else {
      const controls = this._formGroup.controls;
      controls.id_soggetto.patchValue(null);
      controls.id_soggetto.clearValidators();
      controls.id_soggetto.updateValueAndValidity();
      this._initSoggettiSelect([]);
      this._formGroup.updateValueAndValidity();

      this._elencoSoggetti = [];
      this._hideSoggettoDropdown = true;
    }
  }

  _onChangeSoggetto(event: any) {
    console.log(this._formGroup.controls.id_soggetto.value);
  }

  public _updateMapper: string = '';

  _hasVerifica = (): boolean => {
    const monitoraggio: any = this.authenticationService._getConfigModule('monitoraggio');

    const _showMonitoraggio: boolean = !!monitoraggio?.abilitato;
    const _showVerifiche: boolean = !!monitoraggio?.verifiche_abilitate;

    const _authType: string = this.client?.dati_specifici?.auth_type || '';

    return (
      // _isSoggettoMonitoraggio &&
      _showMonitoraggio &&
      _showVerifiche &&
      this.client?.utilizzato_in_adesioni_configurate &&
      (_authType.includes('https') || _authType.includes('sign') || _authType.includes('pdnd'))
    );
  }
}
