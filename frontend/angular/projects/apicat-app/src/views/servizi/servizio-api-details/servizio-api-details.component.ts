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
import { AfterContentChecked, Component, EventEmitter, Input, OnChanges, OnDestroy, OnInit, Output, SimpleChanges, ViewChild } from '@angular/core';
import { Observable, of, Subject, Subscription } from 'rxjs';
import { catchError, debounceTime, map, switchMap } from 'rxjs/operators';
import { HttpParams } from '@angular/common/http';
import { Router, ActivatedRoute } from '@angular/router';
import { AbstractControl, FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule, UntypedFormArray, ValidatorFn, Validators } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';

import { MenuAction, ConfigService, Tools, EventsManagerService, EventType, AllegatoComponent, COMPONENTS_IMPORTS, YesnoDialogBsComponent } from '@linkit/components';
import { CustomValidators } from '@linkit/validators';
import { UtilsLib } from '@app/lib/utils/utils.lib';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { ComponentBreadcrumbsData } from '@app/views/servizi/route-resolver/component-breadcrumbs.resolver';

import { ServizioApiCreate } from './servizio-api-create';
import { profiliDeiGruppi, profiloAmmessoDaiSoggetti, soggettoApiRisultante } from './soggetto-api';
import { ProfiliUrlDiscordanti, profiliUrlDiscordanti } from './url-profili';

import { ModalChoicesComponent } from '@app/components/modal-choices/modal-choices.component';

import { ApiAuthTypeGroup, ApiConfiguration, ApiCreateRequest, ApiReadDetails, ApiUpdateRequest, IHistory, Profile } from './servizio-api-interfaces';
import { isApiPdndConfigured } from '../pdnd-menu.util';
import { Grant } from '@app/model/grant';

import { CommonModule } from '@angular/common';
import { APP_COMPONENTS_IMPORTS } from '@app/components/components-imports';
import { MarkAsteriskDirective } from '@app/directives/mark-asterisk/mark-asterisk.directive';
import { DisablePermissionDirective } from '@app/directives/disable-permission/disable-permission.directive';
import { MonitorDropdwnComponent } from '../components/monitor-dropdown/monitor-dropdown.component';
import { ErrorViewComponent } from '@app/components/error-view/error-view.component';
import { ServizioDisclaimer, disclaimersDeiProfili, disclaimersDelProfilo, disclaimersDelleProprieta, loadServizioDisclaimers } from '../servizio-disclaimers';
import { ambienteClasseDato, filtraGruppiPerRuoli } from '../servizio-proprieta-custom';
import { ServizioDisclaimerBannerComponent } from '../components/servizio-disclaimer-banner/servizio-disclaimer-banner.component';
import { MapperPipe } from '@app/lib/pipes/mapper.pipe';
import { PluralTranslatePipe } from '@app/lib/pipes/plural-translate.pipe';
import { MarkdownModule } from 'ngx-markdown';

import * as _ from 'lodash';
import { RateLimiting, RegolaRateLimiting, adeguaQuote, quoteDaRighe, regolaRateLimiting } from '../rate-limiting';
import { RateLimitingQuoteComponent } from '../rate-limiting-quote/rate-limiting-quote.component';
declare const saveAs: any;

export const EROGATO_SOGGETTO_DOMINIO: string = 'erogato_soggetto_dominio';
export const EROGATO_SOGGETTO_ADERENTE: string = 'erogato_soggetto_aderente';

export type Campo = {
    nome_gruppo: string;
    classe_dato: string;
    nome: string;
    etichetta: string;
    tipo: string;
    required: boolean;
    valori?: any[];
    regular_expression?: string;
    ruoli_abilitati?: string[];
};

export type GruppiCampi = Record<string, Campo[]>;

@Component({
    selector: 'app-servizio-api-details',
    templateUrl: 'servizio-api-details.component.html',
    styleUrls: ['servizio-api-details.component.scss'],
    standalone: true,
    imports: [
        CommonModule,
        ReactiveFormsModule,
        ...COMPONENTS_IMPORTS,
        RateLimitingQuoteComponent,
        ...APP_COMPONENTS_IMPORTS,
        MarkAsteriskDirective,
        DisablePermissionDirective,
        MonitorDropdwnComponent,
        ErrorViewComponent,
        ServizioDisclaimerBannerComponent,
        MarkdownModule,
        MapperPipe,
        PluralTranslatePipe
    ]
})
export class ServizioApiDetailsComponent implements OnInit, OnChanges, OnDestroy, AfterContentChecked {
    static readonly Name = 'ServizioApiDetailsComponent';
    readonly model: string = 'api';

    @Input() id: string | null = null;
    @Input() sid: string | null = null;
    @Input() servizioApi: ApiReadDetails | null = null;
    @Input() config: any = null;

    /** Modalità embedded: nessuna route, nessun chrome di pagina; init da
     *  @Input, salvataggio/annulla via @Output (usato dal wizard workflow). */
    @Input() embedded: boolean = false;
    /** In embedded: apre direttamente in creazione (nuova API). */
    @Input() createMode: boolean = false;
    /** In embedded dettaglio: entra direttamente in modifica dopo il load. */
    @Input() startEdit: boolean = false;
    /** Fase del wizard (collaudo | produzione): in creazione mostra solo la base url di quell'ambiente. */
    @Input() fase: string | null = null;
    /** Nome proposto in creazione dal wizard (prima API del servizio). */
    @Input() nomeSuggerito: string | null = null;
    /** Disclaimer del servizio passati dal wizard; se assenti vengono caricati qui. */
    @Input() disclaimers: ServizioDisclaimer[] | null = null;
    _disclaimersCaricati: ServizioDisclaimer[] = [];
    private _langSub: Subscription | null = null;

    // Disclaimer del form API caricati con i profili selezionati (anche non ancora salvati)
    _disclaimersForm: ServizioDisclaimer[] | null = null;
    private _profiliDisclaimerKey: string | null = null;
    private readonly _profiliDisclaimer$ = new Subject<string[]>();
    private _formDisclaimerSubs: Subscription[] = [];

    /** Ambiente delle quote di rate limiting indicate in creazione: quello della fase. */
    get _ambienteRateLimiting(): 'collaudo' | 'produzione' {
        if (this.fase) { return this.fase === 'produzione' ? 'produzione' : 'collaudo'; }
        return this.service?.skip_collaudo ? 'produzione' : 'collaudo';
    }

    get _rateLimitingCtrl(): UntypedFormArray | null {
        return (this._formGroup?.get('rate_limiting') as UntypedFormArray) || null;
    }

    /** Regola del rate limiting dai profili scelti nel form. */
    _regolaRateLimiting: RegolaRateLimiting = regolaRateLimiting([], []);
    /** In creazione: quote tolte dal form perche' non piu` ammesse dai profili scelti. */
    _rateLimitingAdeguato: boolean = false;
    /** In modifica: quote salvate per ambiente da adeguare ai profili scelti (inviate al salvataggio). */
    _quoteSalvateDaAdeguare: { collaudo?: RateLimiting[]; produzione?: RateLimiting[] } = {};

    get _rateLimitingPrevisto(): boolean {
        const _regola = this._regolaRateLimiting;
        return _regola.periodi.length > 0 && !!(_regola.quotaTotale || _regola.quotaFruitore);
    }

    get _quoteSalvateAdeguate(): boolean {
        return Object.keys(this._quoteSalvateDaAdeguare).length > 0;
    }

    /** Ricalcola la regola al cambio dei profili e adegua le quote non piu` ammesse. */
    private _aggiornaRegolaRateLimiting() {
        const _gruppi = (this._formGroup?.get('authTypes')?.value || []).map((a: any) => ({ profilo: a?.profilo }));
        const _regola = regolaRateLimiting(_gruppi, Tools.Configurazione?.servizio?.api?.profili || []);
        this._regolaRateLimiting = _regola;

        const _ctrl = this._rateLimitingCtrl;
        if (this._isNew && _ctrl) {
            const _pieno = (v: any) => v !== null && v !== undefined && v !== '';
            for (let i = _ctrl.length - 1; i >= 0; i--) {
                const _riga = _ctrl.at(i);
                const _valore = _riga.getRawValue();
                if (_valore.periodo && !_regola.periodi.includes(_valore.periodo)) {
                    _ctrl.removeAt(i);
                    this._rateLimitingAdeguato = this._rateLimitingAdeguato || _pieno(_valore.quota) || _pieno(_valore.quota_fruitore);
                    continue;
                }
                if (!_regola.quotaTotale && _pieno(_valore.quota)) { _riga.get('quota')?.setValue(null); this._rateLimitingAdeguato = true; }
                if (!_regola.quotaFruitore && _pieno(_valore.quota_fruitore)) { _riga.get('quota_fruitore')?.setValue(null); this._rateLimitingAdeguato = true; }
            }
            _ctrl.enable({ emitEvent: false });
            RateLimitingQuoteComponent.applicaRegola(_ctrl, _regola, this._grant?.ruoli);
        }

        this._quoteSalvateDaAdeguare = {};
        if (!this._isNew && this.servizioApi && this._formGroup?.get('ruolo')?.value === this.EROGATO_SOGGETTO_DOMINIO) {
            (['collaudo', 'produzione'] as const).forEach((ambiente) => {
                const _config: any = ambiente === 'collaudo' ? this.servizioApi?.configurazione_collaudo : this.servizioApi?.configurazione_produzione;
                const _adeguate = adeguaQuote(_config?.rate_limiting || [], _regola);
                if (_adeguate.modificate) { this._quoteSalvateDaAdeguare[ambiente] = _adeguate.quote; }
            });
        }
    }

    /** Blocchi di configurazione con le quote salvate adeguate ai profili: gli altri dati dell'ambiente restano invariati. */
    private _configurazioniQuoteAdeguate(): any {
        const _blocchi: any = {};
        (['collaudo', 'produzione'] as const).forEach((ambiente) => {
            const _quote = this._quoteSalvateDaAdeguare[ambiente];
            const _config: any = ambiente === 'collaudo' ? this.servizioApi?.configurazione_collaudo : this.servizioApi?.configurazione_produzione;
            if (!_quote || !_config) { return; }
            if (!this.authenticationService.canEditField('servizio', 'api', this.service?.stato || '', ambiente, this._grant?.ruoli)) { return; }
            _blocchi[`configurazione_${ambiente}`] = {
                protocollo: _config.protocollo || undefined,
                // Il BE sostituisce l'intero blocco: si reinviano tutti i dati salvati (compreso url_prefix)
                dati_erogazione: { ...(_config.dati_erogazione || {}) },
                rate_limiting: _quote
            };
        });
        return _blocchi;
    }

    /** Base url di collaudo in creazione: solo nella fase collaudo; senza fase se il collaudo non e` saltato. */
    get _showUrlCollaudo(): boolean {
        return this.fase ? this.fase === 'collaudo' : !this.service?.skip_collaudo;
    }

    /** Base url di produzione in creazione: solo nella fase produzione; senza fase sempre. */
    get _showUrlProduzione(): boolean {
        return this.fase ? this.fase === 'produzione' : true;
    }

    @Output() close: EventEmitter<any> = new EventEmitter<any>();
    @Output() save: EventEmitter<any> = new EventEmitter<any>();

    @ViewChild('des') des!: AllegatoComponent;

    appConfig: any;

    _singleColumn: boolean = false;
    _showAllAttachments: boolean = true;

    _isDetails = true;

    _editable: boolean = true;
    _deleteable: boolean = false;
    _isEdit = false;
    _isModify = false;
    _closeEdit = true;
    _isNew = false;
    _newDescrittore = false;
    
    _customAuth = false;
    _customAuthOrig = false;
    _customAuthAdded = false;
    
    _formGroup: FormGroup = new FormGroup({});
    _descrittoreCtrl: FormControl = new FormControl('', []);

    servizioApiResponse: any = null;
    _servizioApi: ServizioApiCreate = new ServizioApiCreate({});
    _servizioApiCreate: ServizioApiCreate = new ServizioApiCreate({});
    service: any = null;
    _hasSpecifica: boolean = true;

    _grant: Grant | null = null;

    _spin: number = 0;
    _loaded: boolean = false;
    _downloading: boolean = true;
    desktop: boolean = false;
    
    _useRoute: boolean = true;

    breadcrumbs: any[] = [
        { label: 'APP.TITLE.Services', url: '', type: 'link', iconBs: 'grid-3x3-gap' },
        { label: '...', url: '', type: 'link' },
        { label: 'APP.SERVICES.TITLE.API', url: '', type: 'link' },
        { label: '...', url: '', type: 'link' }
    ];

    _error: boolean = false;
    _errorMsg: string = '';
    _errors: any[] = [];

    _servicePlaceHolder: string = './assets/images/logo-placeholder.png';
    _organizationLogoPlaceholder: string = './assets/images/organization-placeholder.png';
    _serviceLogoPlaceholder: string = './assets/images/service-placeholder.png';

    _selectedService: any = null;

    _collaudo: boolean = true;
    _richiesteEnabled: boolean = true;
    _risposteEnabled: boolean = true;
    _adesioniMultiple: boolean = false;
    _apiMultiple: boolean = false;
    _codiceAssetObbligatorio: boolean = false;
    _specificaObbligatorio: boolean = false;
    _transazioni: boolean = false;
    _info_gateway_visualizzate: boolean = false;

    _authTypes: any[] = [];
    _profili: any[] = [];

    /** Soggetti del dominio del servizio: con più di uno l'API ha un soggetto da determinare. */
    _soggettiDominio: any[] = [];
    /** Soggetti ammessi dai profili del form (il primo è l'automatico); null se non calcolati. */
    _soggettiApi: any[] | null = null;
    /** Opzioni della scelta del soggetto (riferimento stabile per ng-select). */
    _opzioniSoggettoApi: any[] = [];
    /** Il gestore ha scelto il soggetto: la scelta resta finché è ammessa. */
    _sceltaSoggettoManuale: boolean = false;
    private readonly _soggettiApi$ = new Subject<string[]>();
    private _soggettiApiKey: string | null = null;
    private _soggettiDominioSid: string | null = null;
    _profiliFiltered: any[] = [];
    _pdndTypes: any[] = [];
    _pdnd: any = null;
    _apiProprietaCustom: any[] = [];
    _apiProprietaCustomGrouped: any = null;
    _ruoli: any[] = [];
    _labelDominio: string = '';
    _labelAderente: string = '';
    _tipoInterfaccia: any[] = [
        { value: 'soap', label: 'APP.INTERFACE.soap' },
        { value: 'rest', label: 'APP.INTERFACE.rest' }
    ];

    EROGATO_SOGGETTO_DOMINIO: string = EROGATO_SOGGETTO_DOMINIO;
    EROGATO_SOGGETTO_ADERENTE: string = EROGATO_SOGGETTO_ADERENTE;

    _loadingRisorse: boolean = false;
    _risorseOpen: boolean = false;
    _star: number = -1;
    _risorseOrig: string[] = [];
    _risorse: string[] = [];
    _risorseSelected: string[] = [];
    _authSelected: any[] = [];
    private _profiliOptionsCache: { key: string, items: any[] } = { key: '', items: [] };
    _authTypesSelected: any[] = [];

    _customProperties: any = [];
    _customPropertiesFormGroup: FormGroup = new FormGroup({});

    _showTrigger: boolean = true;

    modalChoiceRef!: BsModalRef;

    _markAsteriskUpdated: boolean = true;
    _updateResources: string = '';

    _updateMapper: string = '';

    _otherActions: MenuAction[] = [];
    _showExternalOtherActions: boolean = false;

    _isPDND: boolean = false;

    _isDominioEsterno: boolean = false;

    _componentBreadcrumbs: ComponentBreadcrumbsData | null = null;

    _fromDashboard: boolean = false;
    _dashboardSection: string = '';

    debugMandatoryFields: boolean = false;

    showHistory: boolean = false;

    hideVersions: boolean = false;

    constructor(
        private readonly route: ActivatedRoute,
        private readonly router: Router,
        private readonly formBuilder: FormBuilder,
        private readonly translate: TranslateService,
        private readonly modalService: BsModalService,
        private readonly configService: ConfigService,
        public tools: Tools,
        public eventsManagerService: EventsManagerService,
        public utilsLib: UtilsLib,
        public apiService: OpenAPIService,
        public utils: UtilService,
        public authenticationService: AuthenticationService
    ) {
        this.route.data.subscribe((data) => {
            if (!data.componentBreadcrumbs) return;
            this._componentBreadcrumbs = data.componentBreadcrumbs;
            this._initBreadcrumb();
        });

        this.appConfig = this.configService.getConfiguration();
        this.hideVersions = this.appConfig?.AppConfig?.Services?.hideVersions || false;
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

        const _srv: any = Tools.Configurazione?.servizio;
        this._apiMultiple = _srv ? _srv.api_multiple : false;
        this._adesioniMultiple = _srv ? _srv.adesioni_multiple : false;
        this._richiesteEnabled = this._apiMultiple;
        this._risposteEnabled = this._apiMultiple;
        this._codiceAssetObbligatorio = (_srv?.api) ? _srv.api.codice_asset_obbligatorio : false;
        this._specificaObbligatorio = (_srv?.api) ? _srv.api.specifica_obbligatorio : false;
        this._authTypes = (_srv?.api) ? _srv.api.auth_type : [];
        this._profili = (_srv?.api) ? _srv.api.profili : [];
        this._pdndTypes = (_srv?.api) ? _srv.api.pdnd_types || [] : [];
        this._info_gateway_visualizzate = (_srv?.api) ? _srv.api.info_gateway_visualizzate : false;
        this._pdnd = Tools.Configurazione?.pdnd || null;
    }

    ngOnInit() {
        this._initDisclaimerProfili();
        this._initSoggettiApi();
        this.eventsManagerService.on('INIT_DATA', (event: any) => {
            this._initData(true);
        });

        if (this.embedded) {
            this._useRoute = false;
            this._initEmbedded();
            this._caricaDisclaimers();
        } else {
        this.route.params.subscribe(params => {
            let _id = params['id'];
            const _cid = params['cid'];
            if (_cid) { _id = _cid; }
                if (_id) {
                    this.sid = _id;
                    if (params['aid'] !== 'new') {
                    this.id = params['aid'];
                    this._isDetails = true;
                    this.configService.getConfig('api').subscribe(
                            (config: any) => {
                                this.config = config;
                                this._singleColumn = config.editSingleColumn || false;
                                this._showAllAttachments = config.showAllAttachments || false;
                                if (!this.service) {
                                    this._loadAll();
                                } else {
                                    this._initBreadcrumb();
                                    this._initRuoli();
                                    this._initOtherActionMenu();

                                    if (this.servizioApi) {
                                        this.eventsManagerService.broadcast('INIT_DATA');
                                    }
                                    this._updateMapper = new Date().getTime().toString();
                                    this._loadServiceApi();
                                }
                            }
                        );
                    } else {
                        this.configService.getConfig('api').subscribe(
                            (config: any) => {
                                this.config = config;
                                this._singleColumn = config.editSingleColumn || false;
                                this._isNew = true;
                                this._isEdit = true;

                                if (!this.service) {
                                    this._loadServizio();
                                }
                                this._servizioApiCreate.id_servizio = this.sid;
                                this._initForm({ ...this._servizioApiCreate });
                            }
                        );
                    }
                }
            }
        );
        this._caricaDisclaimers();
        }

        this.eventsManagerService.on(EventType.PROFILE_UPDATE, (event: any) => {
            const _srv: any = Tools.Configurazione?.servizio;
            this._apiMultiple = _srv ? _srv.api_multiple : false;
            this._adesioniMultiple = _srv ? _srv.adesioni_multiple : false;
            this._richiesteEnabled = this._apiMultiple;
            this._risposteEnabled = this._apiMultiple;
            this._codiceAssetObbligatorio = (_srv?.api) ? _srv.api.codice_asset_obbligatorio : false;
            this._specificaObbligatorio = (_srv?.api) ? _srv.api.specifica_obbligatorio : false;
            this._authTypes = (_srv?.api) ? _srv.api.auth_type : [];
            this._profili = (_srv?.api) ? _srv.api.profili : [];
            this._pdndTypes = (_srv?.api) ? _srv.api.pdnd_types || [] : [];
            this._info_gateway_visualizzate = (_srv?.api) ? _srv.api.info_gateway_visualizzate : false;
            this._pdnd = Tools.Configurazione?.pdnd || null;
        });
    }

    /** Init in modalità embedded (nessuna route): creazione o dettaglio da @Input. */
    ngOnDestroy() {
        this._langSub?.unsubscribe();
        this._formDisclaimerSubs.forEach((sub: Subscription) => sub.unsubscribe());
    }

    get _disclaimersAttivi(): ServizioDisclaimer[] {
        if (this._isEdit && this._disclaimersForm) { return this._disclaimersForm; }
        return this.disclaimers ?? this._disclaimersCaricati;
    }

    private _initDisclaimerProfili() {
        this._formDisclaimerSubs.push(
            this._profiliDisclaimer$.pipe(
                debounceTime(250),
                switchMap((profili: string[]) => loadServizioDisclaimers(this.apiService, this.translate, this.sid as string, profili).pipe(
                    map((list: ServizioDisclaimer[]) => disclaimersDeiProfili(list, profili))
                ))
            ).subscribe((list: ServizioDisclaimer[]) => { this._disclaimersForm = list; }),
            this.translate.onLangChange.subscribe(() => {
                this._profiliDisclaimerKey = null;
                this._aggiornaDisclaimerProfili();
            })
        );
    }

    /** Nel form API ricarica i disclaimer quando cambiano i profili selezionati. */
    private _aggiornaDisclaimerProfili() {
        if (!this._isEdit || !this.sid || !this._formGroup?.get('authTypes')) { return; }
        const _profili: string[] = Array.from(new Set(this._getAllProfileValues().filter((p: string) => !!p)));
        const _key = [..._profili].sort().join('|');
        if (_key === this._profiliDisclaimerKey) { return; }
        this._profiliDisclaimerKey = _key;
        this._profiliDisclaimer$.next(_profili);
    }

    private _initSoggettiApi() {
        this._formDisclaimerSubs.push(
            this._soggettiApi$.pipe(
                debounceTime(250),
                switchMap((profili: string[]) => this._getSoggettiApi(profili).pipe(catchError(() => of(null))))
            ).subscribe((list: any[] | null) => {
                this._soggettiApi = list;
                this._opzioniSoggettoApi = list || [];
                this._applicaSoggettoApi();
            })
        );
    }

    /** Soggetti del dominio ammessi dai profili, nell'ordine dei gruppi; senza profili tutti i soggetti del dominio. */
    private _getSoggettiApi(profili: string[], sid: string | null = this.sid): Observable<any[]> {
        let _params = new HttpParams();
        profili.forEach((p: string) => { _params = _params.append('profilo', p); });
        return this.apiService.getList(`servizi/${sid}/soggetti-api`, { params: _params }).pipe(
            map((resp: any) => resp?.content || [])
        );
    }

    /** Carica una volta per servizio i soggetti del dominio. */
    private _caricaSoggettiDominio() {
        const _sid = this.sid || this.service?.id_servizio || null;
        if (!_sid || _sid === this._soggettiDominioSid) { return; }
        this._soggettiDominioSid = _sid;
        this._getSoggettiApi([], _sid).subscribe({
            next: (list: any[]) => {
                this._soggettiDominio = list;
                if (this._isEdit && this.service && this._formGroup?.get('protocollo')?.value) {
                    this._initProfiliFilterred();
                }
                this._aggiornaSoggettiApi();
            },
            error: () => { this._soggettiDominio = []; }
        });
    }

    /** Ricalcola i soggetti ammessi quando cambiano ruolo o profili (solo con più soggetti nel dominio). */
    private _aggiornaSoggettiApi() {
        if (!this._isEdit || this._soggettiDominio.length <= 1 || !this._formGroup) { return; }
        const _profili = (this._formGroup.get('ruolo')?.value === this.EROGATO_SOGGETTO_DOMINIO && this._formGroup.get('authTypes'))
            ? profiliDeiGruppi(this._getAllProfileValues())
            : [];
        const _key = _profili.join('|');
        if (_key === this._soggettiApiKey && this._soggettiApi) {
            this._applicaSoggettoApi();
            return;
        }
        this._soggettiApiKey = _key;
        this._soggettiApi$.next(_profili);
    }

    /** Allinea la scelta del soggetto e l'etichetta del ruolo ai soggetti ammessi. */
    private _applicaSoggettoApi() {
        const _ctrl = this._formGroup?.get('id_soggetto');
        if (this._soggettiApi && _ctrl) {
            const _scelta = this._sceltaSoggettoManuale ? _ctrl.value : null;
            const _soggetto = soggettoApiRisultante(this._soggettiApi, _scelta, this._isNew ? null : this.servizioApi?.soggetto?.id_soggetto);
            const _id = _soggetto?.id_soggetto || null;
            if (_ctrl.value !== _id) { _ctrl.setValue(_id, { emitEvent: false }); }
        }
        this._aggiornaLabelRuolo();
    }

    _onChangeSoggettoApi() {
        this._sceltaSoggettoManuale = true;
        this._aggiornaLabelRuolo();
    }

    /** Scelta del soggetto dell'API: solo il gestore, con più soggetti nel dominio e campi modificabili. */
    get _mostraSceltaSoggetto(): boolean {
        return this._isEdit && !this._campiBloccati && this._soggettiDominio.length > 1 && this._isGestore();
    }

    /** I profili scelti escludono tutti i soggetti del dominio: il salvataggio non sarebbe accettato. */
    get _profiliSenzaSoggetto(): boolean {
        return this._isEdit && !this._campiBloccati && Array.isArray(this._soggettiApi) && this._soggettiApi.length === 0;
    }

    /** I profili scelti portano a URL di invocazione diverse nel dominio: il salvataggio non sarebbe accettato. */
    get _profiliUrlDiscordanti(): ProfiliUrlDiscordanti | null {
        if (!this._isEdit || this._campiBloccati || !this.service?.dominio?.nome) { return null; }
        const _scelti = profiliDeiGruppi((this._formGroup?.get('authTypes')?.value || []).map((a: any) => a?.profilo));
        if (_scelti.length < 2) { return null; }
        return profiliUrlDiscordanti(this._profili, _scelti, this.service.dominio.nome, !!this.service.fruizione);
    }

    _messaggioProfiliUrlDiscordanti(esito: ProfiliUrlDiscordanti): string {
        return this.translate.instant('APP.MESSAGE.ERROR.VAL.400.PROFILO.URL.INVOCAZIONE', {
            profilo: this._getProfiloLabelMapper(esito.profilo),
            profiloDiscordante: this._getProfiloLabelMapper(esito.profiloDiscordante),
            dominio: this.service?.dominio?.nome
        });
    }

    _messaggioProfiliSenzaSoggetto(): string {
        const _profili = profiliDeiGruppi(this._getAllProfileValues()).map((cod: string) => this._getProfilo(cod)?.etichetta || cod);
        return this.translate.instant('APP.MESSAGE.ERROR.VAL.400.PROFILO.SOGGETTO', { dominio: this.service?.dominio?.nome, profilo: _profili.join(', ') });
    }

    /** Soggetto che l'API avrà: in modifica quello risultante dai profili, altrimenti quello dell'API o il default del dominio. */
    _soggettoApi(): any {
        const _default = this.service?.dominio?.soggetto_referente;
        if (this._isEdit && this._soggettiApi) {
            const _id = this._formGroup?.get('id_soggetto')?.value;
            return this._soggettiApi.find((s: any) => s.id_soggetto === _id) || _default;
        }
        return (!this._isNew && this.servizioApi?.soggetto) || _default;
    }

    /** Organizzazione che eroga l'API: quella del suo soggetto o, in mancanza, del soggetto referente del dominio. */
    _organizzazioneApiNome(): string {
        const _soggetto = this._soggettoApi();
        const _referente = this.service?.dominio?.soggetto_referente;
        return _soggetto?.organizzazione?.nome || _referente?.organizzazione?.nome || _soggetto?.nome || '';
    }

    /** Aggiorna l'etichetta del ruolo "dominio" con l'organizzazione dell'API (le fruizioni citano l'ente erogatore). */
    private _aggiornaLabelRuolo() {
        if (this.service?.fruizione || !this._ruoli?.length) { return; }
        const _label = this.translate.instant('APP.ROLE.ErogatoSoggettoDominio.opzione', { soggetto: this._organizzazioneApiNome() });
        if (_label === this._labelDominio) { return; }
        this._labelDominio = _label;
        this._ruoli = this._ruoli.map((r: any) => (r.value === this.EROGATO_SOGGETTO_DOMINIO) ? { ...r, label: _label } : r);
    }

    /** Disclaimer di profilo senza gruppo, sotto la scelta del profilo. */
    _disclaimersProfiloMapper = (profilo: string, disclaimers: ServizioDisclaimer[]): ServizioDisclaimer[] => {
        return disclaimersDelProfilo(disclaimers, profilo, this.fase);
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

    /** Disclaimer dei gruppi di proprieta` custom: l'ambiente e` la classe dato del gruppo. */
    _disclaimersDelGruppoMapper = (proprieta: any[], disclaimers: ServizioDisclaimer[]): ServizioDisclaimer[] => {
        return disclaimersDelleProprieta(disclaimers, proprieta);
    }

    private _initEmbedded() {
        this.configService.getConfig('api').subscribe((config: any) => {
            this.config = config;
            this._singleColumn = config.editSingleColumn || false;
            this._showAllAttachments = config.showAllAttachments || false;
            if (this.createMode) {
                this._isNew = true;
                this._isEdit = true;
                if (!this.service) { this._loadServizio(); }
                this._servizioApiCreate.id_servizio = this.sid;
                this._applyWizardDefaults();
                this._initForm({ ...this._servizioApiCreate });
            } else {
                this._isDetails = true;
                if (!this.service) {
                    this._loadAll();
                } else {
                    this._initRuoli();
                    this._initOtherActionMenu();
                    this._loadServiceApi();
                }
            }
        });
    }

    ngOnChanges(changes: SimpleChanges): void {
        if (changes.id) {
            this.id = changes.id.currentValue;
            this._loadAll();
        }
        if (changes.service) {
            const service = changes.service.currentValue;
            this.servizioApi = service.source;
            this.id = this.servizioApi?.id_api || null;
        }
    }

    ngAfterContentChecked(): void {
        this.desktop = (window.innerWidth >= 992);
    }

    _loadAll() {
        this._loadServizio();
        this._loadServiceApi();
    }

    /** Descrizione facoltativa ma, se compilata, di almeno 10 caratteri: il valore gia` salvato resta valido finche' non cambia. */
    _lunghezzaMinimaDescrizione(salvata: string | null): ValidatorFn {
        const _minima = CustomValidators.minLengthTrimmed(10);
        return (control: AbstractControl) => (salvata && control.value === salvata) ? null : _minima(control);
    }

    _hasControlError(name: string) {
        return !!(this.f[name].errors && this.f[name].touched);
    }

    get f(): { [key: string]: AbstractControl } {
        return this._formGroup.controls;
    }

    getInvalidFields(formGroup: FormGroup): string[] {
        const invalidFields: string[] = [];
    
        Object.keys(formGroup.controls).forEach(key => {
            const control = formGroup.get(key);
    
            if (control instanceof FormGroup) {
                invalidFields.push(...this.getInvalidFields(control));
            } else if (control?.invalid) {
                invalidFields.push(key);
            }
        });
    
        return invalidFields;
    }

    _initForm(data: any = null) {
        if (data) {
            let _group: any = {};
            Object.keys(data).forEach((key) => {
                let value = '';
                switch (key) {
                    case 'nome':
                        value = data[key] ? data[key] : '';
                        _group[key] = new FormControl(value, [
                            Validators.required,
                            Validators.maxLength(255)
                        ]);
                        break;
                    case 'ruolo':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [Validators.required]);
                        break;
                    case 'protocollo':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, this._isNew ? [Validators.required] : []);
                        break;
                    case 'descrizione':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [
                            Validators.maxLength(255),
                            this._lunghezzaMinimaDescrizione(value)
                        ]);
                        break;
                    case 'versione':
                        value = data[key] ? data[key] : '';
                        _group[key] = new FormControl(value, [
                            Validators.required,
                            Validators.pattern("^[1-9][0-9]*$")
                        ]);
                        break;
                    case 'codice_asset':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value,
                            this._codiceAssetObbligatorio ? [Validators.required, Validators.maxLength(255)] : [Validators.maxLength(255)]
                        );
                        break;
                    default:
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, []);
                        break;
                }
            });
            _group.descrittore = this._descrittoreCtrl;

            if (this._isNew && (this._specificaObbligatorio || this._hasSpecifica)) {
                this._descrittoreCtrl.setValidators([Validators.required]);
            }

            const _authTypes = this.formBuilder.array([]);
            _group.authTypes = _authTypes;
            if (this._isNew) {
                _group.rate_limiting = new UntypedFormArray([]);
            }

            this._formGroup = new FormGroup(_group);

            if (this.servizioApi?.configurazione_collaudo?.protocollo) {
                this._formGroup.get('protocollo')?.setValue(this.servizioApi.configurazione_collaudo.protocollo);
            }

            if (!this._isNew && !this._canAdd()) {
                ['nome', 'versione', 'ruolo'].forEach((key: string) => this._formGroup.get(key)?.disable());
            }
        }
    }

    _toggleSpecifica() {
        this._hasSpecifica = !this._hasSpecifica;
        setTimeout(() => {
            if (this._specificaObbligatorio || this._hasSpecifica) {
                this._descrittoreCtrl.setValidators([Validators.required]);
            } else {
                this._descrittoreCtrl.clearValidators();
                // Se la specifica viene disabilitata e il protocollo è già selezionato,
                // inizializza l'array di autenticazione
                const controls = this._formGroup.controls;
                if (controls.protocollo.value && controls.ruolo.value === this.EROGATO_SOGGETTO_DOMINIO) {
                    this._setAuthsArrayWithoutSpecification();
                }
            }
            this._descrittoreCtrl.updateValueAndValidity();
            this.__descrittoreChange(null);
        }, 100);
    }

    _onServiceLoaded(event: any, field: string) {
        this._selectedService = event.target.services[0];
    }

    __onSave(body: any) {
        this.__resetError();
        const _body = this._prepareBodySaveApi(body);
        this._spin++;
        this.apiService.saveElement(this.model, _body)
            .subscribe({
                next: (response: any) => {
                    this.id = response.id_api;
                    this.servizioApiResponse = JSON.parse(JSON.stringify(response));
                    this.servizioApi = response;
                    this._servizioApi = new ServizioApiCreate({ ...response });
                    this._initBreadcrumb();
                    this._isEdit = false;
                    this._isNew = false;
                    this._spin--;
                    this.save.emit({ id: this.id, api: response, update: false });
                    if (this._useRoute) {
                        this.router.navigate(['servizi', this.sid, this.model, this.id], { replaceUrl: true, queryParamsHandling: 'preserve' });
                    }
                },
                error: (error: any) => {
                    this._spin--;
                    this._error = true;
                    this._errorMsg = this.utils.GetErrorMsg(error);
                }
            });
    }

    _prepareBodySaveApi(body: any) {
        console.log('_prepareBodySaveApi', body);
        // skip_collaudo: in creazione la sezione collaudo e` sostituita dalla
        // produzione. Non esiste un collaudo reale, quindi i valori di base
        // provengono dal campo produzione e vengono duplicati nelle due
        // configurazioni (il tipo richiede comunque configurazione_collaudo).
        const _skipCollaudo = !!this.service?.skip_collaudo;
        const _baseUrl = _skipCollaudo ? body.url_produzione : body.url_collaudo;

        const configurazioneCollaudo: ApiConfiguration = {
            protocollo: body.protocollo,
            dati_erogazione: {
                url: _baseUrl || null,
                nome_gateway: body.nome_gateway || null,
                versione_gateway: body.versione_gateway || null,
            }
        };

        let configurazioneProduzione: ApiConfiguration | undefined = undefined;

        if (_skipCollaudo || body.url_produzione) {
            configurazioneProduzione = {
                protocollo: body.protocollo,
                dati_erogazione: {
                    url: body.url_produzione || null
                }
            };
        }

        const _newBody: ApiCreateRequest = {
            nome: body.nome,
            versione: body.versione || '1',
            id_servizio: body.id_servizio,
            ruolo: body.ruolo,
            descrizione: body.descrizione?.trim() || null,
            codice_asset: body.codice_asset,
            configurazione_collaudo: configurazioneCollaudo,
            configurazione_produzione: configurazioneProduzione,
            proprieta_custom: [],
            gruppi_auth_type: [],
        };

        if (this._hasSpecifica) {
            if (body.content && body.filename) {
                configurazioneCollaudo.specifica = {
                    content_type: body.estensione ? body.estensione : null,
                    content: body.content,
                    filename: body.filename
                };
                if (configurazioneProduzione) {
                    configurazioneProduzione.specifica = {
                        content_type: body.estensione ? body.estensione : null,
                        content: body.content,
                        filename: body.filename
                    };
                }
            };
        }

        const _quote = (body.ruolo === this.EROGATO_SOGGETTO_DOMINIO)
            ? quoteDaRighe(this._rateLimitingCtrl?.getRawValue() || [], this._regolaRateLimiting)
            : [];
        if (_quote.length) {
            if (this._ambienteRateLimiting === 'produzione' && configurazioneProduzione) {
                configurazioneProduzione.rate_limiting = _quote;
            } else if (this._ambienteRateLimiting === 'collaudo') {
                configurazioneCollaudo.rate_limiting = _quote;
            }
        }

        if (this._mostraSceltaSoggetto && body.id_soggetto) {
            _newBody.id_soggetto = body.id_soggetto;
        }

        if (body.ruolo === this.EROGATO_SOGGETTO_DOMINIO) {;
            _newBody.gruppi_auth_type = body.authTypes.map((item: any):ApiAuthTypeGroup => {
                return {
                    profilo: item.profilo,
                    resources: item.resources,
                    note: item.note || null,
                };
            });
        }

        if (this._apiProprietaCustomGrouped && Object.keys(this._apiProprietaCustomGrouped).length) {
            // Raggruppa le proprietà per nome_gruppo (non per label_gruppo)
            // Questo gestisce correttamente il caso in cui proprietà con lo stesso label_gruppo
            // abbiano diversi nome_gruppo (es: PDNDCollaudo e PDNDCollaudo_identificativo)
            const risultato: Record<string, { nome: string; valore: string }[]> = {};

            Object.keys(this._apiProprietaCustomGrouped).forEach(labelGruppo => {
                this._apiProprietaCustomGrouped[labelGruppo].forEach((campo: any) => {
                    // Cerca il valore usando il nome_gruppo specifico della proprietà
                    const valoriGruppo = body.proprieta_custom?.[campo.nome_gruppo];
                    if (!valoriGruppo) return;

                    const nome = campo.nome;
                    const valore = valoriGruppo[nome];

                    // Salta valori non validi
                    const valoreNonValido =
                        valore === undefined ||
                        valore === null ||
                        (typeof valore === 'string' && valore.trim() === '') ||
                        (typeof valore === 'number' && Number.isNaN(valore));

                    if (valoreNonValido) return;

                    // Raggruppa per nome_gruppo nel risultato
                    if (!risultato[campo.nome_gruppo]) {
                        risultato[campo.nome_gruppo] = [];
                    }
                    risultato[campo.nome_gruppo].push({ nome, valore });
                });
            });

            _newBody.proprieta_custom = Object.entries(risultato).map(([gruppo, proprieta]) => ({
                gruppo,
                proprieta
            }));
        }

        return _newBody;
    }

    __onUpdate(id: string | null, body: any) {
        this.__resetError();
        let _body = this._prepareBodyUpdateApi(body);
        this._spin++;
        this.apiService.putElement(this.model, id, _body).subscribe(
            (response: any) => {
                this._isEdit = !this._closeEdit;
                this.servizioApiResponse = JSON.parse(JSON.stringify(response));
                this.servizioApi = response;
                this._servizioApi = new ServizioApiCreate({ ...response });
                this.id = response.id_api;
                this.save.emit({ id: this.id, servizioApiapi: response, update: true });
                this._soggettiApi = null;
                this._soggettiApiKey = null;
                this._sceltaSoggettoManuale = false;
                this._aggiornaLabelRuolo();
                this._spin--;
                this._updateMapper = new Date().getTime().toString();
                this._loaded = true;
                this._initBreadcrumb();
            },
            (error: any) => {
                this._spin--;
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
            }
        );
    }

    _prepareBodyUpdateApi(body: any) {
        const _ruolo = this._formGroup.get('ruolo')?.value;
        let _newBody: ApiUpdateRequest = {
            identificativo: {
                nome: body.nome,
                versione: body.versione,
                ruolo: body.ruolo,
                ...((this._mostraSceltaSoggetto && body.id_soggetto) ? { id_soggetto: body.id_soggetto } : {}),
            },
            dati_generici: {
                descrizione: body.descrizione?.trim() || null,
                codice_asset: body.codice_asset || null,
            },
        };

        if (_ruolo === this.EROGATO_SOGGETTO_DOMINIO) {
            _newBody.dati_specifica = {
                ..._newBody.dati_specifica,
                gruppi_auth_type: body.authTypes?.map((item: any) => {
                    const _proprietaCustom: any[] = [];
                    Object.keys(item.customProperties || {}).forEach((key: string) => {
                        if (item.customProperties[key]) {
                            _proprietaCustom.push({
                                nome: key,
                                valore: item.customProperties[key]
                            });
                        }
                    });

                    return {
                        profilo: item.profilo,
                        resources: item.resources,
                        note: item.note || null,
                        proprieta_custom: _proprietaCustom
                    };
                })
            }
        }

        // Il BE sovrascrive solo i gruppi inviati: si inviano i soli gruppi presenti nel form
        // (quelli di altri ambienti o nascosti per ruolo restano invariati).
        // Un gruppo svuotato viene inviato vuoto per cancellarne i valori salvati.
        if (this._apiProprietaCustomGrouped && Object.keys(this._apiProprietaCustomGrouped).length) {
            const risultato: Record<string, { nome: string; valore: string }[]> = {};
            const _gruppiSalvati: any[] = this._servizioApi?.proprieta_custom || [];
            // Valori letti dai FormControl: quelli disabilitati da disablePermission non sono in _formGroup.value
            const proprietaCustomGroup = this._formGroup.controls['proprieta_custom'] as FormGroup | undefined;
            Object.keys(this._apiProprietaCustomGrouped).forEach(labelGruppo => {
                this._apiProprietaCustomGrouped[labelGruppo].forEach((campo: any) => {
                    const gruppoControl = proprietaCustomGroup?.get(campo.nome_gruppo) as FormGroup | null;
                    const control = gruppoControl?.get(campo.nome);
                    if (!control) return;

                    const nome = campo.nome;
                    const valore = control.value;

                    const valoreNonValido =
                        valore === undefined ||
                        valore === null ||
                        (typeof valore === 'string' && valore.trim() === '') ||
                        (typeof valore === 'number' && Number.isNaN(valore));

                    if (!valoreNonValido) {
                        (risultato[campo.nome_gruppo] ??= []).push({ nome, valore });
                    } else if (!risultato[campo.nome_gruppo] && _gruppiSalvati.some((g: any) => g.gruppo === campo.nome_gruppo)) {
                        risultato[campo.nome_gruppo] = [];
                    }
                });
            });

            if (Object.keys(risultato).length) {
                _newBody.dati_custom = {
                    proprieta_custom: Object.entries(risultato).map(([gruppo, proprieta]) => ({
                        gruppo,
                        proprieta
                    }))
                };
            }
        }

        const _specifica = _newBody.dati_specifica;
        const _body: any = this.authenticationService._removeDNM('servizio', this.service.stato, _newBody, this._grant?.ruoli);
        // La descrizione resta modificabile anche quando i dati generici non lo sono; il codice asset
        // si legge dal controllo perche' da disabilitato manca nel valore del form
        if (!_body.dati_generici) {
            _body.dati_generici = {
                descrizione: body.descrizione?.trim() || null,
                codice_asset: this._formGroup.get('codice_asset')?.value || null
            };
        }
        // Le note delle autenticazioni restano modificabili anche quando la specifica non lo e'
        if (this._campiBloccati && _specifica) {
            _body.dati_specifica = _specifica;
        }
        Object.assign(_body, this._configurazioniQuoteAdeguate());
        // Il BE autorizza il blocco `identificativo` anche sulla classe `api`, pure a valori invariati.
        if (!this._canAdd()) {
            delete _body.identificativo;
        }
        return _body;
    }

    /**
     * Gruppi di proprieta` custom del form: in creazione anche quelli dell'ambiente iniziale
     * (collaudo, o produzione se il collaudo e` saltato), in modifica solo quelli non ambientali.
     */
    _gruppiProprietaCustomDelForm(): any[] {
        const _srv: any = Tools.Configurazione?.servizio;
        const _ambienteEscluso = this.service?.skip_collaudo ? 'collaudo' : 'produzione';
        return (_srv?.api?.proprieta_custom || []).filter((p: any) => {
            const _ambiente = ambienteClasseDato(p.classe_dato);
            return this._isNew ? (_ambiente !== _ambienteEscluso) : (_ambiente === null);
        });
    }

    /** Dopo la bozza dell'API restano modificabili solo descrizione e note, per tutti i ruoli. */
    get _campiBloccati(): boolean {
        return !this._isNew && !!this.service && this.service.stato !== 'bozza';
    }

    /** Con i campi bloccati contano solo descrizione e note: i valori gia' salvati non impediscono il salvataggio. */
    get _formValido(): boolean {
        if (!this._campiBloccati) { return this._formGroup.valid; }
        const _authTypes = this._formGroup.get('authTypes') as FormArray | null;
        const _modificabili = [this._formGroup.get('descrizione'), ...(_authTypes?.controls || []).map((g: AbstractControl) => g.get('note'))];
        return _modificabili.every((c: AbstractControl | null) => !c || c.valid || c.disabled);
    }

    _getGroupNameByLabel(group: any) {
        const _proprietaCustom = this._gruppiProprietaCustomDelForm();
        return _proprietaCustom.find((item: any) => item.label_gruppo === group)?.nome_gruppo || group;
    }

    _onSubmit(form: any, close: boolean = true) {
        if (this._isEdit && this._formValido) {
            this._closeEdit = close;
            if (this._isNew) {
                this.__onSave(form);
            } else {
                this.__onUpdate(this.servizioApi?.id_api || null, form);
            }
        }
    }

    _confirmDelection() {
        this.utils._confirmDelection(null, this._deleteServiceApi.bind(this));
    }

    _deleteServiceApi(data: any) {
        this.apiService.deleteElement(this.model, this.servizioApi?.id_api || null).subscribe({
            next: (response) => {
                if (this._componentBreadcrumbs) {
                    this.router.navigate(['servizi', this._componentBreadcrumbs.service.id_servizio, 'componenti', this.sid, 'api'], { queryParamsHandling: 'preserve' });
                } else {
                    this.router.navigate(['servizi', this.sid, 'api'], { queryParamsHandling: 'preserve' });
                }
            },
            error: (error) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
            }
        });
    }

    /** Valori proposti nella creazione dal wizard: nome, ruolo "erogata dal dominio" e interfaccia REST. */
    private _applyWizardDefaults() {
        if (!this.embedded) { return; }
        this._servizioApiCreate.nome = this.nomeSuggerito || null;
        this._servizioApiCreate.ruolo = this.EROGATO_SOGGETTO_DOMINIO as any;
        this._servizioApiCreate.protocollo = 'rest' as any;
    }

    /** Il ruolo proposto va inizializzato come una scelta dell'utente, a servizio caricato. */
    private _initWizardRuolo() {
        if (this.embedded && this.createMode && this._isNew && this._formGroup.get('ruolo')?.value) {
            this.__changeRuolo(null, true);
        }
    }

    _initRuoli() {
        // L'etichetta del ruolo "dominio" cita l'organizzazione: per i servizi intermediati (fruizione)
        // quella erogatrice del servizio, per gli altri quella del soggetto dell'API.
        const _soggettoDominio = this.service?.fruizione
            ? (this.service?.soggetto_erogatore?.organizzazione?.nome ?? this._organizzazioneApiNome())
            : this._organizzazioneApiNome();
        this._labelDominio = this.translate.instant('APP.ROLE.ErogatoSoggettoDominio.opzione', { soggetto: _soggettoDominio });
        this._labelAderente = this.translate.instant('APP.ROLE.ErogatoSoggettoAderente.opzione');
        this._ruoli = [
            { value: this.EROGATO_SOGGETTO_DOMINIO, label: this._labelDominio, key: this.EROGATO_SOGGETTO_DOMINIO },
            { value: this.EROGATO_SOGGETTO_ADERENTE, label: this._labelAderente, key: this.EROGATO_SOGGETTO_ADERENTE }
        ];
        this._caricaSoggettiDominio();
    }

    _initOtherActionMenu() {
        this._otherActions = [
            new MenuAction({
                type: 'menu',
                title: 'APP.MENU.ApiDescriptor',
                icon: 'download',
                subTitle: '',
                action: 'download_service_api',
                enabled: this._canJoin()
            }),
            new MenuAction({
                type: 'divider',
                title: '',
                enabled: this._canJoin()
            }),
            new MenuAction({
                type: 'menu',
                title: 'APP.MENU.DeleteApi',
                icon: 'trash text-danger',
                subTitle: '',
                action: 'delete',
                enabled: this._canAdd()
            }),
            new MenuAction({
                type: 'divider',
                title: '',
                enabled: this._canAdd()
            })
        ];
    }

    _loadServizio() {
        if (this.sid) {
        this.service = null;
        this._spin++;
        this.apiService.getDetails('servizi', this.sid, 'grant').subscribe({
            next: (grant: any) => {
                this._grant = grant;
                console.log('grant', this._grant);
                this.apiService.getDetails('servizi', this.sid).subscribe({
                    next: (response: any) => {
                        this.service = response;
                        this._isDominioEsterno = this.service.dominio.soggetto_referente.organizzazione.intermediata || false;
                        this._initBreadcrumb();
                        this._initRuoli();
                        this._initOtherActionMenu();
                        this._initWizardRuolo();

                        if (this.servizioApi) {
                            this.eventsManagerService.broadcast('INIT_DATA');
                        }
                        this._spin--;
                        this._updateMapper = new Date().getTime().toString();
                    },
                    error: (error: any) => {
                        Tools.OnError(error);
                    }
                });
            },
            error: (error: any) => {
                Tools.OnError(error);
                this._spin--;
            }
        });
        }
    }

    _loadServiceApi() {
        if (this.id) {
            this._isModify = true;
            this.servizioApi = null;
            this._spin++;
            this.apiService.getDetails(this.model, this.id).subscribe({
                next: (response: any) => {
                    this.servizioApiResponse = JSON.parse(JSON.stringify(response));
                    this.servizioApi = response; // new ServizioApi({ ...response });
                    this._servizioApi = new ServizioApiCreate({ ...response });
                    this._hasSpecifica = (this.servizioApi?.configurazione_collaudo?.specifica !== undefined);
                    this._initForm({ ...this._servizioApi });
                    this._aggiornaLabelRuolo();
                    this._updateMapper = new Date().getTime().toString();

                    if (this.service) {
                        this.eventsManagerService.broadcast('INIT_DATA');
                    }

                    this._initBreadcrumb();
                    this._spin--;

                    this.__disableUrlFields(this._formGroup.controls);

                    if (this.embedded && this.startEdit) {
                        this._editServizioApi();
                    }
                },
                error: (error: any) => {
                    this._spin--;
                    Tools.OnError(error);
                }
            });
        }
    }

    _initData(isInit: boolean = false) {
        if (this.service && this.servizioApi) {
            const controls: any = this._formGroup.controls;

            this.__changeRuolo({ value: this.servizioApi.ruolo }, isInit);
            controls.descrittore.setValue(this.servizioApi.configurazione_collaudo?.specifica || '');
            this._newDescrittore = false;
            this.__descrittoreChange(this.servizioApi.configurazione_collaudo?.specifica || '', isInit);
            if (this.servizioApi.gruppi_auth_type?.length !== 0) {
                const _authTypes: ApiAuthTypeGroup[] = this.servizioApi.gruppi_auth_type || [];
                this._risorseSelected = [];
                this._authSelected = [];
                _authTypes.forEach((auth: any) => {
                    (auth.resources || []).forEach((r: string) => this._risorseSelected.push(r));
                    this._authSelected.push(auth.profilo);
                    const _profile = this._profili.find((item: any) => item.codice_interno === auth.profilo);
                    if (_profile?.pdnd_type) {
                        this._isPDND = true;
                    }
                });
                this._setAuthsArray(_authTypes);
                this._customAuthOrig = (_authTypes.length > 1);

                this._updateAuthTypesSelected();
                this._initProprietaCustom();
            }
            this._aggiornaRegolaRateLimiting();
            this._aggiornaSoggettiApi();
            this._formGroup.updateValueAndValidity();

            this._initProfiliFilterred();
        }
    }

    _initBreadcrumb() {
        const _nome: string = this.service ? this.service.nome : null;
        const _versione: string = this.service ? this.service.versione : null;
        const _toolTipServizio = this.service ? this.translate.instant('APP.WORKFLOW.STATUS.' + this.service.stato) : '';
        const _api = this.servizioApi;
        const _titleAPI = _api
            ? (this.hideVersions ? _api.nome : `${_api.nome} v. ${_api.versione}`)
            : (this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New'));

        let title = this.hideVersions
            ? (_nome || this.id || '...')
            : ((_nome && _versione) ? `${_nome} v. ${_versione}` : (this.id || '...'));
        let baseUrl = `/servizi`;

        if (this._componentBreadcrumbs) {
            title = this.hideVersions
                ? (_nome || this.id || '...')
                : ((_nome && _versione) ? `${_nome} v. ${_versione}` : (this.id || '...'));
            baseUrl = `/servizi/${this._componentBreadcrumbs.service.id_servizio}/componenti`;
        }

        const _mainLabel = this._componentBreadcrumbs ? 'APP.TITLE.Components' : 'APP.TITLE.Services';
        const _mainTooltip = this._componentBreadcrumbs ? 'APP.TOOLTIP.ComponentsList' : '';
        const _mainIcon = this._componentBreadcrumbs ? '' : 'grid-3x3-gap';

        this.breadcrumbs = [
            { label: _mainLabel, url: `${baseUrl}/`, type: 'link', iconBs: _mainIcon, tooltip: _mainTooltip },
            { label: `${title}`, url: `${baseUrl}/${this.sid}`, type: 'link', tooltip: _toolTipServizio },
            { label: 'APP.SERVICES.TITLE.API', url: `${baseUrl}/${this.sid}/api`, type: 'link', tooltip: 'APP.TOOLTIP.ApiList' },
            { label: `${_titleAPI}`, url: ``, type: 'link', tooltip: '' }
        ];

        if(this._componentBreadcrumbs){
            this.breadcrumbs.unshift(...this._componentBreadcrumbs.breadcrumbs);
        }

        if (this._fromDashboard && !this._componentBreadcrumbs) {
            const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
            this.breadcrumbs[0] = { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams };
        }
    }

    _editServizioApi() {
        this._initForm({ ...this._servizioApi });
        this._initData();
        setTimeout(() => {
            this._isEdit = true;
            this._aggiornaDisclaimerProfili();
            this._aggiornaSoggettiApi();
            this._error = false;
            this.showHistory = false;
            const controls: any = this._formGroup.controls;
            this._formGroup.updateValueAndValidity();
            this.__disableUrlFields(controls);
        }, 100);
    }

    _onClose() {
        this.close.emit({ id: this.id, servizioApi: this._servizioApi });
    }

    _onSave() {
        this.save.emit({ id: this.id, servizioApi: this._servizioApi });
    }

    _onCancelEdit() {
        this._isEdit = false;
        this._error = false;
        this._errorMsg = '';
        this._errors = [];
        this._customAuth = this._customAuthOrig;
        if (this.embedded) {
            this.close.emit({ id: this.id, servizioApi: this._isNew ? null : this._servizioApi });
            return;
        }
        if (this._isNew) {
            if (this._useRoute) {
                if (this._componentBreadcrumbs) {
                    this.router.navigate(['servizi', this._componentBreadcrumbs.service.id_servizio, 'componenti', this.sid, 'api'], { queryParamsHandling: 'preserve' });
                } else {
                    this.router.navigate(['servizi', this.sid, 'api'], { queryParamsHandling: 'preserve' });
                }
            } else {
                this.close.emit({ id: this.id, servizioApi: null });
            }
        } else {
            this.servizioApi = JSON.parse(JSON.stringify(this.servizioApiResponse));
            this._servizioApi = new ServizioApiCreate({ ...this.servizioApi });
            this._soggettiApi = null;
            this._soggettiApiKey = null;
            this._sceltaSoggettoManuale = false;
            this._aggiornaLabelRuolo();
            this._hasSpecifica = (this.servizioApi?.configurazione_collaudo?.specifica !== undefined);
            this._initForm({ ...this._servizioApi });
            this._initData();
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

    _downloadServizioApiExport() {
        this.__resetError();
        this._downloading = true;
        this.apiService.download(this.model, this.id, `export`).subscribe({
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

    _downloadSpecifica(versione: number = 0) {
        this.__resetError();
        this._downloading = true;
        let aux: any;
        if (versione && versione > 0) {
            aux = this.utils._queryToHttpParams({ versione: versione });
        }
        this.apiService.download(this.model, this.id, `specifica/download`, aux).subscribe({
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

    __changeRuolo(event: any, isInit: boolean = false) {
        const controls = this._formGroup.controls;
        const _ruolo: string = controls.ruolo.value;

        setTimeout(() => {
            this.__resetGAT();
            this.__checkAutenticazione(_ruolo);

            if (controls.protocollo.value && controls.ruolo.value === this.EROGATO_SOGGETTO_DOMINIO) {
                if (!isInit) { this.__loadRisorse(); }
            } else {
                this._resetProprietaCustom();
            }
            this._aggiornaSoggettiApi();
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
            if (controls[field]) {
                controls[field].setValidators([Validators.required]);
                // Forza l'aggiornamento per triggerare statusChanges e aggiornare l'asterisco
                controls[field].updateValueAndValidity();
            }
        });

        // skip_collaudo: la sezione collaudo e` nascosta e sostituita dalla
        // produzione; sposto l'obbligatorieta` dalla url di collaudo a quella di
        // produzione per non bloccare il salvataggio con un campo nascosto.
        if (this._isNew && this.service?.skip_collaudo) {
            if (controls.url_collaudo) {
                controls.url_collaudo.clearValidators();
                controls.url_collaudo.updateValueAndValidity();
            }
            if (controls.url_produzione) {
                controls.url_produzione.setValidators([Validators.required]);
                controls.url_produzione.updateValueAndValidity();
            }
        }

        // Base url non mostrata (fase del wizard): non obbligatoria e vuota, quindi non inviata.
        if (this._isNew) {
            if (!this._showUrlCollaudo && controls.url_collaudo) {
                controls.url_collaudo.setValue(null);
                controls.url_collaudo.clearValidators();
                controls.url_collaudo.updateValueAndValidity();
            }
            if (!this._showUrlProduzione && controls.url_produzione) {
                controls.url_produzione.setValue(null);
                controls.url_produzione.clearValidators();
                controls.url_produzione.updateValueAndValidity();
            }
        }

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
        this.__disableUrlFields(controls);
        controls.authTypes.disable();
        controls.authTypes.clearValidators();
        controls.authTypes.updateValueAndValidity();
        this._formGroup.updateValueAndValidity();
    }

    __disableUrlFields(controls: any){
        controls.url_produzione.setValue(null);
        controls.url_produzione.disable();
        controls.url_produzione.clearValidators();
        controls.url_produzione.updateValueAndValidity();
        controls.url_collaudo.setValue(null);
        controls.url_collaudo.disable();
        controls.url_collaudo.clearValidators();
        controls.url_collaudo.updateValueAndValidity();
        this._formGroup.updateValueAndValidity();
    }

    __protocolloChange() {
        if (!this._hasSpecifica) {
            this._setAuthsArrayWithoutSpecification();
        }

        if (this._descrittoreCtrl.value) {
            this._descrittoreCtrl.setValue('');
            if (this.des) {
                this.des.reset();
            }
            this.__resetGAT();
        }
    }

    __resetGAT() {
        this._risorseSelected = [];
        this._authSelected = [];
    }
    
    _onDescrittoreChange(value: any) {
        this._newDescrittore = true;
        this.__descrittoreChange(value);
    }

    __descrittoreChange(value: any, isInit: boolean = false) {
        this.__resetGAT();

        const controls = this._formGroup.controls;
        controls.filename.patchValue(value ? value.file : null);
        controls.estensione.patchValue(value ? value.type : null);
        controls.content.patchValue(value ? value.data : null);
        controls.uuid.patchValue(value ? value.uuid : null);
        this._formGroup.updateValueAndValidity();
        if (value && controls.protocollo.value && controls.ruolo.value === this.EROGATO_SOGGETTO_DOMINIO && !isInit) {
            this.__loadRisorse();
        }
    }

    __loadRisorse() {
        this.__resetError();
        const controls = this._formGroup.controls;
        const _apiType: string = controls.protocollo.value;
        const _contentType: string = controls.estensione.value ? controls.estensione.value : null;
        const _document: string = controls.content.value;
        const _uuid: string = controls.uuid.value;
        if (_apiType && (_document || _uuid)) {
            const _body: any = {
                api_type: _apiType,
                document: {}
            };
            if (_document) {
                _body.document.type = 'inline';
                _body.document.content_type = _contentType;
                _body.document.document = _document;
            } else {
                _body.document.type = 'uuid';
                _body.document.uuid = _uuid;
            }
            this._loadingRisorse = true;
            this.apiService.saveElement('tools/lista-risorse-api', _body).subscribe({
                next: (response: any) => {
                    this._risorseOrig = response;
                    const _dominio = this.service.dominio?.nome;
                    this._profiliFiltered = this._profili.filter((item: any) => this._profiloUtilizzabile(item, _apiType, _dominio));
                    this._loadingRisorse = false;
                    if (this._isNew) {
                        this._autoSelectAllResurces(response);
                    }
                },
                error: (error: any) => {
                    this._error = true;
                    this._errorMsg = this.utils.GetErrorMsg(error);
                    this._risorse = [];
                    this._descrittoreCtrl.setValue('');
                    if (this.des) {
                        this.des.reset();
                    }
                    this._loadingRisorse = false;
                }
            });
        }
    }

    __compareWith(el: any, item: any): boolean {
        return (item && el.code === item.code);
    }

    __onRemove(event: any) {
        this._risorseSelected = this._risorseSelected.filter((s: string) => {
            return ((event.target.resources || []).indexOf(s) === -1);
        });
        this._authSelected = this._authSelected.filter((at: string) => {
            return (event.target.profilo !== at);
        });
    }

    __resetError() {
        this._error = false;
        this._errorMsg = '';
        this._errors = [];
    }

    _autoSelectAllResurces(resource: string[]) {
        this.__resetError();
        if (resource.length !== 0) {
            this._risorseSelected = _.union(this._risorseSelected, resource);

            const _auth = {
                profilo: '',
                resources: resource,
                note: ''
            };
            this._setAuthsArray([ _auth ]);
        }
    }

    _initProfiliFilterred() {
        const controls = this._formGroup.controls;
        const _apiType: string = controls.protocollo.value;
        const _dominio = this.service.dominio?.nome;

        this._profiliFiltered = this._profili.filter((item: any) => this._profiloUtilizzabile(item, _apiType, _dominio));
    }

    /** Profilo proponibile: compatibile con l'API e ammesso da dominio, tipo di dominio e soggetti del dominio. */
    _profiloUtilizzabile(item: any, apiType: string, dominio: string): boolean {
        const _isCompatibile = (item.compatibilita === undefined) || (item.compatibilita === apiType);
        const _hasDomini = !item.domini?.length || item.domini.some((d: any) => d?.dominio === dominio);
        const _hasTipoDominio = !item.tipo_dominio || (this._isDominioEsterno ? (item.tipo_dominio === 'esterno') : (item.tipo_dominio === 'interno'));
        const _soggetti = this._soggettiDominio.length
            ? this._soggettiDominio.map((s: any) => s.nome)
            : [this.service?.dominio?.soggetto_referente?.nome];
        return _isCompatibile && _hasDomini && _hasTipoDominio && profiloAmmessoDaiSoggetti(item, _soggetti);
    }

    _setAuthsArrayWithoutSpecification() {
        this.__resetError();
        this.__resetGAT();

        this._initProfiliFilterred();

        this._loadingRisorse = true;
        setTimeout(() => {
            const _auth = {
                profilo: '',
                resources: ['/dummy'],
                note: ''
            };
            this._setAuthsArray([ _auth ]);
            this._loadingRisorse = false;
        }, 0);
    }

    _hasControlCustomPropertiesError(name: string, index: number) {
        return (this.cfgc(index)[name].errors && this.cfgc(index)[name].touched);
    }

    _hasControlCustomPropertiesValue(name: string, index: number) {
        return this.cfgc(index)[name]?.value;
    }

    // customFormGroup

    afg(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        return _authGroupCntrl;
    }

    afgc(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        return _authGroupCntrl.controls;
    }

    cfg(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        const _customPropertiesCntrl: FormGroup = _authGroupCntrl.controls['customProperties'] as FormGroup;
        return _customPropertiesCntrl;
    }

    // customFormGroupControls
    cfgc(index: number): { [key: string]: AbstractControl } {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        const _customPropertiesCntrl: FormGroup = _authGroupCntrl.controls['customProperties'] as FormGroup;
        return _customPropertiesCntrl.controls;
    }

    cfgcName(index: number, name: string) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        const _customPropertiesCntrl: FormGroup = _authGroupCntrl.controls['customProperties'] as FormGroup;
        return _customPropertiesCntrl.controls[name];
    }

    _getProfilo(cod: string) {
        return this._profili.find((item: any) => item.codice_interno === cod);
    }

    _getProfiloLabelMapper = (cod: string) => {
        const _profilo = this._profili.find((item: any) => item.codice_interno === cod);
        return _profilo ? _profilo.etichetta : cod;
    }

    _getProfiloProprietaValue(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        return _authGroupCntrl.controls.profilo.value;
    }

    _getProfiloAuthType(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        const ac: any = _authGroupCntrl.controls.profilo.value;
        return this._getProfilo(ac)?.auth_type || '';
    }

    _getAllProfileValues() {
        const profiles: string[] = [];
        for (let i = 0; i < this.authTypesArray().length; i++) {
            const _authGroupCntrl: FormGroup = this.authTypesArray().at(i) as FormGroup;
            profiles.push(_authGroupCntrl.controls.profilo.value);
        }
        return profiles;
    }

    _onChangeProfilo(event: any, index: number = -1) {
        this._removeCustomControls(index);

        this._markAsteriskUpdated = false;

        const profilo_codice_interno = this._getProfiloProprietaValue(index);
        this._isPDND = !!this._getProfilo(profilo_codice_interno)?.pdnd_type;

        this._markAsteriskUpdated = true;

        this._updateAuthTypesSelected();
        this._initProprietaCustom();
        this._aggiornaRegolaRateLimiting();
        this._aggiornaSoggettiApi();
    }

    _removeCustomControls(index: number = -1) {
        if (index >= 0) {
            const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
            _authGroupCntrl.removeControl('customProperties');
            this._formGroup.updateValueAndValidity();
        }
    }

    _createAuthGroup(data: any) {
        const _auth: any = {
            // "Autenticazione prevista" obbligatoria solo quando è presente una
            // specifica di interfaccia. Senza specifica il profilo è facoltativo
            // (altrimenti bloccherebbe il salvataggio, cfr. Issue gitlab-162).
            profilo: [data.profilo || null, this._hasSpecifica ? [Validators.required] : []],
            resources: [data.resources, [Validators.required]],
            note: [data.note, [Validators.maxLength(255)]]
        };

        const _customProperties = this._getProfilo(data.profilo)?.proprieta_custom || [];

        if (_customProperties.length) {
            const _cpf: any = {};
            _customProperties.forEach((item: any) => {
                const _validators = [];
                if (item.required) { _validators.push(Validators.required); }
                if (item.regular_expression) { _validators.push(Validators.pattern(item.regular_expression)); }
                const p = data.proprieta_custom.find((p: any) => p.nome === item.nome );
                const _value = p?.valore || '';
                _cpf[item.nome] = [_value, [..._validators] ];
            });
            
            _auth.customProperties = this.formBuilder.group(_cpf);
        }

        return this.formBuilder.group(_auth);
    }

    _removeAuthGroup(index: number = -1) {
        if (index >= 0) {
            const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
            const _deletedResources = _authGroupCntrl.controls.resources.value;
            this._risorseSelected = this._risorseSelected.filter((i: string) => !_deletedResources.filter((y: string) => y === i).length);
            this.authTypesArray().removeAt(index);
            this._updateResources = new Date().getTime().toString();
        }
        this._aggiornaDisclaimerProfili();
        this._aggiornaRegolaRateLimiting();
        this._aggiornaSoggettiApi();
    }

    _setAuthsArray(auths: any[]) {
        this._formGroup.removeControl('authTypes');

        let transformedAuths = auths.map((auth: any) => this._createAuthGroup(auth));

        const _aba = this.formBuilder.array(transformedAuths);
        this._formGroup.addControl('authTypes', _aba);
    }

    _openChoiceModal(list: any[], selected: any[], index: number) {
        const initialState = {
            list: list,
            selected: selected,
        };
        this.modalChoiceRef = this.modalService.show(ModalChoicesComponent, {
            ignoreBackdropClick: true,
            class: 'modal-with-65',
            initialState: initialState
        });
        this.modalChoiceRef.content.onClose.subscribe(
            (result: any) => {
                const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
                const _oldResources = _authGroupCntrl.controls.resources.value;
                const _newResources = this._risorseSelected.filter((i: string) => !_oldResources.filter((y: string) => y === i).length);
                _authGroupCntrl.controls.resources.setValue(result);
                this._risorseSelected = _.union(_newResources, result);
                this._updateResources = new Date().getTime().toString();
            }
        );
    }

    _changeResources(index: number) {
        const _authGroupCntrl: FormGroup = this.authTypesArray().at(index) as FormGroup;
        const resources: any = _authGroupCntrl.controls.resources.value;

        const _risorseFiltered = this._risorseOrig.filter((el: string) => {
            return (this._risorseSelected.indexOf(el) === -1) || ( resources.indexOf(el) !== -1);
        });

        this._openChoiceModal(_risorseFiltered, resources, index);
    }

    authTypesArray(): FormArray {
        return this._formGroup.get('authTypes') as FormArray;
    }

    _onToggleCustomAuth() {
        this._customAuth = !this._customAuth;
    }

    _onResetCustomAuth() {
        if ( this._customAuthAdded ) {
            const _authArray: FormArray = this.authTypesArray();
            _authArray.clear();
            this._autoSelectAllResurces(this._risorseOrig);
            this._customAuthAdded = false;
        }
        this._customAuth = false;
    }

    _onAddCustomAuth() {
        const _auth = {
            profilo: '',
            resources: [],
            note: ''
        };

        const authTypesArray = this.authTypesArray();
        authTypesArray.push(this._createAuthGroup(_auth));
        this._customAuthAdded = true;
    }

    _geControlResourcest(index: number) {
        const controls: any = this._formGroup.controls;
        const _authGroup = controls.authTypes.value[index];
        return _authGroup.resources;
    }

    _canAddAuthentication() {
        return (this._risorseSelected.length !== this._risorseOrig.length);
    }

    _canAddAuthenticationMapper = (): boolean => {
        return this._canAddAuthentication();
    }

    _isGestore() {
        return this.authenticationService.isGestore(this._grant?.ruoli);
    }

    _canEditMapper = (): boolean => {
        return this.authenticationService.canEdit('servizio', 'api', this.service?.stato || '', this._grant?.ruoli);
    }

    _canJoin() {
        return this.authenticationService.canJoin('servizio', this.service?.stato);
    }

    _canJoinMapper = (): boolean => {
        return this._canJoin();
    }

    _canAdd() {
        return this.authenticationService.canManageApi(this._grant);
    }

    _canAddMapper = (): boolean => {
        return this._canAdd();
    }

    // Stato e grant come argomenti del pipe: il risultato si aggiorna quando arrivano i dati del servizio
    _canEditFieldMapper = (field: string, stato: string = this.service?.stato, grant: Grant | null = this._grant): boolean => {
        return this.authenticationService.canEditField('servizio', 'api', stato || '', field, grant?.ruoli);
    }

    _hasPDNDConfiguredMapper = (): boolean => {
        return isApiPdndConfigured(this.servizioApi, this._profili, this._pdndTypes);
    }

    _canShowPDNDActionsMapper = (): boolean => {
        // Verifica se PDND è configurato
        const hasPDNDConfigured = this._hasPDNDConfiguredMapper();
        if (!hasPDNDConfigured) {
            return false;
        }

        return !!this._pdndDelSoggettoApi();
    }

    /** Produttore PDND del soggetto dell'API, senza ripiegare sul soggetto di default del dominio. */
    _pdndDelSoggettoApi(): any | null {
        const _soggetto = this.servizioApi?.soggetto?.nome;
        if (!_soggetto || !this._pdnd) { return null; }
        return this._pdnd.find((item: any) => item.nome_soggetto === _soggetto) || null;
    }

    _alertPDNDNotAvailable() {
        this.modalService.show(YesnoDialogBsComponent, {
            ignoreBackdropClick: true,
            initialState: {
                title: this.translate.instant('APP.TITLE.Attention'),
                messages: [this.translate.instant('APP.SERVICES.PDND_ALERT.Message')],
                confirmText: this.translate.instant('APP.BUTTON.Close'),
                confirmColor: 'primary',
                hideCancel: true
            }
        });
    }

    // API Proprietà custom

    acfg() {
        return this._formGroup.controls['proprieta_custom'] as FormGroup;
    }

    acfgc(group_name: string) {
        return (this._formGroup.controls['proprieta_custom'] as FormGroup).get(group_name) as FormGroup;
    }

    _hasControlApiCustomPropertiesError(group_name: string, name: string) {
        return (this.acfgc(group_name).controls[name].errors && this.acfgc(group_name).controls[name].touched);
    }

    _hasControlApiCustomPropertiesValue(name: string) {
        return (this.acfg().controls[name] && this.acfg().controls[name].value);
    }

    _resetProprietaCustom() {
        this._formGroup.removeControl('proprieta_custom');
        this._apiProprietaCustom = [];
        this._apiProprietaCustomGrouped = [];
    }

    _getGroupLabelMapper = (group: any): string => {
        const _proprietaCustom = this._gruppiProprietaCustomDelForm();
        let labelGroup = _proprietaCustom.find((item: any) => item.nome_gruppo === group)?.label_gruppo;
        if (!labelGroup) {
            labelGroup = _proprietaCustom.find((item: any) => item.label_gruppo === group)?.label_gruppo;
        }
        return labelGroup;
    }

    _initProprietaCustom() {
        const fieldToGroup = 'label_gruppo';

        this._resetProprietaCustom();

        const profiles = this._getAllProfileValues();

        const _srv: any = Tools.Configurazione?.servizio;
        const profili: Profile[] = _srv.api?.profili.filter((p: any) => profiles.includes(p.codice_interno));

        const _proprietaCustom = this._gruppiProprietaCustomDelForm();

        _proprietaCustom.forEach((item: any) => {
            if (item.profili && !item.profili.some((p: string) => profili.some((pr: Profile) => pr.codice_interno === p))) {
                return;
            }

            if (item.auth_type && !item.auth_type.some((auth_type: string) => profili.some((pr: Profile) => pr.auth_type === auth_type))) {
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
        this._apiProprietaCustomGrouped = _.groupBy(this._apiProprietaCustom, fieldToGroup);

        const filtered = this.filtraCampiPerRuoli(this._apiProprietaCustomGrouped, this._grant?.ruoli || []);

        if (this._apiProprietaCustom.length) {
            this._formGroup.addControl('proprieta_custom', this.formBuilder.group({}));

            Object.keys(filtered).forEach((key: any) => {
                (filtered[key] || []).forEach((item: any) => {
                    const _validators = [];

                    item._req = this.authenticationService.getCustomPropertyRequirement('servizio', this.service?.stato, item.classe_dato, item.required, !!this.service?.skip_collaudo);
                    if (item._req.now) { _validators.push(Validators.required); }
                    if (item.regular_expression) { _validators.push(Validators.pattern(item.regular_expression)); }

                    if (!this.proprietaCustom.contains(item.nome_gruppo)) {
                        this.proprietaCustom.addControl(item.nome_gruppo, this.formBuilder.group({}));
                    }

                    const _gruppo = this._servizioApi.proprieta_custom?.find((pc: any) => {
                        return (pc.gruppo === item.nome_gruppo);
                    });
                    const _value = _gruppo?.proprieta.find((p: any) => p.nome === item.nome );
                    let _val = _value ? _value.valore : null;
                    if (!this._servizioApi.proprieta_custom?.length && (item.tipo === 'select')) {
                        const _defaultItem = item.valori.find((item: any) => item.default);
                        _val =_defaultItem?.nome || null;
                    }

                    const group = this.proprietaCustom.get(item.nome_gruppo) as FormGroup;
                    group.addControl(item.nome, new FormControl(_val, [..._validators]));
                });
            });
            this._apiProprietaCustomGrouped = { ...filtered };
        }

        this._updateMapper = new Date().getTime().toString();
        this._aggiornaDisclaimerProfili();
    }

    filtraCampiPerRuoli(data: GruppiCampi, ruoliUtente: string[]): GruppiCampi {
        return filtraGruppiPerRuoli(data, ruoliUtente);
    }

    get proprietaCustom(): FormGroup {
        return this._formGroup.get('proprieta_custom') as FormGroup;
    }

    /** Profili selezionabili (esclusi quelli gia' usati): stesso array finche' l'elenco non cambia,
     *  altrimenti ng-select ricarica le opzioni a ogni change detection e perde la selezione. */
    get _profiliOptions(): any[] {
        const _items = (this._profiliFiltered || []).filter((p: any) => !(this._authSelected || []).some((o: any) => o.code === p.codice_interno));
        const _key = _items.map((p: any) => p.codice_interno).join('|');
        if (_key !== this._profiliOptionsCache.key) {
            this._profiliOptionsCache = { key: _key, items: _items };
        }
        return this._profiliOptionsCache.items;
    }

    _updateAuthTypesSelected() {
        this._authTypesSelected = [];
        this._formGroup.value['authTypes'].forEach((item: any) => {
        const _index = this._profili.findIndex((p: any) => { return (p.codice_interno === item.profilo); });
        if (_index !== -1) {
            this._authTypesSelected.push(this._profili[_index].auth_type);
        }
        });
        this._authTypesSelected = _.uniq(this._authTypesSelected);
    }

    _hasIdentificativoeServicePDND() {
        const _eserviceId = this.acfg() ? this._hasControlApiCustomPropertiesValue('identificativo_eservice_pdnd') : null;
        return (_eserviceId !== null);
    }

    _hasIdentificativoeServicePDNDMapper = (): boolean => {
        return this._hasIdentificativoeServicePDND();
    }

    _getCustomSelectLabelMapper = (cod: string, name: string, group: string) => {
        if (!cod) return cod;
        const _srv: any = Tools.Configurazione?.servizio;
        const _proprietaCustom = (_srv?.api) ? _srv.api.proprieta_custom : [];
        // Il template passa apc.key = label_gruppo (chiave usata in _.groupBy),
        // ma piu' nome_gruppo possono condividere lo stesso label_gruppo
        // (es. PDNDCollaudo + PDNDCollaudo_identificativo, entrambi label "PDND").
        // Cerchiamo la proprieta attraverso TUTTI i gruppi che matchano.
        const _matchingGroups = _proprietaCustom.filter((item: any) => item.nome_gruppo === group || item.label_gruppo === group);
        const _pItem = _matchingGroups
            .flatMap((g: any) => g.proprieta ?? [])
            .find((item: any) => item.nome === name);
        const _label = _pItem?.valori?.find((item: any) => item.nome === cod)?.etichetta;

        return _label || cod;
    }

    _showAllegati() {
        this.router.navigate(['allegati'], { relativeTo: this.route, queryParamsHandling: 'preserve' });
    }

    _showPDNDConfiguration() {
        const _queryParams = { };
        if (this._componentBreadcrumbs) {
            this.router.navigate(
                ['servizi', this._componentBreadcrumbs.service.id_servizio, 'componenti', this.sid, 'api', this.id, 'pdnd-configuration'],
                { queryParams: _queryParams, queryParamsHandling: 'merge' }
            );
            } else {
            this.router.navigate(
                ['servizi', this.sid, 'api', this.id, 'pdnd-configuration'],
                { queryParams: _queryParams, queryParamsHandling: 'merge' }
            );
        }
    }

    _showPDND() {
        if (!this._canShowPDNDActionsMapper()) {
            this._alertPDNDNotAvailable();
            return;
        }
        const _pdnd = this._pdndDelSoggettoApi();
        if (_pdnd) {
            const _queryParams = {
                producerIdCollaudo: _pdnd.collaudo.id_producer,
                producerIdProduzione: _pdnd.produzione.id_producer
            };
            if (this._componentBreadcrumbs) {
                this.router.navigate(
                    ['servizi', this._componentBreadcrumbs.service.id_servizio, 'componenti', this.sid, 'api', this.id, 'subscribers'],
                    { queryParams: _queryParams, queryParamsHandling: 'merge' }
                );
            } else {
                this.router.navigate(
                    ['servizi', this.sid, 'api', this.id, 'subscribers'],
                    { queryParams: _queryParams, queryParamsHandling: 'merge' }
                );
            }
        }
    }

    _showGeneralInformationsPDND() {
        if (!this._canShowPDNDActionsMapper()) {
            this._alertPDNDNotAvailable();
            return;
        }
        const _pdnd = this._pdndDelSoggettoApi();
        if (_pdnd) {
            const _queryParams = {
                producerIdCollaudo: _pdnd.collaudo.id_producer,
                producerIdProduzione: _pdnd.produzione.id_producer
            };
            if (this._componentBreadcrumbs) {
                this.router.navigate(
                    ['servizi', this._componentBreadcrumbs.service.id_servizio, 'componenti', this.sid, 'api', this.id, 'pdnd-informations'],
                    { queryParams: _queryParams, queryParamsHandling: 'merge' }
                );
            } else {
                this.router.navigate(
                    ['servizi', this.sid, 'api', this.id, 'pdnd-informations'],
                    { queryParams: _queryParams, queryParamsHandling: 'merge' }
                );
            }
        }
    }

    onActionMonitor(event: any) {
        switch (event.action) {
            case 'delete':
                this._confirmDelection();
                break;
            case 'download_service_api':
                this._downloadServizioApiExport();
                break;
            case 'backview': {
                const url = `/servizi/${this.service.id_servizio}/view`;
                this.router.navigate([url]);
                break;
            }
            default:
                break;
        }
    }

    _showMandatoryFields(controls: any) {
        if (this.debugMandatoryFields) {
            console.group('Mandatory fields')
            let _nessuno: boolean = true;
            Object.keys(controls).forEach((key, index) => {
                if (controls[key].hasValidator(Validators.required)) {
                    console.log(index + ') ', key)
                    _nessuno = false
                }
            });
            if (_nessuno) {
                console.log('NESSUN CAMPO OBBLIGATORIO');
            }
            console.groupEnd();
        }
    }

    _goToProductionConfiguration(){
        this.router.navigate(['servizi', this.sid, 'api', this.id, 'configuration', 'produzione'], { queryParamsHandling: 'preserve' });
    }

    _goToTestingConfiguration(){
        this.router.navigate(['servizi', this.sid, 'api', this.id, 'configuration', 'collaudo'], { queryParamsHandling: 'preserve' });
    }

    getFieldsStatus(): string[] {
        const controls: any = this._formGroup.controls;
        return Object.getOwnPropertyNames(controls).map(function(c){
            const f = controls[c]; 
            return`${c} - ${f.valid} - ${f.status}`;
        });
    }
}
