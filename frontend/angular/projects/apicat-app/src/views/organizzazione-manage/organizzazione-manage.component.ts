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
import { Component, DestroyRef, computed, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { TranslateModule } from '@ngx-translate/core';

import { COMPONENTS_IMPORTS } from '@linkit/components';

import { OrganizzazioneManageContesto } from './organizzazione-manage-contesto.service';

/**
 * Gestione organizzazione: intestazione e navigazione tra le sezioni (Utenti, Domini, Audit),
 * ciascuna rotta figlia con i propri filtri.
 */
@Component({
  selector: 'app-organizzazione-manage',
  templateUrl: './organizzazione-manage.component.html',
  styleUrls: ['./organizzazione-manage.component.scss'],
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TranslateModule, ...COMPONENTS_IMPORTS],
  providers: [OrganizzazioneManageContesto]
})
export class OrganizzazioneManageComponent {
  static readonly Name = 'OrganizzazioneManageComponent';

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly ctx = inject(OrganizzazioneManageContesto);

  readonly breadcrumbs = computed(() => [
    { label: 'APP.ORGANIZATION_MANAGE.Title', url: '', type: 'title', iconBs: 'buildings' },
    { label: this.ctx.organizzazione()?.nome || this.ctx.id() || '', url: '', type: 'title' }
  ]);

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe((params) => {
      this.ctx.imposta(params.get('id'));
    });
  }

  onBreadcrumb(event: any): void {
    if (event?.url) { this.router.navigate([event.url]); }
  }
}
