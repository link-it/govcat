/*
 * GovCat - GovWay API Catalogue
 * https://github.com/link-it/govcat
 *
 * Copyright (c) 2021-2026 Link.it srl (https://link.it).
 */
import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, HttpHandler, HttpRequest, HttpResponse } from '@angular/common/http';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';

import { ConfigService } from '@linkit/components';
import { AuthenticationService } from '@services/authentication.service';

import { SolaLetturaInterceptor } from './sola-lettura.interceptor';

describe('SolaLetturaInterceptor', () => {
  let interceptor: SolaLetturaInterceptor;
  let handler: HttpHandler;
  let solaLettura: boolean;

  beforeEach(() => {
    solaLettura = true;
    handler = { handle: vi.fn().mockReturnValue(of(new HttpResponse({ status: 200 }))) };
    TestBed.configureTestingModule({
      providers: [
        { provide: ConfigService, useValue: { getConfiguration: () => ({ AppConfig: { GOVAPI: { HOST: '/govcat-api/api/v1', HOST_PDND: '/govcat-api/pdnd/v1' } } }) } },
        { provide: AuthenticationService, useValue: { isSolaLettura: () => solaLettura } }
      ]
    });
    interceptor = TestBed.inject(SolaLetturaInterceptor);
  });

  const esegui = (method: string, url: string): any => {
    let errore: any = null;
    const req = new HttpRequest(method as any, url, method === 'GET' || method === 'DELETE' ? null : {});
    interceptor.intercept(req, handler).subscribe({ error: (e: any) => { errore = e; } });
    return errore;
  };

  it('should block the catalogue writes', () => {
    for (const [method, url] of [
      ['POST', '/govcat-api/api/v1/servizi'],
      ['PUT', '/govcat-api/api/v1/adesioni/1'],
      ['DELETE', '/govcat-api/api/v1/servizi/1/allegati/2'],
      ['POST', '/govcat-api/api/v1/adesioni/1/stato'],
      ['PUT', '/govcat-api/api/v1/utenti/1'],
      ['POST', '/govcat-api/pdnd/v1/collaudo/agreements/1/approve'],
      ['POST', '/govcat-api/pdnd/v1/produzione/purposes/1/unsuspend'],
      ['POST', '/govcat-api/pdnd/v1/collaudo/tenants/1/attributes']
    ]) {
      const errore = esegui(method, url);
      expect(errore instanceof HttpErrorResponse).toBe(true);
      expect(errore.status).toBe(403);
      expect(errore.error.detail).toBe('AUT.403.SOLA.LETTURA');
    }
    expect(handler.handle).not.toHaveBeenCalled();
  });

  it('should let the reads, the personal actions and the other hosts through', () => {
    for (const [method, url] of [
      ['GET', '/govcat-api/api/v1/servizi'],
      ['PUT', '/govcat-api/api/v1/profilo'],
      ['DELETE', '/govcat-api/api/v1/profilo/organizzazione'],
      ['POST', '/govcat-api/api/v1/registrazione/completa'],
      ['PUT', '/govcat-api/api/v1/notifiche/1'],
      ['PUT', '/govcat-api/api/v1/utenti/1/settings/notifiche'],
      ['POST', '/govcat-api/api/v1/tools/lista-risorse-api'],
      ['POST', '/govcat-api/monitor/v1/transazioni?q=1'],
      ['POST', '/govcat-api/pdnd/v1/collaudo/organizations/origin/IPA/externalId/x/eservices'],
      ['POST', '/assets/config/app-config.json']
    ]) {
      expect(esegui(method, url)).toBeNull();
    }
    expect(handler.handle).toHaveBeenCalledTimes(10);
  });

  it('should let everything through when the read-only mode does not apply', () => {
    solaLettura = false;
    expect(esegui('POST', '/govcat-api/api/v1/servizi')).toBeNull();
    expect(handler.handle).toHaveBeenCalledTimes(1);
  });
});
