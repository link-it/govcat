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

import { AdesioniComponent } from './adesioni.component';
import { AdesioneDetailsComponent } from './adesione-details/adesione-details.component';
import { AdesioneCreateComponent } from './adesione-create/adesione-create.component';
import { AdesioneViewComponent } from './adesione-view/adesione-view.component';
import { AdesioneConfigurazioneWizardComponent } from './adesione-configurazione-wizard/adesione-configurazione-wizard.component';
import { solaLetturaGuard } from '@app/guard/sola-lettura.guard';

export const ADESIONI_ROUTES: Routes = [
  {
    path: '',
    children: [
      {
        path: '',
        component: AdesioniComponent
      },
      // Nuovo layout creazione adesione (FASE 0 wizard-like).
      // DEVE precedere `:id/edit` perche` Angular valuta le rotte in
      // ordine: `new/edit` matcha sia questa che `:id/edit` (id='new').
      {
        path: 'new/edit',
        canActivate: [solaLetturaGuard],
        data: { breadcrumb: 'Nuova adesione', solaLetturaRedirect: ['/adesioni'] },
        component: AdesioneCreateComponent
      },
      {
        path: ':id/edit',
        data: { breadcrumb: ':id/edit' },
        component: AdesioneDetailsComponent
      },
      {
        path: ':id/view',
        data: { breadcrumb: 'Visualizzazione adesione' },
        component: AdesioneViewComponent
      },
      {
        path: ':id',
        data: { breadcrumb: 'Configurazione Wizard' },
        component: AdesioneConfigurazioneWizardComponent
      },
      {
        path: ':id/referenti',
        data: { breadcrumb: 'Referents' },
        loadChildren: () => import('./adesione-referenti/adesione-referenti.routes').then(m => m.ADESIONE_REFERENTI_ROUTES)
      },
      {
        path: ':id/comunicazioni',
        data: { breadcrumb: 'comunicazioni' },
        loadChildren: () => import('./adesione-comunicazioni/adesione-comunicazioni.routes').then(m => m.ADESIONE_COMUNICAZIONI_ROUTES)
      },
      {
        path: ':id/configurazioni',
        data: { breadcrumb: 'configurazioni' },
        loadChildren: () => import('./adesione-configurazioni/adesione-configurazioni.routes').then(m => m.ADESIONE_CONFIGURAZIONI_ROUTES)
      },
      {
        path: ':id/registro-operazioni',
        data: { breadcrumb: 'RegistroOperazioni', registro: 'adesione' },
        loadChildren: () => import('../registro-operazioni/registro-operazioni.routes').then(m => m.REGISTRO_OPERAZIONI_ROUTES)
      }
    ]
  }
];
