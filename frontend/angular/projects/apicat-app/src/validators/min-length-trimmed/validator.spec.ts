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
import { describe, it, expect } from 'vitest';
import { FormControl } from '@angular/forms';

import { minLengthTrimmed } from './validator';

describe('minLengthTrimmed(10)', () => {
  const validator = minLengthTrimmed(10);
  const valida = (value: any) => validator(new FormControl(value));

  it('should accept empty values', () => {
    expect(valida(null)).toBeNull();
    expect(valida(undefined)).toBeNull();
    expect(valida('')).toBeNull();
  });

  it('should accept a value of only spaces as empty', () => {
    expect(valida('   \n\t ')).toBeNull();
  });

  it('should accept a value with at least 10 characters', () => {
    expect(valida('0123456789')).toBeNull();
    expect(valida('Descrizione lunga')).toBeNull();
  });

  it('should reject a shorter value, ignoring leading and trailing spaces', () => {
    expect(valida('abc')).toEqual({ minLengthTrimmed: { requiredLength: 10, actualLength: 3 } });
    expect(valida('   012345678   ')).toEqual({ minLengthTrimmed: { requiredLength: 10, actualLength: 9 } });
  });
});
