import { describe, it, expect, vi, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';
import { of, throwError } from 'rxjs';

import { ConfigService, Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { RegistroOperazioniComponent } from './registro-operazioni.component';
import { RegistroOperazioneDialogComponent } from './registro-operazione-dialog/registro-operazione-dialog.component';

describe('RegistroOperazioniComponent', () => {
  let apiService: any;
  let modalService: any;
  let auth: any;
  let routeData: Record<string, any>;
  let routeParams: Record<string, string>;
  let parentParams: Record<string, string>;

  const riga = (over: any = {}) => ({
    id_operazione: 'o1', data: '2026-12-02T10:00:00Z', origine: 'utente', ambito: 'catalogo',
    tipo_operazione: 'scrittura', operazione: 'updateApi', esito: 'ok', stato_http: 200, ...over
  });

  const crea = () => TestBed.runInInjectionContext(() => new RegistroOperazioniComponent());

  beforeEach(() => {
    routeData = {};
    routeParams = {};
    parentParams = {};
    apiService = {
      getList: vi.fn().mockReturnValue(of({ content: [riga()], page: { totalElements: 1 }, _links: {} })),
      getDetails: vi.fn().mockReturnValue(of({ nome: 'Servizio', versione: 1 }))
    };
    modalService = { show: vi.fn() };
    auth = {
      isGestore: vi.fn().mockReturnValue(false),
      isCoordinatore: vi.fn().mockReturnValue(false),
      isAmministratoreOrganizzazione: vi.fn().mockReturnValue(false),
      hasMenuAmministrazione: vi.fn().mockReturnValue(false),
      verificacanPermessiMenuAmministrazione: vi.fn().mockReturnValue({ canRead: false })
    };
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { snapshot: {
          get data() { return routeData; },
          get paramMap() { return convertToParamMap(routeParams); },
          get pathFromRoot(): any[] { return [{ paramMap: convertToParamMap(parentParams) }, this]; }
        } } },
        { provide: Router, useValue: { navigate: vi.fn() } },
        { provide: ConfigService, useValue: { getConfig: vi.fn().mockReturnValue(of({ itemRow: {} })) } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: {
          _removeEmpty: (o: any) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v != null)),
          _queryToHttpParams: (q: any) => q
        } },
        { provide: TranslateService, useValue: { instant: (k: string) => ({ 'APP.AUDIT_OPS.OPERAZIONE.updateApi': 'Modifica dell\'API', 'APP.AUDIT_OPS.TIPO_RISORSA.adesioni': 'Adesione' } as any)[k] || k } },
        { provide: BsModalService, useValue: modalService },
        { provide: AuthenticationService, useValue: auth }
      ]
    });
  });

  it('should show only the own operations to a plain user', () => {
    const c = crea();
    expect(c._vedeAltri).toBe(false);
    expect(c._filtroUtente).toBe(false);
    expect(c._titolo).toBe('APP.AUDIT_OPS.TITLE.LeMieOperazioni');
    expect(c.breadcrumbs.length).toBe(1);
  });

  it('should show the whole log under the configurations to the gestore', () => {
    auth.isGestore.mockReturnValue(true);
    const c = crea();
    expect(c._vedeAltri).toBe(true);
    expect(c._filtroUtente).toBe(true);
    expect(c._titolo).toBe('APP.AUDIT_OPS.TITLE.RegistroOperazioni');
    expect(c.breadcrumbs.map((b: any) => b.label)).toEqual(['APP.TITLE.Configurations', 'APP.AUDIT_OPS.TITLE.RegistroOperazioni']);
  });

  it('should keep the organization administrator out of the configurations', () => {
    auth.isAmministratoreOrganizzazione.mockReturnValue(true);
    const c = crea();
    expect(c._vedeAltri).toBe(true);
    expect(c._filtroUtente).toBe(false);
    expect(c.breadcrumbs.length).toBe(1);
  });

  it('should propose the last 7 days', () => {
    const c = crea();
    c.ngOnInit();
    const da: Date = c._formGroup.value.data_da;
    const a: Date = c._formGroup.value.data_a;
    expect(Math.round((a.getTime() - da.getTime()) / (24 * 3600 * 1000))).toBeGreaterThanOrEqual(7);
    expect(c._config).toEqual({ itemRow: {} });
  });

  it('should send the free text as principal and the dates as whole days', () => {
    const c = crea();
    const q = c._query({ q: 'mario', data_da: new Date(2026, 10, 25, 9), data_a: null, esito: 'ko', origine: '' });
    expect(q).toEqual({ esito: 'ko', principal: 'mario', data_da: new Date(2026, 10, 25).toISOString() });
  });

  it('should load the log sorted by date and map the rows', () => {
    const c = crea();
    c._onSearch({ esito: 'ok' });
    expect(apiService.getList).toHaveBeenCalledWith('audit', { params: { esito: 'ok', sort: 'data,desc' } }, '');
    expect(c.righe().length).toBe(1);
    const s = c.righe()[0].source;
    expect(s._titolo).toBe('Modifica dell\'API');
    expect(s._messaggioErrore).toBe('');
    expect(s._batch).toBe('');
    expect(c.paging().totalElements).toBe(1);
    expect(c.spin()).toBe(false);
  });

  it('should mark the batch rows and show the error code', () => {
    const c = crea();
    const r = c._riga(riga({ origine: 'batch', esito: 'ko', stato_http: 500, codice_errore: 'ADE.500', tipo_risorsa: 'adesioni', id_risorsa: 'a1' }));
    expect(r.source._batch).toBe('batch');
    expect(r.source._messaggioErrore).toBe('ADE.500');
    expect(r.source._risorsa).toBe('Adesione');
  });

  it('should show the name of the target in the title instead of the metadata', () => {
    const c = crea();
    const r = c._riga(riga({ descrizione_risorsa: 'Servizio v1', tipo_risorsa: 'servizi', id_risorsa: 's1' }));
    expect(r.source._titolo).toBe('Modifica dell\'API · Servizio v1');
    expect(r.source._risorsa).toBe('');
  });

  it('should show all the scope tabs in the full log, GovWay configuration only with the automatic configuration', () => {
    const configurazione = Tools.Configurazione;
    Tools.Configurazione = { adesione: { configurazione_automatica: [{ stato_iniziale: 'autorizzato_collaudo' }] } } as any;
    expect(crea().tabAmbiti).toEqual(['', 'catalogo', 'pdnd', 'monitoraggio', 'configurazione_govway']);
    Tools.Configurazione = { adesione: {} } as any;
    expect(crea().tabAmbiti).toEqual(['', 'catalogo', 'pdnd', 'monitoraggio']);
    Tools.Configurazione = configurazione;
  });

  it('should filter by the selected scope tab', () => {
    const c = crea();
    c._onSearch({ esito: 'ok' });
    c._selezionaAmbito('pdnd');
    expect(c.ambitoAttivo()).toBe('pdnd');
    expect(apiService.getList).toHaveBeenLastCalledWith('audit', { params: { esito: 'ok', ambito: 'pdnd', sort: 'data,desc' } }, '');
    c._selezionaAmbito('pdnd');
    expect(apiService.getList).toHaveBeenCalledTimes(2);
    c._selezionaAmbito('');
    expect(apiService.getList).toHaveBeenLastCalledWith('audit', { params: { esito: 'ok', sort: 'data,desc' } }, '');
  });

  it('should load the next page from the links', () => {
    apiService.getList.mockReturnValueOnce(of({ content: [riga()], page: { totalElements: 2 }, _links: { next: { href: 'next-url' } } }));
    const c = crea();
    c._onSearch({});
    apiService.getList.mockReturnValueOnce(of({ content: [riga({ id_operazione: 'o2' })], page: { totalElements: 2 }, _links: {} }));
    c.__loadMoreData();
    expect(apiService.getList).toHaveBeenLastCalledWith('audit', undefined, 'next-url');
    expect(c.righe().map((r: any) => r.id)).toEqual(['o1', 'o2']);
    c.__loadMoreData();
    expect(apiService.getList).toHaveBeenCalledTimes(2);
  });

  it('should signal a loading error', () => {
    apiService.getList.mockReturnValue(throwError(() => ({ status: 500 })));
    const c = crea();
    c._onSearch({});
    expect(c.errore()).toBe(true);
    expect(c.spin()).toBe(false);
    expect(Tools.OnError).toHaveBeenCalled();
  });

  const avviaContesto = (registro: string, id: string, data: any = {}) => {
    const { idDominio, uid, ...altri } = data;
    routeData = { registro, ...altri };
    routeParams = { ...(id ? { id } : {}), ...(idDominio ? { idDominio } : {}), ...(uid ? { uid } : {}) };
    const c = crea();
    c.ngOnInit();
    vi.useFakeTimers();
    c.ngAfterViewInit();
    vi.runAllTimers();
    vi.useRealTimers();
    return c;
  };

  it('should filter on the service and keep the breadcrumb of the service', () => {
    localStorage.setItem('SERVIZI_VIEW', 'FALSE');
    let c = avviaContesto('servizio', 's1');
    expect(apiService.getDetails).toHaveBeenCalledWith('servizi', 's1');
    expect(apiService.getList.mock.calls[0][1].params.id_servizio).toBe('s1');
    expect(c.tabAmbiti).toEqual([]);
    expect(c.breadcrumbs.map((b: any) => [b.label, b.url])).toEqual([
      ['APP.TITLE.Services', '/servizi'], ['Servizio v. 1', '/servizi/s1'], ['APP.AUDIT_OPS.TITLE.RegistroOperazioni', '']
    ]);
    localStorage.setItem('SERVIZI_VIEW', 'TRUE');
    c = avviaContesto('servizio', 's1');
    expect(c.breadcrumbs[1].url).toBe('/servizi/s1/view');
    localStorage.removeItem('SERVIZI_VIEW');
  });

  it('should keep the breadcrumb of the subscription, also inside the service', () => {
    apiService.getDetails.mockReturnValue(of({ soggetto: { organizzazione: { nome: 'Ente' } }, servizio: { nome: 'Servizio', versione: 2 } }));
    let c = avviaContesto('adesione', 'a1');
    expect(apiService.getList.mock.calls[0][1].params.id_adesione).toBe('a1');
    expect(c.tabAmbiti).toEqual([]);
    expect(c.breadcrumbs.map((b: any) => [b.label, b.url])).toEqual([
      ['APP.TITLE.Subscriptions', '/adesioni/'], ['Ente - Servizio v. 2', '/adesioni/a1'], ['APP.AUDIT_OPS.TITLE.RegistroOperazioni', '']
    ]);
    const sb = { service: { id_servizio: 's1' }, breadcrumbs: [{ label: 'APP.TITLE.Services', url: '/servizi' }, { label: 'Servizio v. 2', url: '/servizi/s1/view/' }] };
    c = avviaContesto('adesione', 'a1', { serviceBreadcrumbs: sb });
    expect(c.breadcrumbs.map((b: any) => b.url)).toEqual(['/servizi', '/servizi/s1/view/', '/servizi/s1/adesioni/', '/servizi/s1/adesioni/a1', '']);
    expect(c.breadcrumbs[3].label).toBe('Ente');
  });

  it('should filter on the organization of the parent route when embedded in the organization management', () => {
    parentParams = { id: 'o1' };
    const c = avviaContesto('organizzazione', '', { incorporato: true });
    expect(c._incorporato).toBe(true);
    expect(apiService.getList.mock.calls[0][1].params.id_organizzazione).toBe('o1');
    expect(c.tabAmbiti.length).toBeGreaterThan(1);
    expect(apiService.getDetails).not.toHaveBeenCalled();
  });

  it('should keep the breadcrumb of the organization management for its domains and users', () => {
    apiService.getDetails.mockReturnValue(of({ nome: 'Interno' }));
    parentParams = { id: 'o1' };
    let c = avviaContesto('dominio', '', { registroParam: 'idDominio', fromOrgManage: true, idDominio: 'd1' });
    expect(apiService.getDetails).toHaveBeenCalledWith('domini', 'd1');
    expect(apiService.getList.mock.calls[0][1].params).toEqual(expect.objectContaining({ tipo_risorsa: 'domini', id_risorsa: 'd1' }));
    expect(c.breadcrumbs.map((b: any) => [b.label, b.url])).toEqual([
      ['APP.ORGANIZATION_MANAGE.Title', ''], ['APP.ORGANIZATION_MANAGE.TabDomini', '/organizzazione-manage/o1/domini'],
      ['Interno', '/organizzazione-manage/o1/domini/d1'], ['APP.AUDIT_OPS.TITLE.RegistroOperazioni', '']
    ]);
    apiService.getDetails.mockReturnValue(of({ nome: 'Mario', cognome: 'Rossi' }));
    c = avviaContesto('utente', '', { registroParam: 'uid', fromOrgManage: true, uid: 'u1' });
    expect(c.breadcrumbs.map((b: any) => b.url)).toEqual(['', '/organizzazione-manage/o1/utenti', '/organizzazione-manage/o1/utenti/u1', '']);
  });

  it('should filter on the configuration object and keep the breadcrumb of its section', () => {
    apiService.getDetails.mockReturnValue(of({ nome: 'Mario', cognome: 'Rossi' }));
    const c = avviaContesto('utente', 'u1');
    expect(apiService.getDetails).toHaveBeenCalledWith('utenti', 'u1');
    const params = apiService.getList.mock.calls[0][1].params;
    expect([params.tipo_risorsa, params.id_risorsa]).toEqual(['utenti', 'u1']);
    expect(c._risorsaFissa).toBe(true);
    expect(c.tabAmbiti).toEqual([]);
    expect(c.breadcrumbs.map((b: any) => [b.label, b.url])).toEqual([
      ['APP.TITLE.Configurations', ''], ['APP.TITLE.Users', '/utenti'], ['Mario Rossi', '/utenti/u1'], ['APP.AUDIT_OPS.TITLE.RegistroOperazioni', '']
    ]);
  });

  it('should filter on the group and keep the breadcrumb of the groups', () => {
    apiService.getDetails.mockReturnValue(of({ nome: 'WAAS' }));
    const c = avviaContesto('gruppo', 'g1');
    expect(apiService.getDetails).toHaveBeenCalledWith('gruppi', 'g1');
    const params = apiService.getList.mock.calls[0][1].params;
    expect([params.tipo_risorsa, params.id_risorsa]).toEqual(['gruppi', 'g1']);
    expect(c.breadcrumbs.map((b: any) => [b.label, b.url]).slice(0, 3)).toEqual([
      ['APP.TITLE.Configurations', ''], ['APP.TITLE.Groups', '/gruppi'], ['WAAS', '/gruppi/g1']
    ]);
  });

  it('should use the id in the breadcrumb when the object cannot be read', () => {
    apiService.getDetails.mockReturnValue(throwError(() => ({ status: 404 })));
    const c = avviaContesto('dominio', 'd1');
    expect(c.breadcrumbs[2]).toEqual(expect.objectContaining({ label: 'd1', url: '/domini/d1' }));
  });

  it('should not filter by context when opened from the menu', () => {
    const c = avviaContesto(undefined as any, 'x');
    expect(apiService.getDetails).not.toHaveBeenCalled();
    expect(apiService.getList.mock.calls[0][1].params.id_servizio).toBeUndefined();
    expect(c.breadcrumbs.length).toBe(1);
  });

  it('should name the chosen user in the filter', () => {
    auth.isGestore.mockReturnValue(true);
    const c = crea();
    c._onChangeUtente({ id_utente: 'u1', nome: 'Mario', cognome: 'Rossi' });
    expect(c.searchFields.find((f: any) => f.field === 'id_utente').callBack('u1')).toBe('Mario Rossi');
  });

  it('should open the detail of a row in a side panel', () => {
    const c = crea();
    const r = c._riga(riga());
    c._apriDettaglio({ data: r, event: {} });
    expect(modalService.show).toHaveBeenCalledWith(RegistroOperazioneDialogComponent, expect.objectContaining({
      class: 'modal-drawer-end',
      initialState: { item: r.source, filtroContesto: {} }
    }));
  });
});
