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

/** Ruoli usati per le voci di menu della gestione del servizio. */
export interface RuoliGestioneServizio {
  isGestore(grant?: string[]): boolean;
  canManagement(module: string, submodule: string, state: string, grant?: string[]): boolean;
}

/**
 * Voce "Gestione" del servizio (e "Audit", che ne segue la visibilità): per i package
 * solo il gestore, altrimenti i ruoli di gestione del servizio.
 */
export function gestioneServizioVisibile(auth: RuoliGestioneServizio, servizio: any, ruoli: string[] = []): boolean {
  if (!servizio) { return false; }
  return servizio.package
    ? auth.isGestore(ruoli)
    : auth.canManagement('servizio', 'servizio', servizio.stato, ruoli);
}
