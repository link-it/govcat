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
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

import { OpenAPIService } from '@app/services/openAPI.service';

/**
 * Soggetto aderente di un'adesione a un servizio di fruizione: uno dei soggetti del dominio.
 * Per tutti il default del dominio (in modifica il soggetto attuale), solo il gestore sceglie.
 */

/** Soggetto aderente iniziale: l'attuale dell'adesione, altrimenti il soggetto di default del dominio. */
export function soggettoFruizioneIniziale(servizio: any, attuale: any | null | undefined): any | null {
  return attuale?.id_soggetto ? attuale : (servizio?.dominio?.soggetto_referente || null);
}

/** Opzioni del gestore: i soggetti del dominio, più l'attuale se non è più tra questi (resta accettato). */
export function opzioniSoggettoFruizione(soggettiDominio: any[], attuale: any | null | undefined): any[] {
  const _opzioni = [...(soggettiDominio || [])];
  if (attuale?.id_soggetto && !_opzioni.some((s: any) => s.id_soggetto === attuale.id_soggetto)) {
    _opzioni.push(attuale);
  }
  return _opzioni;
}

/** Soggetti del dominio del servizio (il primo è il default); lista vuota in caso di errore. */
export function soggettiDominioServizio$(apiService: OpenAPIService, idServizio: string | null | undefined): Observable<any[]> {
  if (!idServizio) { return of([]); }
  return apiService.getList(`servizi/${idServizio}/soggetti-api`).pipe(
    map((resp: any) => resp?.content || []),
    catchError(() => of([]))
  );
}
