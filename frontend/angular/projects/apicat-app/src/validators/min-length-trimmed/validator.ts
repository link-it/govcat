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
import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';
import { isPresent } from '../util/lang';

/**
 * Lunghezza minima contata senza gli spazi iniziali e finali.
 * Un valore vuoto o di soli spazi e` valido (per l'obbligatorieta` usare Validators.required).
 * Errore: { minLengthTrimmed: { requiredLength, actualLength } }.
 */
export const minLengthTrimmed = (length: number): ValidatorFn => {
  return (control: AbstractControl): ValidationErrors | null => {
    if (!isPresent(control.value)) {
      return null;
    }
    const actualLength = String(control.value).trim().length;
    if (actualLength === 0 || actualLength >= length) {
      return null;
    }
    return { minLengthTrimmed: { requiredLength: length, actualLength } };
  };
};
