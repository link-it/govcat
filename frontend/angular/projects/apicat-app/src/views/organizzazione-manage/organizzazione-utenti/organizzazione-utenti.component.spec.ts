import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { BehaviorSubject, Subject, of } from 'rxjs';
import { vi } from 'vitest';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';

import { ConfigService, Tools } from '@linkit/components';
import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@services/utils.service';

import { OrganizzazioneManageContesto } from '../organizzazione-manage-contesto.service';
import { OrganizzazioneUtentiComponent } from './organizzazione-utenti.component';

describe('OrganizzazioneUtentiComponent', () => {
  let apiService: any;
  let router: any;
  let modalService: any;
  let ctx: any;
  let queryParams$: BehaviorSubject<any>;

  const crea = () => TestBed.runInInjectionContext(() => new OrganizzazioneUtentiComponent());

  beforeEach(() => {
    queryParams$ = new BehaviorSubject(convertToParamMap({}));
    apiService = {
      getList: vi.fn().mockReturnValue(of({ content: [{ utente: { id_utente: 'u1', nome: 'Mario', cognome: 'Rossi', ruolo_pdnd: 'admin' }, ruolo_organizzazione: 'operatore_api' }], page: { totalElements: 1 }, _links: {} })),
      postElementRelated: vi.fn().mockReturnValue(of({})),
      deleteElementRelated: vi.fn().mockReturnValue(of({}))
    };
    router = { navigate: vi.fn() };
    modalService = { show: vi.fn() };
    ctx = {
      id: signal('o1'),
      organizzazione: signal({ nome: 'Ente' }),
      totaleUtenti: signal(12),
      totaleDaGestire: signal(2),
      canManage: vi.fn().mockReturnValue(true),
      canModify: vi.fn().mockReturnValue(true),
      aggiornaConteggi: vi.fn()
    };
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { queryParamMap: queryParams$ } },
        { provide: Router, useValue: router },
        { provide: ConfigService, useValue: { getConfig: vi.fn().mockReturnValue(of({ itemRow: {} })) } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: {
          _removeEmpty: (o: any) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v != null)),
          _queryToHttpParams: (q: any) => q
        } },
        { provide: TranslateService, useValue: { instant: (k: string) => k } },
        { provide: BsModalService, useValue: modalService },
        { provide: OrganizzazioneManageContesto, useValue: ctx }
      ]
    });
  });

  it('should list the members of the organization by default', () => {
    const c = crea();
    expect(c.filtro()).toBe('associati');
    expect(apiService.getList).toHaveBeenCalledWith('organizzazioni/o1/utenti', { params: {} }, '');
    expect(c.righe()[0]).toEqual(expect.objectContaining({ id_utente: 'u1', cognome: 'Rossi', ruolo_organizzazione: 'operatore_api', ruolo_pdnd_admin: 'admin' }));
  });

  it('should list the users to manage with the filter of the query param, keeping the search', () => {
    const c = crea();
    c._onSearch({ q: 'ros' });
    queryParams$.next(convertToParamMap({ filtro: 'da_gestire' }));
    expect(c.filtro()).toBe('da_gestire');
    expect(apiService.getList).toHaveBeenLastCalledWith('utenti', { params: { q: 'ros', dashboard: 'true' } }, '');
  });

  it('should show the count of the active filter from the list and the other from the totals', () => {
    const c = crea();
    expect(c.totale('associati')).toBe(1);
    expect(c.totale('da_gestire')).toBe(2);
  });

  it('should change the filter through the query param', () => {
    const c = crea();
    c.selezionaFiltro('da_gestire');
    expect(router.navigate).toHaveBeenCalledWith([], expect.objectContaining({ queryParams: { filtro: 'da_gestire' } }));
    router.navigate.mockClear();
    c.selezionaFiltro('associati');
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('should open the user keeping the filter for the way back', () => {
    queryParams$.next(convertToParamMap({ filtro: 'da_gestire' }));
    const c = crea();
    c.apriDettaglio({ id_utente: 'u1' });
    expect(router.navigate).toHaveBeenCalledWith(['/organizzazione-manage', 'o1', 'utenti', 'u1'], { queryParams: { filtro: 'da_gestire' } });
  });

  it('should add a user and refresh list and counters', () => {
    const onClose = new Subject<any>();
    modalService.show.mockReturnValue({ content: { onClose } });
    const c = crea();
    c.apriAggiunta();
    expect(modalService.show.mock.calls[0][1].initialState).toEqual(expect.objectContaining({ mode: 'add', presetIdOrganizzazione: 'o1', presetNomeOrganizzazione: 'Ente' }));
    onClose.next({ id_utente: 'u2', ruolo_organizzazione: null });
    expect(apiService.postElementRelated).toHaveBeenCalledWith('organizzazioni', 'o1', 'utenti', { id_utente: 'u2', ruolo_organizzazione: null });
    expect(ctx.aggiornaConteggi).toHaveBeenCalled();
  });

  it('should not add or remove users in read-only mode', () => {
    ctx.canModify.mockReturnValue(false);
    const c = crea();
    c.apriAggiunta();
    c.confermaRimozione({ id_utente: 'u1' });
    expect(modalService.show).not.toHaveBeenCalled();
  });
});
