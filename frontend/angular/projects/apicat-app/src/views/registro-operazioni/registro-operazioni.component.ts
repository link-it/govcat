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
import { AfterViewInit, Component, OnDestroy, OnInit, ViewChild, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { FormControl, FormGroup } from '@angular/forms';

import { TranslateService } from '@ngx-translate/core';
import { BsDatepickerConfig } from 'ngx-bootstrap/datepicker';
import { BsModalService } from 'ngx-bootstrap/modal';
import { Observable, Subject, Subscription, concat, of } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, filter, map, switchMap, tap } from 'rxjs/operators';

import { COMPONENTS_IMPORTS, ConfigService, SearchBarFormComponent, Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';
import { Page } from '@app/models/page';
import { LnkButtonComponent } from '@app/components/lnk-ui/button/button.component';

import {
  AMBIENTI, ContestoRegistro, ContestoRisorsa, ESITI, ItemAudit, ORIGINI, RISORSE_REGISTRO, TIPI_OPERAZIONE,
  chiaveValore, etichettaTipoRisorsa, filtroContesto, messaggiErrore, periodoDefault, periodoQuery,
  registroNelMenuAmministrazione, tabAmbitiContesto, titoloRiga, vedeOperazioniAltrui, configurazioneAutomaticaAttiva
} from './registro-operazioni';
import { RegistroOperazioneDialogComponent } from './registro-operazione-dialog/registro-operazione-dialog.component';

/** Registro delle operazioni: il backend restituisce solo le righe visibili all'utente in sessione. */
@Component({
  selector: 'app-registro-operazioni',
  templateUrl: 'registro-operazioni.component.html',
  styleUrls: ['registro-operazioni.component.scss'],
  standalone: true,
  imports: [CommonModule, ...COMPONENTS_IMPORTS, LnkButtonComponent]
})
export class RegistroOperazioniComponent implements OnInit, AfterViewInit, OnDestroy {
  static readonly Name = 'RegistroOperazioniComponent';
  readonly model: string = 'audit';

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly configService = inject(ConfigService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utils = inject(UtilService);
  private readonly translate = inject(TranslateService);
  private readonly modalService = inject(BsModalService);
  private readonly authenticationService = inject(AuthenticationService);

  @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

  readonly righe = signal<any[]>([]);
  readonly paging = signal<Page>(new Page({}));
  readonly spin = signal<boolean>(true);
  readonly errore = signal<boolean>(false);

  _config: any = null;
  private _links: any = null;
  private _preventMultiCall: boolean = false;
  private _filtri: any = {};
  private _subs: Subscription[] = [];

  readonly origini = ORIGINI;
  readonly tipiOperazione = TIPI_OPERAZIONE;
  readonly esiti = ESITI;
  /**
   * Tab della lista: tutte le operazioni e una per ambito possibile nella pagina d'origine.
   * Si calcola a ogni lettura: aprendo direttamente la pagina, la configurazione remota arriva dopo.
   */
  get tabAmbiti(): string[] {
    return tabAmbitiContesto(this._contesto, configurazioneAutomaticaAttiva(Tools.Configurazione));
  }
  readonly ambitoAttivo = signal<string>('');
  readonly ambienti = AMBIENTI;

  /** Vede anche le operazioni degli altri utenti (filtro per utente utile). */
  readonly _vedeAltri: boolean;
  /** Il selettore degli utenti richiede la lista utenti (gestore e coordinatore). */
  readonly _filtroUtente: boolean;

  /** Etichette dei filtri impostati dal selettore utenti. */
  private readonly _etichette: Record<string, string> = {};

  /** Pagina figlia di un servizio, di un'adesione, di un'organizzazione o di un oggetto: filtro fisso e breadcrumb della pagina d'origine. */
  readonly _contesto: ContestoRegistro | null;
  /** Sezione di una pagina che ha già intestazione e breadcrumb (gestione organizzazione). */
  readonly _incorporato: boolean;
  /** Registro di un oggetto aperto dalla gestione organizzazione: id dell'organizzazione per il breadcrumb. */
  private readonly _idOrgManage: string | null;
  private readonly _idContesto: string | null;
  private readonly _filtroFisso: Record<string, string>;
  /** Registro di un oggetto: tipo e identificativo dell'oggetto sono fissi, non filtri. */
  readonly _risorsaFissa: boolean;

  _formGroup: FormGroup = new FormGroup({
    q: new FormControl(''),
    data_da: new FormControl<Date | null>(null),
    data_a: new FormControl<Date | null>(null),
    id_utente: new FormControl<string | null>(null),
    origine: new FormControl(''),
    tipo_operazione: new FormControl(''),
    esito: new FormControl(''),
    ambiente: new FormControl(''),
    operazione: new FormControl(''),
    tipo_risorsa: new FormControl(''),
    id_risorsa: new FormControl('')
  });

  sortField: string = 'data';
  sortDirection: string = 'desc';
  sortFields: any[] = [{ field: 'data', label: 'APP.AUDIT_OPS.LABEL.Data', icon: '' }];
  searchFields: any[] = [];

  breadcrumbs: any[] = [];

  _bsDateConfig: Partial<BsDatepickerConfig> = {
    containerClass: 'theme-dark-blue',
    dateInputFormat: 'DD/MM/YYYY',
    showTodayButton: true,
    todayPosition: 'left',
    showClearButton: true,
    clearPosition: 'right'
  };

  utenti$!: Observable<any[]>;
  readonly utentiInput$ = new Subject<string>();
  utentiLoading: boolean = false;
  readonly minLengthTerm = 1;

  constructor() {
    this._vedeAltri = vedeOperazioniAltrui(this.authenticationService);
    this._filtroUtente = this.authenticationService.isGestore() || this.authenticationService.isCoordinatore();
    this._contesto = this.route.snapshot.data?.['registro'] || null;
    this._incorporato = !!this.route.snapshot.data?.['incorporato'];
    this._idContesto = this._contesto ? this._parametro(this.route.snapshot.data?.['registroParam'] || 'id') : null;
    this._idOrgManage = this.route.snapshot.data?.['fromOrgManage'] ? this._parametro('id') : null;
    this._filtroFisso = filtroContesto(this._contesto, this._idContesto);
    this._risorsaFissa = !!this._filtroFisso['tipo_risorsa'];
    this._bsDateConfig = {
      ...this._bsDateConfig,
      todayButtonLabel: this.translate.instant('APP.BUTTON.Today'),
      clearButtonLabel: this.translate.instant('APP.BUTTON.Clear')
    };
    this.searchFields = this._initSearchFields();
    this.breadcrumbs = this._initBreadcrumbs();
  }

  ngOnInit(): void {
    const _periodo = periodoDefault();
    this._formGroup.patchValue({ data_da: _periodo.data_da, data_a: _periodo.data_a });
    this._initUtentiSelect();
    this._subs.push(
      this.configService.getConfig('registro-operazioni').subscribe((config: any) => { this._config = config; })
    );
  }

  ngAfterViewInit(): void {
    this._caricaContesto().subscribe((entita: any) => {
      if (this._contesto) { this.breadcrumbs = this._breadcrumbsContesto(entita); }
      setTimeout(() => this.searchBarForm ? this.searchBarForm._onSearch(true, false) : this._onSearch(this._formGroup.getRawValue()));
    });
  }

  ngOnDestroy(): void {
    this._subs.forEach((s: Subscription) => s.unsubscribe());
  }

  /** "Le mie operazioni" solo nel registro senza contesto: filtrato su un oggetto mostra anche le operazioni altrui. */
  get _titolo(): string {
    return (this._vedeAltri || this._contesto) ? 'APP.AUDIT_OPS.TITLE.RegistroOperazioni' : 'APP.AUDIT_OPS.TITLE.LeMieOperazioni';
  }

  private _initBreadcrumbs(): any[] {
    const _titolo = { label: this._titolo, url: '', type: 'title', icon: '' };
    return registroNelMenuAmministrazione(this.authenticationService)
      ? [{ label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' }, _titolo]
      : [{ ..._titolo, iconBs: 'journal-text' }];
  }

  private _enumValues(campo: string, valori: string[]): Record<string, string> {
    const _enum: Record<string, string> = {};
    valori.forEach((v: string) => { _enum[v] = chiaveValore(campo, v); });
    return _enum;
  }

  private _initSearchFields(): any[] {
    const _etichetta = (key: string) => (value: any) => this._etichette[key] || value;
    return [
      { field: 'q', label: 'APP.AUDIT_OPS.LABEL.Principal', type: 'string', condition: 'like' },
      { field: 'data_da', label: 'APP.AUDIT_OPS.LABEL.DataDa', type: 'date', condition: 'gte', format: 'DD/MM/YYYY' },
      { field: 'data_a', label: 'APP.AUDIT_OPS.LABEL.DataA', type: 'date', condition: 'lte', format: 'DD/MM/YYYY' },
      { field: 'id_utente', label: 'APP.AUDIT_OPS.LABEL.Utente', type: 'string', condition: 'equal', callBack: _etichetta('id_utente') },
      { field: 'origine', label: 'APP.AUDIT_OPS.LABEL.Origine', type: 'enum', condition: 'equal', enumValues: this._enumValues('origine', ORIGINI) },
      { field: 'tipo_operazione', label: 'APP.AUDIT_OPS.LABEL.TipoOperazione', type: 'enum', condition: 'equal', enumValues: this._enumValues('tipo_operazione', TIPI_OPERAZIONE) },
      { field: 'esito', label: 'APP.AUDIT_OPS.LABEL.Esito', type: 'enum', condition: 'equal', enumValues: this._enumValues('esito', ESITI) },
      { field: 'ambiente', label: 'APP.AUDIT_OPS.LABEL.Ambiente', type: 'enum', condition: 'equal', enumValues: this._enumValues('ambiente', AMBIENTI) },
      { field: 'operazione', label: 'APP.AUDIT_OPS.LABEL.Operazione', type: 'string', condition: 'equal' },
      { field: 'tipo_risorsa', label: 'APP.AUDIT_OPS.LABEL.TipoRisorsa', type: 'string', condition: 'equal' },
      { field: 'id_risorsa', label: 'APP.AUDIT_OPS.LABEL.IdRisorsa', type: 'string', condition: 'equal' }
    ];
  }

  /** Parametro della rotta o di una rotta padre (la sezione incorporata non eredita `:id`). */
  private _parametro(nome: string): string | null {
    return [...this.route.snapshot.pathFromRoot].reverse().map((r) => r.paramMap.get(nome)).find((v) => v !== null) ?? null;
  }

  /** Entità della pagina d'origine (null se non letta o se serve solo al breadcrumb, nascosto nella sezione incorporata). */
  private _caricaContesto(): Observable<any> {
    if (!this._contesto || !this._idContesto || this._incorporato) { return of(null); }
    const _modelli: Record<string, string> = { servizio: 'servizi', adesione: 'adesioni' };
    const _model = RISORSE_REGISTRO[this._contesto as ContestoRisorsa]?.tipo || _modelli[this._contesto];
    return this.apiService.getDetails(_model, this._idContesto).pipe(catchError(() => of(null)));
  }

  /** Breadcrumb della pagina d'origine seguito dal registro, come le altre pagine figlie. */
  _breadcrumbsContesto(entita: any): any[] {
    const _id = this._idContesto;
    const _registro = { label: this._titolo, url: '', type: 'title' };
    switch (this._contesto) {
      case 'servizio': {
        // Come le altre pagine figlie: aperta dalla vetrina, il servizio riporta alla vetrina
        const _view = (localStorage.getItem('SERVIZI_VIEW') === 'TRUE') ? '/view' : '';
        return [
          { label: 'APP.TITLE.Services', url: '/servizi', type: 'link', iconBs: 'grid-3x3-gap' },
          { label: entita?.nome ? `${entita.nome} v. ${entita.versione}` : _id, url: `/servizi/${_id}${_view}`, type: 'link' },
          _registro
        ];
      }
      case 'adesione': {
        const _sb = this.route.snapshot.data?.['serviceBreadcrumbs'];
        const _org = entita?.soggetto?.organizzazione?.nome;
        const _servizio = entita?.servizio ? `${entita.servizio.nome} v. ${entita.servizio.versione}` : '';
        const _baseUrl = _sb ? `/servizi/${_sb.service.id_servizio}/adesioni` : '/adesioni';
        const _titolo = _sb ? (_org || _id) : ([_org, _servizio].filter(Boolean).join(' - ') || _id);
        return [
          ...(_sb?.breadcrumbs || []),
          { label: 'APP.TITLE.Subscriptions', url: `${_baseUrl}/`, type: 'link', iconBs: 'display' },
          { label: _titolo, url: `${_baseUrl}/${_id}`, type: 'link' },
          _registro
        ];
      }
      default: {
        const _risorsa = RISORSE_REGISTRO[this._contesto as ContestoRisorsa];
        if (!_risorsa) { return this.breadcrumbs; }
        const _nome = entita?.cognome ? `${entita.nome} ${entita.cognome}` : entita?.nome;
        if (this._idOrgManage) {
          const _sezione = `/organizzazione-manage/${this._idOrgManage}/${_risorsa.tipo}`;
          const _etichette: Record<string, string> = { domini: 'APP.ORGANIZATION_MANAGE.TabDomini', utenti: 'APP.ORGANIZATION_MANAGE.TabUtenti' };
          return [
            { label: 'APP.ORGANIZATION_MANAGE.Title', url: '', type: 'title', iconBs: 'buildings' },
            { label: _etichette[_risorsa.tipo] || _risorsa.titolo, url: _sezione, type: 'link' },
            { label: _nome || _id, url: `${_sezione}/${_id}`, type: 'link' },
            _registro
          ];
        }
        return [
          { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
          { label: _risorsa.titolo, url: `/${_risorsa.tipo}`, type: 'link' },
          { label: _nome || _id, url: `/${_risorsa.tipo}/${_id}`, type: 'link' },
          _registro
        ];
      }
    }
  }

  private _initUtentiSelect() {
    if (!this._filtroUtente) { return; }
    this.utenti$ = concat(
      of([]),
      this.utentiInput$.pipe(
        filter((term: string) => term !== null && term.length >= this.minLengthTerm),
        distinctUntilChanged(),
        debounceTime(500),
        tap(() => { this.utentiLoading = true; }),
        switchMap((term: string) => this.apiService.getList('utenti', { params: { q: term } }).pipe(
          map((resp: any) => resp?.content || []),
          catchError(() => of([])),
          tap(() => { this.utentiLoading = false; })
        ))
      )
    );
  }

  _onChangeUtente(utente: any) {
    if (utente?.id_utente) {
      this._etichette['id_utente'] = [utente.nome, utente.cognome].filter(Boolean).join(' ') || utente.principal || utente.id_utente;
    }
    setTimeout(() => this.searchBarForm?.setNotCloseForm(false), 200);
  }

  _onClickSelect(event: Event) {
    this.searchBarForm?.setNotCloseForm(true);
    event.stopPropagation();
  }

  /** Query del backend: il testo libero cerca nel principal, le date diventano estremi della giornata. */
  _query(values: any): any {
    const { q, data_da, data_a, ...altri } = values || {};
    const _query: any = { ...this.utils._removeEmpty(altri), ...periodoQuery(data_da, data_a), ...this._filtroFisso };
    if (q) { _query.principal = q; }
    return _query;
  }

  _onSearch(values: any) {
    this._filtri = this._query(values);
    this._carica();
  }

  _onSubmit() {
    this.searchBarForm?._onSearch();
  }

  _selezionaAmbito(ambito: string) {
    if (ambito === this.ambitoAttivo()) { return; }
    this.ambitoAttivo.set(ambito);
    this._resetScroll();
    this._carica();
  }

  _onSort(event: any) {
    this.sortField = event.sortField;
    this.sortDirection = event.sortBy;
    this._carica();
  }

  refresh() {
    this._carica();
  }

  private _carica(url: string = '') {
    this.spin.set(true);
    this.errore.set(false);
    let _options: any = undefined;
    if (!url) {
      this.righe.set([]);
      this._links = null;
      const _ambito = this.ambitoAttivo() ? { ambito: this.ambitoAttivo() } : {};
      const _query = { ...this._filtri, ..._ambito, sort: `${this.sortField},${this.sortDirection}` };
      _options = { params: this.utils._queryToHttpParams(_query, false) };
    }
    this.apiService.getList(this.model, _options, url).subscribe({
      next: (response: any) => {
        this.paging.set(new Page(response?.page || {}));
        this._links = response?._links || null;
        const _nuove = (response?.content || []).map((item: ItemAudit) => this._riga(item));
        this.righe.set(url ? [...this.righe(), ..._nuove] : _nuove);
        this._preventMultiCall = false;
        this.spin.set(false);
      },
      error: (error: any) => {
        this.errore.set(true);
        this._preventMultiCall = false;
        this.spin.set(false);
        Tools.OnError(error);
      }
    });
  }

  /** Riga per `ui-item-row`: etichette già tradotte, così la configurazione resta dichiarativa. */
  _riga(item: ItemAudit): any {
    return {
      id: item.id_operazione,
      editMode: false,
      enableCollapse: false,
      source: {
        ...item,
        _titolo: titoloRiga(item, (k: string) => this.translate.instant(k)),
        // Il nome è già nel titolo: qui solo il tipo di oggetto quando il nome manca
        _risorsa: item.descrizione_risorsa ? '' : etichettaTipoRisorsa(item.tipo_risorsa, (k: string) => this.translate.instant(k)),
        _batch: item.origine === 'batch' ? item.origine : '',
        _messaggioErrore: this._messaggioErrore(item)
      }
    };
  }

  /** Messaggio tradotto dell'errore delle operazioni fallite, mostrato nel tooltip dell'icona. */
  private _messaggioErrore(item: ItemAudit): string {
    return messaggiErrore(item, (k: string, p?: any) => this.translate.instant(k, p)).map((m) => m.testo).join('; ');
  }

  __loadMoreData() {
    if (this._links?.next && !this._preventMultiCall) {
      this._preventMultiCall = true;
      this._carica(this._links.next.href);
    }
  }

  _trackBy(index: number, item: any) {
    return item.id;
  }

  _apriDettaglio(riga: any) {
    this.modalService.show(RegistroOperazioneDialogComponent, {
      class: 'modal-drawer-end',
      ignoreBackdropClick: false,
      initialState: { item: riga?.source || riga?.data?.source || riga, filtroContesto: this._filtroFisso }
    });
  }

  _resetScroll() {
    Tools.ScrollElement('container-scroller', 0);
  }

  onBreadcrumb(event: any) {
    if (event?.url) { this.router.navigate([event.url]); }
  }
}
