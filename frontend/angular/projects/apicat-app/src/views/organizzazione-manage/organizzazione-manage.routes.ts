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

import { OrganizzazioneManageComponent } from './organizzazione-manage.component';
import { OrganizzazioneUtentiComponent } from './organizzazione-utenti/organizzazione-utenti.component';
import { OrganizzazioneDominiComponent } from './organizzazione-domini/organizzazione-domini.component';
import { DominioDetailsComponent } from '../domini/dominio-details/dominio-details.component';
import { UtenteDetailsComponent } from '../utenti/utente-details/utente-details.component';
import { solaLetturaGuard } from '@app/guard/sola-lettura.guard';

export const ORGANIZZAZIONE_MANAGE_ROUTES: Routes = [
  // Pagine di dettaglio a tutta pagina, prima della rotta con le sezioni.
  // `DominioDetailsComponent` e `UtenteDetailsComponent` leggono `data.fromOrgManage`
  // per adattare breadcrumb e ritorno alla sezione d'origine.
  {
    path: ':id/domini/new',
    canActivate: [solaLetturaGuard],
    component: DominioDetailsComponent,
    data: { title: 'Nuovo dominio', fromOrgManage: true, solaLetturaRedirect: ['/organizzazione-manage', ':id', 'domini'] }
  },
  {
    path: ':id/domini/:idDominio',
    component: DominioDetailsComponent,
    data: { title: 'Dominio', fromOrgManage: true }
  },
  // Il param del dominio qui e` `:idDominio` (la route standard `/domini/:id/referenti`
  // usa `:id`): la component referenti normalizza i due param.
  {
    path: ':id/domini/:idDominio/referenti',
    loadChildren: () => import('../domini/dominio-referenti/dominio-referenti.routes').then(m => m.DOMINIO_REFERENTI_ROUTES),
    data: { title: 'Referenti dominio', fromOrgManage: true }
  },
  {
    path: ':id/domini/:idDominio/audit',
    loadChildren: () => import('../registro-operazioni/registro-operazioni.routes').then(m => m.REGISTRO_OPERAZIONI_ROUTES),
    data: { title: 'Audit', registro: 'dominio', registroParam: 'idDominio', fromOrgManage: true }
  },
  {
    path: ':id/utenti/:uid',
    component: UtenteDetailsComponent,
    data: { title: 'Dettaglio utente', fromOrgManage: true }
  },
  {
    path: ':id/utenti/:uid/audit',
    loadChildren: () => import('../registro-operazioni/registro-operazioni.routes').then(m => m.REGISTRO_OPERAZIONI_ROUTES),
    data: { title: 'Audit', registro: 'utente', registroParam: 'uid', fromOrgManage: true }
  },
  { path: ':id/registro-operazioni', redirectTo: ':id/audit' },
  // Sezioni della gestione organizzazione, ciascuna con i propri filtri
  {
    path: ':id',
    component: OrganizzazioneManageComponent,
    data: { title: 'Gestione Organizzazione' },
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'utenti' },
      { path: 'utenti', component: OrganizzazioneUtentiComponent },
      { path: 'domini', component: OrganizzazioneDominiComponent },
      {
        path: 'audit',
        loadChildren: () => import('../registro-operazioni/registro-operazioni.routes').then(m => m.REGISTRO_OPERAZIONI_ROUTES),
        data: { title: 'Audit', registro: 'organizzazione', incorporato: true }
      }
    ]
  }
];
