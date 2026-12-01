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
import { AfterContentChecked, Component, EventEmitter, HostListener, Input, OnDestroy, OnInit, Output } from '@angular/core';
import { Subscription } from 'rxjs';
import { CommonModule } from '@angular/common';

import { COMPONENTS_IMPORTS, Tools, ConfigService } from '@linkit/components';
import { MapperPipe } from '@app/lib/pipes/mapper.pipe';
import { MarkAsteriskDirective } from '@app/directives/mark-asterisk/mark-asterisk.directive';
import { MonitorDropdwnComponent } from '../components/monitor-dropdown/monitor-dropdown.component';
import { ServizioDisclaimer, disclaimersDelleProprieta, loadServizioDisclaimers } from '../servizio-disclaimers';
import { ambienteClasseDato, filtraGruppiPerRuoli, proprietaVisibilePerRuoli } from '../servizio-proprieta-custom';
import { etichettaUrlPredefinita, urlInvocazioneConfigurate, URL_INVOCAZIONE_DEFAULT } from '../servizio-api-url-invocazione';
import { ServizioDisclaimerBannerComponent } from '../components/servizio-disclaimer-banner/servizio-disclaimer-banner.component';
import { MarkdownModule } from 'ngx-markdown';
import { DisablePermissionDirective } from '@app/directives/disable-permission/disable-permission.directive';
import { Router, ActivatedRoute } from '@angular/router';
import { AbstractControl, FormBuilder, FormControl, FormGroup, UntypedFormArray, UntypedFormControl, UntypedFormGroup, Validators } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';

import { OpenAPIService } from '@app/services/openAPI.service';

import { ComponentBreadcrumbsData } from '@app/views/servizi/route-resolver/component-breadcrumbs.resolver';

import { Grant, RightsEnum } from '@app/model/grant';

import * as _ from 'lodash';
import { ApiConfiguration, ApiConfigurationRead, ApiCustomProperty, ApiDefinitionUpdateWithFile, ApiDefinitionUpdateWithReference, ApiReadDetails, ApiUpdateRequest, IHistory, Profile, CustomProperty } from '../servizio-api-details/servizio-api-interfaces';
import { AuthenticationService } from '@app/services/authentication.service';
import { UtilService } from '@app/services/utils.service';
import { RegolaRateLimiting, adeguaQuote, quotaModificabile, quoteDaRighe, rateLimitingApplicabile, regolaRateLimiting } from '../rate-limiting';
import { RateLimitingQuoteComponent } from '../rate-limiting-quote/rate-limiting-quote.component';
declare const saveAs: any;

interface ApiFormValues {
  nome_gateway: string;
  versione_gateway: number | null;
  url: string;
  protocollo: string;
  protocollo_dettaglio: string;
}

interface ApiForm {
  nome_gateway: FormControl<string>;
  versione_gateway: FormControl<number | null>;
  url: FormControl<string>;
  protocollo: FormControl<string | null>;
  url_invocazione: FormControl<string[]>;
  rate_limiting: UntypedFormArray;
  proprieta_custom: UntypedFormGroup;
  descrittore: UntypedFormControl;
}

export const EROGATO_SOGGETTO_DOMINIO: string = 'erogato_soggetto_dominio';
export const EROGATO_SOGGETTO_ADERENTE: string = 'erogato_soggetto_aderente';

type Campo = {
  nome_gruppo: string;
  nome: string;
  [key: string]: any;
};

type Raggruppamento = {
  [gruppo: string]: { nome: string; valore: any }[];
};

@Component({
  selector: 'app-servizio-api-configuration',
  templateUrl: 'servizio-api-configuration.component.html',
  styleUrls: ['servizio-api-configuration.component.scss'],
  standalone: true,
  imports: [CommonModule, ...COMPONENTS_IMPORTS, MapperPipe, MarkAsteriskDirective, MonitorDropdwnComponent, MarkdownModule, DisablePermissionDirective, ServizioDisclaimerBannerComponent, RateLimitingQuoteComponent]
})
export class ServizioApiConfigurationComponent implements OnInit, OnDestroy, AfterContentChecked {
  static readonly Name = 'ServizioApiConfigurationComponent';
  readonly model: string = 'api';

  EROGATO_SOGGETTO_DOMINIO: string = EROGATO_SOGGETTO_DOMINIO;
  EROGATO_SOGGETTO_ADERENTE: string = EROGATO_SOGGETTO_ADERENTE;

  id: number = 0;
  sid: string | null = null;

  environmentId: 'collaudo' | 'produzione' = 'collaudo'; // collaudo / produzione

  /** Modalità embedded: nessuna route/chrome; init da @Input, save via @Output. */
  @Input() embedded: boolean = false;
  @Input() apiId: string | null = null;
  @Input() sidInput: string | null = null;
  @Input() ambiente: string | null = null;
  /** Entra direttamente in modifica dopo il load (embedded). */
  @Input() startEdit: boolean = false;
  /** Disclaimer del servizio passati dal wizard; se assenti vengono caricati qui. */
  @Input() disclaimers: ServizioDisclaimer[] | null = null;
  _disclaimersCaricati: ServizioDisclaimer[] = [];
  private _langSub: Subscription | null = null;

  @Output() saved: EventEmitter<any> = new EventEmitter<any>();
  @Output() closed: EventEmitter<any> = new EventEmitter<any>();

  Tools = Tools;

  config: any;

  service: any = null;
  servizioApi: ApiReadDetails | null = null;
  proprieta_custom: any[] = [];

  _grant: Grant | null = null;
  readonly RightsEnum = RightsEnum;

  _spin: boolean = true;
  desktop: boolean = false;

  showHistory: boolean = false;

  _useRoute: boolean = false;

  _isNew: boolean = false;
  _singleColumn: boolean = false;
  _info_gateway_visualizzate: boolean = false;
  _specificaObbligatorio: boolean = false;

  _downloading = false;

  breadcrumbs: any[] = [
    { label: 'APP.TITLE.Services', url: '', type: 'link', iconBs: 'grid-3x3-gap' },
    { label: '...', url: '', type: 'link' },
    { label: 'APP.SERVICES.TITLE.API', url: '', type: 'link' },
    { label: '...', url: '', type: 'link' },
    { label: 'APP.TITLE.PDNDConfiguration', url: '', type: 'link' }
  ];

  _descrittoreCtrl: UntypedFormControl = new UntypedFormControl('', [Validators.required]);

  _formGroup: FormGroup<ApiForm> = new FormGroup<ApiForm>({
    nome_gateway: new FormControl('', { nonNullable: true }),
    versione_gateway: new FormControl(null, [
      Validators.pattern("^[1-9][0-9]*$")
    ]),
    url: new FormControl('', { nonNullable: true }),
    protocollo: new FormControl<string | null>(null, [Validators.required]),
    url_invocazione: new FormControl<string[]>([], { nonNullable: true }),
    rate_limiting: new UntypedFormArray([]),
    proprieta_custom: new UntypedFormGroup({}),
    descrittore: this._descrittoreCtrl
  });

  /** Rate limiting dell'API per l'ambiente (solo API erogate dal soggetto del dominio), secondo la regola dei profili. */
  _regolaRateLimiting: RegolaRateLimiting = regolaRateLimiting([], []);
  /** Quote salvate non piu` ammesse dai profili dell'API, rimosse dal form. */
  _rateLimitingAdeguato: boolean = false;

  get _rateLimitingCtrl(): UntypedFormArray {
    return this._formGroup.get('rate_limiting') as UntypedFormArray;
  }

  get _rateLimitingVisibile(): boolean {
    const _regola = this._regolaRateLimiting;
    return rateLimitingApplicabile(this.servizioApi) && _regola.periodi.length > 0 && !!(_regola.quotaTotale || _regola.quotaFruitore);
  }

  /** Almeno una quota modificabile con i ruoli dell'utente: altrimenti le quote non si inviano (restano invariate). */
  private get _rateLimitingModificabile(): boolean {
    const _ruoli = this._grant?.ruoli || [];
    return quotaModificabile(this._regolaRateLimiting.quotaTotale, _ruoli) || quotaModificabile(this._regolaRateLimiting.quotaFruitore, _ruoli);
  }

  private _initRateLimiting(configuration: any) {
    this._regolaRateLimiting = regolaRateLimiting(this.servizioApi?.gruppi_auth_type, Tools.Configurazione?.servizio?.api?.profili || []);
    const _adeguate = adeguaQuote(configuration?.rate_limiting || [], this._regolaRateLimiting);
    this._rateLimitingAdeguato = _adeguate.modificate;
    RateLimitingQuoteComponent.carica(this._rateLimitingCtrl, _adeguate.quote);
    if (this._rateLimitingVisibile && this._canEditFieldMapper(this.environmentId)) {
      this._rateLimitingCtrl.enable({ emitEvent: false });
      RateLimitingQuoteComponent.applicaRegola(this._rateLimitingCtrl, this._regolaRateLimiting, this._grant?.ruoli);
    } else {
      this._rateLimitingCtrl.disable({ emitEvent: false });
    }
  }

  /** URL di invocazione selezionabili per l'ambiente: la predefinita in testa, poi quelle censite in configurazione. */
  _urlInvocazioneOpzioni: { identificativo: string; etichetta: string }[] = [];
  /** Selezione della specifica di collaudo, per "Copia da collaudo". */
  private _urlInvocazioneCollaudo: string[] = [];

  viewValues: ApiFormValues = {
    nome_gateway: '',
    versione_gateway: null,
    url: '',
    protocollo: '',
    protocollo_dettaglio: '',
  };

  private testingValues: ApiFormValues = {
    nome_gateway: '',
    versione_gateway: null,
    url: '',
    protocollo: '',
    protocollo_dettaglio: '',
  };

  _tipoInterfaccia: any[] = [
    { value: 'soap', label: 'APP.INTERFACE.soap' },
    { value: 'rest', label: 'APP.INTERFACE.rest' }
  ];
  _hasSpecifica = false;

  _configuration: ApiConfigurationRead | null = null;

  _pdnd: any = null;
  _apiProprietaCustom: any[] = [];
  _apiProprietaCustomGrouped: any = null;

  _updateMapper: string = '';
  _markAsteriskUpdated: boolean = true;

  _isEdit: boolean = false;

  _error: boolean = false;
  _errorMsg: string = '';

  _message = 'APP.MESSAGE.ChooseEnvironment';
  _messageHelp = 'APP.MESSAGE.ChooseEnvironmentHelp';

  _componentBreadcrumbs: ComponentBreadcrumbsData | null = null;

  _fromDashboard: boolean = false;
  _dashboardSection: string = '';

  hideVersions: boolean = false;

  fieldToGroup = 'label_gruppo'; // nome_gruppo | label_gruppo

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly formBuilder: FormBuilder,
    private readonly translate: TranslateService,
    private readonly configService: ConfigService,
    private readonly tools: Tools,
    private readonly apiService: OpenAPIService,
    private readonly utils: UtilService,
    private readonly authenticationService: AuthenticationService
  ) {
    this.route.data.subscribe((data) => {
      if (!data.componentBreadcrumbs) return;
      this._componentBreadcrumbs = data.componentBreadcrumbs;
      this._initBreadcrumb();
    });

    this.config = this.configService.getConfiguration();
    this.hideVersions = this.config?.AppConfig?.Services?.hideVersions || false;
    const _state = this.router.getCurrentNavigation()?.extras.state;
    this.service = _state?.service || null;
    this._grant = _state?.grant;

    this.route.queryParams.subscribe((val) => {
      if (val.from === 'dashboard') {
        this._fromDashboard = true;
        this._dashboardSection = val.section || '';
        this._initBreadcrumb();
      }
    });

    this._mantieniUrlInvocazioneNonVuota();
  }

  @HostListener('window:resize') _onResize() {
    this.desktop = (window.innerWidth >= 992);
  }

  ngOnInit() {
    if (this.embedded) {
      this.sid = this.sidInput ?? this.sid;
      this.id = this.apiId as any;
      this.environmentId = (this.ambiente as any) || 'collaudo';
      this._loadServizio();
      this._caricaDisclaimers();
      return;
    }
    this.route.params.subscribe(params => {
      let _id = params['id'];
      const _cid = params['cid'];
      if (_cid) { _id = _cid; }
      if (_id) {
        this.sid = _id;
        this.id = params['aid'];
        this.environmentId = params['id_ambiente'] || '';

        if (this.service) {
          this._initBreadcrumb();
        } else {
          this._loadServizio();
        }
        this._caricaDisclaimers();
      }
    });
  }

  ngOnDestroy() {
    this._langSub?.unsubscribe();
  }

  get _disclaimersAttivi(): ServizioDisclaimer[] {
    return this.disclaimers ?? this._disclaimersCaricati;
  }

  /** Fuori dal wizard i disclaimer si caricano qui e si ricaricano al cambio lingua. */
  private _caricaDisclaimers() {
    if (this.disclaimers || !this.sid) { return; }
    const _sid = this.sid;
    loadServizioDisclaimers(this.apiService, this.translate, _sid).subscribe((list) => { this._disclaimersCaricati = list; });
    if (!this._langSub) {
      this._langSub = this.translate.onLangChange.subscribe(() => this._caricaDisclaimers());
    }
  }

  _disclaimersDelGruppoMapper = (proprieta: any[], disclaimers: ServizioDisclaimer[]): ServizioDisclaimer[] => {
    return disclaimersDelleProprieta(disclaimers, proprieta, this.environmentId);
  }

  /** Copia dei valori dal collaudo: ha senso solo in produzione e quando il
   *  collaudo NON e` stato saltato (con `skip_collaudo` non esiste alcuna
   *  configurazione di collaudo da cui copiare). */
  showCopyFromTesting(): boolean {
    return this.environmentId === 'produzione' && !this.service?.skip_collaudo;
  }

  copyTestingValue(field: string, overwrite: boolean = true) {
    const control = this._formGroup.get(field);
    if (!control || control.disabled || (!overwrite && control.value)) {
      return;
    }

    if (field === 'url_invocazione') {
      // Solo gli identificativi censiti anche per l'ambiente di destinazione
      const _disponibili = this._urlInvocazioneOpzioni.map((o) => o.identificativo);
      control.setValue(this._selezioneNonVuota(this._urlInvocazioneCollaudo.filter((id) => _disponibili.includes(id))));
      return;
    }

    const _value = this.getTestingValue(field);
    control.setValue((field === 'protocollo') ? (_value || null) : _value);
    if (field === 'protocollo') {
      this.copySepcificationValue();
    }
  }

  /** Pulsante "Copia da collaudo" del singolo campo: solo se il campo e` modificabile. */
  _canCopyFromTesting(control: AbstractControl | null | undefined): boolean {
    return this.showCopyFromTesting() && !!control?.enabled;
  }

  /** Le URL di esposizione si copiano solo se anche il collaudo ne censisce in configurazione. */
  _canCopyUrlInvocazioneFromTesting(control: AbstractControl | null | undefined): boolean {
    return this._canCopyFromTesting(control) && urlInvocazioneConfigurate('collaudo').length > 0;
  }

  getTestingValue(field: string) {
    const values: any = this.testingValues
    return values[field];
  }

  getCustomPropertyTestingValue(nome_gruppo: string, nome: string, nomeGruppoTecnico?: string) {
    const _srv: any = Tools.Configurazione.servizio;
    const proprieta_custom = this.servizioApi?.proprieta_custom || [];

    // `nome_gruppo` e' la chiave del form (`fieldToGroup`, di default 'label_gruppo'), condivisa da piu'
    // gruppi: quando disponibile si parte dal nome tecnico del gruppo del campo.
    const group = nomeGruppoTecnico
      ? _srv.api.proprieta_custom.find((item: any) => item.nome_gruppo === nomeGruppoTecnico)
      : _srv.api.proprieta_custom.find((item: any) => item[this.fieldToGroup] === nome_gruppo);
    if (!group) {
      return;
    }

    const collaudoGroup = _srv.api.proprieta_custom.find((item: any) => item.id_correlazione === group.id_correlazione && ambienteClasseDato(item.classe_dato) === 'collaudo');
    if (!collaudoGroup) {
      return;
    }

    const proprietaCustomCollaudo = proprieta_custom.find((item: any) => item.gruppo === collaudoGroup.nome_gruppo);

    if (!proprietaCustomCollaudo) {
      return;
    }

    const proprieta = proprietaCustomCollaudo.proprieta.find((item: any) => item.nome === nome);

    if (!proprieta) {
      return;
    }

    return proprieta.valore;
  }

  copyCustomPropertyTestingValue(nome_gruppo: string, nome: string, overwrite: boolean = true, nomeGruppoTecnico?: string) {
    const control = this._formGroup.get('proprieta_custom')?.get(nome_gruppo)?.get(nome);
    if (!control || control.disabled || (!overwrite && control.value)) {
      return;
    }
    control.setValue(this.getCustomPropertyTestingValue(nome_gruppo, nome, nomeGruppoTecnico));
  }

  copyAllTestingValues() {
    this.copyTestingValue('nome_gateway', false);
    this.copyTestingValue('versione_gateway', false);
    this.copyTestingValue('url', false);
    this.copyTestingValue('protocollo', false);
    // La sola URL predefinita equivale a nessuna scelta: si copia la selezione del collaudo
    if (this._urlInvocazioneVisibile && urlInvocazioneConfigurate('collaudo').length > 0 && this._isSoloUrlPredefinita(this._formGroup.get('url_invocazione')?.value)) {
      this.copyTestingValue('url_invocazione');
    }

    this.copySepcificationValue(false);

    const proprieta_custom = this._apiProprietaCustom || [];

    proprieta_custom.forEach((group: any) => {
      // Il controllo e' sotto la chiave del form (`fieldToGroup`); il nome tecnico individua il gruppo di collaudo
      this.copyCustomPropertyTestingValue(group[this.fieldToGroup], group.nome, false, group.nome_gruppo);
    });
  }

  private copySepcificationValue(overwrite: boolean = true) {
    if (!this._canEditFieldMapper(this.environmentId) || (!overwrite && this._descrittoreCtrl?.value?.file)) {
      return;
    }
    const configuration = this.servizioApi?.configurazione_collaudo;
    this._descrittoreCtrl.setValue({
      file: configuration?.specifica?.filename || '',
      type: configuration?.specifica?.content_type || '',
      uuid: configuration?.specifica?.uuid || ''
    });
    this._hasSpecifica = !!configuration?.specifica;
  }

  _hasControlError(name: string) {
    return !!(this.f[name].errors && this.f[name].touched);
  }

  get f(): { [key: string]: AbstractControl } {
    return this._formGroup.controls as any;
  }

  ngAfterContentChecked(): void {
    this.desktop = (window.innerWidth >= 992);
  }

  // Stato e grant come argomenti del pipe: il risultato si aggiorna quando arrivano i dati del servizio
  /** Selettore visibile solo se la configurazione censisce URL per l'ambiente. */
  get _urlInvocazioneVisibile(): boolean {
    return this._urlInvocazioneOpzioni.length > 1;
  }

  private _initUrlInvocazioneOpzioni() {
    const _ambiente = this.environmentId === 'produzione' ? 'produzione' : 'collaudo';
    const _configurate = urlInvocazioneConfigurate(_ambiente);
    this._urlInvocazioneOpzioni = _configurate.length ? [
      { identificativo: URL_INVOCAZIONE_DEFAULT, etichetta: etichettaUrlPredefinita() || this.translate.instant('APP.LABEL.UrlPredefinita') },
      ..._configurate.map((item) => ({ identificativo: item.identificativo, etichetta: item.etichetta || item.identificativo }))
    ] : [];
  }

  /** Selezione salvata (assente = sola URL predefinita), limitata alle voci censite. */
  private _selezioneUrlInvocazione(configuration: any): string[] {
    const _salvata: string[] = configuration?.url_invocazione?.length ? configuration.url_invocazione : [URL_INVOCAZIONE_DEFAULT];
    if (!this._urlInvocazioneOpzioni.length) { return _salvata; }
    const _disponibili = this._urlInvocazioneOpzioni.map((o) => o.identificativo);
    return this._selezioneNonVuota(_salvata.filter((id) => _disponibili.includes(id)));
  }

  /** La selezione non resta mai vuota: senza altre URL vale la predefinita. */
  private _selezioneNonVuota(ids: string[] | null | undefined): string[] {
    return ids?.length ? ids : [URL_INVOCAZIONE_DEFAULT];
  }

  private _mantieniUrlInvocazioneNonVuota() {
    const _ctrl = this._formGroup.get('url_invocazione');
    _ctrl?.valueChanges.subscribe((valore: string[] | null) => {
      if (!valore?.length) { _ctrl.setValue([URL_INVOCAZIONE_DEFAULT], { emitEvent: false }); }
    });
  }

  /** La predefinita non si rimuove quando e` l'unica selezionata. */
  _urlInvocazioneRimovibileMapper = (identificativo: string, selezione: string[] | null | undefined): boolean => {
    return !(identificativo === URL_INVOCAZIONE_DEFAULT && this._isSoloUrlPredefinita(selezione));
  }

  private _isSoloUrlPredefinita(valore: string[] | null | undefined): boolean {
    return !valore?.length || (valore.length === 1 && valore[0] === URL_INVOCAZIONE_DEFAULT);
  }

  /** Etichette della selezione corrente, per la sola lettura. */
  _etichetteUrlInvocazioneMapper = (selezione: string[] | null | undefined): string => {
    const _ids = selezione?.length ? selezione : [URL_INVOCAZIONE_DEFAULT];
    return _ids.map((id) => this._urlInvocazioneOpzioni.find((o) => o.identificativo === id)?.etichetta || id).join(', ');
  }

  _canEditFieldMapper = (field: string, stato: string = this.service?.stato, grant: Grant | null = this._grant): boolean => {
    return this.authenticationService.canEditField('servizio', 'api', stato || '', field, grant?.ruoli);
  }

  _initBreadcrumb() {
    const _nome: string = this.service ? this.service.nome : null;
    const _versione: string = this.service ? this.service.versione : null;
    const _toolTipServizio = this.service ? this.translate.instant('APP.WORKFLOW.STATUS.' + this.service.stato) : '';
    const _api = this.servizioApi;
    const _titleAPI = _api ? `${_api.nome} v. ${_api.versione}` : this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New');

    let title = (_nome && _versione) ? (this.hideVersions ? `${_nome}` : `${_nome} v. ${_versione}`) : this.id ? `${this.id}` : '...';
    let baseUrl = `/servizi`;

    if (this._componentBreadcrumbs) {
      title = (_nome && _versione) ? `${_nome} v. ${_versione}` : this.id ? `${this.id}` : '...';
      baseUrl = `/servizi/${this._componentBreadcrumbs.service.id_servizio}/componenti`;
    }

    const _mainLabel = this._componentBreadcrumbs ? 'APP.TITLE.Components' : 'APP.TITLE.Services';
    const _mainTooltip = this._componentBreadcrumbs ? 'APP.TOOLTIP.ComponentsList' : '';
    const _mainIcon = this._componentBreadcrumbs ? '' : 'grid-3x3-gap';

    this.breadcrumbs = [
      { label: _mainLabel, url: `${baseUrl}/`, type: 'link', iconBs: _mainIcon, tooltip: _mainTooltip },
      { label: `${title}`, url: `${baseUrl}/${this.sid}`, type: 'link', tooltip: _toolTipServizio },
      { label: 'APP.SERVICES.TITLE.API', url: `${baseUrl}/${this.sid}/api`, type: 'link', tooltip: 'APP.TOOLTIP.ApiList' },
      { label: `${_titleAPI}`, url: `${baseUrl}/${this.sid}/api/${this.id}`, type: 'link', tooltip: '' },
      { label: this.environmentId == 'collaudo' ? 'APP.TITLE.TestingConfiguration' : 'APP.TITLE.ProductionConfiguration', url: ``, type: 'link' }
    ];

    if (this._componentBreadcrumbs) {
      this.breadcrumbs.unshift(...this._componentBreadcrumbs.breadcrumbs);
    }

    if (this._fromDashboard && !this._componentBreadcrumbs) {
      const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
      this.breadcrumbs[0] = { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams };
    }
  }

  _loadServizio() {
    if (this.sid) {
      this.service = null;
      this._spin = true;
      this.apiService.getDetails('servizi', this.sid, 'grant').subscribe({
        next: (grant: any) => {
          this._grant = grant;

          const _srv: any = Tools.Configurazione?.servizio;
          this._specificaObbligatorio = (_srv && _srv.api) ? _srv.api.specifica_obbligatorio : false;

          this._descrittoreCtrl.setValidators([Validators.required]);
          if (!this._specificaObbligatorio) {
            // this._descrittoreCtrl.clearValidators();
          }

          this.apiService.getDetails('servizi', this.sid).subscribe({
            next: (response: any) => {
              this.service = response;
              this._initBreadcrumb();
              this._spin = false;
              this._loadServizioApi();
            },
            error: (error: any) => {
              Tools.OnError(error);
              this._spin = false;
            }
          });
        },
        error: (error: any) => {
          Tools.OnError(error);
        }
      });
    }
  }

  rawData: string = '';

  _loadServizioApi() {
    if (this.id) {
      this.servizioApi = null;
      this.apiService.getDetails(this.model, this.id).subscribe({
        next: (response: ApiReadDetails) => {
          this.rawData = JSON.stringify(response);
          this.mapApiDetailsToFormValues();
        },
        error: (error: any) => {
          Tools.OnError(error);
        }
      });
    }
  }

  private mapApiDetailsToFormValues() {
    this.servizioApi = JSON.parse(this.rawData);
    this._resetProprietaCustom();
    if (!this.servizioApi) {
      return;
    }
    const testingConfiguration = this.servizioApi.configurazione_collaudo;

    this.testingValues = {
      nome_gateway: testingConfiguration?.dati_erogazione?.nome_gateway || '',
      versione_gateway: testingConfiguration?.dati_erogazione?.versione_gateway || null,
      url: testingConfiguration?.dati_erogazione?.url || '',
      protocollo: testingConfiguration?.protocollo || '',
      protocollo_dettaglio: testingConfiguration?.protocollo_dettaglio || ''
    };

    const configuration = this.environmentId === 'collaudo' ? this.servizioApi.configurazione_collaudo : this.servizioApi.configurazione_produzione;
    this._configuration = configuration || null;

    this.viewValues = {
      nome_gateway: configuration?.dati_erogazione?.nome_gateway || '',
      versione_gateway: configuration?.dati_erogazione?.versione_gateway || null,
      url: configuration?.dati_erogazione?.url || '',
      protocollo: configuration?.protocollo || '',
      protocollo_dettaglio: configuration?.protocollo_dettaglio || ''
    };
    this._initUrlInvocazioneOpzioni();
    this._urlInvocazioneCollaudo = this._selezioneUrlInvocazione(testingConfiguration);
    this._rateLimitingCtrl.clear({ emitEvent: false });
    this._formGroup.setValue({
      nome_gateway: configuration?.dati_erogazione?.nome_gateway || '',
      versione_gateway: configuration?.dati_erogazione?.versione_gateway || null,
      url: configuration?.dati_erogazione?.url || '',
      protocollo: configuration?.protocollo || null,
      url_invocazione: this._selezioneUrlInvocazione(configuration),
      rate_limiting: [],
      proprieta_custom: [],
      descrittore: null
    });
    this._initRateLimiting(configuration);
    // Modificabile secondo i permessi della sezione dell'ambiente (non riservato al gestore)
    const _urlInvocazioneCtrl = this._formGroup.get('url_invocazione');
    if (this._canEditFieldMapper(this.environmentId)) {
      _urlInvocazioneCtrl?.enable({ emitEvent: false });
    } else {
      _urlInvocazioneCtrl?.disable({ emitEvent: false });
    }

    if (this.environmentId === 'collaudo') {
      this._hasSpecifica = configuration?.specifica || !configuration?.protocollo ? true : false;
    } else {

      if (configuration?.protocollo){
        this._hasSpecifica = configuration?.specifica ? true : false;
      } else {
        const _configurationCollaudo = this.servizioApi.configurazione_collaudo;
        if (!configuration?.protocollo){
          this._hasSpecifica = _configurationCollaudo?.specifica ? true : false;
        }
      }
    }

    if (this._hasSpecifica) {
      this._descrittoreCtrl.setValue({
        file: configuration?.specifica?.filename || '',
        type: configuration?.specifica?.content_type || '',
        uuid: configuration?.specifica?.uuid || ''
      });
    } else {
      this._descrittoreCtrl.clearValidators();
    }

    this.proprieta_custom = this.servizioApi?.proprieta_custom || [];
    this._initBreadcrumb();
    this._initProprietaCustom();

    this.__checkAutenticazione(this.servizioApi.ruolo);

    if (this.embedded && this.startEdit) {
      this._isEdit = true;
    }
  }

  _downloadSpecifica(versione: number = 0) {
    this._downloading = true;
    let aux: any;
    if (versione && versione > 0) {
      aux = this.utils._queryToHttpParams({ versione: versione });
    }
    this.apiService.download(this.model, this.id, `specifica/${this.environmentId}/download`, aux).subscribe({
      next: (response: any) => {
        let filename: string = Tools.GetFilenameFromHeader(response);
        saveAs(response.body, filename);
        this._downloading = false;
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._downloading = false;
      }
    });
  }

  _downloadHistory(item: IHistory) {
    this._downloadSpecifica(item.versione);
  }

  toggleHistorical() {
    this.showHistory = !this.showHistory;
  }

  _onDescrittoreChange(value: any) {
    // this._newDescrittore = true;
  }

  _getEService(environment: string) {
    let _environment: string = (environment === 'collaudo') ? 'PDNDCollaudo' : 'PDNDProduzione';
    let _eservice: string = '';
    let _index: number = -1;
    if (this.servizioApi?.proprieta_custom?.length) {
      _index = this.servizioApi.proprieta_custom?.findIndex((item: any) => item.gruppo === _environment);
      if (_index !== -1) {
        const _property = this.servizioApi.proprieta_custom[_index].proprieta.find((item: any) => item.nome === 'identificativo_eservice_pdnd');
        // _eservice = _property.valore;
      }
    }
    return _eservice;
  }

  _onCancelEdit() {
    this._isEdit = false;
    this._error = false;
    this._errorMsg = '';
    if (this.embedded) {
      this.closed.emit();
      return;
    }
    this.mapApiDetailsToFormValues();
  }

  _onSubmit(form: any) {
    if (this._isEdit && this._formGroup.valid) {
      console.log('_onSubmit', form);
      this._onSaveApi(form);
    }
  }

  _hasPDNDConfigureddMapper = (environment: string): boolean => {
    return !!this._getEService(environment);
  }

  onBreadcrumb(event: any) {
    if (event.params) {
      this.router.navigate([event.url], { queryParams: event.params });
    } else {
      this.router.navigate([event.url], { queryParamsHandling: 'preserve' });
    }
  }

  onActionMonitor(event: any) {
    switch (event.action) {
      case 'backview':
        const url = `/servizi/${this.service.id_servizio}/view`;
        this.router.navigate([url]);
        break;
      default:
        break;
    }
  }

  acfg() {
    return this._formGroup.controls['proprieta_custom'] as UntypedFormGroup;
  }

  acfgc(group_name: string) {
    return (this._formGroup.controls['proprieta_custom'] as UntypedFormGroup).get(group_name) as UntypedFormGroup;
  }

  _hasControlApiCustomPropertiesError(group_name: string, name: string) {
    return (this.acfgc(group_name).controls[name].errors && this.acfgc(group_name).controls[name].touched);
  }

  _hasControlApiCustomPropertiesValue(name: string) {
    return (this.acfg().controls[name]?.value);
  }

  _resetProprietaCustom() {
    (this._formGroup as UntypedFormGroup).removeControl('proprieta_custom');
    this._formGroup.addControl('proprieta_custom', this.formBuilder.group({}));
    this._apiProprietaCustom = [];
    this._apiProprietaCustomGrouped = [];
  }

  _getGroupLabelMapper = (group: any): string => {
    const _srv: any = Tools.Configurazione.servizio;
    let _proprietaCustom = (_srv?.api) ? _srv.api.proprieta_custom : [];
    return _proprietaCustom.find((item: any) => item[this.fieldToGroup] === group)?.label_gruppo;
  }

  _getGroupNameByFieldGroup(group: any) {
    const _srv: any = Tools.Configurazione.servizio;
    let _proprietaCustom = (_srv?.api) ? _srv.api.proprieta_custom : [];
    return _proprietaCustom.find((item: any) => item[this.fieldToGroup] === group)?.nome_gruppo;
  }

  _getGroupNameByFieldGroupMapper = (group: any): string => {
    return this._getGroupNameByFieldGroup(group);
  }

  _initProprietaCustom() {
    const profiles: string[] = this.servizioApi?.gruppi_auth_type?.map((item: any) => item.profilo) || [];

    const _srv: any = Tools.Configurazione.servizio;
    const profili: Profile[] = _srv.api?.profili.filter((p: any) => profiles.includes(p.codice_interno));

    _srv.api.proprieta_custom.forEach((item: any) => {
      if (item.profili && !item.profili.some((p: string) => profili.some((pr: Profile) => pr.codice_interno === p))) {
        return;
      }

      if (item.auth_type && !item.auth_type.some((auth_type: string) => profili.some((pr: Profile) => pr.auth_type === auth_type))) {
        return;
      }

      if (ambienteClasseDato(item.classe_dato) !== this.environmentId) {
        return;
      }

      const _ruoli_abilitati = item.ruoli_abilitati;
      item.proprieta.sort((a: any, b: any) => a.index - b.index).forEach((proprieta: any) => {
        this._apiProprietaCustom.push({
          nome_gruppo: item.nome_gruppo,
          label_gruppo: item.label_gruppo,
          classe_dato: item.classe_dato,
          ...proprieta,
          ruoli_abilitati: _ruoli_abilitati ? [ ..._ruoli_abilitati ] : undefined
        });
      });
    });
    // Solo i campi visibili per i ruoli dell'utente: anche "Copia valori collaudo" usa l'elenco piatto
    const _ruoli = this._grant?.ruoli || [];
    this._apiProprietaCustom = this._apiProprietaCustom.filter((item: any) => proprietaVisibilePerRuoli(item, _ruoli));
    this._apiProprietaCustomGrouped = filtraGruppiPerRuoli(_.groupBy(this._apiProprietaCustom, this.fieldToGroup), _ruoli);

    if (this._apiProprietaCustom.length) {
      this._formGroup.addControl('proprieta_custom', this.formBuilder.group({}));

      Object.keys(this._apiProprietaCustomGrouped).forEach((key: any) => {
        (this._apiProprietaCustomGrouped[key] || []).forEach((item: any) => {
          const _validators = [];

          item._req = this.authenticationService.getCustomPropertyRequirement('servizio', this.service?.stato, item.classe_dato, item.required, !!this.service?.skip_collaudo);
          if (item._req.now) { _validators.push(Validators.required); }
          if (item.regular_expression) { _validators.push(Validators.pattern(item.regular_expression)); }

          if (!this.proprietaCustom.contains(item[this.fieldToGroup])) {
            this.proprietaCustom.addControl(item[this.fieldToGroup], this.formBuilder.group({}));
          }

          const _gruppo = this.servizioApi?.proprieta_custom?.find((pc: any) => {
            return (pc.gruppo === item.nome_gruppo);
          });
          const _value = _gruppo?.proprieta.find((p: any) => p.nome === item.nome);
          let _val = _value ? _value.valore : null;
          if (!this.servizioApi?.proprieta_custom?.length && (item.tipo === 'select')) {
            const _defaultItem = item.valori.find((item: any) => item.default);
            _val = _defaultItem?.nome || null;
          }

          const group = this.proprietaCustom.get(item[this.fieldToGroup]) as FormGroup;
          group.addControl(item.nome, new FormControl(_val, [..._validators]));
        });
      });
    }

    this._updateMapper = new Date().getTime().toString();
  }

  get proprietaCustom(): FormGroup {
    return this._formGroup.get('proprieta_custom') as FormGroup;
  }

  _getCustomSelectLabelMapper = (cod: string, name: string, group: string) => {
    if (!cod) return cod;
    const _srv: any = Tools.Configurazione?.servizio;
    const _proprietaCustom = (_srv?.api) ? _srv.api.proprieta_custom : [];
    // Il template passa apc.key = label_gruppo, ma piu' nome_gruppo possono
    // condividere lo stesso label_gruppo (es. PDNDCollaudo + PDNDCollaudo_identificativo,
    // entrambi label "PDND"). Cerchiamo la proprieta attraverso TUTTI i gruppi
    // che matchano, non solo il primo.
    const _matchingGroups = _proprietaCustom.filter((item: any) => item.nome_gruppo === group || item.label_gruppo === group);
    const _pItem = _matchingGroups
      .flatMap((g: any) => g.proprieta ?? [])
      .find((item: any) => item.nome === name);
    const _label = _pItem?.valori?.find((item: any) => item.nome === cod)?.etichetta;

    return _label || cod;
  }

  _onSaveApi(formValues: any) {
    const request: ApiUpdateRequest = {};

    const configuration: ApiConfiguration = {
      protocollo: this._formGroup.get('protocollo')?.value || undefined,
      dati_erogazione: {
        // Il BE sostituisce l'intero blocco: i dati non gestiti dal form (es. url_prefix) restano quelli salvati
        ...(this._configuration?.dati_erogazione || {}),
        nome_gateway: this._formGroup.get('nome_gateway')?.value || undefined,
        versione_gateway: this._formGroup.get('versione_gateway')?.value || undefined,
        url: this._formGroup.get('url')?.value || undefined
      }
    };

    if (this._descrittoreCtrl.value?.data && this._hasSpecifica) {
      const file = this._descrittoreCtrl.value;
      const specificaFile: ApiDefinitionUpdateWithFile = {
        tipo_documento: 'nuovo',
        content_type: file.type,
        filename: file.file,
        content: file.data
      };
      configuration.specifica = specificaFile;
    } else if (this._descrittoreCtrl.value?.uuid && this._hasSpecifica) {
      const file = this._descrittoreCtrl.value;
      const specificaFile: ApiDefinitionUpdateWithReference = {
        tipo_documento: 'uuid_copia',
        uuid: file.uuid
      };
      configuration.specifica = specificaFile;
      // it is defining a copy of the file
    } else if (this._configuration?.specifica?.uuid && this._hasSpecifica) {
      const specificaReference: ApiDefinitionUpdateWithReference = {
        tipo_documento: 'uuid',
        uuid: this._configuration.specifica.uuid
      };
      configuration.specifica = specificaReference;
    } else {
      configuration.specifica = null;
    }

    // Lista completa se modificabile (vuota = sola URL predefinita); omessa altrimenti (selezione invariata)
    const _urlInvocazioneCtrl = this._formGroup.get('url_invocazione');
    if (this._urlInvocazioneVisibile && _urlInvocazioneCtrl?.enabled) {
      configuration.url_invocazione = [...(_urlInvocazioneCtrl.value || [])];
    }

    // Elenco completo delle quote se modificabile (vuoto = nessun rate limiting); omesso altrimenti (invariate)
    if (this._rateLimitingVisibile && this._rateLimitingCtrl.enabled && this._rateLimitingModificabile) {
      configuration.rate_limiting = quoteDaRighe(this._rateLimitingCtrl.getRawValue(), this._regolaRateLimiting);
    }

    if (this.environmentId === 'collaudo') {
      request.configurazione_collaudo = configuration;
    } else {
      request.configurazione_produzione = configuration;
    }

    // Il BE sovrascrive solo i gruppi inviati: si inviano i soli gruppi dell'ambiente in modifica
    // (gli altri restano invariati e non ricadono nei controlli sui dati non modificabili).
    // Un gruppo svuotato viene inviato vuoto per cancellarne i valori salvati.
    if (this._apiProprietaCustomGrouped && Object.keys(this._apiProprietaCustomGrouped).length) {
      const result: ApiCustomProperty[] = this.generaApiCustomPropertiesDaFlatMap(this._apiProprietaCustomGrouped, { proprieta_custom: formValues.proprieta_custom });
      const _gruppiSalvati: any[] = this.servizioApi?.proprieta_custom || [];
      Object.values(this._apiProprietaCustomGrouped).flat().forEach((campo: any) => {
        const _gruppo = campo.nome_gruppo;
        // Campi disabilitati (non modificabili) restano fuori dal valore del form: il gruppo non va svuotato
        const _modificabile = !!this._formGroup.get('proprieta_custom')?.get(campo[this.fieldToGroup])?.get(campo.nome)?.enabled;
        if (_modificabile && !result.some(r => r.gruppo === _gruppo) && _gruppiSalvati.some((g: any) => g.gruppo === _gruppo)) {
          result.push({ gruppo: _gruppo, proprieta: [] });
        }
      });

      if (result.length) {
        request.dati_custom = { proprieta_custom: result };
      }
    }

    this.apiService.putElement(this.model, this.id, request).subscribe({
      next: (response: any) => {
        this._isEdit = false;
        this._loadServizioApi();
        if (this.embedded) { this.saved.emit(response); }
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
      }
    });
  }

  generaApiCustomPropertiesDaFlatMap(
    definizioni: { [label_gruppo: string]: (CustomProperty & {
      nome_gruppo: string;
      label_gruppo: string;
      classe_dato: string;
    })[] },
    formValues: { proprieta_custom: { [label_gruppo: string]: { [nome: string]: any } } }
  ): ApiCustomProperty[] {
    const risultato: Record<string, { nome: string; valore: string }[]> = {};

    for (const label_gruppo in definizioni) {
      const campi = definizioni[label_gruppo];
      const valoriGruppo = formValues.proprieta_custom?.[label_gruppo];
      if (!valoriGruppo) continue;

      for (const campo of campi) {
        const nome = campo.nome;
        const valore = valoriGruppo[nome];

        const valoreNonValido =
          valore === undefined ||
          valore === null ||
          (typeof valore === 'string' && valore.trim() === '') ||
          (typeof valore === 'number' && isNaN(valore));

        if (valoreNonValido) {
          console.warn(`Campo escluso: ${nome} (gruppo: ${campo.nome_gruppo}) - valore non valido`);
          continue;
        }

        if (!risultato[campo.nome_gruppo]) {
          risultato[campo.nome_gruppo] = [];
        }

        risultato[campo.nome_gruppo].push({ nome, valore });
      }
    }

    return Object.entries(risultato).map(([gruppo, proprieta]) => ({
      gruppo,
      proprieta
    }));
  }

  _toggleSpecifica() {
    this._hasSpecifica = !this._hasSpecifica;
    setTimeout(() => {
      if (this._specificaObbligatorio || this._hasSpecifica) {
        this._descrittoreCtrl.setValidators([Validators.required]);
      } else {
        this._descrittoreCtrl.clearValidators();
      }
      this._descrittoreCtrl.updateValueAndValidity();
    }, 100);
  }

  __checkAutenticazione(ruolo: string) {
    const controls: any = this._formGroup.controls;
    if (ruolo === this.EROGATO_SOGGETTO_DOMINIO) {
        this.__checkAmbiente(controls);
    } else {
        this.__disableAmbiente(controls);
    }
    this._formGroup.updateValueAndValidity();
}

  __checkAmbiente(controls: any) {
      const _notModifiableFields = this.authenticationService._getClassesNotModifiable('servizio', 'api', this.service.stato);
      const _mandatoryFields = this.authenticationService._getFieldsMandatory('servizio', 'api', this.service.stato);

      _mandatoryFields.forEach((field: string) => {

          if(this.environmentId === 'collaudo' && field === 'url_collaudo') {
            field = 'url';
          }

          if(this.environmentId === 'produzione' && field === 'url_produzione') {
            field = 'url';
          }

          if (controls[field]) {
              controls[field].setValidators([Validators.required]);
          }
          });

          if (!this._isNew) {
          _notModifiableFields.forEach((field: string) => {
              if (controls[field]) {
              controls[field].disable();
              }
          });
      }
      
      this._formGroup.updateValueAndValidity();
  }

  __disableAmbiente(controls: any) {
      controls.url_produzione?.disable();
      controls.url_produzione?.clearValidators();
      controls.url_collaudo?.disable();
      controls.url_collaudo?.clearValidators();
      this._formGroup.updateValueAndValidity();
  }

  _canEditMapper = (): boolean => {
    if (this.authenticationService.isGestore(this._grant?.ruoli)) { return true; }
    if (this.authenticationService.isSolaLettura()) { return false; }
    const mandatoryClasses: string[] = this.authenticationService._getClassesMandatory('servizio', 'api', this.service?.stato || '');
    return !mandatoryClasses.some((item: string) => item === this.environmentId);
  }

  _isGestore() {
    return this.authenticationService.isGestore(this._grant?.ruoli);
  }

  sortByIndexPreservingOrderMapper = (arr: any[]) => this.utils.sortByIndexPreservingOrder(arr);

  sortByFieldPreservingOthersMapper = (arr: any[], field: string) => this.utils.sortByFieldPreservingOthers(arr, field);
}
