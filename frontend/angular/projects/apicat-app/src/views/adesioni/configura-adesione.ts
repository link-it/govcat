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

/** Ruoli usati per le voci di menu della configurazione dell'adesione. */
export interface RuoliConfiguraAdesione {
  isGestore(grant?: string[]): boolean;
  _isDatoSempreModificabile(module: string, classeDato: string, grant?: string[]): boolean;
}

const STATI_FINALI = ['pubblicato_produzione', 'pubblicato_produzione_senza_collaudo'];

/**
 * Voce "Configura" dell'adesione (e "Audit", che ne segue la visibilità): prima della
 * produzione per tutti; dopo solo al gestore e a chi può sempre modificare i referenti.
 */
export function configuraAdesioneVisibile(auth: RuoliConfiguraAdesione, adesione: any, ruoli: string[] = []): boolean {
  if (!adesione) { return false; }
  return !STATI_FINALI.includes(adesione.stato || '')
    || auth.isGestore(ruoli)
    || auth._isDatoSempreModificabile('adesione', 'referenti', ruoli);
}
