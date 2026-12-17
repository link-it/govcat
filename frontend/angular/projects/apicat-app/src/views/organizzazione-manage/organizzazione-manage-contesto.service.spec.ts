import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthenticationService } from '@services/authentication.service';
import { OpenAPIService } from '@services/openAPI.service';

import { OrganizzazioneManageContesto, elementiRisposta } from './organizzazione-manage-contesto.service';

describe('OrganizzazioneManageContesto', () => {
  let apiService: any;
  let auth: any;

  const crea = () => TestBed.inject(OrganizzazioneManageContesto);

  beforeEach(() => {
    apiService = {
      getDetails: vi.fn().mockReturnValue(of({ nome: 'Ente' })),
      getList: vi.fn((path: string) => of({ page: { totalElements: path === 'domini' ? 3 : path === 'utenti' ? 2 : 12 } }))
    };
    auth = {
      isGestore: vi.fn().mockReturnValue(false),
      isCoordinatore: vi.fn().mockReturnValue(false),
      isAmministratoreOrganizzazione: vi.fn((id: string) => id === 'o1'),
      isSolaLettura: vi.fn().mockReturnValue(false)
    };
    TestBed.configureTestingModule({
      providers: [
        OrganizzazioneManageContesto,
        { provide: OpenAPIService, useValue: apiService },
        { provide: AuthenticationService, useValue: auth }
      ]
    });
  });

  it('should load the organization and the counters of the sections', () => {
    const ctx = crea();
    ctx.imposta('o1');
    expect(apiService.getDetails).toHaveBeenCalledWith('organizzazioni', 'o1');
    expect(ctx.organizzazione()?.nome).toBe('Ente');
    expect(apiService.getList).toHaveBeenCalledWith('organizzazioni/o1/utenti', { params: { size: '1' } });
    expect(apiService.getList).toHaveBeenCalledWith('utenti', { params: { dashboard: 'true', size: '1' } });
    expect([ctx.totaleUtenti(), ctx.totaleDaGestire(), ctx.totaleDomini()]).toEqual([12, 2, 3]);
  });

  it('should keep the page usable when the organization or a counter cannot be read', () => {
    apiService.getDetails.mockReturnValue(throwError(() => ({ status: 404 })));
    apiService.getList = vi.fn().mockReturnValue(throwError(() => ({ status: 500 })));
    const ctx = crea();
    ctx.imposta('o1');
    expect(ctx.errore()).toBe(true);
    expect(ctx.totaleUtenti()).toBe(0);
  });

  it('should allow management to the organization admin and modifications only outside read-only mode', () => {
    const ctx = crea();
    expect(ctx.canManage()).toBe(false);
    ctx.imposta('o1');
    expect(ctx.canManage()).toBe(true);
    expect(ctx.canModify()).toBe(true);
    auth.isSolaLettura.mockReturnValue(true);
    expect(ctx.canModify()).toBe(false);
    ctx.imposta('o2');
    expect(ctx.canManage()).toBe(false);
  });

  it('should read the items of any paged response', () => {
    expect(elementiRisposta({ content: [1] })).toEqual([1]);
    expect(elementiRisposta({ items: [2] })).toEqual([2]);
    expect(elementiRisposta([3])).toEqual([3]);
    expect(elementiRisposta(null)).toEqual([]);
  });
});
