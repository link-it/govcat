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

import { ServiziComponent } from './servizi.component';
import { ServizioDetailsComponent } from './servizio-details/servizio-details.component';
import { ServizioCreateWizardComponent } from './servizio-create-wizard/servizio-create-wizard.component';
import { ServizioWorkflowWizardComponent } from './servizio-workflow-wizard/servizio-workflow-wizard.component';
import { ServizioViewComponent } from './servizio-view/servizio-view.component';
import { ServiceBreadcrumbsResolver } from './route-resolver/service-breadcrumbs.resolver';

import { ForbidAnonymousGuard } from '@app/guard/forbid-anonymous.guard';
import { CategorieGuard } from '@app/guard/categorie.guard';
import { MonitoraggioGuard } from '@app/guard/monitoraggio.guard';
import { gestioneServizioGuard } from '@app/guard/gestione-servizio.guard';
import { solaLetturaGuard } from '@app/guard/sola-lettura.guard';

export const SERVIZI_ROUTES: Routes = [
  {
    path: '',
    children: [
      {
        path: '',
        data: { breadcrumb: 'Servizi' },
        component: ServiziComponent
      },
      {
        path: 'new/wizard',
        canActivate: [ForbidAnonymousGuard, solaLetturaGuard],
        data: { breadcrumb: 'Nuovo servizio', solaLetturaRedirect: ['/servizi'] },
        component: ServizioCreateWizardComponent
      },
      {
        // Creazione classica: rotta esplicita PRIMA di `:id` (che ora e' il
        // wizard), altrimenti `servizi/new` verrebbe intercettata dal wizard.
        path: 'new',
        canActivate: [ForbidAnonymousGuard, solaLetturaGuard],
        data: { breadcrumb: 'Nuovo servizio', solaLetturaRedirect: ['/servizi'] },
        component: ServizioDetailsComponent
      },
      {
        // Default: il dettaglio del servizio e' ora il wizard a fasi.
        path: ':id',
        canActivate: [ForbidAnonymousGuard, gestioneServizioGuard],
        data: { breadcrumb: 'Dettaglio servizio' },
        component: ServizioWorkflowWizardComponent
      },
      {
        // Vista/modifica classica, accessibile su rotta dedicata.
        path: ':id/classic',
        canActivate: [ForbidAnonymousGuard, gestioneServizioGuard],
        data: { breadcrumb: 'Dettaglio servizio' },
        component: ServizioDetailsComponent
      },
      {
        // Backward-compat: la vecchia rotta wizard reindirizza al default.
        path: ':id/wizard',
        redirectTo: ':id',
        pathMatch: 'full'
      },
      {
        path: ':sid/view',
        data: { breadcrumb: 'Visualizzazione servizio' },
        component: ServizioViewComponent
      },
      {
        path: ':id/adesioni',
        canActivate: [ForbidAnonymousGuard],
        loadChildren: () => import('../../views/adesioni/adesioni.routes').then(m => m.ADESIONI_ROUTES),
        resolve: { serviceBreadcrumbs: ServiceBreadcrumbsResolver }
      },
      {
        path: ':id/gruppi',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Gruppi' },
        loadChildren: () => import('./servizio-gruppi/servizio-gruppi.routes').then(m => m.SERVIZIO_GRUPPI_ROUTES)
      },
      {
        path: ':id/categorie',
        canActivate: [ForbidAnonymousGuard, CategorieGuard],
        data: { breadcrumb: 'Categorie' },
        loadChildren: () => import('./servizio-categorie/servizio-categorie.routes').then(m => m.SERVIZIO_CATEGORIE_ROUTES)
      },
      {
        path: ':id/referenti',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Referenti' },
        loadChildren: () => import('./servizio-referenti/servizio-referenti.routes').then(m => m.SERVIZIO_REFERENTI_ROUTES)
      },
      {
        path: ':id/comunicazioni',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Comunicazioni' },
        loadChildren: () => import('./servizio-comunicazioni/servizio-comunicazioni.routes').then(m => m.SERVIZIO_COMUNICAZIONI_ROUTES)
      },
      {
        path: ':id/allegati',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Allegati' },
        loadChildren: () => import('./servizio-allegati/servizio-allegati.routes').then(m => m.SERVIZIO_ALLEGATI_ROUTES)
      },
      {
        path: ':id/messaggi',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Messaggi' },
        loadChildren: () => import('./servizio-messaggi/servizio-messaggi.routes').then(m => m.SERVIZIO_MESSAGGI_ROUTES)
      },
      {
        path: ':id/api',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'API' },
        loadChildren: () => import('./servizio-api/servizio-api.routes').then(m => m.SERVIZIO_API_ROUTES)
      },
      {
        path: ':id/componenti',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'Componenti' },
        loadChildren: () => import('./servizio-componenti/servizio-componenti.routes').then(m => m.SERVIZIO_COMPONENTI_ROUTES)
      },
      {
        path: ':id/transazioni',
        canActivate: [ForbidAnonymousGuard, MonitoraggioGuard],
        data: { breadcrumb: 'Transazioni', funzione: 'transazioni' },
        loadChildren: () => import('./transazioni/transazioni.routes').then(m => m.TRANSAZIONI_ROUTES)
      },
      {
        path: ':id/statistiche',
        canActivate: [ForbidAnonymousGuard, MonitoraggioGuard],
        data: { breadcrumb: 'Statistiche', funzione: 'statistiche' },
        loadChildren: () => import('./statistiche/statistiche.routes').then(m => m.STATISTICHE_ROUTES)
      },
      {
        path: ':id/audit',
        canActivate: [ForbidAnonymousGuard, MonitoraggioGuard],
        data: { breadcrumb: 'Audit', audit: true },
        loadChildren: () => import('./transazioni/transazioni.routes').then(m => m.AUDIT_ROUTES)
      },
      {
        path: ':id/verifiche',
        canActivate: [ForbidAnonymousGuard, MonitoraggioGuard],
        data: { breadcrumb: 'Verifiche', funzione: 'verifiche' },
        loadChildren: () => import('./verifiche/verifiche.routes').then(m => m.VERIFICHE_ROUTES)
      },
      {
        path: ':id/registro-operazioni',
        canActivate: [ForbidAnonymousGuard],
        data: { breadcrumb: 'RegistroOperazioni', registro: 'servizio' },
        loadChildren: () => import('../registro-operazioni/registro-operazioni.routes').then(m => m.REGISTRO_OPERAZIONI_ROUTES)
      }
    ]
  }
];
