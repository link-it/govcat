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
import { AfterContentChecked, AfterViewInit, Component, HostListener, OnInit, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { UntypedFormGroup, ReactiveFormsModule } from '@angular/forms';

import { TranslateModule } from '@ngx-translate/core';
import { InfiniteScrollDirective } from 'ngx-infinite-scroll';

import { Tools, ConfigService, SearchBarFormComponent, COMPONENTS_IMPORTS } from '@linkit/components';

import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { HasPermissionDirective } from '@app/directives/has-permission/has-permission.directive';
import { AutoFillScrollDirective } from '@app/lib/directives/auto-fill-scroll.directive';
import { MapperPipe } from '@app/lib/pipes/mapper.pipe';
import { TreeViewComponent } from '@app/components/tree-view/tree-view.component';
import { ROTTA_GRUPPI } from './gruppo-details/gruppo-details.component';

import { Page } from '../../models/page';
import { CardType } from '@app/lib/ui/card/card.component';

@Component({
    selector: 'app-gruppi',
    templateUrl: 'gruppi.component.html',
    styleUrls: ['gruppi.component.scss'],
    standalone: true,
    imports: [
        ReactiveFormsModule,
        TranslateModule,
        InfiniteScrollDirective,
        ...COMPONENTS_IMPORTS,
        HasPermissionDirective,
        AutoFillScrollDirective,
        MapperPipe,
        TreeViewComponent
    ]
})
export class GruppiComponent implements OnInit, AfterViewInit, AfterContentChecked {
    static readonly Name = 'GruppiComponent';
    readonly model: string = 'gruppi'; // <<==== parametro di routing per la _loadXXXXX

    @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

    Tools = Tools;

    config: any;
    gruppiConfig: any;

    gruppi: any[] = [];
    _paging: Page = new Page({});
    _links: any = {};

    _currentGroup: any = null;

    _hasFilter: boolean = false;
    _formGroup: UntypedFormGroup = new UntypedFormGroup({});
    _filterData: any[] = [];

    _preventMultiCall: boolean = false;

    _spin: boolean = true;
    desktop: boolean = false;

    _message: string = 'APP.MESSAGE.NoResults';
    _messageHelp: string = 'APP.MESSAGE.NoResultsHelp';
    _messageUnimplemented: string = 'APP.MESSAGE.Unimplemented';
    _messageNoResponseUnimplemented: string = 'APP.MESSAGE.NoResponseUnimplemented';

    _error: boolean = false;
    _errorMsg: string = '';

    showHistory: boolean = true;
    showSearch: boolean = true;
    showSorting: boolean = true;

    sortField: string = 'date';
    sortDirection: string = 'asc';
    sortFields: any[] = [];

    searchFields: any[] = [
        // { field: 'creationDateFrom', label: 'APP.LABEL.Date', type: 'date', condition: 'gt', format: 'DD/MM/YYYY' },
        // { field: 'creationDateTo', label: 'APP.LABEL.Date', type: 'date', condition: 'lt', format: 'DD/MM/YYYY' },
    ];

    breadcrumbs: any[] = [
        { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
        { label: 'APP.TITLE.Groups', url: '', type: 'title', icon: '' }
    ];

    listMode: boolean = false;
    CardType = CardType;

    apiUrl: string = '';

    _deleting: boolean = false;

    constructor(
        private readonly router: Router,
        private readonly configService: ConfigService,
        public tools: Tools,
        private readonly apiService: OpenAPIService,
        private readonly utils: UtilService,
        private readonly authenticationService: AuthenticationService
    ) {
        this.config = this.configService.getConfiguration();
        this.apiUrl = this.config.AppConfig.GOVAPI.HOST;

        this._initSearchForm();
    }

    @HostListener('window:resize') _onResize() {
        this.desktop = (window.innerWidth >= 992);
    }

    ngOnInit() {
        this.configService.getConfig(this.model).subscribe(
            (config: any) => {
                this.gruppiConfig = config;
                this.listMode = this.gruppiConfig.defaultView !== 'list'; // list | card
            }
        );
    }

    ngAfterViewInit() {
        if (!(this.searchBarForm?._isPinned())) {
            setTimeout(() => {
                this._loadGruppi();
            }, 100);
        }
    }

    ngAfterContentChecked(): void {
        this.desktop = (window.innerWidth >= 992);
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
        this._formGroup = new UntypedFormGroup({});
    }

    _loadGruppi(query: any = null, url: string = '') {
        this._setErrorMessages(false);
        if (!url) { this._links = null; }
        
        let aux: any;
        query = { ...query, gruppo_padre_null: true };
        aux = { params: this.utils._queryToHttpParams(query) };

        this._spin = true;
        this.apiService.getList(this.model, aux, url).subscribe({
            next: (response: any) => {

                if (response) {
                    this._paging = new Page(response.page);
                    this._links = response._links || null;
                }

                if (response.content) {
                    const _list: any = response.content.map((gruppo: any) => {
                        const element = {
                            id: gruppo.id_gruppo,
                            id_gruppo: gruppo.id_gruppo,
                            nome: gruppo.nome,
                            logo: gruppo.immagine || '',
                            immagine: gruppo.immagine || '',
                            descrizione: gruppo.descrizione || '',
                            descrizione_sintetica: gruppo.descrizione_sintetica || '',
                            children: gruppo.figli,
                            figli: gruppo.figli,
                            hasChildren: !!gruppo.figli,
                            source: { ...gruppo },
                        };
                        return element;
                    });
                    this.gruppi = (url) ? [...this.gruppi, ..._list] : [..._list];
                    this._preventMultiCall = false;
                }
                this._spin = false;
                Tools.ScrollTo(0);
            },
            error: (error: any) => {
                this._spin = false;
                this._preventMultiCall = false;
                this._setErrorMessages(true);
            }
        });
    }

    __loadMoreData() {
        if (this._links?.next && !this._preventMultiCall) {
            this._preventMultiCall = true;
            this._loadGruppi(null, this._links.next.href);
        }
    }

    _onNew() {
        this.router.navigate([ROTTA_GRUPPI, 'new']);
    }

    _onSubmit(form: any) {
        if (this.searchBarForm) {
            this.searchBarForm._onSearch();
        }
    }

    _onSearch(values: any) {
        this._filterData = values;
        this._loadGruppi(this._filterData);
    }

    _resetForm() {
        this._filterData = [];
        this._loadGruppi(this._filterData);
    }

    _onSort(event: any) {
        console.log(event);
    }

    _timestampToMoment(value: number) {
        return value ? new Date(value) : null;
    }

    onBreadcrumb(event: any) {
        this.router.navigate([event.url]);
    }

    _resetScroll() {
        Tools.ScrollElement('container-scroller', 0);
    }

    onOpen(event: any) {
        console.log('onOpen', event);
    }

    onAction(event: any) {
        switch(event.action) {
            case 'add':
                this.router.navigate([ROTTA_GRUPPI, 'new'], { queryParams: { padre: event.item.id_gruppo } });
                break;
            case 'edit':
                this.router.navigate([ROTTA_GRUPPI, event.item.id_gruppo], { state: { modifica: true } });
                break;
            case 'link':
                this.router.navigate([ROTTA_GRUPPI, event.item.id_gruppo]);
                break;
            case 'remove':
                this._currentGroup = event.item;
                this._confirmDelection(event.item);
            break;
        }
    }

    _confirmDelection(data: any) {
        this.utils._confirmDelection(data, this.__deleteGruppo.bind(this));
    }

    __deleteGruppo(data: any) {
        this.__resetError();
        this._deleting = true;
        this.apiService.deleteElement(this.model, this._currentGroup.id_gruppo).subscribe({
            next: (response) => {
                this._deleting = false;
                this._loadGruppi();
            },
            error: (error) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
                this._deleting = false;
            }
        });
    }

    __resetError() {
        this._error = false;
        this._errorMsg = '';
    }

    _hasPermissioMapper = (menu: string, grant: string): boolean => {
        return this.authenticationService.hasPermission(menu, grant);
    }
}
