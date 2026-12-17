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
import { Component, ElementRef, OnInit, ViewChild } from '@angular/core';
import { CommonModule, Location } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';

import { TranslateModule, TranslateService } from '@ngx-translate/core';

import { COMPONENTS_IMPORTS, ConfigService, Tools, MenuAction } from '@linkit/components';
import { ScrollComponent } from '@app/components/scroll/scroll.component';
import { MonitorDropdwnComponent } from '@app/views/servizi/components/monitor-dropdown/monitor-dropdown.component';
import {
  HeroImageComponent,
  StatoChipComponent,
  RefsComponent,
  EnvToggleComponent,
  ActionBannerComponent,
  EnvValue,
  LnkRefItem,
  tagForRuolo,
  humanizeRuolo,
} from '@app/components/vetrina';

import { AuthenticationService } from '@app/services/authentication.service';
import { NavigationService } from '@app/services/navigation.service';
import { OpenAPIService } from '@app/services/openAPI.service';
import { ServiceBreadcrumbsData } from '@app/views/servizi/route-resolver/service-breadcrumbs.resolver';

import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { servizioNonAccessibile } from '@app/views/servizi/servizio-accessibile';
import { ComponentAuthTypeEnum } from '@app/model/componentAuthTypeEnum';
import { Grant } from '@app/model/grant';
import { SEGMENTO_REGISTRO } from '@app/views/registro-operazioni/registro-operazioni';
import { configuraAdesioneVisibile } from '../configura-adesione';

import * as _ from 'lodash';
declare const saveAs: any;

export interface Organization {
  id_organizzazione: string;
  nome: string;
  descrizione: string;
  codice_ente: string;
  codice_fiscale_soggetto: string;
  id_tipo_utente: string;
  referente: boolean;
  aderente: boolean;
  multi_soggetto: boolean;
}

export interface User {
  id_utente: string;
  nome: string;
  cognome: string;
  telefono_aziendale: string;
  email_aziendale: string;
  username: string;
  stato: string;
  ruolo: string;
  organizzazione?: Organization;
  classi_utente: string[];
}

export interface Referent {
  utente: User;
  tipo: 'referente' | 'referente_servizio' | 'utente_organizzazione' | 'referente_tecnico' | 'referente_dominio';
  ruolo_non_valido?: boolean;
}

export interface Domain {
  id_dominio: string;
  nome: string;
  soggetto_referente: {
    id_soggetto: string;
    nome: string;
    descrizione: string;
    organizzazione: Organization;
    referente: boolean;
    aderente: boolean;
  };
  visibilita: string;
  classi: any[];
  descrizione: string;
}

export interface Service {
  id_servizio: string;
  nome: string;
  versione: string;
  immagine?: boolean;
  descrizione_sintetica: string;
  visibilita: string;
  stato: string;
  multi_adesione: boolean;
  dominio: Domain;
}

export interface RichiestaErogazione {
  api: {
    id_api: string;
    nome: string;
    versione: number;
    servizio: Service;
    descrizione: string;
    codice_asset: string;
    ruolo: string;
    protocollo: string;
    protocollo_dettaglio: string;
    specifica: {
      uuid: string;
      content_type: string;
      filename: string;
    };
    proprieta_custom: any[];
  };
}

export interface Adesione {
  id_adesione: string;
  id_logico: string | null;
  skip_collaudo?: boolean;
  soggetto: {
    id_soggetto: string;
    nome: string;
    organizzazione: Organization;
    referente: boolean;
    aderente: boolean;
  };
  servizio: Service;
  stato: string;
  data_creazione: string;
  data_ultimo_aggiornamento: string;
  utente_richiedente: User;
  utente_ultimo_aggiornamento: User;
  client_richiesti: { profilo: string }[];
  erogazioni_richieste: RichiestaErogazione[];
}

export interface Certificate {
  uuid: string;
  content_type: string;
  filename: string;
}

export interface Client {
  id_client: string;
  descrizione?: string;
  indirizzo_ip?: string;
  soggetto: {
    id_soggetto: string;
    nome: string;
    organizzazione: Organization;
    referente: boolean;
    aderente: boolean;
  };
  ambiente: string;
  nome: string;
  stato: string;
  dati_specifici: {
    auth_type: string;
    client_id?: string;
    certificato_autenticazione: {
      tipo_certificato: string;
      certificato: Certificate;
    };
    certificato_firma: {
      tipo_certificato: string;
      certificato: Certificate;
    };
    username: string;
    url_redirezione: string;
    url_esposizione: string;
    help_desk: string;
    nome_applicazione_portale: string;
  };
  profilo: string;
}

export interface ReferentView {
  id: string;
  name: string;
  email: string;
  types: string[];
  /** Ruolo non piu' valido nell'organizzazione per almeno uno dei ruoli. */
  nonValido?: boolean;
}

export interface AuthModeView {
  iop: string;
  client_id: string;
  client_id_label: string;
  canViewClientId: boolean;
  name: string;
  description: string;
  ip: string;
  authCertificate?: Certificate;
  canDownloadAuthCertificate: boolean;
  signCertificate?: Certificate;
  canDownloadSignCertificate: boolean;
  editMode: boolean;
  username: string;
  canViewUsername: boolean;
  url_redirezione: string;
  url_esposizione: string;
  help_desk: string;
  nome_applicazione_portale?: string;
  canViewOAuthCode: boolean;
  canViewIpfruizione: boolean;
}

export interface ApiView {
  name: string;
  url: string;
  ip: string;
  editMode: boolean;
}

const clientRowConfig = {
  itemRow: {
    primaryText: [{ field: "name", type: "text", emptySpace: true }],
    secondaryText: [
      {
        "badged": true,
        "field": "iop",
        "type": "tag",
        "class": "badge badge-pill badge-success",
      }
    ]
  },
  metadata: {
    text: [
      {
        field: "profilo",
        type: "text",
        tooltip: "subscriber"
      }
    ],
    label: []
  },
  options: {
    iop: {}
  }
};

@Component({
  selector: 'app-adesione-view',
  templateUrl: './adesione-view.component.html',
  styleUrls: ['./adesione-view.component.scss'],
  standalone: true,
  imports: [
    CommonModule,
    TranslateModule,
    ...COMPONENTS_IMPORTS,
    ScrollComponent,
    MonitorDropdwnComponent,
    HeroImageComponent,
    StatoChipComponent,
    RefsComponent,
    EnvToggleComponent,
    ActionBannerComponent
  ]
})
export class AdesioneViewComponent implements OnInit {

  @ViewChild("myScroll") myScroll!: ElementRef;

  public id: number | null = null;
  public config: any = {};
  public breadcrumbs: any[] = [
    { label: 'APP.TITLE.Subscriptions', url: '', type: 'title', iconBs: 'display' },
    { label: '...', url: '', type: 'title' }
  ];
  public _spin = false;
  public _loadingConfiguration = false;
  public _showScroll = false;
  public adesione: Adesione | null = null;
  public _downloading = false;
  public referents: ReferentView[] = [];
  /** Falso se il servizio dell'adesione non e` visibile all'utente (i suoi referenti rispondono 404/403). */
  public _servizioAccessibile: boolean = true;
  public referentiLoading: boolean = true;
  public maxReferenti: number = 3;
  public environment: string = 'collaudo';
  public authModes: AuthModeView[] = [];
  public apis: ApiView[] = [];
  public clientRowConfig = clientRowConfig;

  /**
   * Visibilita` sezione referenti / richiedente. Letti come getter
   * da `Tools.Configurazione` cosi` riflettono lo stato corrente
   * della config remota: su hard refresh il constructor parte
   * prima che `Tools.Configurazione` sia popolata e i valori
   * verrebbero congelati a `false`, lasciando vuota la sezione
   * referenti (la chiamata `loadReferents()` esce subito alla
   * guardia iniziale).
   */
  get _showReferents(): boolean {
    return Tools.Configurazione?.adesione?.mostra_referenti === 'enabled';
  }
  get _showRichiedente(): boolean {
    return Tools.Configurazione?.adesione?.mostra_richiedente === 'enabled';
  }

  // Issue 254 (NEW VETRINA): stato del nuovo layout vetrina.
  /** Indice del pannello auth aperto (`-1` = nessuno). Default 0. */
  public openAuth: number = 0;
  /** Indice del pannello endpoint aperto (`-1` = nessuno). Default 0. */
  public openEp: number = 0;
  /** Mini-toast (es. "Copiato") mostrato in fondo alla pagina. */
  public toast: string | null = null;
  private _toastTimer: any = null;

  private readonly model = 'adesioni';
  private readonly apiUrl: string = '';
  private readonly defaultLogo: string = './assets/images/logo-servizio.png';
  private _serviceBreadcrumbs: ServiceBreadcrumbsData | null = null;

  public grant: Grant | null = null;
  
  _bottomActions: MenuAction[] = [];
  
  constructor(
    private readonly router: Router,
    private readonly location: Location,
    private readonly route: ActivatedRoute,
    private readonly translate: TranslateService,
    private readonly apiService: OpenAPIService,
    private readonly configService: ConfigService,
    private readonly authenticationService: AuthenticationService,
    private readonly navigationService: NavigationService
  ) {
    const config = this.configService.getConfiguration();
    this.apiUrl = config.AppConfig.GOVAPI.HOST;

    this.route.data.subscribe((data) => {
      if (!data.serviceBreadcrumbs) return;
      this._serviceBreadcrumbs = data.serviceBreadcrumbs;
      this._initBreadcrumb();
    });
  }

  public ngOnInit(): void {
    this.route.params.subscribe(params => {
      if (params['id']) {
        this.id = params['id'];
        this.loadAdesione(true);
      }
    });

    this.configService.getConfig(this.model).subscribe(
      (config: any) => {
        this.config = config;
      }
    );
  }

  public onScroll(e: Event): void {
    this._showScroll = ((e.target as Element).scrollTop > 180);
  }

  public _onScrollToTop() {
    this.myScroll.nativeElement.scrollTop = 0;
  }

  public onBreadcrumb(event: any) {
    this.router.navigate([event.url]);
  }

  updateBottomActions() {
    this._bottomActions = [];
    if (configuraAdesioneVisibile(this.authenticationService, this.adesione, this.grant?.ruoli || [])) {
      // Ultime voci del menu, come "Audit" e "Gestione" nella vetrina del servizio
      this._bottomActions = [
        new MenuAction({ type: 'divider', enabled: true }),
        new MenuAction({
          type: 'menu',
          title: 'APP.AUDIT_OPS.MENU.RegistroAdesione',
          icon: 'journal-text',
          subTitle: '',
          action: SEGMENTO_REGISTRO,
          enabled: true
        }),
        new MenuAction({
          type: 'menu',
          title: 'APP.ADESIONI.TITLE.Configure',
          icon: 'gear',
          subTitle: '',
          action: 'configura',
          principale: 'gestione',
          enabled: true
        })
      ];
    }
  }

  public getLogoMapper = (bg: boolean = false): string => {
    return this.adesione?.servizio.immagine ? `${this.apiUrl}/servizi/${this.adesione.servizio.id_servizio}/immagine` : this.defaultLogo;
  }

  public downloadSchedaAdesione() {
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
          Tools.OnError(error);
        }
      });
    }
  }

  public canDownloadSchedaAdesioneMapper(): boolean {
    if (!this.adesione) return false;
    return this.authenticationService.canDownloadSchedaAdesione(this.adesione.stato);
  }

  public onProductionClick() {
    this.environment = 'produzione';
    this.onEnvironmentChange();
  }

  public onTestClick() {
    this.environment = 'collaudo';
    this.onEnvironmentChange();
  }

  public download(mode: AuthModeView, certificate?: Certificate) {
    if (!certificate) return;

    const _partial = `${this.environment}/client/${certificate.uuid}/download`;
    this.apiService.download(this.model, this.id, _partial).subscribe({
      next: (response: any) => {
        let name: string = `${certificate.filename}`;
        saveAs(response.body, name);
        this._downloading = false;
      },
      error: (error: any) => {
        Tools.OnError(error);
      }
    });
  }

  public onActionMonitor(event: any) {
    const mouseEvent = event?.event as MouseEvent | undefined;
    switch (event.action) {
      case 'configura':
        this.configureAdesione(mouseEvent);
        break;
      case 'gestione':
        this._navigateRelative(mouseEvent, ['..']);
        break;
      case SEGMENTO_REGISTRO:
        this._navigateRelative(mouseEvent, ['..', SEGMENTO_REGISTRO]);
        break;
      case 'comunicazioni':
      default:
        localStorage.setItem('ADESIONI_VIEW', 'TRUE');
        this._navigateRelative(mouseEvent, ['..', 'comunicazioni']);
        break;
    }
  }

  private _navigateRelative(event: MouseEvent | undefined, path: string[]) {
    if (this.navigationService.shouldOpenInNewTab(event)) {
      event?.preventDefault();
      event?.stopPropagation();
      // Build absolute URL from relative path
      const urlTree = this.router.createUrlTree(path, { relativeTo: this.route });
      const url = this.router.serializeUrl(urlTree);
      // prepareExternalUrl aggiunge il baseHref (es. /apicat-app/) all'URL
      const fullUrl = this.location.prepareExternalUrl(url);
      window.open(fullUrl, '_blank');
    } else {
      this.router.navigate(path, { relativeTo: this.route });
    }
  }

  private _initBreadcrumb() {
    const _organizzazione = this.adesione ? this.adesione.soggetto.organizzazione.nome : null;
    const _servizio = this.adesione ? this.adesione.servizio.nome : null;
    const _versione = this.adesione ? this.adesione.servizio.versione : null;

    let title = this.adesione ? `${_organizzazione} - ${_servizio} v. ${_versione}` : this.id ? `${this.id}` : this.translate.instant('APP.TITLE.New');
    let baseUrl = `/${this.model}`;

    if (this._serviceBreadcrumbs) {
      title = _organizzazione;
      baseUrl = `/servizi/${this._serviceBreadcrumbs.service.id_servizio}/${this.model}`;
    }

    if (this.adesione?.id_logico) {
      title = `${title} (${this.adesione.id_logico})`;
    }

    this.breadcrumbs = [
      { label: 'APP.TITLE.Subscriptions', url: `${baseUrl}/`, type: 'link', iconBs: 'display' },
      { label: title, url: ``, type: 'link' },
    ];

    if (this._serviceBreadcrumbs) {
      this.breadcrumbs.unshift(...this._serviceBreadcrumbs.breadcrumbs);
    }
  }

  private loadAdesione(spin: boolean = true) {
    this._spin = spin;
    this.apiService.getDetails(this.model, this.id, 'grant').subscribe({
      next: (grant: any) => {
        this.grant = grant;
        console.log('grant: ', this.grant);

        this.apiService.getDetails(this.model, this.id).subscribe({
          next: (response: any) => {
            console.log('adesione: ', response);
            this.adesione = response;
            this._spin = false;
            this._initBreadcrumb();

            if (this.adesione?.stato.includes('produzione') || this._collaudoSaltato){
              this.environment = 'produzione';
            }

            this.updateBottomActions();
            
            this.loadReferents();
            this.onEnvironmentChange();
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

  private loadReferents() {
    if (!this._showReferents) {
      this.referentiLoading = false;
      return;
    }
    this.referentiLoading = true;
    forkJoin({
      referenti: this.apiService.getDetails(this.model, this.id, 'referenti'),
      referentiDominio: this.apiService.getDetails('domini', this.adesione?.servizio.dominio.id_dominio, 'referenti').pipe(
        catchError(() => of({ content: [] }))
      ),
      referentiServizio: this.apiService.getDetails('servizi', this.adesione?.servizio.id_servizio, 'referenti').pipe(
        catchError((error: any) => {
          this._servizioAccessibile = !servizioNonAccessibile(error);
          return of({ content: [] });
        })
      )
    }).subscribe({
      next: (response: any) => {
        const referents: Referent[] = response.referenti.content.map((item: any) => ({ ...item, tipo: `${item.tipo}_adesione` }));
        const serviceReferents: Referent[] = response.referentiServizio.content.map((item: any) => ({ ...item, tipo: `${item.tipo}_servizio` }));
        const domainReferents: Referent[] = response.referentiDominio.content.map((item: any) => ({ ...item, tipo: `${item.tipo}_dominio` }));

        const reduceReferents = (acc: ReferentView[], cur: Referent) => {
          const index = acc.findIndex((item: ReferentView) => item.id === cur.utente.id_utente);
          if (index === -1) {
            acc.push({
              id: cur.utente.id_utente,
              email: cur.utente.email_aziendale,
              name: `${cur.utente.nome} ${cur.utente.cognome}`,
              types: [cur.tipo != 'referente' || !cur.utente.ruolo ? cur.tipo : cur.utente.ruolo],
              nonValido: !!cur.ruolo_non_valido
            });
          } else {
            acc[index].types.push(cur.tipo);
            acc[index].nonValido = acc[index].nonValido || !!cur.ruolo_non_valido;
          }
          return acc;
        };

        // Ruolo principale: prima quello sull'adesione, poi servizio e dominio.
        const allReferents = [
          ...referents,
          // `referente_servizio` deprecato in favore di `utente_organizzazione`:
          // accettiamo entrambi i tipi per non perdere i referenti dei servizi
          // su dati legacy non ancora aggiornati.
          ...serviceReferents.filter(ref => ref.tipo === 'referente_servizio' || ref.tipo === 'utente_organizzazione'),
          ...domainReferents.filter(ref => ref.tipo === 'referente_dominio')
        ];
        this.referents = allReferents.reduce(reduceReferents, []);

        this.referentiLoading = false;
      },
      error: (error: any) => {
        Tools.OnError(error);
        this._spin = false;
        this.referentiLoading = false;
      }
    });
  }

  private loadErogazioni() {
    // endpoint API risposta
    this.apiService.getDetails(this.model, this.id, this.environment + '/erogazioni').subscribe({
      next: (result) => {
        const mapApiDetails = (configuredApis: any[]) => {
          if (!this.adesione?.erogazioni_richieste) return [];

          return this.adesione.erogazioni_richieste.map((requestedApi: RichiestaErogazione): ApiView => {
            const associatedApi: any = configuredApis.find((el: any) => { return requestedApi.api.id_api === el.api.id_api })

            return {
              name: `${requestedApi.api.nome} v.${requestedApi.api.versione}`,
              url: associatedApi ? associatedApi.url : '-',
              ip: associatedApi ? associatedApi.indirizzi_ip : '-',
              editMode: false
            };
          })
        };

        this.apis = mapApiDetails(result.content);

      }, error: (error: any) => {
        Tools.OnError(error);
      }
    });
  }

  private loadClients() {
    this._loadingConfiguration = true;
    // modalita di autenticazione
    this.apiService.getDetails(this.model, this.id, this.environment + '/client').subscribe({
      next: (result) => {
        if (!this.adesione?.client_richiesti) return;

        const mapClientDetails = (clients: Client[]): AuthModeView[] => {
          if (!this.adesione?.client_richiesti) return [];

          return _.uniqWith(this.adesione.client_richiesti, _.isEqual).map((clientRichiesto) => {
            const client: Client | undefined = clients.find((client: Client) => client.profilo === clientRichiesto.profilo);

            const profiloRichiesto = Tools.Configurazione.servizio.api.profili.find((profilo: {codice_interno: string, etichetta: string, auth_type: string}) => profilo.codice_interno === clientRichiesto.profilo);

            return {
              iop: profiloRichiesto.etichetta,
              client_id: client?.dati_specifici?.client_id || '-',
              client_id_label: this.getLabelClientId(client?.dati_specifici?.auth_type),
              canViewClientId: this.canViewClientId(client?.dati_specifici?.auth_type),
              name: client ? client.nome : '-',
              description: client?.descrizione ? client.descrizione : '',
              ip: client?.indirizzo_ip ? client.indirizzo_ip : '-',
              authCertificate: client?.dati_specifici?.certificato_autenticazione?.certificato,
              canDownloadAuthCertificate: this.canDownloadAuthCertificate(client?.dati_specifici?.auth_type),
              signCertificate: client?.dati_specifici?.certificato_firma?.certificato,
              canDownloadSignCertificate: this.canDownloadSignCertificate(client?.dati_specifici?.auth_type),
              editMode: false,
              username: client?.dati_specifici?.username || '-',
              canViewUsername: client?.dati_specifici?.auth_type === ComponentAuthTypeEnum.HttpBasic,
              url_redirezione: client?.dati_specifici?.url_redirezione || '-',
              url_esposizione: client?.dati_specifici?.url_esposizione || '-',
              help_desk: client?.dati_specifici?.help_desk || '-',
              nome_applicazione_portale: client?.dati_specifici?.nome_applicazione_portale || '-',
              canViewOAuthCode: this.canViewOAuthCode(client?.dati_specifici?.auth_type),
              canViewIpfruizione: this.canViewIpFruizione(client?.dati_specifici?.auth_type)
            };
          });
        }

        this.authModes = mapClientDetails(result.content);
        this._loadingConfiguration = false;
      },
      error: (error: any) => {
        this._loadingConfiguration = false;
        Tools.OnError(error);
      }
    });
  }

  private canViewIpFruizione(authType: string | undefined): boolean {
    if (!authType) return false;
    const authTypes: any = this.authenticationService._getConfigModule('servizio').api.auth_type;
    const configAuthType = authTypes.find((x: any) => x.type == authType);
    return (configAuthType?.indirizzi_ip) || false;
  }

  private canDownloadSignCertificate(authType: string | undefined): boolean {
    if (!authType) return false;

    return ['sign', 'https_sign', 'sign_pdnd', 'https_pdnd_sign'].indexOf(authType) !== -1;
  }

  private canDownloadAuthCertificate(authType: string | undefined): boolean {
    if (!authType) return false;
    return ['https', 'https_sign', 'https_pdnd', 'https_pdnd_sign'].indexOf(authType) !== -1;
  }

  private canViewClientId(authType: string | undefined): boolean {
    if (!authType) return false;
    return ['pdnd', 'https_pdnd', 'sign_pdnd', 'https_pdnd_sign', 'oauth_client_credentials', 'oauth_authorization_code'].indexOf(authType) !== -1;
  }

  private canViewOAuthCode(authType: string | undefined): boolean {
    if (!authType) return false;
    return ['oauth_authorization_code'].indexOf(authType) !== -1;
  }

  private getLabelClientId(authType: string | undefined): string {
    if (!authType) return 'APP.CLIENT.LABEL.ClientId';
    return (['pdnd', 'https_pdnd', 'sign_pdnd', 'https_pdnd_sign'].indexOf(authType) === -1) ? 'APP.CLIENT.LABEL.ClientId' : 'APP.CLIENT.LABEL.ClientIdPDND';
  }

  private onEnvironmentChange() {
    this.apis = [];
    this.authModes = [];
    this.loadErogazioni();
    this.loadClients();
  }

  onAvatarError(event: any) {
    event.target.src = './assets/images/avatar.png'
  }

  configureAdesione(event?: MouseEvent) {
    if (this.config?.useEditWizard) {
      this._navigateRelative(event, ['..']);
    } else {
      this._navigateRelative(event, ['..', 'configurazione']);
    }
  }

  // -------------------------------------------------------------------
  // Issue 254 (NEW VETRINA): helper per il nuovo layout vetrina.
  // -------------------------------------------------------------------

  /**
   * Mappa `ReferentView[]` (struttura legacy con `name`/`types`) nello
   * shape `LnkRefItem[]` consumato da `<lnk-refs>`: il primo tipo e` il
   * ruolo principale, gli altri finiscono nel tooltip del `+N`.
   */
  public get referentsAsLnkRefs(): LnkRefItem[] {
    return (this.referents || []).map((r: ReferentView) => {
      const primary = r.types?.[0] || '';
      return {
        id: r.id,
        nome: r.name,
        email: r.email,
        ruolo: this._ruoloLabel(primary),
        tag: tagForRuolo(primary),
        ruoliAggiuntivi: (r.types || []).slice(1).map((t: string) => this._ruoloLabel(t, true)),
        nonValido: !!r.nonValido,
      };
    });
  }

  /** Ruolo tradotto; con `contesto` il ruolo di dominio riporta il nome del dominio. */
  private _ruoloLabel(t: string, contesto: boolean = false): string {
    const _key = 'APP.ROLE.' + t;
    const _tradotto = this.translate.instant(_key);
    const _label = (_tradotto && _tradotto !== _key) ? _tradotto : humanizeRuolo(t);
    const _dominio = this.adesione?.servizio?.dominio?.nome;
    return (contesto && _dominio && t.endsWith('_dominio')) ? `${_label} (${_dominio})` : _label;
  }

  /** Toggle del pannello auth: chiude se gia` aperto. */
  public toggleAuth(i: number): void {
    this.openAuth = this.openAuth === i ? -1 : i;
  }

  /** Toggle del pannello endpoint: chiude se gia` aperto. */
  public toggleEp(i: number): void {
    this.openEp = this.openEp === i ? -1 : i;
  }

  /** Copia stringa negli appunti + mini-toast. */
  public copy(value: string | null | undefined): void {
    if (!value) return;
    try {
      navigator.clipboard?.writeText(value);
      this._showToast(this.translate.instant('APP.MESSAGE.CopiedToClipboard'));
    } catch {
      // Silente: clipboard non disponibile (es. http test).
    }
  }

  private _showToast(msg: string): void {
    this.toast = msg;
    if (this._toastTimer) { clearTimeout(this._toastTimer); }
    this._toastTimer = setTimeout(() => {
      this.toast = null;
      this._toastTimer = null;
    }, 1900);
  }

  /** Handler del nuovo `<lnk-env-toggle>` (sostituisce i 2 bottoni
   *  legacy con `onTestClick()` / `onProductionClick()`). */
  /** Collaudo saltato: nella vista adesione e` disponibile solo la produzione. */
  get _collaudoSaltato(): boolean {
    return !!this.adesione?.skip_collaudo;
  }

  public onEnvToggle(env: EnvValue): void {
    if (env === 'collaudo' && this._collaudoSaltato) { return; }
    this.environment = env;
    this.onEnvironmentChange();
  }

  /** Naviga alla vetrina pubblica del servizio
   *  (`/servizi/:id_servizio/view`): rotta read-only accessibile
   *  anche a chi non ha ruoli di gestione sul servizio. La
   *  rotta `/servizi/:id` (senza `/view`) attiva
   *  `ServizioDetailsComponent` con `ForbidAnonymousGuard` e
   *  reindirizza a `gruppi` per utenti senza grant. */
  public onGoToService(event?: MouseEvent): void {
    const idServizio = this.adesione?.servizio?.id_servizio;
    if (!idServizio) return;
    const path = ['/servizi', idServizio, 'view'];
    const idAdesione = this.adesione?.id_adesione;
    const queryParams = idAdesione
      ? { fromAdesione: idAdesione, fromAdesioneMode: 'view' }
      : undefined;
    if (this.navigationService.shouldOpenInNewTab(event)) {
      event?.preventDefault();
      event?.stopPropagation();
      const urlTree = this.router.createUrlTree(path, { queryParams });
      const url = this.router.serializeUrl(urlTree);
      const fullUrl = this.location.prepareExternalUrl(url);
      window.open(fullUrl, '_blank');
    } else {
      this.router.navigate(path, { queryParams });
    }
  }
}
