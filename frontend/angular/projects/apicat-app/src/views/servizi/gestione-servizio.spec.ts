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
import { gestioneServizioVisibile } from './gestione-servizio';

describe('gestioneServizioVisibile', () => {
  const auth = (gestore: boolean, gestione: boolean) => ({
    isGestore: vi.fn().mockReturnValue(gestore),
    canManagement: vi.fn().mockReturnValue(gestione)
  });

  it('should follow the management roles of the service', () => {
    expect(gestioneServizioVisibile(auth(false, true), { stato: 'bozza' }, ['referente'])).toBe(true);
    expect(gestioneServizioVisibile(auth(false, false), { stato: 'bozza' }, [])).toBe(false);
  });

  it('should allow only the gestore on a package', () => {
    expect(gestioneServizioVisibile(auth(false, true), { package: true }, ['referente'])).toBe(false);
    expect(gestioneServizioVisibile(auth(true, false), { package: true }, [])).toBe(true);
  });

  it('should be hidden without a service', () => {
    expect(gestioneServizioVisibile(auth(true, true), null)).toBe(false);
  });
});
