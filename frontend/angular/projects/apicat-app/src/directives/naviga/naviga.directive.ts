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
import { Directive, HostListener, inject, input } from '@angular/core';

import { NavigationService } from '@app/services/navigation.service';

/**
 * Navigazione da un pulsante: con Ctrl/Cmd o il tasto centrale del mouse apre la rotta in una
 * nuova scheda, come i link dei menu e delle liste.
 */
@Directive({
  selector: '[appNaviga]',
  standalone: true
})
export class NavigaDirective {
  private readonly navigationService = inject(NavigationService);

  readonly appNaviga = input.required<any[]>();

  @HostListener('click', ['$event'])
  @HostListener('auxclick', ['$event'])
  onClick(event: MouseEvent): void {
    if (event.type === 'auxclick' && event.button !== 1) { return; }
    this.navigationService.navigateWithEvent(event, this.appNaviga());
  }
}
