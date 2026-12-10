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
import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

import { AuthenticationService } from '../services/authentication.service';
import { OpenAPIService } from '../services/openAPI.service';
import { configurazioneRemota$ } from './configurazione-remota';

/**
 * Pagine di creazione e modifica: con il catalogo in sola lettura rimanda alla pagina
 * indicata in `data.solaLetturaRedirect` (i segmenti `:param` prendono il valore del parametro, anche delle rotte padre),
 * per default all'elenco dei servizi. Con `data.solaLetturaNuovo` (nome di un parametro)
 * vale solo quando il parametro e' `new`, per le pagine di dettaglio che fanno anche da creazione.
 */
export const solaLetturaGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const router = inject(Router);
  const authenticationService = inject(AuthenticationService);
  const apiService = inject(OpenAPIService);
  const _param = (nome: string): string | null => [...route.pathFromRoot].reverse().map((r: ActivatedRouteSnapshot) => r.paramMap.get(nome)).find((v: string | null) => v !== null) ?? null;
  const _nuovo: string | undefined = route.data?.['solaLetturaNuovo'];
  if (_nuovo && _param(_nuovo) !== 'new') {
    return true;
  }
  const _segmenti: string[] = route.data?.['solaLetturaRedirect'] || ['/servizi'];
  const _redirect = router.createUrlTree(_segmenti.map((s: string) => (s.startsWith(':') ? (_param(s.substring(1)) || s) : s)));
  return configurazioneRemota$(apiService).pipe(
    catchError(() => of(null)),
    map((configurazione: any) => (authenticationService.isSolaLettura(configurazione) ? _redirect : true))
  );
};
