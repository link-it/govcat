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
import { Routes } from '@angular/router';

import { TaxonomiesComponent } from './taxonomies.component';
import { TaxonomyDetailsComponent } from './taxonomy-details/taxonomy-details.component';
import { solaLetturaGuard } from '@app/guard/sola-lettura.guard';

export const TAXONOMIES_ROUTES: Routes = [
  {
    path: '',
    children: [
      {
        path: '',
        data: { breadcrumb: 'Tassonomie' },
        component: TaxonomiesComponent
      },
      {
        path: ':id',
        canActivate: [solaLetturaGuard],
        data: { breadcrumb: ':id', solaLetturaNuovo: 'id', solaLetturaRedirect: ['/tassonomie'] },
        component: TaxonomyDetailsComponent
      },
      {
        path: ':id/categorie',
        data: { breadcrumb: 'Categorie' },
        loadChildren: () => import('./taxonomy-categories/taxonomy-categories.routes').then(m => m.TAXONOMY_CATEGORIES_ROUTES)
      }
    ]
  }
];
