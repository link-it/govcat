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
import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { TranslateModule } from '@ngx-translate/core';

import { WizardSubstepperComponent } from './wizard-substepper.component';

describe('WizardSubstepperComponent', () => {
  const steps = [
    { code: 'in_compilazione', stati: ['bozza'] },
    { code: 'in_approvazione', stati: ['richiesto_collaudo'] },
    { code: 'configurato', stati: ['pubblicato_collaudo'] }
  ] as any[];

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [WizardSubstepperComponent, TranslateModule.forRoot()] });
  });

  const aperti = (openCodes: string[]): string[] => {
    const fixture = TestBed.createComponent(WizardSubstepperComponent);
    fixture.componentRef.setInput('steps', steps);
    fixture.componentRef.setInput('currentState', 'pubblicato_collaudo');
    fixture.componentRef.setInput('openCodes', openCodes);
    fixture.detectChanges();
    return fixture.componentInstance.items.filter((i) => i.open).map((i) => i.code);
  };

  it('should keep the completed steps closed by default', () => {
    expect(aperti([])).toEqual([]);
  });

  it('should open the collapsible steps listed in openCodes', () => {
    expect(aperti(['in_compilazione'])).toEqual(['in_compilazione']);
  });

  it('should not open a step without a panel', () => {
    expect(aperti(['in_approvazione'])).toEqual([]);
  });
});
