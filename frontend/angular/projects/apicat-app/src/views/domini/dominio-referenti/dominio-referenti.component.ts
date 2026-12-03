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
import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';

import { BsModalService } from 'ngx-bootstrap/modal';
import { TranslateService } from '@ngx-translate/core';

import { COMPONENTS_IMPORTS, Tools, YesnoDialogBsComponent } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';
import { LnkReferenteCardComponent } from '@app/components/lnk-ui/referente-card/referente-card.component';
import { ServizioReferenteAddFormComponent } from '@app/views/servizi/servizio-workflow-wizard/servizio-referente-add-form/servizio-referente-add-form.component';

import { ROTTA_MIEI_DOMINI } from '../miei-domini/miei-domini';

/** Pagina dei referenti di un dominio: card dei referenti e aggiunta inline, come nella gestione del servizio. */
@Component({
  selector: 'app-dominio-referenti',
  templateUrl: 'dominio-referenti.component.html',
  styleUrls: ['dominio-referenti.component.scss'],
  standalone: true,
  imports: [CommonModule, ...COMPONENTS_IMPORTS, LnkReferenteCardComponent, ServizioReferenteAddFormComponent]
})
export class DominioReferentiComponent implements OnInit {
  static readonly Name = 'DominioReferentiComponent';
  readonly model: string = 'domini';

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly modalService = inject(BsModalService);
  private readonly translate = inject(TranslateService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utilService = inject(UtilService);
  private readonly authenticationService = inject(AuthenticationService);

  id: string | null = null;
  dominio: any = null;
  /** Organizzazione del dominio: i candidati referenti sono utenti di questa organizzazione. */
  _idOrganizzazione: string | null = null;

  readonly referenti = signal<any[]>([]);
  readonly spin = signal<boolean>(false);
  readonly errore = signal<boolean>(false);

  /** Comando Aggiungi (vedi `AuthenticationService.canManageReferentiDominio`). */
  _canManage: boolean = false;
  /** Form di aggiunta aperto. */
  _aggiuntaAperta: boolean = false;

  /** Aperta dalla gestione organizzazione (`/organizzazione-manage/:id/domini/:idDominio/referenti`). */
  _fromOrgManage: boolean = false;
  _orgManageId: string | null = null;
  /** Aperta da "I miei domini" (`/miei-domini/:id/referenti`): breadcrumb e ritorno puntano al dominio. */
  _fromReferente: boolean = false;

  breadcrumbs: any[] = [];

  ngOnInit() {
    const url = this.router.url || '';
    this._fromOrgManage = url.includes('/organizzazione-manage/');
    if (this._fromOrgManage) {
      const m = url.match(/\/organizzazione-manage\/([^\/]+)/);
      this._orgManageId = m ? m[1] : null;
    }
    this._fromReferente = url.includes(`${ROTTA_MIEI_DOMINI}/`);

    this.route.params.subscribe((params) => {
      const dominioId = params['idDominio'] || params['id'];
      if (dominioId && dominioId !== 'new') {
        this.id = dominioId;
        this._initBreadcrumb();
        this._loadDominio();
        this._loadReferenti();
      }
    });
  }

  _initBreadcrumb() {
    const _title = this.dominio ? `${this.dominio.nome}` : `${this.id || ''}`;
    if (this._fromOrgManage && this._orgManageId) {
      this.breadcrumbs = [
        { label: '', url: '', type: 'title', iconBs: 'gear' },
        { label: 'APP.MENU.Organizations', url: `/organizzazioni`, type: 'link' },
        { label: 'APP.LABEL.Domain', url: `/organizzazione-manage/${this._orgManageId}?tab=domini`, type: 'link' },
        { label: _title, url: `/organizzazione-manage/${this._orgManageId}/domini/${this.id}`, type: 'link' },
        { label: 'APP.TITLE.ServiceReferents', url: ``, type: 'link' }
      ];
      return;
    }
    if (this._fromReferente) {
      this.breadcrumbs = [
        { label: 'APP.MIEI_DOMINI.Title', url: ROTTA_MIEI_DOMINI, type: 'link', iconBs: 'diagram-3' },
        { label: _title, url: `${ROTTA_MIEI_DOMINI}/${this.id}`, type: 'link' },
        { label: 'APP.TITLE.ServiceReferents', url: '', type: 'link' }
      ];
      return;
    }
    this.breadcrumbs = [
      { label: '', url: '', type: 'title', iconBs: 'gear' },
      { label: 'APP.LABEL.Domain', url: `/${this.model}`, type: 'link' },
      { label: _title, url: `/${this.model}/${this.id}`, type: 'link' },
      { label: 'APP.TITLE.ServiceReferents', url: ``, type: 'link' }
    ];
  }

  _loadDominio() {
    if (!this.id) { return; }
    this.apiService.getDetails(this.model, this.id).subscribe({
      next: (response: any) => {
        this.dominio = response;
        this._idOrganizzazione = response?.soggetto_referente?.organizzazione?.id_organizzazione || null;
        this._updateCanManage();
        this._initBreadcrumb();
      },
      error: (error: any) => { Tools.OnError(error); }
    });
  }

  _loadReferenti() {
    if (!this.id) { return; }
    this.spin.set(true);
    this.errore.set(false);
    this.apiService.getDetails(this.model, this.id, 'referenti', { params: { size: '100' } }).subscribe({
      next: (response: any) => {
        this.referenti.set(response?.content || []);
        this._updateCanManage();
        this.spin.set(false);
      },
      error: (error: any) => {
        this.errore.set(true);
        this.spin.set(false);
        Tools.OnError(error);
      }
    });
  }

  _updateCanManage() {
    this._canManage = this.authenticationService.canManageReferentiDominio(this.dominio, this.referenti());
  }

  /** Rimuovi per riga: il referente solo i referenti tecnici (vedi `canRemoveReferenteDominio`). */
  _canRemove(referente: any): boolean {
    return this._canManage && this.authenticationService.canRemoveReferenteDominio(this.dominio, this.referenti(), referente);
  }

  apriAggiunta() {
    this._aggiuntaAperta = true;
  }

  chiudiAggiunta() {
    this._aggiuntaAperta = false;
  }

  onReferenteAggiunto() {
    this._aggiuntaAperta = false;
    this._loadReferenti();
  }

  _deleteReferente(referente: any) {
    const _ref = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: {
        title: this.translate.instant('APP.TITLE.Attention'),
        messages: [this.translate.instant('APP.MESSAGE.AreYouSure')],
        cancelText: this.translate.instant('APP.BUTTON.Cancel'),
        confirmText: this.translate.instant('APP.BUTTON.Confirm'),
        confirmColor: 'danger'
      }
    });
    _ref.content?.onClose.subscribe((response: any) => {
      if (!response) { return; }
      this.apiService.deleteElementRelated(this.model, this.id, `referenti/${referente?.utente?.id_utente}?tipo_referente=${referente?.tipo}`).subscribe({
        next: () => {
          // L'amministratore che rimuove sé stesso da "I miei domini" perde i comandi: torna al dominio
          const _isSelf = referente?.tipo === 'referente' && referente?.utente?.id_utente === this.authenticationService.getUser()?.id_utente;
          if (_isSelf && this._fromReferente && !this.authenticationService.canManageReferentiDominio(this.dominio, [])) {
            this._onBack();
            return;
          }
          this._loadReferenti();
        },
        error: (error: any) => {
          // Errore del backend tradotto (es. AUT.403.REFERENTE.DOMINIO.RIMOZIONE), altrimenti il messaggio generico
          const _message = error?.error?.detail ? this.utilService.GetErrorMsg(error) : this.translate.instant('APP.MESSAGE.ERROR.NoDeleteReferent');
          Tools.showMessage(_message, 'danger', true);
        }
      });
    });
  }

  _onBack() {
    this.router.navigateByUrl(`${ROTTA_MIEI_DOMINI}/${this.id}`);
  }

  onBreadcrumb(event: any) {
    // Gli URL con query param (es. `?tab=domini`) vanno navigati per intero
    const url: string = event?.url || '';
    if (url.includes('?')) {
      this.router.navigateByUrl(url);
    } else if (url) {
      this.router.navigate([url]);
    }
  }
}
