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
import { Component, DestroyRef, ViewChild, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { FormControl, FormGroup } from '@angular/forms';

import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';

import { COMPONENTS_IMPORTS, ConfigService, SearchBarFormComponent, Tools, YesnoDialogBsComponent } from '@linkit/components';

import { LnkButtonComponent } from '@app/components/lnk-ui/button/button.component';
import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@services/utils.service';

import { Page } from '../../../models/page';
import { DOMINI_MODEL, OrganizzazioneManageContesto, elementiRisposta } from '../organizzazione-manage-contesto.service';

/**
 * Sezione Domini della gestione organizzazione. Il backend restituisce i domini
 * dell'organizzazione di sessione (header `X-Organization-Context`).
 */
@Component({
  selector: 'app-organizzazione-domini',
  templateUrl: './organizzazione-domini.component.html',
  standalone: true,
  imports: [TranslateModule, ...COMPONENTS_IMPORTS, LnkButtonComponent]
})
export class OrganizzazioneDominiComponent {
  private readonly router = inject(Router);
  private readonly translate = inject(TranslateService);
  private readonly modalService = inject(BsModalService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utils = inject(UtilService);
  readonly ctx = inject(OrganizzazioneManageContesto);

  @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

  readonly righe = signal<any[]>([]);
  readonly paging = signal<Page>(new Page({}));
  readonly spin = signal<boolean>(true);
  readonly errore = signal<boolean>(false);
  readonly config = signal<any>(null);

  private _links: any = null;
  private _preventMultiCall: boolean = false;
  private _filtri: any = {};

  _formGroup: FormGroup = new FormGroup({ q: new FormControl('') });
  searchFields: any[] = [{ field: 'q', label: 'APP.LABEL.FreeSearch', type: 'string', condition: 'like' }];

  constructor() {
    inject(ConfigService).getConfig('domini').pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe((cfg: any) => this.config.set(cfg));
    this._carica();
  }

  refresh(): void {
    this._carica();
    this.ctx.aggiornaConteggi();
  }

  _onSubmit(): void {
    this.searchBarForm?._onSearch();
  }

  _onSearch(values: any): void {
    this._filtri = this.utils._removeEmpty(values);
    this._carica();
  }

  _onSort(_event: any): void { /* ordinamento fisso */ }

  private _carica(url: string = ''): void {
    if (!this.ctx.id()) { return; }
    this.spin.set(true);
    this.errore.set(false);
    let _options: any = undefined;
    if (!url) {
      this.righe.set([]);
      this._links = null;
      _options = { params: this.utils._queryToHttpParams(this._filtri) };
    }
    this.apiService.getList(DOMINI_MODEL, _options, url).subscribe({
      next: (response: any) => {
        this.paging.set(new Page(response?.page || {}));
        this._links = response?._links || null;
        const _nuove = elementiRisposta(response);
        this.righe.set(url ? [...this.righe(), ..._nuove] : _nuove);
        this._preventMultiCall = false;
        this.spin.set(false);
      },
      error: (err: any) => {
        this.errore.set(true);
        this._preventMultiCall = false;
        this.spin.set(false);
        Tools.OnError(err);
      }
    });
  }

  __loadMoreData(): void {
    if (this._links?.next && !this._preventMultiCall) {
      this._preventMultiCall = true;
      this._carica(this._links.next.href);
    }
  }

  apriAggiunta(): void {
    const _id = this.ctx.id();
    if (!this.ctx.canModify() || !_id) { return; }
    this.router.navigate(['/organizzazione-manage', _id, 'domini', 'new']);
  }

  apriDettaglio(dominio: any): void {
    const _id = this.ctx.id();
    if (!this.ctx.canManage() || !_id || !dominio?.id_dominio) { return; }
    this.router.navigate(['/organizzazione-manage', _id, 'domini', dominio.id_dominio]);
  }

  confermaRimozione(dominio: any): void {
    if (!this.ctx.canModify() || !dominio?.id_dominio) { return; }
    const _modalRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: {
        title: this.translate.instant('APP.TITLE.Attention'),
        messages: [this.translate.instant('APP.DOMINI.MESSAGE.RemoveConfirm', { nome: dominio.nome || dominio.id_dominio })],
        cancelText: this.translate.instant('APP.BUTTON.Cancel'),
        confirmText: this.translate.instant('APP.BUTTON.Confirm'),
        confirmColor: 'danger'
      }
    });
    _modalRef.content?.onClose.subscribe((response: boolean) => {
      if (!response) { return; }
      this.apiService.deleteElement(DOMINI_MODEL, dominio.id_dominio).subscribe({
        next: () => this.refresh(),
        error: (err: any) => Tools.OnError(err)
      });
    });
  }
}
