/*
 * GovCat - GovWay API Catalogue
 * https://github.com/link-it/govcat
 *
 * Copyright (c) 2021-2026 Link.it srl (https://link.it).
 */
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, convertToParamMap } from '@angular/router';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { isObservable, of } from 'rxjs';

import { Tools } from '@linkit/components';
import { AuthenticationService } from '../services/authentication.service';
import { OpenAPIService } from '../services/openAPI.service';

import { solaLetturaGuard } from './sola-lettura.guard';

describe('solaLetturaGuard', () => {
  let isSolaLettura: any;
  let saved: any;

  beforeEach(() => {
    saved = Tools.Configurazione;
    Tools.Configurazione = { generale: {} };
    isSolaLettura = vi.fn().mockReturnValue(true);
    TestBed.configureTestingModule({
      providers: [
        { provide: Router, useValue: { createUrlTree: (c: any[]) => ({ commands: c }) as unknown as UrlTree } },
        { provide: AuthenticationService, useValue: { isSolaLettura } },
        { provide: OpenAPIService, useValue: { getList: vi.fn().mockReturnValue(of({})) } }
      ]
    });
  });

  afterEach(() => { Tools.Configurazione = saved; });

  const esegui = (data: any, params: any = {}): any => {
    const padre = { paramMap: convertToParamMap({ id: 'padre', sid: 'srv' }) };
    const route: any = { data, paramMap: convertToParamMap(params) };
    route.pathFromRoot = [padre, route];
    let esito: any;
    TestBed.runInInjectionContext(() => {
      const r = solaLetturaGuard(route as ActivatedRouteSnapshot, {} as RouterStateSnapshot);
      if (isObservable(r)) { r.subscribe((v: any) => { esito = v; }); } else { esito = r; }
    });
    return esito;
  };

  it('should redirect to the configured page, filling the parameters', () => {
    expect(esegui({ solaLetturaRedirect: ['/servizi', ':id', 'view'] }, { id: 'abc' })).toEqual({ commands: ['/servizi', 'abc', 'view'] });
    expect(isSolaLettura).toHaveBeenCalledWith(Tools.Configurazione);
  });

  it('should redirect to the services by default', () => {
    expect(esegui({})).toEqual({ commands: ['/servizi'] });
  });

  it('should read the parameters of the parent routes too', () => {
    expect(esegui({ solaLetturaRedirect: ['/servizi', ':sid'] }, { id: 'abc' })).toEqual({ commands: ['/servizi', 'srv'] });
  });

  it('should apply to the detail pages only when they create a new item', () => {
    const data = { solaLetturaNuovo: 'id', solaLetturaRedirect: ['/tassonomie'] };
    expect(esegui(data, { id: 'abc' })).toBe(true);
    expect(esegui(data, { id: 'new' })).toEqual({ commands: ['/tassonomie'] });
  });

  it('should allow the page when the read-only mode does not apply', () => {
    isSolaLettura.mockReturnValue(false);
    expect(esegui({ solaLetturaRedirect: ['/adesioni'] })).toBe(true);
  });
});
