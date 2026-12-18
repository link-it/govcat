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
import { Injectable, inject, signal } from '@angular/core';
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

import { AuthenticationService } from '@services/authentication.service';
import { OpenAPIService } from '@services/openAPI.service';

import { ItemOrganizzazione } from '../../model/itemOrganizzazione';

export const ORG_MODEL = 'organizzazioni';
export const UTENTI_SUB_PATH = 'utenti';
export const UTENTI_MODEL = 'utenti';
export const DOMINI_MODEL = 'domini';

/** Parametri della lista degli utenti da gestire (stessa vista della dashboard). */
export const PARAMETRI_DA_GESTIRE = { dashboard: 'true' };

/** Valore del query param `filtro` della sezione Utenti per gli utenti da gestire. */
export const FILTRO_DA_GESTIRE = 'da_gestire';

/** Elementi di una risposta paginata, qualunque sia la forma restituita. */
export function elementiRisposta(response: any): any[] {
  if (Array.isArray(response?.content)) { return response.content; }
  if (Array.isArray(response?.items)) { return response.items; }
  return Array.isArray(response) ? response : [];
}

/**
 * Stato condiviso dalla pagina di gestione organizzazione e dalle sue sezioni:
 * organizzazione, permessi e contatori mostrati nella navigazione.
 */
@Injectable()
export class OrganizzazioneManageContesto {
  private readonly apiService = inject(OpenAPIService);
  private readonly authenticationService = inject(AuthenticationService);

  readonly id = signal<string | null>(null);
  readonly organizzazione = signal<ItemOrganizzazione | null>(null);
  readonly errore = signal<boolean>(false);

  readonly totaleUtenti = signal<number>(0);
  readonly totaleDaGestire = signal<number>(0);
  readonly totaleDomini = signal<number>(0);

  imposta(id: string | null): void {
    this.id.set(id);
    this.organizzazione.set(null);
    this.errore.set(false);
    if (!id) { return; }
    this.apiService.getDetails(ORG_MODEL, id).subscribe({
      next: (response: any) => this.organizzazione.set(response),
      error: () => this.errore.set(true)
    });
    this.aggiornaConteggi();
  }

  canManage(): boolean {
    const _id = this.id();
    if (!_id) { return false; }
    return this.authenticationService.isGestore()
      || this.authenticationService.isCoordinatore()
      || this.authenticationService.isAmministratoreOrganizzazione(_id);
  }

  /** Aggiunta, modifica e rimozione di utenti e domini: escluse con il catalogo in sola lettura. */
  canModify(): boolean {
    return this.canManage() && !this.authenticationService.isSolaLettura();
  }

  /** Contatori della navigazione, senza filtri di ricerca. */
  aggiornaConteggi(): void {
    const _id = this.id();
    if (!_id) { return; }
    this._totale(`${ORG_MODEL}/${_id}/${UTENTI_SUB_PATH}`).subscribe((n: number) => this.totaleUtenti.set(n));
    this._totale(UTENTI_MODEL, PARAMETRI_DA_GESTIRE).subscribe((n: number) => this.totaleDaGestire.set(n));
    this._totale(DOMINI_MODEL).subscribe((n: number) => this.totaleDomini.set(n));
  }

  private _totale(path: string, params: Record<string, string> = {}): Observable<number> {
    return this.apiService.getList(path, { params: { ...params, size: '1' } }).pipe(
      map((response: any) => response?.page?.totalElements ?? elementiRisposta(response).length),
      catchError(() => of(0))
    );
  }
}
