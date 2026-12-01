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
import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { Router, ActivatedRoute } from '@angular/router';
import { UntypedFormControl, UntypedFormGroup, ReactiveFormsModule } from '@angular/forms';
import { HttpParams } from '@angular/common/http';

import { TranslateService, TranslateModule } from '@ngx-translate/core';

import { ConfigService, Tools, SearchBarFormComponent, COMPONENTS_IMPORTS } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';

import { NavigationService } from '@app/services/navigation.service';
import { Page } from '../../models/page';

import { CommonModule } from '@angular/common';
import { AuthenticationService } from '@app/services/authentication.service';

@Component({
  selector: 'app-taxonomies',
  templateUrl: 'taxonomies.component.html',
  styleUrls: ['taxonomies.component.scss'],
  standalone: true,
  imports: [
    CommonModule,
    ...COMPONENTS_IMPORTS
  ]
})
export class TaxonomiesComponent implements OnInit, OnDestroy {
  static readonly Name = 'TaxonomiesComponent';
  readonly model: string = 'tassonomie';

  @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

  config: any;
  taxonomiesConfig: any;

  taxonomies: any[] = [];
  _paging: Page = new Page({});
  _links: any = {};

  _hasFilter: boolean = true;
  _formGroup: UntypedFormGroup = new UntypedFormGroup({});
  _filterData: any[] = [];

  _preventMultiCall: boolean = false;

  _spin: boolean = true;

  _message: string = 'APP.MESSAGE.NoResults';
  _messageHelp: string = 'APP.MESSAGE.NoResultsHelp';
  _messageUnimplemented: string = 'APP.MESSAGE.Unimplemented';

  _error: boolean = false;

  showHistory: boolean = false;
  showSearch: boolean = true;
  showSorting: boolean = true;

  sortField: string = 'nome';
  sortDirection: string = 'asc';
  sortFields: any[] = [
    { field: 'nome', label: 'APP.LABEL.nome', icon: '' }
  ];

  searchFields: any[] = [
    { field: 'q', label: 'APP.LABEL.FreeSearch', type: 'string', condition: 'like' },
    { field: 'nome', label: 'APP.LABEL.nome', type: 'string', condition: 'like' }
  ];
  useCondition: boolean = false;

  breadcrumbs: any[] = [
    { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
    { label: 'APP.TITLE.Taxonomies', url: '', type: 'title', icon: '' }
  ];

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private translate: TranslateService,
    private configService: ConfigService,
    public tools: Tools,
    public apiService: OpenAPIService,
    private utils: UtilService,
    private navigationService: NavigationService,
    private readonly authenticationService: AuthenticationService
  ) {
    this.config = this.configService.getConfiguration();

    this._initSearchForm();
  }

  /** Catalogo in sola lettura per l'utente corrente. */
  get _solaLettura(): boolean {
    return this.authenticationService.isSolaLettura();
  }

  ngOnInit() {
    this.configService.getConfig(this.model).subscribe(
      (config: any) => {
        this.taxonomiesConfig = config;
        // this._loadTaxonomies(this._filterData);
      }
    );
  }

  ngOnDestroy() {}

  ngAfterViewInit() {
    if (!(this.searchBarForm && this.searchBarForm._isPinned())) {
      setTimeout(() => {
        this.refresh();
      }, 100);
    }
  }

  refresh() {
    this._loadTaxonomies(this._filterData);
  }

  _setErrorMessages(error: boolean) {
    this._error = error;
    if (this._error) {
      this._message = 'APP.MESSAGE.ERROR.Default';
      this._messageHelp = 'APP.MESSAGE.ERROR.DefaultHelp';
    } else {
      this._message = 'APP.MESSAGE.NoResults';
      this._messageHelp = 'APP.MESSAGE.NoResultsHelp';
    }
  }

  _initSearchForm() {
    this._formGroup = new UntypedFormGroup({
      q: new UntypedFormControl(''),
      nome: new UntypedFormControl('')
    });
  }

  _loadTaxonomies(query: any = null, url: string = '') {
    this._spin = true;
    let aux: any;
    this._setErrorMessages(false);
    
    if (!url) {
      this.taxonomies = [];
      this._links = null;
      const sort: any = { sort: `${this.sortField},${this.sortDirection}` }
      query = { ...query, ...sort };
      aux = { params: this.utils._queryToHttpParams(query) };
    }

    this.apiService.getList(this.model, aux, url).subscribe({
      next: (response: any) => {

        response ? this._paging = new Page(response.page) : null;
        response ? this._links = response._links || null : null;

        if (response.content) {
          const _list: any = response.content.map((tax: any) => {
            
            const element = {
              id: tax.id_tassonomia,
              editMode: false,
              enableCollapse: false,
              source: { ...tax }
            };
            return element;
          });

          this.taxonomies = (url) ? [...this.taxonomies, ..._list] : [..._list];
          this._preventMultiCall = false;

          this._spin = false;
        }
        Tools.ScrollTo(0);
        
      },
      error: (error: any) => {
        this._setErrorMessages(true);
        this._preventMultiCall = false;
        this._spin = false;
        Tools.OnError(error);
      }
    });
  }

  __loadMoreData() {
    if (this._links && this._links.next && !this._preventMultiCall) {
      this._preventMultiCall = true;
      this._loadTaxonomies(null, this._links.next.href);
    }
  }

  _onEdit(event: any, param: any) {
    if (this.searchBarForm) {
      this.searchBarForm._pinLastSearch();
    }
    // Supporto per apertura in nuova scheda (Ctrl+Click, Cmd+Click, middle-click)
    const mouseEvent = this.navigationService.extractEvent(event);
    const data = this.navigationService.extractData(param) || param;
    const route = [this.model, data.id];
    this.navigationService.navigateWithEvent(mouseEvent, route);
  }

  _onOpenInNewTab(event: any) {
    const data = this.navigationService.extractData(event);
    const route = [this.model, data.id];
    this.navigationService.openInNewTab(route);
  }

  _onNew() {
    this.router.navigate([this.model, 'new']);
  }

  _onSubmit(form: any) {
    if (this.searchBarForm) {
      this.searchBarForm._onSearch();
    }
  }

  _onSearch(values: any) {
    this._filterData = values;
    if (Object.keys(this._filterData).some(x => (x !== null && x !== ''))) {
      this._loadTaxonomies(this._filterData);
    }
  }

  _resetForm() {
    this._filterData = [];
    this._loadTaxonomies(this._filterData);
  }

  _onSort(event: any) {
    this.sortField = event.sortField;
    this.sortDirection = event.sortBy;
    this._loadTaxonomies(event);
  }

  onBreadcrumb(event: any) {
    this.router.navigate([event.url]);
  }

  _resetScroll() {
    Tools.ScrollElement('container-scroller', 0);
  }

  _sortToHttpParams(sort: any) : HttpParams {
    let httpParams = new HttpParams();
    httpParams = httpParams.set('sort', `${sort.sortField}` + ',' + `${sort.sortBy}`);
    return httpParams; 
  }

  onChangeSearchDropdwon(event: any){
    setTimeout(() => {
      this.searchBarForm.setNotCloseForm(false)
    }, 200);
  }

  onSelectedSearchDropdwon($event: Event){
    this.searchBarForm.setNotCloseForm(true)
    $event.stopPropagation();
  }

}
