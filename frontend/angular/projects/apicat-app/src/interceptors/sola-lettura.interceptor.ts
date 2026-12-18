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
import { HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Injectable, Injector, inject } from '@angular/core';
import { Observable, throwError } from 'rxjs';

import { ConfigService } from '@linkit/components';
import { AuthenticationService } from '@services/authentication.service';

const METODI_SCRITTURA: string[] = ['POST', 'PUT', 'PATCH', 'DELETE'];

/** Scritture consentite anche in sola lettura: azioni personali e POST che sono letture. */
const SCRITTURE_CONSENTITE: RegExp[] = [
  /^\/profilo(\/|$)/,
  /^\/registrazione(\/|$)/,
  /^\/notifiche\/[^/]+$/,
  /^\/utenti\/[^/]+\/settings(\/notifiche)?$/,
  /^\/tools\//
];

/** Sulle API PDND l'unica POST consentita e' la ricerca degli e-service di un ente. */
const LETTURE_PDND: RegExp = /^\/[^/]+\/organizations\/origin\/[^/]+\/externalId\/[^/]+\/eservices$/;

/** Codice d'errore restituito dal backend per le scritture in sola lettura. */
const SOLA_LETTURA_ERROR_DETAIL = 'AUT.403.SOLA.LETTURA';

/**
 * Con il catalogo in sola lettura blocca le scritture verso le API del catalogo e della PDND,
 * salvo le eccezioni. I servizi sono letti al momento dell'uso per evitare
 * la dipendenza circolare con HttpClient.
 */
@Injectable({ providedIn: 'root' })
export class SolaLetturaInterceptor implements HttpInterceptor {

  private readonly injector = inject(Injector);

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (!this._isScritturaBloccabile(req) || !this.injector.get(AuthenticationService).isSolaLettura()) {
      return next.handle(req);
    }
    return throwError(() => new HttpErrorResponse({
      status: 403,
      statusText: 'Forbidden',
      url: req.url,
      error: { status: 403, title: 'Forbidden', detail: SOLA_LETTURA_ERROR_DETAIL }
    }));
  }

  private _isScritturaBloccabile(req: HttpRequest<any>): boolean {
    if (!METODI_SCRITTURA.includes(req.method.toUpperCase())) { return false; }
    const url = req.url;
    const _govapi = this.injector.get(ConfigService).getConfiguration()?.AppConfig?.GOVAPI || {};
    const _catalogo = this._path(url, _govapi.HOST);
    if (_catalogo !== null) {
      return !SCRITTURE_CONSENTITE.some((re: RegExp) => re.test(_catalogo));
    }
    const _pdnd = this._path(url, _govapi.HOST_PDND);
    return _pdnd !== null && !LETTURE_PDND.test(_pdnd);
  }

  /** Percorso relativo all'host indicato, `null` se la richiesta e' verso un altro host. */
  private _path(url: string, host: string | undefined): string | null {
    if (!host) { return null; }
    const _index = url.indexOf(host);
    if (_index === -1) { return null; }
    return url.substring(_index + host.length).split('?')[0];
  }
}
