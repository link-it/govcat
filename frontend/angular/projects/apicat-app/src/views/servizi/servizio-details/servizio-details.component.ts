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
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators, FormsModule } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';

import { MenuAction, ConfigService, EventsManagerService, Tools, EventType, COMPONENTS_IMPORTS } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService, RUOLI_ORG_REFERENTE } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { ComponentBreadcrumbsData } from '@app/views/servizi/route-resolver/component-breadcrumbs.resolver';

import { Servizio } from './servizio';
import { ServizioCreate, Soggetto } from './servizioCreate';

import { concat, forkJoin, Observable, of, Subject, throwError } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, map, startWith, switchMap, tap } from 'rxjs/operators';

import { Grant } from '@app/model/grant';
import { ADESIONE_DOMINIO_LIBERA, AdesioneDominio, adesioneBloccataDalDominio, adesioneImpostaDalDominio, applicaAdesioneDominio } from '../servizio-adesione-dominio';

import { CommonModule } from '@angular/common';
import { APP_COMPONENTS_IMPORTS } from '@app/components/components-imports';
import { DisablePermissionDirective } from '@app/directives/disable-permission/disable-permission.directive';
import { MarkAsteriskDirective } from '@app/directives/mark-asterisk/mark-asterisk.directive';
import { WorkflowComponent } from '@app/components/workflow/workflow.component';
import { ErrorViewComponent } from '@app/components/error-view/error-view.component';
import { MonitorDropdwnComponent } from '../components/monitor-dropdown/monitor-dropdown.component';
import { NotificationBarComponent } from '../../notifications/notification-bar/notification-bar.component';
import { MarkdownModule } from 'ngx-markdown';
import { MapperPipe } from '@app/lib/pipes/mapper.pipe';
import { motivoSkipCollaudoBloccato } from '../servizio-verifica-stato';
import { HttpImgSrcPipe } from '@app/lib/pipes/http-img-src.pipe';

declare const saveAs: any;
import moment from 'moment';
import { PagedTypeahead, PaginaTypeahead, paginaDaRisposta } from '@app/lib/utils/paged-typeahead';
import { CARD_IMAGE_ASPECT_RATIO } from '@app/components/lnk-ui/card/card.component';
import { CropPreviewComponent } from '@app/lib/ui/crop-preview/crop-preview.component';
import { motivoNonEliminabile } from '../servizio-non-eliminabile';

@Component({
    selector: 'app-servizio-details',
    templateUrl: 'servizio-details.component.html',
    styleUrls: ['servizio-details.component.scss'],
    standalone: true,
    imports: [
        CommonModule,
        CropPreviewComponent,
        FormsModule,
        ReactiveFormsModule,
        RouterModule,
        ...COMPONENTS_IMPORTS,
        ...APP_COMPONENTS_IMPORTS,
        DisablePermissionDirective,
        MarkAsteriskDirective,
        WorkflowComponent,
        ErrorViewComponent,
        MonitorDropdwnComponent,
        NotificationBarComponent,
        MarkdownModule,
        MapperPipe,
        HttpImgSrcPipe
    ]
})
export class ServizioDetailsComponent implements OnInit, OnChanges, AfterContentChecked {
    static readonly Name = 'ServizioDetailsComponent';
    readonly model: string = 'servizi';

    @Input() id: string | null = null;
    @Input() data: any = null;
    @Input() config: any = null;

    @Output() close: EventEmitter<any> = new EventEmitter<any>();
    @Output() save: EventEmitter<any> = new EventEmitter<any>();

    Tools = Tools;

    dominio: any = null;
    richiedente: any = null;
    utenteUltimaModifica: any = null;
    anagrafiche: any = {};

    appConfig: any;

    _editable: boolean = true;
    _deleteable: boolean = false;
    _isEdit = false;
    _closeEdit = true;
    _isNew = false;
    _formGroup: FormGroup = new FormGroup({});
    _data: Servizio = new Servizio({});
    _dataCreate: ServizioCreate = new ServizioCreate({});

    _spin: boolean = true;
    _downloading: boolean = true;
    _changingStatus: boolean = false;
    desktop: boolean = false;

    _useRoute: boolean = true;

    breadcrumbs: any[] = [
        { label: 'APP.TITLE.Services', url: '', type: 'link', iconBs: 'grid-3x3-gap' },
        { label: '...', url: '', type: 'link' }
    ];

    _error: boolean = false;
    _errorMsg: string = '';
    _errors: any[] = [];
    _fromStatus: string = '';
    _toStatus: string = '';

    apiUrl: string = '';
    _imagePlaceHolder: string = './assets/images/logo-placeholder-16x9.svg';
    _maxImageSize: number = (Tools.Configurazione?.servizio?.max_image_size || 2) * 1024 * 1024;

    /** Domini per la select: ricerca paginata con caricamento allo scroll. */
    dominiTypeahead: PagedTypeahead<any> = this._nuoviDomini([]);
    selectedDominio: any;

    utenti$!: Observable<any[]>;
    utentiInput$ = new Subject<string>();
    utentiLoading: boolean = false;
    selectedUtente: any;

    referenti$!: Observable<any[]>;
    referentiInput$ = new Subject<string>();
    referentiLoading: boolean = false;
    selectedreferente: any;

    referentiTecnici$!: Observable<any[]>;
    referentiTecniciInput$ = new Subject<string>();
    referentiTecniciLoading: boolean = false;
    selectedreferenteTecnico: any;

    minLengthTerm = 1;

    generalConfig: any = Tools.Configurazione || null;

    _singleColumn: boolean = false;
    _showMarkdown: boolean = false;
    _showMarkdownPreview: boolean = false;

    _otherLinks: any[] = [];
    _otherLinksDefault: any[] = [
        {
            title: 'APP.SERVICES.TITLE.ApiInformations',
            subTitle: 'APP.SERVICES.TITLE.ApiInformations_sub',
            buttonTitle: 'APP.SERVICES.TITLE.ApiInformations',
            buttonIcon: 'bi bi-code-slash',
            route: 'api',
            show: true
        },
        {
            title: 'APP.SERVICES.TITLE.ComponentsInformations',
            subTitle: 'APP.SERVICES.TITLE.ComponentsInformations_sub',
            buttonTitle: 'APP.SERVICES.TITLE.ComponentsInformations',
            buttonIcon: 'bi bi-code-slash',
            route: 'componenti',
            show: true
        },
        {
            title: 'APP.SERVICES.TITLE.Attachments',
            subTitle: 'APP.SERVICES.TITLE.Attachments_sub',
            buttonTitle: 'APP.SERVICES.TITLE.Attachments',
            buttonIcon: 'bi bi-file-earmark-text',
            route: 'allegati',
            show: true
        },
        // {
        //   title: 'APP.SERVICES.TITLE.Specific',
        //   subTitle: 'APP.SERVICES.TITLE.Specific_sub',
        //   buttonTitle: 'APP.SERVICES.TITLE.Specific',
        //   buttonIcon: 'navigate_next',
        //   route: 'allegati-specifica',
        //   show: true
        // },
        {
            title: 'APP.SERVICES.TITLE.ShowReferents',
            subTitle: 'APP.SERVICES.TITLE.ShowReferents_sub',
            buttonTitle: 'APP.SERVICES.TITLE.ShowReferents',
            buttonIcon: 'bi bi-people',
            route: 'referenti',
            show: true
        },
        {
            title: 'APP.SERVICES.TITLE.ShowGroups',
            subTitle: 'APP.SERVICES.TITLE.ShowGroups_sub',
            buttonTitle: 'APP.SERVICES.TITLE.ShowGroups',
            buttonIcon: 'bi bi-folder',
            route: 'gruppi',
            show: true
        },
        {
            title: 'APP.SERVICES.TITLE.ShowCategories',
            subTitle: 'APP.SERVICES.TITLE.ShowCategories_sub',
            buttonTitle: 'APP.SERVICES.TITLE.ShowCategories',
            buttonIcon: 'bi bi-tags',
            route: 'categorie',
            show: true
        }
    ];

    _otherActions: MenuAction[] = [
        new MenuAction({
            type: 'menu',
            title: 'APP.MENU.JoinService',
            icon: 'display',
            subTitle: '',
            action: 'join_service',
            enabled: true
        }),
        new MenuAction({
            type: 'submenu',
            title: 'APP.MENU.eServiceDescriptor',
            icon: 'download',
            subTitle: '',
            action: 'download_service',
            enabled: true,
            submenus: [
                new MenuAction({
                    type: 'submenu',
                    title: 'APP.MENU.DownloadeServiceDescriptorZip',
                    icon: 'file-zip',
                    subTitle: '',
                    action: 'download_service',
                    enabled: true,
                }),
                new MenuAction({
                    type: 'menu',
                    title: 'APP.MENU.DownloadeServiceDescriptorCsv',
                    icon: 'filetype-csv',
                    subTitle: '',
                    action: 'download_service_extended',
                    enabled: true
                })
            ]
        }),
        new MenuAction({
            type: 'divider',
            title: '',
            enabled: true
        })
    ];
    _showExternalOtherActions: boolean = true;
    _showDeleteActions: boolean = false;

    modalChoiceRef!: BsModalRef;

    _grant: Grant | null = null;
    _updateData: string = '';

    _tipiVisibilitaServizio = [
        { label: 'EreditataDominio ', value: null },
        ...Tools.TipiVisibilitaServizio
    ];

    _tipiServizio = [
        { label: 'API', value: 'API', enabled: true },
        { label: 'Generico', value: 'Generico', enabled: true }
    ];

    hasServiziApi: boolean = false;
    hasGenerico: boolean = false;

    _notification: any = null;
    _notificationId: string = '';
    _notificationMessageId: string = '';

    _hasMultiDominio: boolean = false;
    _multiDominioEmail: string | null = null;
    _hasFlagConsentiNonSottoscrivibile: boolean = false;
    /** Opzioni di adesione imposte dal dominio del servizio. */
    _adesioneDominio: AdesioneDominio = ADESIONE_DOMINIO_LIBERA;
    _hasAdesioniMultiple: boolean = false;
    
    _isFruizione: boolean = false;

    organizzazioniInterne$!: Observable<any[]>;
    organizzazioniInterneInput$ = new Subject<string>();
    organizzazioniInterneLoading: boolean = false;
    selectedOrganizzazione: any;

    selectedSoggetto: any;

    _disabled_id_soggetto: any = null;
    _hideSoggettoDropdown: boolean = true;
    _hideSoggettoInfo: boolean = true;
    _elencoSoggetti: any[] = [];
    
    _isDominioDeprecato: boolean = false;

    _showDateCreationModification: boolean = true;

    debugMandatoryFields: boolean = false;

    _componentBreadcrumbs: ComponentBreadcrumbsData | null = null;

    _fromDashboard: boolean = false;
    _dashboardSection: string = '';

    hideVersions: boolean = false;

    /** Checkbox "Package" e visibilita' "componente" nascoste di default (`AppConfig.Services.showPackage`) finche' la gestione dei package non e' completa. */
    _showPackage: boolean = false;
    /** Proporzione del logo come nella card del catalogo. */
    readonly _logoRatio: number = CARD_IMAGE_ASPECT_RATIO;

    constructor(
        public route: ActivatedRoute,
        private readonly router: Router,
        private readonly translate: TranslateService,
        private readonly modalService: BsModalService,
        private readonly configService: ConfigService,
        private readonly eventsManagerService: EventsManagerService,
        public tools: Tools,
        private readonly apiService: OpenAPIService,
        private readonly utils: UtilService,
        private readonly authenticationService: AuthenticationService
    ) {
        this.route.data.subscribe((data) => {
            if (!data.componentBreadcrumbs) return;
            this._componentBreadcrumbs = data.componentBreadcrumbs;
            this._initBreadcrumb();
        });

        this.appConfig = this.configService.getConfiguration();
        this.apiUrl = this.appConfig.AppConfig.GOVAPI.HOST;
        const servizio = this.authenticationService._getConfigModule('servizio');
        this.hasServiziApi = servizio?.api?.abilitato || false;
        this.hasGenerico = servizio?.generico?.abilitato || false;
        this._tipiServizio.forEach((ts: any) => {
            ts.enabled = (ts.value === 'API' && this.hasServiziApi) || (ts.value === 'Generico' && this.hasGenerico);
        });

        this._hasMultiDominio = Tools.Configurazione?.dominio?.multi_dominio || false;
        this._multiDominioEmail = Tools.Configurazione?.dominio?.multi_dominio?.email || null;
        this._hasFlagConsentiNonSottoscrivibile = Tools.Configurazione?.servizio.consenti_non_sottoscrivibile || false;
        this._hasAdesioniMultiple = Tools.Configurazione?.servizio?.adesioni_multiple || false;
        this.hideVersions = this.appConfig?.AppConfig?.Services?.hideVersions || false;
        this._showPackage = this.appConfig?.AppConfig?.Services?.showPackage === true;
    }

    ngOnInit() {
        localStorage.setItem('SERVIZI_VIEW', 'FALSE');
        this.loadAnagrafiche();

        if (this._isGestore() && this._componenteSelezionabile) {
            this._tipiVisibilitaServizio = [ ...this._tipiVisibilitaServizio, { value: 'componente', label: 'componente'} ];
        }

        this.route.params.subscribe(params => {
        let _id = params['id'];
        const _cid = params['cid'];
        if (_cid) { _id = _cid; }
            if (_id && _id !== 'new') {
                this.id = _id;
                this.configService.getConfig(this.model).subscribe(
                    (config: any) => {
                        this.config = config;
                        this._singleColumn = config.editSingleColumn || false;
                        this._showMarkdown = config.showMarkdown || false;
                        this._loadAll();
                    }
                );
            } else {

                this._initBreadcrumb();

                this.configService.getConfig(this.model).subscribe(
                    (config: any) => {
                        this.config = config;
                        this._singleColumn = config.editSingleColumn || false;
                        this._showMarkdown = config.showMarkdown || false;
                        this.data = this._dataCreate;
                        this._initForm({ ...this._dataCreate });
                        this._initDominiSelect([]);
                        // this._initUtentiSelect([]);
                        this._initReferentiSelect([]);
                        this._initReferentiTecniciSelect([]);
                        this._initOrganizzazioniInterneSelect([]);
                        // In multi-dominio, disabilita i referenti finché non viene selezionato un dominio
                        if (this._hasMultiDominio) {
                            this._formGroup.get('referente')?.disable();
                            this._formGroup.get('referente_tecnico')?.disable();
                        }
                        this._isNew = true;
                        this._isEdit = true;
                        this._spin = false;
                    }
                );
            }
        });

        this.route.queryParams.subscribe((val) => {
            this._notification = null;
            this._notificationId = '';
            this._notificationMessageId = '';
            if (val.from === 'dashboard') {
                this._fromDashboard = true;
                this._dashboardSection = val.section || '';
                this._initBreadcrumb();
            }
            if (val.notificationId && val.messageid) {
                this._notificationId = val.notificationId;
                this._notificationMessageId = val.messageid;
            }
            if (val.notification) {
                const _notification = JSON.parse(decodeURI(atob(val.notification)));
                this._notification = _notification;
                this._notificationId = this._notification.id_notifica;
                this._notificationMessageId = this._notification.entita.id_entita;
            }
        })

        this.eventsManagerService.on(EventType.PROFILE_UPDATE, (event: any) => {
            this.generalConfig = Tools.Configurazione || null;
            this._hasMultiDominio = Tools.Configurazione?.dominio?.multi_dominio || false;
            this._multiDominioEmail = Tools.Configurazione?.dominio?.multi_dominio?.email || null;
            this._hasFlagConsentiNonSottoscrivibile = Tools.Configurazione?.servizio.consenti_non_sottoscrivibile || false;
            this._hasAdesioniMultiple = Tools.Configurazione?.servizio?.adesioni_multiple || false;
            this._updateOtherLinks();
            // In creazione con multi-dominio, disabilita i referenti se il dominio non è selezionato
            if (this._isNew && this._hasMultiDominio && !this.selectedDominio && this._formGroup) {
                this._formGroup.get('referente')?.disable();
                this._formGroup.get('referente_tecnico')?.disable();
                this._initReferentiSelect([]);
                this._initReferentiTecniciSelect([]);
            }
        });
    }

    ngOnChanges(changes: SimpleChanges): void {
        if (changes.id) {
            this.id = changes.id.currentValue;
            this._loadAll();
        }
    }

    ngAfterContentChecked(): void {
        this.desktop = (window.innerWidth >= 992);
    }

    _loadAll() {
        this._loadService();
    }

    _hasControlError(name: string) {
        return !!(this.f[name]?.errors && this.f[name]?.touched);
    }

    _isVisibilita(type: string) {
        return this.f['visibilita']?.value === type;
    }
    
    _isVisibilitaNull() {
        return (this.f['visibilita'] && (!this.f['visibilita'].value || this.f['visibilita'].value === 'null'));
    }

    _isVisibilitaNullMapper = (): boolean => {
        return (this._isVisibilitaNull() && (!this._isNew || this.selectedDominio));
    }

    _canMonitoraggioMapper = (): boolean => {
        return this.authenticationService.canMonitoraggio(this._grant?.ruoli);
    }

    _updateOtherLinks() {
        this._otherLinks = this._otherLinksDefault.filter((item: any) => {
            if (item.route === 'categorie') {
                const _taxonomiesRemoteConfig: any = this.authenticationService._getConfigModule('servizio');
                const _showTaxonomies = _taxonomiesRemoteConfig?.tassonomie_abilitate || false;
                return _showTaxonomies;
            }
            if (item.route === 'api') {
                return !this.data?.package;
            }
            if (item.route === 'componenti') {
                return this.data?.package || false;
            }
            return true;
        });

        const _isGestore = this.authenticationService.isGestore();

        this._otherActions = this._otherActions.map((item: any) => {
            let _enabled = true;
            const _canJoin = this._canJoin();
            switch (item.action) {
                case 'join_service':
                    _enabled = _canJoin && !this.authenticationService.isSolaLettura();
                break;
                case 'download_service':
                    _enabled = _canJoin;
                break;
                default:
                    if (item.type === 'divider') {
                        _enabled = _canJoin;
                    }
            }

            let _subMenus = [];
            if (item.submenus) {
                _subMenus = item.submenus.map((subItem: any) => {
                    let _subEnabled = true;
                    switch (subItem.action) {
                        case 'download_service_extended':
                            _subEnabled = _isGestore;
                        break;
                    }
                    return {
                        ...subItem,
                        enabled: _subEnabled
                    };
                });
            }

            const _item = { ...item, enabled: _enabled };
            if (_subMenus.length > 0) {
                _item.submenus = _subMenus;
            }

            return _item;
        });
    }

    /**
     * Path assoluto verso una sotto-sezione del dettaglio, valido in entrambi i
     * contesti d'uso di questo componente:
     *  - dettaglio servizio (rotta `servizi/:id/classic`) -> `servizi/:id/<route>`
     *  - dettaglio componente (rotta `servizi/:id/componenti/:cid`) -> `servizi/:id/componenti/:cid/<route>`
     * Nel contesto componente la sezione classica vive sotto `:id`, non sotto `/classic`.
     */
    _sectionRoute(route: string): any[] {
        if (this._componentBreadcrumbs) {
            return [this.model, this._componentBreadcrumbs.service.id_servizio, 'componenti', this.id, route];
        }
        return [this.model, this.id, route];
    }

    onLinkClick(item: any) {
        this.router.navigate(this._sectionRoute(item.route), { state: { service: this.data, grant: this._grant }, queryParamsHandling: 'preserve' });
    }

    get f(): { [key: string]: AbstractControl } {
        return this._formGroup.controls;
    }

    _isReferenteRequired(): boolean {
        const _cambioStato = this.authenticationService._getWorkflowCambiStato('servizio', 'bozza');
        return !!_cambioStato?.dati_obbligatori?.includes('referenti');
    }

    _userFullName(user: any): string {
        return [user?.nome, user?.cognome].filter(Boolean).join(' ');
    }

    _initForm(data: any = null) {
        if (data) {
            let _group: any = {};
            Object.keys(data).forEach((key) => {
                let value = '';
                let boolValue = false; 
                switch (key) {
                    // case 'id_servizio':
                    //   value = data[key] ? data[key] : null;
                    //   _group[key] = new FormControl(value, [Validators.required]);
                    //   break;
                    // case 'utente_richiedente':
                    // case 'utente_ultima_modifica':
                    case 'referente':
                    // case 'referente_tecnico':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, this._isReferenteRequired() ? [Validators.required] : []);
                        break;
                    case 'versione':
                        value = data[key] ? data[key] : '';
                        _group[key] = new FormControl(value, [
                            Validators.required,
                            Validators.pattern("^[1-9][0-9]*$")
                        ]);
                        break;
                    case 'nome':
                    case 'descrizione_sintetica':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [
                            Validators.required,
                            Validators.maxLength(255)
                        ]);
                        break;
                    case 'descrizione':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [
                            // Validators.required,
                            Validators.maxLength(4000)
                        ]);
                        break;
                    case 'note':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [
                            Validators.maxLength(1000)
                        ]);
                        break;
                    case 'termini_ricerca':
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, [
                            Validators.maxLength(255)
                        ]);
                        break;
                    case 'multi_adesione':
                        value = data[key] ? data[key] : false;
                        _group[key] = new FormControl({ value: value, disabled: true }, [Validators.required]);
                        break;
                    case 'id_dominio':
                    // case 'dominio':
                        value = data['dominio'] ? data['dominio'].id_dominio : this.generalConfig?.dominio?.dominio_default;
                        _group[key] = new FormControl(value, [Validators.required]);
                        break;
                    // case 'id_gruppo':
                    // // case 'gruppo':
                    //   value = data['gruppo'] ? data['gruppo'].id_gruppo : null;
                    //   _group[key] = new FormControl(value, []);
                    //   break;
                    case 'classi':
                        value = (data[key] ? data[key] : []);
                        _group[key] = new FormControl(value, []);
                        break;
                    case 'data_creazione':
                    case 'data_ultima_modifica':
                        const _now = moment().format('DD-MM-YYYY hh:mm:ss');
                        value = data[key] ? moment(data[key]).format('DD-MM-YYYY HH:mm:ss') : _now;
                        _group[key] = new FormControl({ value: value, disabled: true }, []);
                        break;
                    // case 'package':
                    //   value = data[key] ? data[key] : false;
                    //   _group[key] = new FormControl({ value: value, disabled: this.hasApi || this.hasComponenti }, []);
                    //   break;
                    case 'skip_collaudo':
                        value = data[key] ? data[key] : false;
                        _group[key] = new FormControl(value, []);
                        break;
                    case 'adesione_disabilitata':
                    case 'fruizione':
                        boolValue = data[key] ? data[key] : false;
                        _group[key] = new FormControl(boolValue, []);
                        break;
                    default:
                        value = data[key] ? data[key] : null;
                        _group[key] = new FormControl(value, []);
                        break;
                }
            });
            this._formGroup = new FormGroup(_group);

            const controls: any = this._formGroup.controls;
            if (this._isVisibilita('riservato')) {
                controls.classi.setValidators(Validators.required);
            } else {
                controls.classi.clearValidators();
            }
            controls.classi.updateValueAndValidity();

            this.updateTipiVisibilitaServizio();

            this.enableDisableControlPackage();
            this.enableDisableControlAdesioneConsentita();
        }
    }

    updateTipiVisibilitaServizio() {
        const _origTipiVisibilitaServizio = [
            { label: 'EreditataDominio', value: null },
            ...Tools.TipiVisibilitaServizio  
        ];

        const _isPackage = this._formGroup.get('package')?.value || false;
        if (_isPackage) {
            this._tipiVisibilitaServizio = [ ..._origTipiVisibilitaServizio ];
        } else {
            if (this._isGestore() && this._componenteSelezionabile) {
                this._tipiVisibilitaServizio = [ ..._origTipiVisibilitaServizio, { value: 'componente', label: 'componente'} ];
            }
        }
    }

    __onSave(body: any) {
        this.__resetError();
        const _body = this._prepareBodySaveServizio(body);
        this._spin = true;
        this.apiService.saveElement(this.model, _body).subscribe({
            next: (response: any) => {
                this.id = response.id_servizio;
                this.data = response;
                this._data = new Servizio({ ...response });
                this._initBreadcrumb();
                this._spin = false;
                this._isEdit = false;
                this._isNew = false;
                HttpImgSrcPipe.invalidateCache(`/servizi/${this.id}/immagine`);
                this.save.emit({ id: this.id, service: response, update: false });
                this.router.navigate([this.model, this.id], { replaceUrl: true });
            },
            error: (error: any) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
                this._spin = false;
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
            }
        });
    }

    _prepareBodySaveServizio(body: any) {
        const _classi: any[] = body.classi || [];

        const _newBody: any = {
            tipo: (body.tipo || null),
            nome: (body.nome || null),
            versione: body.versione || '1',
            id_dominio: body.id_dominio || this.generalConfig.dominio.dominio_default,
            // id_gruppo: body.id_gruppo || null,
            descrizione_sintetica: body.descrizione_sintetica || null,
            descrizione: body.descrizione || null,
            // stato: set by server,
            termini_ricerca: body.termini_ricerca || null,
            multi_adesione: body.multi_adesione || false,
            visibilita: (body.visibilita === 'null') ? null : body.visibilita,
            classi: _classi,
            note: body.note || null,
            immagine: body.immagine,
            adesione_disabilitata: body.adesione_disabilitata || false,
            id_soggetto_erogatore: body.id_soggetto_erogatore || null,
            package: body.package || false,
            skip_collaudo: body.skip_collaudo || false,
            fruizione: body.fruizione || false,
        };

            if (!body.package) {
            _newBody.referenti = [];
            if (body.referente) {
                _newBody.referenti.push({ id_utente: body.referente, tipo: 'referente' });
            }
            if (body.referente_tecnico) {
                _newBody.referenti.push({ id_utente: body.referente_tecnico, tipo: 'referente_tecnico' });
            }
        }

        if (body.tags && Array.isArray(body.tags)) {
            _newBody.tags = body.tags;
        }
        _newBody.taxonomies = [];

        return _newBody;
    }

    __onUpdate(id: number, body: any) {
        this.__resetError();
        const _body = this._prepareBodyUpdateServizio(body);
        this._spin = false;
        this.apiService.putElement(this.model, id, _body).subscribe({
            next: (response: any) => {
                this._isEdit = !this._closeEdit;
                if (response) {
                    this.data = response;
                    this._data = new Servizio({ ...response });
                    this.id = this.data.id_servizio;
                    this._isDominioDeprecato = this.data.dominio.deprecato || false;
                    this._isFruizione = this.data.fruizione || false;
                    this._initBreadcrumb();
                    this.loadCurrentData();
                    if (this.data.package) {
                        this._loadComponenti();
                    } else {
                        this._loadApis();
                }
                } else {
                    this._loadService(false);
                }
                HttpImgSrcPipe.invalidateCache(`/servizi/${this.id}/immagine`);
                // Issue 339: le anagrafiche (tra cui i tag) sono caricate all'apertura
                // della maschera; senza ricaricarle, un tag appena creato non comparirebbe
                // fra i suggerimenti in un edit immediato dopo il salvataggio.
                this.loadAnagrafiche();
                this.save.emit({ id: this.id, data: response, update: true });
                this._spin = false;
            },
            error: (error: any) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
                this._spin = false;
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
            }
        });
    }

    _prepareBodyUpdateServizio(body: any) {
        const _tags: any[] = body.tags || [];
        const _tassonomie: any[] = body.tassonomie || [];
        const _classi: any[] = (body.classi || []).map((item: any) => { return (typeof(item) === 'object') ? item.id_classe_utente : item; });
        let _immagine: any = {};

        if (body.immagine?.uuid) {
            _immagine.tipo_documento = 'uuid';
            _immagine.uuid = body.immagine.uuid;
        } else {
            _immagine = body.immagine;
        }

        const _newBody: any = {
            identificativo: {
                tipo: body.tipo,
                nome: body.nome,
                versione: body.versione,
                id_dominio: body.id_dominio,
                visibilita: (body.visibilita === 'null') ? null : body.visibilita,
                multi_adesione: body.multi_adesione,
                classi: _classi,
                adesione_disabilitata: body.adesione_disabilitata || false,
                id_soggetto_erogatore: body.id_soggetto_erogatore || null,
                package: body.package || false,
                skip_collaudo: body.skip_collaudo || false,
                fruizione: body.fruizione || false
            },
            dati_generici: {
                // gruppo: body.id_gruppo,
                descrizione: body.descrizione || null,
                descrizione_sintetica: body.descrizione_sintetica || null,
                immagine: _immagine,
                tags: _tags,
                tassonomie: _tassonomie,
                termini_ricerca: body.termini_ricerca || null,
                note: body.note || null
            }
        };
        return this.authenticationService._removeDNM('servizio', this.data.stato, _newBody, this._grant?.ruoli);
    }

    _onSubmit(form: any, close: boolean = true) {
        if (this._isEdit && this._formGroup.valid) {
            this._closeEdit = close;
            if (this._isNew) {
                this.__onSave(form);
            } else {
                this.__onUpdate(this.data.id_servizio, form);
            }
        }
    }

    /** Motivo mostrato sul pulsante di eliminazione disabilitato. */
    _motivoNonEliminabile(): string {
        const _isPackage = !!this.data?.package;
        const _haApiOComponenti = this._apiComponentiCaricati ? (_isPackage ? this.hasComponenti : this.hasApi) : null;
        return motivoNonEliminabile(_isPackage, _haApiOComponenti);
    }

    _confirmDelection(data: any = null) {
        this.utils._confirmDelection(data, this.__deleteService.bind(this));
    }

    __deleteService() {
        this.apiService.deleteElement(this.model, this.data.id_servizio).subscribe({
            next: (response) => {
                this.router.navigate([this.model]);
            },
            error: (error) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
            }
        });
    }

    getDomini(term: string | null = null, page: number = 0): Observable<PaginaTypeahead<any>> {
        const _options: any = { params: { page } };
        if (term) { _options.params.q = term; }
        if (!this.authenticationService.isGestore()) {
            _options.params.deprecato = false;
        }
        return this.apiService.getList('domini', _options).pipe(map((resp: any) => paginaDaRisposta(resp)));
    }

    getUtenti(term: string | null = null, role: string | null = null, stato: string = 'abilitato', ruoliOrganizzazione: string[] = []): Observable<any> {
        const _options: any = { params: {} };
        if (term) { _options.params.q = term; }
        if (role) { _options.params.ruolo = role; }
        if (stato) { _options.params.stato = stato; }

        const _idOrgDominio = this.selectedDominio?.soggetto_referente?.organizzazione?.id_organizzazione || null;
        if (ruoliOrganizzazione?.length) {
            // Issue #284: i referenti del servizio sono utenti dell'organizzazione
            // referente del dominio; filtriamo per quell'organizzazione e per
            // `ruolo_organizzazione` (amm.org/operatore API).
            if (_idOrgDominio) {
                _options.params.id_organizzazione = _idOrgDominio;
                _options.params.ruolo_organizzazione = ruoliOrganizzazione;
            }
        } else if (!this._isFruizione && _idOrgDominio) {
            // Select utenti generica: in caso di erogazione filtra per organizzazione.
            _options.params.id_organizzazione = _idOrgDominio;
        }

        return this.apiService.getList('utenti', _options)
            .pipe(map(resp => {
                if (resp.Error) {
                    throwError(() => resp.Error);
                } else {
                    const _items = resp.content.map((item: any) => {
                        item.nome_completo = `${item.nome} ${item.cognome}`;
                        return item;
                    });
                    return _items;
                }
            })
        );
    }

    _canManagement() {
        const _canManagement = this.authenticationService.canManagement('servizio', 'servizio', this.data?.stato, this._grant?.ruoli);
        const _isPackage = this.data?.package || false;
        const _isGestore = this.authenticationService.isGestore(this._grant?.ruoli);
        return _isPackage ? _isGestore : _canManagement;
    }

    _loadService(spin: boolean = true) {
        if (this.id) {
            this._spin = spin;
            if (spin) { this.data = null; }
            this.apiService.getDetails('servizi', this.id, 'grant').subscribe({
                next: (grant: any) => {
                    this._grant = grant;
                    this.apiService.getDetails(this.model, this.id).subscribe({
                        next: (response: any) => {
                            this.data = response;
                            if (this._canManagement()) {
                                this._data = new Servizio({ ...response });
                                this._isDominioDeprecato = this.data.dominio?.deprecato || false;
                                this._isFruizione = this.data.fruizione || false;
                                this._initForm({ ...this._data });
                                this._spin = false;
                                this._initBreadcrumb();
                                this._updateOtherLinks();
                                this.loadCurrentData();
                                if (this.data.package) {
                                    this._loadComponenti();
                                } else {
                                    this._loadApis();
                                }
                                this._enableDisableSkipCollaudo(this.data.dominio);
                                this._setAdesioneDominio(this.data.dominio);
                            } else {
                                this.router.navigate(['servizi', this.data.id_servizio, 'view']);
                            }
                            this._showDeleteActions = (this.data.eliminabile || false) && !this.authenticationService.isSolaLettura();
                        },
                        error: (error: any) => {
                            Tools.OnError(error);
                            this._spin = false;
                        }
                    });
                },
                error: (error: any) => {
                    Tools.OnError(error);
                    this._spin = false;
                }
            });
        }
    }

    _initDominiSelect(defaultValue: any[] = []) {
        this.dominiTypeahead = this._nuoviDomini(defaultValue);
    }

    private _nuoviDomini(iniziali: any[]): PagedTypeahead<any> {
        return new PagedTypeahead<any>(
            (term: string, page: number) => this.getDomini(term, page),
            { iniziali: iniziali.filter(Boolean), chiave: (d: any) => d?.id_dominio }
        );
    }

    _initUtentiSelect(defaultValue: any[] = []) {
        this.utenti$ = concat(
            of(defaultValue),
            this.utentiInput$.pipe(
                // filter(res => {
                //   return res !== null && res.length >= this.minLengthTerm
                // }),
                startWith(''),
                distinctUntilChanged(),
                debounceTime(300),
                tap(() => this.utentiLoading = true),
                switchMap((term: any) => {
                    return this.getUtenti(term).pipe(
                        catchError(() => of([])), // empty list on error
                        tap(() => this.utentiLoading = false)
                    )
                })
            )
        );
    }

    _initReferentiSelect(defaultValue: any[] = []) {
        this.referenti$ = concat(
            of(defaultValue),
            this.referentiInput$.pipe(
                startWith(''),
                distinctUntilChanged(),
                debounceTime(300),
                tap(() => this.referentiLoading = true),
                switchMap((term: any) => {
                    // In creazione con multi-dominio, non caricare utenti se il dominio non è ancora selezionato
                    if (this._isNew && this._hasMultiDominio && !this.selectedDominio) {
                        this.referentiLoading = false;
                        return of([]);
                    }
                    return this.getUtenti(term, null, 'abilitato', RUOLI_ORG_REFERENTE).pipe(
                        catchError(() => of([])), // empty list on error
                        tap(() => this.referentiLoading = false)
                    )
                })
            )
        );
    }

    _initReferentiTecniciSelect(defaultValue: any[] = []) {
        this.referentiTecnici$ = concat(
            of(defaultValue),
            this.referentiTecniciInput$.pipe(
                startWith(''),
                distinctUntilChanged(),
                debounceTime(300),
                tap(() => this.referentiTecniciLoading = true),
                switchMap((term: any) => {
                    // In creazione con multi-dominio, non caricare utenti se il dominio non è ancora selezionato
                    if (this._isNew && this._hasMultiDominio && !this.selectedDominio) {
                        this.referentiTecniciLoading = false;
                        return of([]);
                    }
                    return this.getUtenti(term, null, 'abilitato', RUOLI_ORG_REFERENTE).pipe(
                        catchError(() => of([])), // empty list on error
                        tap(() => this.referentiTecniciLoading = false)
                    )
                })
            )
        );
    }

    _initOrganizzazioniInterneSelect(defaultValue: any[] = []) {
        this.organizzazioniInterne$ = concat(
            of(defaultValue),
            this.organizzazioniInterneInput$.pipe(
                // filter(res => {
                //   return res !== null && res.length >= this.minLengthTerm
                // }),
                startWith(''),
                distinctUntilChanged(),
                debounceTime(300),
                tap(() => this.organizzazioniInterneLoading = true),
                switchMap((term: any) => {
                    return this.getOrganizzazioni(term).pipe(
                        catchError(() => of([])), // empty list on error
                        tap(() => this.organizzazioniInterneLoading = false)
                    )
                })
            )
        );
    }

    loadCurrentData() {
        this._initDominiSelect([this.data.dominio]);

        this.selectedOrganizzazione = this.data.soggetto_erogatore?.organizzazione ?? null;

        this._formGroup.get('id_organizzazione_interna')?.disable();
        this._formGroup.patchValue({id_organizzazione_interna: this.selectedOrganizzazione?.id_organizzazione});

        if (!this.authenticationService.isGestore()) {
            if (this._isDominioDeprecato || this._isFruizione) {
                this._formGroup.get('id_dominio')?.disable();
            }
        }
        this._formGroup.get('id_organizzazione_interna')?.setValidators(this._isFruizione ? [Validators.required] : null);
        this._formGroup.get('id_organizzazione_interna')?.updateValueAndValidity();
        this._formGroup.get('id_soggetto_erogatore')?.setValidators(this._isFruizione ? [Validators.required] : null);
        this._formGroup.get('id_soggetto_erogatore')?.updateValueAndValidity();

        this._initOrganizzazioniInterneSelect(this.selectedOrganizzazione ? [this.selectedOrganizzazione] : []);

        this.richiedente = this.data.utente_richiedente;
        this.utenteUltimaModifica = this.data.utente_ultima_modifica;

        this.getSoggetti(null, this._soggettiSoloReferenti()).subscribe({
            next: (result) => {
                result = this._withSoggettoSalvato(result);
                if (result.length === 1) {
                    this._hideSoggettoDropdown = true;
                    this._hideSoggettoInfo = true;
                    this._formGroup.controls.id_soggetto_erogatore.patchValue(result[0].id_soggetto)
                    this._formGroup.controls.id_soggetto_erogatore.updateValueAndValidity()
                } else {
                    // Mostra il soggetto erogatore solo se c'e' una scelta reale (piu' di un soggetto);
                    // con 0 soggetti non va mostrato (ne' dropdown vuota in edit, ne' in visualizzazione).
                    const _hasChoice = result.length > 1;
                    this._hideSoggettoDropdown = !_hasChoice;
                    this._hideSoggettoInfo = !_hasChoice;
                    this._elencoSoggetti = [...result];
                    this._formGroup.controls.id_soggetto_erogatore.patchValue(this.data.soggetto_erogatore?.id_soggetto)
                    this._formGroup.controls.id_soggetto_erogatore.updateValueAndValidity()
                    this._formGroup.updateValueAndValidity();
                }
            },
            error: (error: any) => {
                Tools.OnError(error);
                this._spin = false;
            }
        });
    }
    

    getOrganizzazioni(term: string | null): Observable<any> {
        // Ente Erogatore = organizzazione referente OPPURE intermediata.
        // I parametri BE `referente`/`intermediata` sono booleani indipendenti
        // (nessun OR lato query): due chiamate + merge con dedup per id.
        // Issue #299: endpoint `organizzazioni/all` (stessi filtri, senza i
        // vincoli di visibilita` troppo stringenti per gli utenti non gestore).
        const _params: any = {};
        if (term) { _params.q = term; }
        const _referenti$ = this.apiService.getList('organizzazioni/all', { params: { ..._params, referente: true } });
        const _intermediate$ = this.apiService.getList('organizzazioni/all', { params: { ..._params, intermediata: true } });
        return forkJoin([_referenti$, _intermediate$]).pipe(
            map(([_resp1, _resp2]: any[]) => {
                const _merged = [...(_resp1?.content || []), ...(_resp2?.content || [])];
                const _seen = new Set<any>();
                return _merged.filter((org: any) => {
                    if (_seen.has(org.id_organizzazione)) { return false; }
                    _seen.add(org.id_organizzazione);
                    return true;
                });
            })
        );
    }

    // Issue #299: i soggetti si filtrano sui referenti solo se l'organizzazione non e` intermediata
    _soggettiSoloReferenti(): boolean {
        return !this.selectedOrganizzazione?.intermediata;
    }

    // Il soggetto gia` salvato resta sempre selezionabile (e non viene sostituito)
    _withSoggettoSalvato(soggetti: any[]): any[] {
        const _salvato = this.data?.soggetto_erogatore;
        if (!_salvato?.id_soggetto || soggetti.some((s: any) => s.id_soggetto === _salvato.id_soggetto)) {
            return soggetti;
        }
        return [_salvato, ...soggetti];
    }

    getSoggetti(term: string | null = null, referente: boolean = false): Observable<any> {
        let _options: any = null;
        if (this.selectedOrganizzazione?.id_organizzazione) {
            _options = { params: { id_organizzazione: this.selectedOrganizzazione?.id_organizzazione } };
        } else {
            _options = { params: { q: term } };
        }
        if (referente) {
            _options.params.referente = referente;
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

    onChangeSelect(event: any, param: string) {
        if (param == 'organizzazione') {
            this.selectedOrganizzazione = event;
            this._checkSoggetto(event);
        }
        if (param == 'soggetto') { this.selectedSoggetto = event }
    }

    _checkSoggetto(event: any) {
        if(event) {
            this.getSoggetti(null, this._soggettiSoloReferenti()).subscribe({
                next: (result) => {
                    const controls = this._formGroup.controls;
                    if (result.length == 1) {
                        this._hideSoggettoDropdown = true;
                        this._hideSoggettoInfo = true;

                        let aux: Soggetto = {
                            aderente: result[0].aderente,
                            id_soggetto: result[0].id_soggetto,
                            nome: result[0].nome,
                            organizzazione: result[0].organizzazione,
                            referente: result[0].referente,
                        }
                        controls.id_soggetto_erogatore.patchValue(aux.id_soggetto);
                        controls.id_soggetto_erogatore.disable();
                        this._disabled_id_soggetto = aux.id_soggetto;
                        
                    } else {
                        // Solo con piu' di un soggetto ha senso mostrare la dropdown; con 0 va nascosta.
                        const _hasChoice = result.length > 1;
                        this._elencoSoggetti = [...result];

                        controls.id_soggetto_erogatore.enable();
                        controls.id_soggetto_erogatore.updateValueAndValidity();
                        this._disabled_id_soggetto = null;
                        this._hideSoggettoDropdown = !_hasChoice;
                        this._hideSoggettoInfo = !_hasChoice;
                    }

                    this._formGroup.updateValueAndValidity();
                },
                error: (err) => console.log(err)
            });
        } else {
            const controls = this._formGroup.controls;
            controls.id_soggetto_erogatore.patchValue(null);
            this._formGroup.updateValueAndValidity();

            this._elencoSoggetti = [];
            this._hideSoggettoDropdown = true;
        }
    }

    async loadAnagrafiche() {
        const tables: any[] = [
            // 'organizzazioni',
            // 'utenti',
            // 'domini',
            'classi-utente',
            'gruppi',
            // Issue 339: GET /tags e` paginato (size default 20, ordine id,asc):
            // senza `size` la tendina mostrava solo i 20 tag piu` vecchi e i nuovi
            // (id piu` alto) non comparivano mai fra i suggerimenti.
            { name: 'tags', param: { size: 1000 } },
            'tassonomie'
        ];
        this.anagrafiche = await this.utils.getAnagrafiche(tables);
    }

    _initBreadcrumb() {
        const _nome: string = this.data ? this.data.nome : 'null';
        const _versione: string = this.data ? this.data.versione : null;

        let title = '';
        if (_nome && _versione) {
            title = this.hideVersions ? `${_nome}` : `${_nome} v. ${_versione}` ;
        } else {
            title = this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New');
        }
        let baseUrl = `/${this.model}`;

        if (this._componentBreadcrumbs) {
            title = (_nome && _versione) ? `${_nome} v. ${_versione}` : '...';
            baseUrl = `/servizi/${this._componentBreadcrumbs.service.id_servizio}/componenti`;
        }

        const _mainLabel = this._componentBreadcrumbs ? 'APP.TITLE.Components' : 'APP.TITLE.Services';
        const _mainTooltip = this._componentBreadcrumbs ? 'APP.TOOLTIP.ComponentsList' : '';
        const _mainIcon = this._componentBreadcrumbs ? '' : 'grid-3x3-gap';

        if (this._fromDashboard && !this._componentBreadcrumbs) {
            const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
            this.breadcrumbs = [
                { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams },
                { label: title, url: ``, type: 'link' },
            ];
        } else {
            this.breadcrumbs = [
                { label: _mainLabel, url: `${baseUrl}`, type: 'link', iconBs: _mainIcon, tooltip: _mainTooltip },
                { label: title, url: ``, type: 'link' },
            ];

            if(this._componentBreadcrumbs){
                this.breadcrumbs.unshift(...this._componentBreadcrumbs.breadcrumbs);
            }
        }
    }

    _editService() {
        this._isEdit = true;
        this._changeEdit(this._isEdit);
        this.__resetError();
        if (this.debugMandatoryFields) { this.utils._showMandatoryFields(this._formGroup); }
    }

    /** Convivenza wizard/form classico: true se il wizard a fasi è abilitato. */
    get _wizardWorkflowEnabled(): boolean {
        return this.appConfig?.AppConfig?.Services?.wizardWorkflowLayout !== false;
    }

    /** Apre la vista guidata (wizard a fasi) del servizio, affiancata a questa. */
    _openWizard() {
        this.router.navigate([this.model, this.id]);
    }

    _onClose() {
        this.close.emit({ id: this.id, service: this._data });
    }

    _onSave() {
        this.save.emit({ id: this.id, service: this._data });
    }

    _onCancelEdit() {
        this._isEdit = false;
        this._showMarkdownPreview = false;
        this.__resetError();
        this._errorMsg = '';
        if (this._isNew) {
            if (this._useRoute) {
                if (this.id) {
                    this.router.navigate([this.model, this.id], { replaceUrl: true });
                } else {
                    this.router.navigate([this.model]);
                }
            } else {
                this.close.emit({ id: this.id, service: null });
            }
        } else {
            this._data = new Servizio({ ...this.data });
            this._isDominioDeprecato = this.data.dominio?.deprecato || false;
            this._isFruizione = this.data.fruizione || false;
            this._initForm({ ...this._data });
            this._changeEdit(this._isEdit);
            this.loadCurrentData();
            this._enableDisableSkipCollaudo(this.data.dominio);
            this.enableDisableControlPackage();
            this._setAdesioneDominio(this.data.dominio);
        }
        this._changeEdit(this._isEdit);
    }

    _changeEdit(edit: boolean) {
        const _canEditMulti = this._isNew || this.authenticationService.canEditField('servizio', 'servizio', this.data?.stato, 'multi_adesione', this._grant?.ruoli);
        if (edit && _canEditMulti) {
            this._formGroup.get('multi_adesione')?.enable();
        } else {
            this._formGroup.get('multi_adesione')?.disable();
        }
        applicaAdesioneDominio(this._formGroup, this._adesioneDominio, false);
    }

    get _adesioneBloccata(): AdesioneDominio {
        return adesioneBloccataDalDominio(this._adesioneDominio, false);
    }

    /** Ricalcola le opzioni imposte dal dominio: i blocchi precedenti vengono sciolti. */
    _setAdesioneDominio(dominio: any) {
        this._adesioneDominio = adesioneImpostaDalDominio(dominio, this._hasFlagConsentiNonSottoscrivibile);
        this._changeEdit(this._isEdit);
        this.enableDisableControlAdesioneConsentita();
    }

    _onEditComponent(event: any, component: any) {
        console.log('_onEditComponent', component);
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

    backPresentationView() {
        const url = `/servizi/${this.id}/view`;
        this.router.navigate([url]);
    }

    onWorkflowAction(event: any) {
        this.__resetError();
        this.utils.__confirmCambioStatoServizio(event, this.data, this._changeStatus.bind(this), true);
    }

    _onChangeType(event: any) {
        console.log('_onChangeType', this._formGroup.get('tipo')?.value);
    }

    /** Motivo per cui "Salta collaudo" non e` modificabile (dominio corrente del form). */
    get _motivoSkipCollaudo(): string | null {
        return motivoSkipCollaudoBloccato(this.data, this.selectedDominio !== undefined ? this.selectedDominio : this.data?.dominio);
    }

    _enableDisableSkipCollaudo(dominio: any) {
        const _ctrl = this._formGroup.get('skip_collaudo');
        if (this._isNew && !dominio?.skip_collaudo) {
            _ctrl?.setValue(false);
        }
        if (motivoSkipCollaudoBloccato(this.data, dominio)) { _ctrl?.disable(); } else { _ctrl?.enable(); }
    }

    _onChangeDominio(event: any) {
        this.selectedDominio = event;

        this._enableDisableSkipCollaudo(this.selectedDominio);
        this._setAdesioneDominio(this.selectedDominio);

        // Re-inizializza le dropdown dei referenti filtrate per la nuova organizzazione
        if (this._isNew) {
            this._formGroup.get('referente')?.setValue(null);
            this._formGroup.get('referente_tecnico')?.setValue(null);
            if (this.selectedDominio) {
                this._formGroup.get('referente')?.enable();
                this._formGroup.get('referente_tecnico')?.enable();
            } else {
                this._formGroup.get('referente')?.disable();
                this._formGroup.get('referente_tecnico')?.disable();
            }
            this._initReferentiSelect([]);
            this._initReferentiTecniciSelect([]);
        }
    }

    _changeStatus(event: any, service: any) {
        this._changingStatus = true;
        const _url: string = `${this.model}/${this.id}/stato`;
        const _body: any = {
            stato: event.status.nome
        };
        this.apiService.saveElement(_url, _body).subscribe({
            next: (response: any) => {
                this.data = { ...response };
                this._data = new Servizio({ ...response });
                this._changingStatus = false;
                const _status: string = this.translate.instant('APP.WORKFLOW.STATUS.' + this.data.stato);
                const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusSuccess', {status: _status});
                Tools.showMessage(_msg, 'success', true);
                this._updateData = new Date().getTime().toString();
            },
            error: (error: any) => {
                this._changingStatus = false;
                this._error = true;
                this._errorMsg = Tools.WorkflowErrorMsg(error);
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
                this._fromStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + this.data.stato);
                this._toStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + event.status.nome);
                const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusError', {status: this._toStatus});
                Tools.showMessage(_msg, 'danger', true);
                this._updateData = new Date().getTime().toString();
            },
        });
    }

    _onChangeVisibilita(event: any) {
        const controls: any = this._formGroup.controls;
        controls.classi.reset();

        if (event.target.value === 'riservato') {
            controls.classi.setValidators(Validators.required);
        } else {
            controls.classi.setValue([]);
            controls.classi.clearValidators();
        }
        controls.classi.updateValueAndValidity();

        this.enableDisableControlPackage();
        this.enableDisableControlAdesioneConsentita();
    }

    _onChangeFruizione(event: any) {
        this._isFruizione = event.target.checked;
        if (!this._isFruizione) {
            this._formGroup.get('id_organizzazione_interna')?.setValue(null);
            this._formGroup.get('id_soggetto_erogatore')?.setValue(null);
        }
        this._formGroup.get('id_organizzazione_interna')?.setValidators(this._isFruizione ? [Validators.required] : null);
        this._formGroup.get('id_organizzazione_interna')?.updateValueAndValidity();
        this._formGroup.get('id_soggetto_erogatore')?.setValidators(this._isFruizione ? [Validators.required] : null);
        this._formGroup.get('id_soggetto_erogatore')?.updateValueAndValidity();
    }

    showReferenti: boolean = true;

    _onChangePackage(event: any) {
        const controls: any = this._formGroup.controls;
        if (this._isNew) {
            if (controls.package.value) {
                controls.referente.clearValidators();
                controls.referente.setValue(null);
                controls.referente.updateValueAndValidity();
                this.showReferenti = false;
            } else {
                controls.referente.setValidators(Validators.required);
                controls.referente.updateValueAndValidity();
                this.showReferenti = true;
            }
        }
        this.updateTipiVisibilitaServizio();
        controls.visibilita.setValue(null);
    }

    _onImageLoaded(event: any) {
        if (event) {
            const _split = event.split(',');
            const _type = _split[0].split(';')[0].replace('data:', '');
            const _content = _split[1];

            const _immagine: any = {
                content_type: _type,
                content: _content
            };
            if (!this._isNew) {
                _immagine.tipo_documento = 'nuovo';
            }

            this._formGroup.get('immagine')?.setValue(_immagine);
        } else {
            this._formGroup.get('immagine')?.setValue(null);
        }
    }

    _compareClassiFn(item: any, selected: any) {
        return item.id_classe_utente === selected.id_classe_utente;
    }

    _downloadServizioExport() {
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

    _downloadServizioEstesoExport() {
        this.__resetError();
        this._downloading = true;

        let aux: any;
        const query = { id_servizio: [ this.id ] };
        aux = this.utils._queryToHttpParams(query);

        this.apiService.download(`${this.model}-export`, null, undefined, aux).subscribe({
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

    _joinServizio() {
        this.router.navigate(['adesioni', 'new', 'edit'], { queryParams: { id_servizio: this.id } });
    }

    __resetError() {
        this._error = false;
        this._errorMsg = '';
    }

    _toggleMarkdownPreview() {
        this._showMarkdownPreview = !this._showMarkdownPreview;
    }

    _canJoin() {
        const _usePackage = this.data?.package || false;
        return this.authenticationService.canJoin('servizio', this.data?.stato, _usePackage);
    }

    _canJoinMapper = (): boolean => {
        return this._canJoin();
    }

    _canEditMapper = (): boolean => {
        return this.authenticationService.canEdit('servizio', 'servizio', this.data?.stato, this._grant?.ruoli);
    }

    _isGestoreMapper = (): boolean => {
        return this.authenticationService.isGestore(this._grant?.ruoli);
    }

    /** Visibilita` e "Salta collaudo": visibili a chi puo` creare un servizio, non solo al gestore. */
    _canCreateServizioMapper = (): boolean => {
        return this.authenticationService.canCreateServizio();
    }

    /**
     * Visibilita` del flag "Intermediato" (fruizione). A differenza di
     * `package` (solo gestore), e` visibile anche agli utenti che possono
     * creare servizi per l'organizzazione di sessione: amministratore
     * organizzazione o operatore API di un'organizzazione referente.
     * Il ruolo si valuta sull'organizzazione di contesto (sessione).
     */
    _canSetFruizioneMapper = (): boolean => {
        if (this.authenticationService.isGestore(this._grant?.ruoli)) { return true; }
        const _orgReferente = !!this.authenticationService.getCurrentOrganization()?.referente;
        return _orgReferente && (
            this.authenticationService.isAmministratoreOrganizzazione() ||
            this.authenticationService.isOperatoreApi()
        );
    }

    onActionMonitor(event: any) {
        let url = '';
        switch (event.action) {
            case 'join_service':
                this._joinServizio();
                break;
            case 'download_service':
                this._downloadServizioExport();
                break;
            case 'download_service_extended':
                this._downloadServizioEstesoExport();
                break;
            case 'backview':
                url = `/servizi/${this.data.id_servizio}/view`;
                this.router.navigate([url], { relativeTo: this.route });
                break;
            default:
                url = `/servizi/${this.data.id_servizio}/${event.action}`;
                this.router.navigate([url], { relativeTo: this.route, queryParamsHandling: 'preserve' });
                break;
        }
    }

    _onCloseNotificationBar(event: any) {
        this.router.navigate([this.model, this.id, 'classic']);
    }

    _isGestore() {
        return this.authenticationService.isGestore();
    }

    /** Opzione di visibilita' "componente": solo con i package abilitati, o se il servizio e' gia' un componente. */
    get _componenteSelezionabile(): boolean {
        return this._showPackage || this.data?.visibilita === 'componente';
    }

    get isComponente() {
        return this._formGroup.get('visibilita')?.value === 'componente' || false;
    }

    enableDisableControlPackage() {
        if (this.hasApi || this.hasComponenti) {
            this._formGroup.get('package')?.disable();
        } else {
            if (this.isComponente) {
                this._formGroup.get('package')?.disable();
            } else {
                this._formGroup.get('package')?.enable();
            }
        }
        this._formGroup.get('package')?.updateValueAndValidity();
    }

    enableDisableControlAdesioneConsentita() {
        if (this.isComponente) {
            this._formGroup.get('adesione_disabilitata')?.setValue(false);
            this._formGroup.get('adesione_disabilitata')?.disable();
        } else {
            this._formGroup.get('adesione_disabilitata')?.enable();
        }
        this._formGroup.get('adesione_disabilitata')?.updateValueAndValidity();
        applicaAdesioneDominio(this._formGroup, this._adesioneDominio, false);
    }

    _getLogoMapper = (data: any): string => {
        return data.immagine ? `${this.apiUrl}/servizi/${data.id_servizio}/immagine`: data.imagePlaceHolder || '';
    }

    get hasHelpPackage() {
        return this.hasApi || this.hasComponenti || this.isComponente;
    }

    get helpTooltipPackage() {
        let label: string = '';

        if (this.hasApi) {
            label = 'APP.TOOLTIP.ServiceHasApi';
        } else if (this.hasComponenti) {
            label = 'APP.TOOLTIP.ServiceHasComponents';
        }
        
        if (this.isComponente) {
            label = 'APP.TOOLTIP.ServiceHasVisibilitaComponent';
        }

        return label;
    }

    get helpTooltipAdesioneConsentita() {
        return this.isComponente ? 'APP.TOOLTIP.ServiceHasVisibilitaComponent' : '';
    }

    apiComponentiLoading: boolean = false;
    /** API o componenti caricati: servono a spiegare perche' il servizio non e' eliminabile. */
    _apiComponentiCaricati: boolean = false;
    hasApi: boolean = false;
    hasComponenti: boolean = false;
    packageToolTip: string = '';

    _loadApis() {
        this.hasApi = false;
        this._apiComponentiCaricati = false;
        const reqs: Observable<any>[] = [];
        let aux: any;
        const query: any = { id_servizio: this.id };
        query.ruolo = 'erogato_soggetto_dominio';
        aux = { params: this.utils._queryToHttpParams(query) };
        reqs.push(
        this.apiService.getList('api', aux)
            .pipe(
                catchError((err) => {
                    return of({ content: [] });
                })
            )
        );
        query.ruolo = 'erogato_soggetto_aderente';
        aux = { params: this.utils._queryToHttpParams(query) };
        reqs.push(
        this.apiService.getList('api', aux)
            .pipe(
                catchError((err) => {
                    return of({ content: [] });
                })
            )
        );

        forkJoin(reqs).subscribe({
            next: (results: Array<any>) => {
                const serviceApiDominio = results[0]?.content ?? [];
                const serviceApiAderente = results[1]?.content ?? [];
                this.apiComponentiLoading = false;
                this.hasApi = (serviceApiDominio.length + serviceApiAderente.length) > 0;
                this._apiComponentiCaricati = true;
                this.enableDisableControlPackage();
                this._updateOtherLinks();
            },
            error: (error: any) => {
                console.log('_loadApis error', error);
                this.apiComponentiLoading = false;
                this._updateOtherLinks();
            }
        });
    }

    _loadComponenti() {
        this.hasComponenti = false;
        this._apiComponentiCaricati = false;
        this.apiService.getDetails(this.model, this.id, 'componenti').subscribe({
            next: (response: any) => {
                this.apiComponentiLoading = false;
                this.hasComponenti = response.content.length > 0;
                this._apiComponentiCaricati = true;
                this.enableDisableControlPackage();
                this._updateOtherLinks();
            },
            error: (error: any) => {
                console.log('_loadComponenti error', error);
                this.apiComponentiLoading = false;
                this._updateOtherLinks();
            }
        });
    }
}
