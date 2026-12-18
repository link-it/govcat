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
import { AfterViewInit, Component, OnDestroy, OnInit, ViewChild, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { FormControl, FormGroup } from '@angular/forms';
import { Subscription } from 'rxjs';
import { skip } from 'rxjs/operators';

import { COMPONENTS_IMPORTS, ConfigService, SearchBarFormComponent, Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { OrganizationContextService } from '@app/services/organization-context.service';
import { Page } from '@app/models/page';
import { LnkButtonComponent } from '@app/components/lnk-ui/button/button.component';

import { ROTTA_MIEI_DOMINI } from './miei-domini';

/** Domini di cui l'utente è referente (non tecnico) nell'organizzazione in sessione. */
@Component({
  selector: 'app-miei-domini',
  templateUrl: 'miei-domini.component.html',
  styleUrls: ['miei-domini.component.scss'],
  standalone: true,
  imports: [CommonModule, ...COMPONENTS_IMPORTS, LnkButtonComponent]
})
export class MieiDominiComponent implements OnInit, AfterViewInit, OnDestroy {
  static readonly Name = 'MieiDominiComponent';
  readonly model: string = 'domini';

  private readonly router = inject(Router);
  private readonly configService = inject(ConfigService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utils = inject(UtilService);
  private readonly organizationContextService = inject(OrganizationContextService);

  @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

  readonly domini = signal<any[]>([]);
  readonly paging = signal<Page>(new Page({}));
  readonly spin = signal<boolean>(true);
  readonly errore = signal<boolean>(false);

  _config: any = null;
  private _links: any = null;
  private _preventMultiCall: boolean = false;
  private _query: any = {};
  private _subs: Subscription[] = [];

  _formGroup: FormGroup = new FormGroup({ q: new FormControl('') });

  readonly breadcrumbs: any[] = [
    { label: 'APP.MIEI_DOMINI.Title', url: '', type: 'title', iconBs: 'diagram-3' }
  ];

  ngOnInit(): void {
    this._subs.push(
      this.configService.getConfig(this.model).subscribe((config: any) => { this._config = config; }),
      // Con un'altra organizzazione in sessione cambiano i domini del referente
      this.organizationContextService.current$.pipe(skip(1)).subscribe(() => this.refresh())
    );
  }

  ngAfterViewInit(): void {
    setTimeout(() => this._carica());
  }

  ngOnDestroy(): void {
    this._subs.forEach((s: Subscription) => s.unsubscribe());
  }

  /** Senza ricerca la lista vuota dipende dall'organizzazione in sessione, non dai filtri. */
  get _haFiltro(): boolean {
    return !!this._query?.q;
  }

  refresh() {
    this._carica();
  }

  _onSearch(values: any) {
    this._query = this.utils._removeEmpty(values || {});
    this._carica();
  }

  _onSubmit() {
    this.searchBarForm?._onSearch();
  }

  private _carica(url: string = '') {
    this.spin.set(true);
    this.errore.set(false);
    let _options: any = undefined;
    if (!url) {
      this.domini.set([]);
      this._links = null;
      _options = { params: this.utils._queryToHttpParams({ ...this._query, miei_domini: true, sort: 'nome,asc' }) };
    }
    this.apiService.getList(this.model, _options, url).subscribe({
      next: (response: any) => {
        this.paging.set(new Page(response?.page || {}));
        this._links = response?._links || null;
        const _nuovi = (response?.content || []).map((d: any) => ({ id: d.id_dominio, editMode: false, enableCollapse: false, source: d }));
        this.domini.set(url ? [...this.domini(), ..._nuovi] : _nuovi);
        this._preventMultiCall = false;
        this.spin.set(false);
      },
      error: (error: any) => {
        this.errore.set(true);
        this._preventMultiCall = false;
        this.spin.set(false);
        Tools.OnError(error);
      }
    });
  }

  __loadMoreData() {
    if (this._links?.next && !this._preventMultiCall) {
      this._preventMultiCall = true;
      this._carica(this._links.next.href);
    }
  }

  _apriDominio(event: any) {
    const _id = event?.data?.source?.id_dominio || event?.data?.id;
    if (_id) { this.router.navigate([ROTTA_MIEI_DOMINI, _id]); }
  }

  _resetScroll() {
    Tools.ScrollElement('container-scroller', 0);
  }

  onBreadcrumb(event: any) {
    if (event?.url) { this.router.navigate([event.url]); }
  }
}
