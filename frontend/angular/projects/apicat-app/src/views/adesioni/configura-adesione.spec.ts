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
import { describe, expect, it, vi } from 'vitest';
import { configuraAdesioneVisibile } from './configura-adesione';

describe('configuraAdesioneVisibile', () => {
  const auth = (gestore: boolean, referentiSempre: boolean) => ({
    isGestore: vi.fn().mockReturnValue(gestore),
    _isDatoSempreModificabile: vi.fn().mockReturnValue(referentiSempre)
  });

  it('should be visible before production', () => {
    expect(configuraAdesioneVisibile(auth(false, false), { stato: 'bozza' }, [])).toBe(true);
  });

  it('should be visible in production only to the gestore or to who can always edit the referents', () => {
    for (const stato of ['pubblicato_produzione', 'pubblicato_produzione_senza_collaudo']) {
      expect(configuraAdesioneVisibile(auth(false, false), { stato }, [])).toBe(false);
      expect(configuraAdesioneVisibile(auth(true, false), { stato }, [])).toBe(true);
      expect(configuraAdesioneVisibile(auth(false, true), { stato }, [])).toBe(true);
    }
  });

  it('should be hidden without a subscription', () => {
    expect(configuraAdesioneVisibile(auth(true, true), null)).toBe(false);
  });
});
