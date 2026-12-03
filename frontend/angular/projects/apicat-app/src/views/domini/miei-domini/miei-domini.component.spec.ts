import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';

import { ConfigService, Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { OrganizationContextService } from '@app/services/organization-context.service';

import { MieiDominiComponent } from './miei-domini.component';

describe('MieiDominiComponent', () => {
  let apiService: any;
  let router: any;
  let org$: BehaviorSubject<any>;

  const dominio = (id: string) => ({ id_dominio: id, nome: `Dominio ${id}`, visibilita: 'pubblico' });
  const crea = () => TestBed.runInInjectionContext(() => new MieiDominiComponent());

  beforeEach(() => {
    vi.useFakeTimers();
    apiService = { getList: vi.fn().mockReturnValue(of({ content: [dominio('d1')], page: { totalElements: 1 }, _links: {} })) };
    router = { navigate: vi.fn() };
    org$ = new BehaviorSubject<any>({ organizzazione: { id_organizzazione: 'o1' } });
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: Router, useValue: router },
        { provide: ConfigService, useValue: { getConfig: vi.fn().mockReturnValue(of({ itemRow: {} })) } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: {
          _removeEmpty: (o: any) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v != null)),
          _queryToHttpParams: (q: any) => q
        } },
        { provide: OrganizationContextService, useValue: { current$: org$.asObservable() } }
      ]
    });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('should list the domains of the referent, without creation', () => {
    const c = crea();
    c.ngOnInit();
    c.ngAfterViewInit();
    vi.runAllTimers();
    expect(apiService.getList).toHaveBeenCalledWith('domini', { params: { miei_domini: true, sort: 'nome,asc' } }, '');
    expect(c.domini().map((d: any) => d.id)).toEqual(['d1']);
    expect(c.paging().totalElements).toBe(1);
    expect(c.spin()).toBe(false);
    expect(c._config).toEqual({ itemRow: {} });
  });

  it('should search by text and say when the empty list depends on the search', () => {
    const c = crea();
    c._onSearch({ q: 'int' });
    expect(apiService.getList).toHaveBeenLastCalledWith('domini', { params: { q: 'int', miei_domini: true, sort: 'nome,asc' } }, '');
    expect(c._haFiltro).toBe(true);
    c._onSearch({ q: '' });
    expect(c._haFiltro).toBe(false);
  });

  it('should load the next page from the links', () => {
    apiService.getList.mockReturnValueOnce(of({ content: [dominio('d1')], page: { totalElements: 2 }, _links: { next: { href: 'next' } } }));
    const c = crea();
    c.refresh();
    apiService.getList.mockReturnValueOnce(of({ content: [dominio('d2')], page: { totalElements: 2 }, _links: {} }));
    c.__loadMoreData();
    expect(apiService.getList).toHaveBeenLastCalledWith('domini', undefined, 'next');
    expect(c.domini().map((d: any) => d.id)).toEqual(['d1', 'd2']);
  });

  it('should reload when the organization in session changes', () => {
    const c = crea();
    c.ngOnInit();
    expect(apiService.getList).not.toHaveBeenCalled();
    org$.next({ organizzazione: { id_organizzazione: 'o2' } });
    expect(apiService.getList).toHaveBeenCalledTimes(1);
    c.ngOnDestroy();
    org$.next({ organizzazione: { id_organizzazione: 'o3' } });
    expect(apiService.getList).toHaveBeenCalledTimes(1);
  });

  it('should signal a loading error', () => {
    apiService.getList.mockReturnValue(throwError(() => ({ status: 403 })));
    const c = crea();
    c.refresh();
    expect(c.errore()).toBe(true);
    expect(c.spin()).toBe(false);
    expect(Tools.OnError).toHaveBeenCalled();
  });

  it('should open the domain in "I miei domini"', () => {
    const c = crea();
    c._apriDominio({ data: { id: 'd1', source: dominio('d1') } });
    expect(router.navigate).toHaveBeenCalledWith(['/miei-domini', 'd1']);
    c._apriDominio({ data: null });
    expect(router.navigate).toHaveBeenCalledTimes(1);
  });
});
