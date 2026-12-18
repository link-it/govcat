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
import { CommonModule, Location } from '@angular/common';
import { ReactiveFormsModule, FormsModule, AbstractControl, FormControl, FormGroup, Validators } from '@angular/forms';
import { Router, ActivatedRoute, RouterModule } from '@angular/router';

import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalService, BsModalRef } from 'ngx-bootstrap/modal';
import { TooltipModule } from 'ngx-bootstrap/tooltip';
import { NgSelectComponent, NgSelectModule } from '@ng-select/ng-select';

import { COMPONENTS_IMPORTS, ConfigService, Tools, EventsManagerService, YesnoDialogBsComponent, MenuAction, EventType } from '@linkit/components';
import { MarkAsteriskDirective } from '@app/directives/mark-asterisk/mark-asterisk.directive';
import { WorkflowComponent } from '@app/components/workflow/workflow.component';
import { ErrorViewComponent } from '@app/components/error-view/error-view.component';
import { NotificationBarComponent } from '../../notifications/notification-bar/notification-bar.component';
import { MonitorDropdwnComponent } from '@app/views/servizi/components/monitor-dropdown/monitor-dropdown.component';

import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService, RUOLI_ORG_REFERENTE } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { Adesione } from './adesione';
import { AdesioneCreate } from './adesioneCreate';
import { AdesioneUpdate, Servizio, Soggetto } from './adesioneUpdate';
import { normalizzaIdLogico, validatoriIdLogico } from '../id-logico';

import { concat, Observable, of, Subject, throwError } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, filter, map, switchMap, tap } from 'rxjs/operators';

declare const saveAs: any;
import moment from 'moment';
import { Utente } from '@app/model/utente';
import { Profilo } from '@app/model/profilo';
import { ServiceBreadcrumbsData } from '@app/views/servizi/route-resolver/service-breadcrumbs.resolver';
import { opzioniSoggettoFruizione, soggettiDominioServizio$, soggettoFruizioneIniziale } from '../soggetto-fruizione';

import { Grant } from '@app/model/grant';

@Component({
  selector: 'app-adesione-details',
  templateUrl: 'adesione-details.component.html',
  styleUrls: ['adesione-details.component.scss'],
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    FormsModule,
    RouterModule,
    TranslateModule,
    ...COMPONENTS_IMPORTS,
    MarkAsteriskDirective,
    WorkflowComponent,
    ErrorViewComponent,
    NotificationBarComponent,
    MonitorDropdwnComponent,
    NgSelectModule,
    TooltipModule
  ]
})
export class AdesioneDetailsComponent implements OnInit, OnChanges, AfterContentChecked {
  static readonly Name = 'AdesioneDetailsComponent';
  readonly model: string = 'adesioni';

  @Input() id: number | null = null;
  @Input() adesione: any = null;
  @Input() config: any = null;

  @Output() close: EventEmitter<any> = new EventEmitter<any>();
  @Output() save: EventEmitter<any> = new EventEmitter<any>();

  @ViewChild('ngSelectOrganizazione', {read: NgSelectComponent}) ngSelectOrganizazione: NgSelectComponent|null = null;

  Tools = Tools;

  dominio: any = null;
  richiedente: any = null;
  anagrafiche: any = null;

  appConfig: any;

  hasTab: boolean = true;
  tabs: any[] = [
    { label: 'Details', icon: 'details', link: 'details', enabled: true }
  ];
  _currentTab: string = 'details';

  _isDetails = true;

  _editable: boolean = true;
  _deleteable: boolean = false;
  _isEdit = false;
  _closeEdit = true;
  _isNew = false;
  _isSelfReferente: boolean = true;
  _formGroup: FormGroup = new FormGroup({});
  _adesione: Adesione = new Adesione({});
  _adesioneCreate: AdesioneCreate = new AdesioneCreate({});
  _adesioneUpdate: AdesioneUpdate = new AdesioneUpdate({});

  serviceProviders: any = null;

  _spin: boolean = false;
  _downloading: boolean = true;
  _changingStatus: boolean = false;
  desktop: boolean = false;

  _useRoute: boolean = true;

  breadcrumbs: any[] = [
    { label: 'APP.TITLE.Subscriptions', url: '', type: 'title', iconBs: 'display' },
    { label: '...', url: '', type: 'title' }
  ];

  _error: boolean = false;
  _errorMsg: string = '';
  _errors: any[] = [];
  _fromStatus: string = '';
  _toStatus: string = '';

  _modalConfirmRef!: BsModalRef;

  apiUrl: string = '';
  _subscriptionPlaceHolder: string = './assets/images/logo-placeholder.png';
  _organizationLogoPlaceholder: string = './assets/images/organization-placeholder.png';
  _subscriptionLogoPlaceholder: string = './assets/images/subscription-placeholder.png';

  _organizations: any[] = [];
  // _subscriptions: any[] = [];
  _selectedSubscription: any = null;

  servizi$!: Observable<any[]>;
  serviziInput$ = new Subject<string>();
  serviziLoading: boolean = false;
  selectedServizio: any;

  soggetti$!: Observable<any[]>;
  soggettiInput$ = new Subject<string>();
  soggettiLoading: boolean = false;
  selectedSoggetto: any;

  organizzazioni$!: Observable<any[]>;
  organizzazioniInput$ = new Subject<string>();
  organizzazioniLoading: boolean = false;
  selectedOrganizzazione: any;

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

  _profilo: Profilo|null = null;
  _orgAppartenenzaUtente: any = null;

  _isBozza: boolean = false;

  _grant: Grant | null = null;
  _updateMapper: string = '';
    
  _disabled_id_soggetto: any = null;

  _id_servizio: any = null;
  _servizio: any = null;
  _isWeb: boolean = false;
  
  _hideSoggettoDropdown: boolean = true;
  _hideSoggettoInfo: boolean = true;
  _elencoSoggetti: any[] = [];

  _scelta_libera_organizzazione: boolean = false;

  _notification: any = null;
  _notificationId: string = '';
  _notificationMessageId: string = '';
  
  _otherActions: MenuAction[] = [
    new MenuAction({
      type: 'menu',
      title: 'APP.ADESIONI.LABEL.DownloadScheda',
      icon: 'download',
      subTitle: '',
      action: 'download_scheda',
      enabled: true
    }),
    new MenuAction({
      type: 'divider',
      title: '',
      enabled: true
    })
  ];

  _serviceBreadcrumbs: ServiceBreadcrumbsData|null = null;

  _fromDashboard: boolean = false;
  _dashboardSection: string = '';

  debugMandatoryFields: boolean = false;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly translate: TranslateService,
    private readonly modalService: BsModalService,
    private readonly configService: ConfigService,
    public tools: Tools,
    public eventsManagerService: EventsManagerService,
    public apiService: OpenAPIService,
    public utils: UtilService,
    public authenticationService: AuthenticationService,
    private readonly location: Location
  ) {
    this.route.data.subscribe((data) => {
      if (!data.serviceBreadcrumbs) return;
      this._serviceBreadcrumbs = data.serviceBreadcrumbs;

      this._isWeb = true;
      this._servizio = this._serviceBreadcrumbs?.service;
      this._id_servizio = this._serviceBreadcrumbs?.service.id_servizio;
      this._adesioneCreate.id_servizio = this._id_servizio;
      this._loadServizio(this._id_servizio, true);

      this._initBreadcrumb();
    });

    this.appConfig = this.configService.getConfiguration();
    this.apiUrl = this.appConfig.AppConfig.GOVAPI.HOST;
  }

  ngOnInit() {
    localStorage.setItem('ADESIONI_VIEW', 'FALSE');

    this._scelta_libera_organizzazione = this.generalConfig?.adesione.scelta_libera_organizzazione || false;

    this.route.params.subscribe(params => {
      if (params['id'] && params['id'] !== 'new') {
        this.id = params['id'];
        this._isDetails = true;
        this.configService.getConfig(this.model).subscribe(
          (config: any) => {
            this.config = config;
            this._singleColumn = config.editSingleColumn || false;
            this._loadAll();
          }
        );

      } else {
        this._initBreadcrumb();
        
        this.configService.getConfig(this.model).subscribe(
          (config: any) => {
            this.config = config;
            this._isNew = true;
            this._singleColumn = config.editSingleColumn || false;
            this._initForm({ ...this._adesioneCreate });
            this._initSoggettiSelect([]);
            this._initOrganizzazioniSelect([]);
            this._initReferentiSelect([]);
            if (!this._id_servizio) {
              this._initServiziSelect([])
            }
            this._initReferentiTecniciSelect([]);
            setTimeout(() => {
              this._onChangeServizio(this._servizio);
            }, 900);

            this._loadProfilo();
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

      if (val.id_servizio) {
        this._id_servizio = val.id_servizio;
        this._adesioneCreate.id_servizio = this._id_servizio;
        this._isWeb = val.web || false;
        this._loadServizio(this._id_servizio);
      }
    });

    this.eventsManagerService.on(EventType.PROFILE_UPDATE, (action: any) => {
      this.generalConfig = Tools.Configurazione || null;
      this._scelta_libera_organizzazione = this.generalConfig?.adesione.scelta_libera_organizzazione || false;
      this._initForm(this._adesioneCreate);
      console.log('Configurazione Remota', Tools.Configurazione);
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes.id) {
      this.id = changes.id.currentValue;
      this._loadAll();
    }
    if (changes.subscription) {
      const subscription = changes.subscription.currentValue;
      this.adesione = subscription.source;
      this.id = this.adesione.id;
    }
  }

  ngAfterContentChecked(): void {
    this.desktop = (window.innerWidth >= 992);
  }

  public onActionMonitor(event: any) {
    if(event.action == 'backview') {
      this.router.navigate(['/adesioni'], { relativeTo: this.route });
    }
    if(event.action == 'download_scheda') {
      this._downloadSchedaAdesione();
    }
    if(event.action == 'comunicazioni') {
      this.router.navigate(['comunicazioni'], { relativeTo: this.route });
    }
  }

  _loadAll() {
    this._loadAdesione();
  }

  _loadServizio(id: string | null, disable = false) {
    this.apiService.getDetails('servizi', id).subscribe((serv) => {
      this._servizio = serv;

      this._initServiziSelect([{'id_servizio': serv.id_servizio, 'nome': serv.nome, 'versione': serv.versione}]);

      if (disable) { this._formGroup.get('id_servizio')?.disable(); }
      this._formGroup.get('id_logico')?.setValidators(validatoriIdLogico(!!this._servizio.multi_adesione));
      this._formGroup.get('id_logico')?.updateValueAndValidity();

      this._showMandatoryFields(this._formGroup.controls);
    });
  }

  _hasControlError(name: string) {
    return !!(this.f[name]?.errors && this.f[name]?.touched);
  }

  _isVisibilita(type: string) {
    return (this.f['visibilita']?.value === type);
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
          case 'id_servizio':
            value = data[key] ? data[key] : null;
            if (this._isWeb) {
              _group[key] = new FormControl({ value: value, disabled: true }, [Validators.required]);
            } else {
              _group[key] = new FormControl(value, [Validators.required]);
            }
            break;
          case 'referente':{
            value = data[key] ? data[key] : null;
            const _referente_obbligatorio = this.generalConfig?.adesione.referente_obbligatorio || false;
            _group[key] = new FormControl(value, (this._isNew &&_referente_obbligatorio) ? [Validators.required] : []);
            break;
          }
          case 'servizio_nome':
          case 'soggetto_nome':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl({ value: value, disabled: true }, []);
            break;
          case 'id_organizzazione':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl({ value: value, disabled: !!value }, [Validators.required]);
            break;
          case 'data_creazione':
          case 'data_ultimo_aggiornamento':{
            const _now = moment().format('DD-MM-YYYY HH:mm:ss');
            value = data[key] ? moment(data[key]).format('DD-MM-YYYY HH:mm:ss') : _now;
            _group[key] = new FormControl({ value: value, disabled: true }, []);
            break;
          }
          case 'id_logico':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, validatoriIdLogico(this._servizio ? !!this._servizio.multi_adesione : true));
            break;
          case 'id_soggetto':
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, [Validators.required]);
            break;
          case 'referente_tecnico':
          default:
            value = data[key] ? data[key] : null;
            _group[key] = new FormControl(value, []);
            break;
        }
      });

      this._formGroup = new FormGroup(_group);

      this.updateIdLogico(this._servizio);

      this._showMandatoryFields(data);
    }
  }

  _showMandatoryFields(data: any) {
    if (this.debugMandatoryFields) {
      console.group('_showMandatoryFields');
      Object.keys(data).forEach((key) => {
        const ctrl = this._formGroup.controls[key];
        if (ctrl.hasValidator(Validators.required)) {
          console.log(`${key}: value=${JSON.stringify(ctrl.value)}, disabled=${ctrl.disabled}, invalid=${ctrl.invalid}, status=${ctrl.status}`);
        }
      });
      console.log(`FORM valid=${this._formGroup.valid}, invalid=${this._formGroup.invalid}, status=${this._formGroup.status}`);
      console.groupEnd();
    }
  }

  _prepareBodySaveAdesione(body: any) {
    if (this._isWeb) {
      body.id_servizio = this._id_servizio;
    }

    const _newBody: any = {
      id_soggetto: body.id_soggetto || this._disabled_id_soggetto,
      id_servizio: body.id_servizio,
      id_logico: normalizzaIdLogico(body.id_logico),
    };

    _newBody.referenti = [];

    if (this._isSelfReferente) {
      const currentUser = this.authenticationService.getUser();
      if (currentUser?.id_utente) {
        _newBody.referenti.push({ id_utente: currentUser.id_utente, tipo: 'referente' });
      }
    } else if (body.referente) {
      _newBody.referenti.push({ id_utente: body.referente, tipo: 'referente' });
    }

    if (body.referente_tecnico) {
      _newBody.referenti.push({ id_utente: body.referente_tecnico, tipo: 'referente_tecnico' });
    }

    if (_newBody.referenti.length === 0) {
      _newBody.referenti = null;
    }

    this._removeNullProperties(_newBody);

    return _newBody;
  }

  _prepareBodyUpdateAdesione(body: any) {
    const _newBody: any = {
      identificativo: {
        id_logico: normalizzaIdLogico(body.id_logico),
        id_soggetto: body.id_soggetto || this._disabled_id_soggetto,
        id_servizio: body.id_servizio || null,
      },
      stato: body.stato
    };

    if(this._id_servizio){
      _newBody.identificativo.id_servizio = this._id_servizio;
    }

    this._removeNullProperties(_newBody.identificativo);
    return _newBody;
  }

  _onServiceLoaded(event: any, field: string) {
    this._selectedSubscription = event.target.subscriptions[0];
  }

  __onSave(body: any) {
    this._error = false;
    
    const _body = this._prepareBodySaveAdesione(body);

    this._spin = true;

    this.apiService.saveElement(this.model, _body).subscribe({
      next: (response: any) => {
        this.id = response.id_adesione;
        this.adesione = response;
        this._adesione = new Adesione({ ...response });

        this._isEdit = false;
        this._isNew = false;
        this._initBreadcrumb();
        
        this._initServiziSelect([]);
        this._initSoggettiSelect([]);
        this._initOrganizzazioniSelect([]);
        this._initReferentiSelect([]);
        this._initReferentiTecniciSelect([]);
        this.router.navigate([this.id], { replaceUrl: true, relativeTo: this.route.parent });
        this._spin = false;
      },
      error: (error: any) => {
        this._error = true;
        this._errorMsg = this.utils.GetErrorMsg(error);
        this._spin = false;
      }
    });
  }
  __onUpdate(id: string, body: any) {
    this._error = false;
    
    const _body = this._prepareBodyUpdateAdesione(body);

    this._spin = true;
    if (_body) {
      this.apiService.putElement(this.model, id, _body).subscribe({
        next: (response: any) => {
          this._isEdit = !this._closeEdit;
          this.adesione = response;
          this._adesione = new Adesione({ ...response });
          this.id = this.adesione.id_adesione;
          this._spin = false;
          this.save.emit({ id: this.id, payment: response, update: true });
        },
        error: (error: any) => {
          this._error = true;
          this._errorMsg = this.utils.GetErrorMsg(error);
          this._spin = false;
        }
      });
    } else {
      console.log('No difference');
    }
  }

  _onSubmit(form: any, close: boolean = true) {
    if (this._isEdit && this._formGroup.valid) {
      this._closeEdit = close;
      if (this._isNew) {
        this.__onSave(form);
      } else { 
        this.__onUpdate(this.adesione.id_adesione, form);
      }
    }
  }

  _deleteService() {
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
          this.apiService.deleteElement(this.model, this.adesione.id).subscribe({
            next: (response) => {
              this.save.emit({ id: this.id, subscription: response, update: false });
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

  getServizi(term: string | null = null): Observable<any> {
    const _options: any = { params: { q: term, 'adesione_consentita': true } };
    return this.apiService.getList('servizi', _options)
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
        if (resp?.Error) {
          throwError(() => resp.Error);
        } else {
          return resp?.content || [];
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

  getDomini(term: string | null = null): Observable<any> {
    // Issue 340: GET /domini e` paginato (size default 20). Senza `size` la
    // ricerca mostrerebbe solo i primi 20 domini: richiediamo una pagina capiente.
    const _options: any = { params: { q: term, size: 1000 } };
    return this.apiService.getList('domini', _options)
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

  getUtenti(term: string | null = null, org: string | null = null, stato: string = 'abilitato', ruoliOrganizzazione: string[] = []): Observable<any> {
    const _options: any = { params: { q: term } };
    if (org) {
      _options.params.id_organizzazione = org;
      // Issue #284: `ruolo_organizzazione` solo con id_organizzazione (vincolo BE).
      if (ruoliOrganizzazione?.length) { _options.params.ruolo_organizzazione = ruoliOrganizzazione; }
    }
    if (stato) { _options.params.stato = stato; }

    return this.apiService.getList('utenti', _options)
      .pipe(
        map(resp => {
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

  /** Quando valorizzato, l'organizzazione e` bloccata sul contesto
   * di sessione e nel template si rende un input testuale read-only
   * al posto del ng-select (evita problemi di bind ng-select +
   * patchValue + disabled durante creazione adesione). */
  _lockedOrgNome: string = '';

  _loadProfilo(spin: boolean = true) {
    this._profilo = this.authenticationService.getCurrentSession();
    console.log('_loadProfilo', this._profilo);
    const _ruolo: string | null = this._profilo?.utente.ruolo || null;
    const currentOrg: any = this.authenticationService.getCurrentOrganization();
    const currentOrgId = currentOrg?.id_organizzazione;

    if (this._scelta_libera_organizzazione || _ruolo == 'gestore' || !currentOrgId) {
      this._lockedOrgNome = '';
      // Quando esiste un'organizzazione di contesto (anche con
      // scelta libera o gestore), seediamo la lista del ng-select
      // con quell'item: senza seed la lista resta vuota finche`
      // l'utente non digita un termine di ricerca, e il valore
      // pre-impostato dal contesto non viene reso a video
      // (ng-select non trova il match per `bindValue` nell'array
      // iniziale vuoto). Lasciamo il control abilitato/editabile.
      const seed = (currentOrg && currentOrgId)
        ? [{ id_organizzazione: currentOrgId, nome: currentOrg.nome }]
        : [];
      this._initOrganizzazioniSelect(seed);
      if (currentOrgId) {
        this._formGroup.patchValue({ id_organizzazione: currentOrgId });
        this._checkSoggetto(currentOrgId);
      }
      return;
    }

    // Auto-select immediato dal contesto di sessione (no API):
    // settiamo il control + disabilitiamo + flag per rendering
    // template come input testo read-only.
    this._lockedOrgNome = currentOrg.nome || '';
    this._formGroup.patchValue({ id_organizzazione: currentOrgId });
    this._formGroup.get('id_organizzazione')?.disable();
    this._checkSoggetto(currentOrgId);
  }

  _loadAdesione(spin: boolean = true) {
    if (this.id) {
      this._spin = spin;
      if(spin) { this.adesione = null; }

      this.apiService.getDetails(this.model, this.id, 'grant').subscribe({
        next: (grant: any) => {
          this._grant = grant;
          console.log('grant', this._grant);
          this.apiService.getDetails(this.model, this.id).subscribe({
            next: (response: any) => {
              this.adesione = response;
              
              this._isBozza = (this.adesione.stato == 'bozza');

              this._adesione = new Adesione({ ...response });

              this._adesione.id_logico = response.id_logico;

              this._adesione.servizio = response.servizio.servizio;
              this._adesione.id_servizio = response.servizio.id_servizio;
              this._adesione.servizio_nome = response.servizio.nome;

              this._adesione.soggetto = response.soggetto.soggetto;
              this._adesione.id_soggetto = response.soggetto.id_soggetto;
              this._adesione.soggetto_nome = response.soggetto.nome;

              this._adesione.organizzazione = response.soggetto.organizzazione;
              this._adesione.id_organizzazione = response.soggetto.organizzazione.id_organizzazione;
              this._adesione.organizzazione_nome = response.soggetto.organizzazione.nome;

              this._initForm({ ...this._adesione });

              // Non più necessaria con soggetto di default
              this.getSoggetti().subscribe({
                next: (result) => {
                  this._elencoSoggetti = [...result];

                  if (result.length == 1) {
                    this._hideSoggettoDropdown = true;
                    this._hideSoggettoInfo = true;
                  } else {
                    this._hideSoggettoDropdown = false;
                    this._hideSoggettoInfo = false;
                    this._elencoSoggetti = [...result];
                    this._formGroup.controls.id_soggetto.patchValue(this.adesione.soggetto.id_soggetto)
                    this._formGroup.controls.id_soggetto.updateValueAndValidity()
                    this._formGroup.updateValueAndValidity();
                  }
                },
                error: (error: any) => {
                  Tools.OnError(error);
                  this._spin = false;
                }
              });

              this._spin = false;

              this._loadServizio(this._adesione.id_servizio);

              this._initBreadcrumb();
              this._updateOtherActions();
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

  _updateOtherActions() {
    const _canJoin = this.authenticationService.canJoin('adesione', this.adesione?.stato);

    const _otherActions = this._otherActions.map((item: any) => {
      let _enabled = true;
      switch (item.action) {
        case 'download_scheda':
          _enabled = _canJoin;
          break;
        default:
          if (item.type === 'divider') {
            _enabled = _canJoin;
          }
      }
      return { ...item, enabled: _enabled };
    });
    this._otherActions = Object.assign([], _otherActions);
  }

  _loadOrganizzazione(id: string) {
    const _options: any = { params: { id_organizzazione: `${id}` } };
    this.apiService.getList('soggetti', _options).subscribe({
      next: (response: any) => {
          // Guard: la lista soggetti per l'organizzazione di sessione
          // puo` essere vuota (utente abilitato all'org senza soggetti
          // associati). In quel caso lasciamo il select libero invece
          // di crashare sull'accesso a `[0].organizzazione`.
          const soggetto = response?.content?.[0];
          const org = soggetto?.organizzazione;
          if (!org?.id_organizzazione) {
            this._initOrganizzazioniSelect([]);
            return;
          }
          this._orgAppartenenzaUtente = soggetto;
          const aux: any = {
            id_organizzazione: org.id_organizzazione,
            nome: org.nome,
          }

          // Race-condition guard: se `_onChangeServizio` ha gia` forzato
          // l'organizzazione (es. servizio con dominio esterno) il control
          // e` `disabled`. In quel caso non sovrascriviamo: il vincolo
          // del servizio prevale sull'auto-select dell'utente.
          const orgCtrl = this._formGroup.get('id_organizzazione');
          if (orgCtrl?.disabled && orgCtrl.value && orgCtrl.value !== org.id_organizzazione) {
            return;
          }

          this.ngSelectOrganizazione?.handleClearClick();
          orgCtrl?.disable();
          this._initOrganizzazioniSelect([aux]);

          setTimeout(() => {
            this._formGroup.patchValue({id_organizzazione: org.id_organizzazione});
            this._checkSoggetto(this._orgAppartenenzaUtente);
          }, 10);
        },
        error: (error: any) => {
          Tools.OnError(error);
        }
    });
  }

  updateIdLogico(servizio: any) {
    if (this._servizio) {
      this._formGroup.get('id_logico')?.setValidators(validatoriIdLogico(!!this._servizio.multi_adesione));
      this._formGroup.get('id_logico')?.updateValueAndValidity();
    }
  }

  _initServiziSelect(defaultValue: any[] = []) {
    this.servizi$ = concat(
      of(defaultValue),
      this.serviziInput$.pipe(
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.serviziLoading = true),
        switchMap((term: any) => {
          return this.getServizi(term).pipe(
            catchError(() => of([])),
            tap(() => this.serviziLoading = false)
          )
        })
      )
    );
  }

  _initSoggettiSelect(defaultValue: any[] = []) {
    this.soggetti$ = concat(
      of(defaultValue),
      this.soggettiInput$.pipe(
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.soggettiLoading = true),
        switchMap((term: any) => {
          return this.getSoggetti(term).pipe(
            catchError(() => of([])),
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
            catchError(() => of([])),
            tap(() => this.organizzazioniLoading = false)
          )
        })
      )
    );
  }

  _initReferentiSelect(defaultValue: any[] = []) {
    
    this.referenti$ = concat(
      of(defaultValue),
      this.referentiInput$.pipe(
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.referentiLoading = true),
        switchMap((term: any) => {
          return this.getUtenti(term, this._formGroup.controls.id_organizzazione.value, 'abilitato', RUOLI_ORG_REFERENTE).pipe(
            catchError(() => of([])),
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
        filter(res => {
          return res !== null && res.length >= this.minLengthTerm
        }),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => this.referentiTecniciLoading = true),
        switchMap((term: any) => {
          return this.getUtenti(term, this._formGroup.controls.id_organizzazione.value, 'abilitato', RUOLI_ORG_REFERENTE).pipe(
            catchError(() => of([])),
            tap(() => this.referentiTecniciLoading = false)
          )
        })
      )
    );
  }

  _initBreadcrumb() {
    const _organizzazione: string = this.adesione ? this.adesione.soggetto.organizzazione.nome : null;
    const _servizio: string = this.adesione ? this.adesione.servizio.nome : null;
    const _versione: string = this.adesione ? this.adesione.servizio.versione : null;

    let title = this.adesione ? `${_organizzazione} - ${_servizio} v. ${_versione}` : this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New');
    let baseUrl = `/${this.model}`;

    if (this._serviceBreadcrumbs) {
      title = this.id ? _organizzazione : title;
      baseUrl = `/servizi/${this._serviceBreadcrumbs.service.id_servizio}/${this.model}`;
    }

    if (this.adesione?.id_logico) {
      title = `${title} (${this.adesione.id_logico})`;
    }

    const _dashboardParams = this._dashboardSection ? { section: this._dashboardSection } : null;
    if (this._fromDashboard && !this._serviceBreadcrumbs) {
      this.breadcrumbs = [
        { label: 'APP.TITLE.Dashboard', url: '/dashboard', type: 'link', iconBs: 'speedometer2', params: _dashboardParams },
        { label: title, url: ``, type: 'link' }
      ];
    } else {
      this.breadcrumbs = [
        { label: 'APP.TITLE.Subscriptions', url: `${baseUrl}/`, type: 'link', iconBs: 'display' },
        { label: title, url: ``, type: 'link' }
      ];

      if(this._serviceBreadcrumbs){
        this.breadcrumbs.unshift(...this._serviceBreadcrumbs.breadcrumbs);
      }
    }
  }

  _clickTab(tab: string) {
    this._currentTab = tab;
  }

  _dummyAction(event: any, param: any) {
    console.log(event, param);
  }

  _editAdesione() {
    
    this._isBozza = (this.adesione.stato == 'bozza');

    this._adesioneUpdate.id_logico = this.adesione.id_logico;
    this._adesioneUpdate.stato = this.adesione.stato;
    this._adesioneUpdate.servizio = this.adesione.servizio;
    this._adesioneUpdate.organizzazione = this.adesione.soggetto.organizzazione;
    this._adesioneUpdate.soggetto = this.adesione.soggetto;
    this._adesioneUpdate.id_servizio = this.adesione.servizio.id_servizio;
    this._adesioneUpdate.id_organizzazione = this.adesione.soggetto.organizzazione.id_organizzazione;
    this._adesioneUpdate.id_soggetto = this.adesione.soggetto.id_soggetto;

    this._initForm({ ...this._adesioneUpdate });
    this._initServiziSelect([this._adesioneUpdate.servizio]);
    this._initSoggettiSelect([this._adesioneUpdate.soggetto]);
    this._initOrganizzazioniSelect([this._adesioneUpdate.organizzazione]);

    this._isEdit = true;
    this._error = false;
  }

  _checkSoggetto(event: any) {
    if(event) {
      this.selectedOrganizzazione = event;
      this.getSoggetti().subscribe({
        next: (result) => {
          const controls = this._formGroup.controls;
          const _abilitaSelezioneSoggetto = this.generalConfig?.adesione?.abilita_selezione_soggetto ?? false;
          const _orgObj = this.selectedOrganizzazione?.organizzazione || this.selectedOrganizzazione;

          if (this._servizio?.fruizione) {
            // Servizio intermediato: soggetto = attuale dell'adesione o default del dominio, bloccato
            // e select nascosta; solo il gestore sceglie fra i soggetti del dominio.
            const _soggReferenteDominio = soggettoFruizioneIniziale(this._servizio, this.adesione?.soggetto);
            if (_soggReferenteDominio?.id_soggetto) {
              this._initSoggettiSelect([_soggReferenteDominio]);
              controls.id_soggetto.patchValue(_soggReferenteDominio.id_soggetto);
              controls.soggetto_nome.patchValue(_soggReferenteDominio.nome);
            } else {
              controls.id_soggetto.patchValue(null);
              controls.soggetto_nome.patchValue(null);
            }
            controls.referente.enable();
            controls.id_soggetto.disable();
            controls.id_soggetto.updateValueAndValidity();
            controls.soggetto_nome.updateValueAndValidity();
            this._disabled_id_soggetto = _soggReferenteDominio?.id_soggetto ?? null;
            this._hideSoggettoDropdown = true;
            this._abilitaSceltaSoggettoFruizione(this.adesione?.soggetto);
          } else if (result.length === 1) {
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
            controls.soggetto_nome.patchValue(aux.nome);
            controls.id_soggetto.disable();
            controls.referente.enable();
            this._disabled_id_soggetto = aux.id_soggetto;
          } else {

            this._elencoSoggetti = [...result];

            // Non intermediato con soggetti multipli: select selezionabile solo se
            // `abilita_selezione_soggetto`; comunque preselezionato il soggetto_default.
            this._hideSoggettoDropdown = !(_abilitaSelezioneSoggetto && result.length > 1);

            const _soggettoDefaultPresente = result.some((sog: any) => sog.id_soggetto === _orgObj?.soggetto_default?.id_soggetto);
            if (_soggettoDefaultPresente) {
              controls.id_soggetto.patchValue(_orgObj.soggetto_default.id_soggetto);
              controls.soggetto_nome.patchValue(_orgObj.soggetto_default.nome);
            } else {
              controls.id_soggetto.patchValue(null);
              controls.soggetto_nome.patchValue(null);
            }
            controls.id_soggetto.updateValueAndValidity();
            controls.soggetto_nome.updateValueAndValidity();
            controls.referente.enable();
            controls.id_soggetto.enable();
            controls.referente.updateValueAndValidity();
            controls.id_soggetto.updateValueAndValidity();
            this._disabled_id_soggetto = null;
          }

          this._initReferentiSelect([]);
          controls.referente.patchValue(null);

          this._formGroup.updateValueAndValidity();
          this._showMandatoryFields(this._formGroup.controls);
        },
        error: (err) => console.log(err)
      });
      
    } else {

      const controls = this._formGroup.controls;
      controls.id_soggetto.setValue(null);
      controls.referente.patchValue(null);
      this._initSoggettiSelect([]);
      this._initReferentiSelect([]);
      this._formGroup.updateValueAndValidity();

      this._elencoSoggetti = [];
      this._hideSoggettoDropdown = true;
    }
  }

  _onChangeSoggetto(event: any) {
    console.log('_onChangeSoggetto', event)
  }

  /** Fruizione: il gestore sceglie il soggetto aderente fra quelli del dominio, se più di uno. */
  _abilitaSceltaSoggettoFruizione(attuale: any | null) {
    const _servizio = this._servizio;
    if (!_servizio?.fruizione || !this.authenticationService.isGestore(this._grant?.ruoli)) { return; }
    soggettiDominioServizio$(this.apiService, _servizio.id_servizio).subscribe((list: any[]) => {
      const _opzioni = opzioniSoggettoFruizione(list, attuale);
      if (this._servizio !== _servizio || _opzioni.length <= 1) { return; }
      this._elencoSoggetti = _opzioni;
      this._hideSoggettoDropdown = false;
      this._formGroup.controls.id_soggetto.enable();
      this._disabled_id_soggetto = null;
      this._formGroup.updateValueAndValidity();
    });
  }

  async _onChangeServizio(servizio?: Servizio) {
    this._servizio = servizio;

    this.updateIdLogico(this._servizio);

    // L'organizzazione dell'adesione (fruitore) e` SEMPRE quella di sessione
    // (impostata da `_loadProfilo`) o scelta dall'utente: non viene mai
    // derivata dal dominio/erogatore del servizio.
    if (servizio && await this.isCurrentUserReferenteServizio(servizio)){
      this._formGroup.get('id_organizzazione')?.enable();
      // Se l'organizzazione è già valorizzata (da _loadProfilo), non resettare
      if (!this._formGroup.get('id_organizzazione')?.value) {
        this._initOrganizzazioniSelect([]);
      }
    } else {
      const currentOrgId = this.authenticationService.getCurrentOrganization()?.id_organizzazione;
      if (currentOrgId) {
        this._loadOrganizzazione(currentOrgId);
      }
    }

    this._showMandatoryFields(this._formGroup.controls);
  }

  _onChangeIdLogico(event: any) {
    this._showMandatoryFields(this._formGroup.controls);
  }

  _checkOrganizzazione(event: any) {
    const controls = this._formGroup.controls;
    if (event) {
      controls.id_organizzazione.enable();
      controls.id_organizzazione.updateValueAndValidity();
    } else {
      controls.id_organizzazione.patchValue(null);
      controls.id_soggetto.patchValue(null);
    }
    this._formGroup.updateValueAndValidity();
  }

  _onClose() {
    this.close.emit({ id: this.id, subscription: this._adesione });
  }

  _onSave() {
    this.save.emit({ id: this.id, subscription: this._adesione });
  }

  _onCancelEdit() {
    this._isEdit = false;
    this._error = false;
    this._errorMsg = '';
    if (this._isNew) {
      if (this._useRoute) {
        this.location.back();
      } else {
        this.close.emit({ id: this.id, subscription: null });
      }
    } else {
      this._adesione = new Adesione({ ...this.adesione });
    }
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

  onWorkflowAction(event: any) {
    this.utils.__confirmCambioStatoServizio(event, this.adesione, this._changeStatus.bind(this));
  }

  _changeStatus(event: any, service: any) {
    this._changingStatus = true;
    const _url: string = `${this.model}/${this.id}/stato`;
    const _body: any = {
      stato: event.status.nome
    };
    this.apiService.saveElement(_url, _body).subscribe({
      next: (response: any) => {
        this.adesione = response;
        this._adesione = new Adesione({ ...response });
        
        this._adesione.servizio_nome = response.servizio.nome;
        this._adesione.soggetto_nome = response.soggetto.nome;

        this._changingStatus = false;
        const _status: string = this.translate.instant('APP.WORKFLOW.STATUS.' + this.adesione.stato);
        const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusSuccess', {status: _status});
        Tools.showMessage(_msg, 'success', true);
        this._updateMapper = Date.now().toString();
      },
      error: (error: any) => {
        this._changingStatus = false;
        this._error = true;
        this._errorMsg = Tools.WorkflowErrorMsg(error);
        this._errors = Tools.filtraErroriComplessi(error.error?.errori);
        this._fromStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + this.adesione.stato);
        this._toStatus = this.translate.instant('APP.WORKFLOW.STATUS.' + event.status.nome);
        const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusError', {status: this._toStatus});
        Tools.showMessage(_msg, 'danger', true);
        this._updateMapper = Date.now().toString();
      },
    });
  }

  _downloadSchedaAdesione() {
    if (this.id) {
      this._downloading = true;

      const _partial = `export`;
      this.apiService.download(this.model, this.id, _partial).subscribe({
        next: (response: any) => {
          let name: string = `SchedaAdesione.pdf`;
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
  }

  _removeNullProperties(obj: any) {
    Object.keys(obj).forEach((k: string) => {
        if (obj[k] == null) {
          delete obj[k];
        }
      })
  }

  _canDownloadSchedaAdesioneMapper = (): boolean => {
    return this.authenticationService.canDownloadSchedaAdesione(this.adesione?.stato);
  }

  _canEditMapper = (): boolean => {
    return this.authenticationService.canEdit('adesione', 'adesione', this.adesione?.stato, this._grant?.ruoli);
  }

  _isGestoreMapper = (): boolean => {
    return this.authenticationService.isGestore(this._grant?.ruoli);
  }

  /**
   * Apre la conferma di eliminazione e, su yes, chiama
   * `DELETE /adesioni/{id_adesione}` poi naviga alla lista.
   * Visibile solo al gestore (Issue #212).
   */
  _confirmDeleteAdesione(): void {
    const initialState = {
      title: this.translate.instant('APP.TITLE.Attention'),
      messages: [ this.translate.instant('APP.MESSAGE.AreYouSure') ],
      cancelText: this.translate.instant('APP.BUTTON.Cancel'),
      confirmText: this.translate.instant('APP.BUTTON.Confirm'),
      confirmColor: 'danger'
    };
    this._modalConfirmRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState
    });
    this._modalConfirmRef.content.onClose.subscribe((response: any) => {
      if (!response) { return; }
      this.apiService.deleteElement(this.model, this.adesione.id_adesione).subscribe({
        next: () => {
          // Ripristina il contesto di navigazione: se l'utente
          // e` arrivato dalla lista adesioni di un servizio, torna
          // a quella; altrimenti alla lista globale.
          const target = this._serviceBreadcrumbs
            ? ['/servizi', this._serviceBreadcrumbs.service.id_servizio, this.model]
            : [this.model];
          this.router.navigate(target);
        },
        error: (error) => {
          this._error = true;
          this._errorMsg = this.utils.GetErrorMsg(error);
        }
      });
    });
  }

  private async isCurrentUserReferenteServizio(servizio: Servizio){
    const referenti = await this.getReferentiServizio(servizio);
    return referenti.some(referente => referente.utente.id_utente === this._profilo?.utente.id_utente);
  }

  private async getReferentiServizio(servizio: Servizio):Promise<{utente: Utente, tipo: string}[]>{
    const result = await this.apiService.getList(`servizi/${servizio.id_servizio}/referenti`, {params: {tipo_referente: 'referente'}}).toPromise()
    return result?.content || [];
  }

  _onCloseNotificationBar(event: any) {
    this.router.navigate([this.model, this.id]);
  }
}
