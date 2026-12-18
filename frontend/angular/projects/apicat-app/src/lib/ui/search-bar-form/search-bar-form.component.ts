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
import { AfterViewInit, Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, OnInit, Output, SimpleChanges } from '@angular/core';
import { UntypedFormGroup, FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';

import { TranslateModule, TranslateService } from '@ngx-translate/core';

import { ConfigService, Tools } from '../../services';
import { TokenSegmentComponent } from './token-segment/token-segment.component';

import moment from 'moment/moment';

declare const $: any;

export interface TokenInterface {
  key: string;
  label: string;
  operator: string;
  value: string;
  data?: string;
  related?: TokenInterface;
  position?: number; // only type = multiple
  original?: TokenInterface; // only type = multiple
}

@Component({
    selector: 'ui-search-bar-form',
    templateUrl: './search-bar-form.component.html',
    styleUrls: [
        './search-bar-form.component.scss'
    ],
    standalone: true,
    imports: [CommonModule, FormsModule, TranslateModule, TokenSegmentComponent]
})
export class SearchBarFormComponent implements OnInit, OnChanges, AfterViewInit {
  private static _nextId = 0;
  readonly _queryId: string = `search-bar-query-${SearchBarFormComponent._nextId++}`;
  @Input() showHistory: boolean = true;
  @Input() historyStore: string = '';
  @Input() showSearch: boolean = true;
  @Input() searchFields: any[] = [];
  @Input() useCondition: boolean = true;
  @Input() showSorting: boolean = true;
  @Input() showDataRange: boolean = false;
  @Input() sortField: string = '';
  @Input() sortDirection: string = 'asc';
  @Input() sortFields: any[] = [];
  @Input() classBlock: string = '';
  @Input() placeholder: string = 'Search or filter results...';
  @Input() formGroup: UntypedFormGroup = new UntypedFormGroup({});
  @Input() autoPin: boolean = false;
  @Input() simple: boolean = false;
  @Input() backColor: string = '#ffffff';
  @Input() hideClose: boolean = true;
  @Input() maxWidth: string = 'none';
  @Input() searchAppend: boolean = false;
  @Input() freeSearch: boolean = true;

  @Output() onSearch: EventEmitter<any> = new EventEmitter();
  @Output() onSort: EventEmitter<any> = new EventEmitter();

  _isOpen: boolean = false;
  _currentValues: any = {};

  _tokens: any[] = [];

  _placeholder: string = '';

  /** Etichetta del campo di ricerca: il segnaposto senza i puntini finali, che sparisce quando si scrive. */
  get _queryLabel(): string {
    return (this.placeholder || '').replace(/[.…\s]+$/, '');
  }

  _history: any = {};
  _historyCount: number = 3;

  config: any;

  _notCloseForm: boolean = false;

  query: string = '';

  constructor(
    private readonly translate: TranslateService,
    private readonly configService: ConfigService,
    private readonly _elementRef: ElementRef
  ) {
    this.config = this.configService.getConfiguration();
    this._historyCount = this.config.AppConfig.Search.HistoryCount || this._historyCount;
  }

  ngOnInit() {
    this._history = this._getHistory();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['placeholder']) {
      this.placeholder = changes['placeholder'].currentValue;
      this._placeholder = this.placeholder;
    }
  }

  ngAfterViewInit() {
    setTimeout(() => {
      this.__restoreLastSearch();
    }, 100);
  }

  private _outsideClickDisable = false;
  
  @Input() set outsideClickDisable(value: boolean) { 
    setTimeout(() => {
      this._outsideClickDisable = value; 
    }, 200);
  }

  @HostListener("document:click", ['$event'])
  clickedOut(event: PointerEvent) {
    const target = event.target as HTMLElement;

    const isInsideComponent = this._elementRef.nativeElement.contains(target);
    const isInDropdownOption = target.closest('.ng-option');
    const isInDropdownPanel = target.closest('.ng-dropdown-panel');
    const isInDatepicker = target.closest('.bs-datepicker-container') || target.closest('bs-datepicker-container');

    const isOutsideClick = !isInsideComponent && !isInDropdownOption && !isInDropdownPanel && !isInDatepicker;

    if (isOutsideClick && this._isOpen && !this._notCloseForm) {
      this._isOpen = false;
      $("#form_toggle").dropdown('hide');
    }
  }

  /** Il pannello dei filtri si chiude anche quando il focus esce dal componente con la tastiera:
   *  aperto, coprirebbe gli elementi che ricevono il focus (WCAG 2.4.11). */
  @HostListener('focusout', ['$event'])
  focusedOut(event: FocusEvent) {
    const next = event.relatedTarget as HTMLElement | null;
    if (!this._isOpen || this._notCloseForm || !next) {
      return;
    }
    const isInside = this._elementRef.nativeElement.contains(next)
      || next.closest('.ng-dropdown-panel, .bs-datepicker-container, bs-datepicker-container, modal-container');
    if (!isInside) {
      this._isOpen = false;
      $("#form_toggle").dropdown('hide');
    }
  }

  setNotCloseForm(value: boolean) {
    this._notCloseForm = value;
  }

  _selectSort(item: any) {
    this.sortField = item.field;
    this.onSort.emit({ sortField: this.sortField, sortBy: this.sortDirection });
  }

  _toggleSortBy() {
    this.sortDirection = this.sortDirection === 'asc' ? 'desc' : 'asc';
    this.onSort.emit({ sortField: this.sortField, sortBy: this.sortDirection });
  }

  _isAscending() {
    return this.sortDirection === 'asc';
  }

  _getSortLabel(field: string) {
    return this.sortFields.find(item => item.field === field).label;
  }

  _onSearch(close: boolean = true, save: boolean = true) {
    if (this.simple) {
      this.onSearch.emit({ q: this.query });
    } else {
      // Get Form data
      const _oldValues = this._currentValues;
      this._currentValues = this.formGroup.getRawValue();
      if (this._currentValues.q) {
        this.query = this._currentValues.q;
      }
      this._tokens = this.__createTokens();
      if (_oldValues !== this._currentValues) {
        if (!this.__isEmptyValues(this._currentValues) && save) {
          this._addHistory(this._currentValues);
          this._history = this._getHistory();
        }
        if (this.autoPin) {
          this._pinLastSearch();
        }
      }
      this.onSearch.emit(this._currentValues);
      if (this._tokens.length > 0) { this._placeholder = ''; }
      if (this._isOpen && close) {
        this._closeSearchDropDpwn(null);
      }
    }
  }

  _setSearch(values: any) {
    setTimeout(() => {
      this._currentValues = values;
      this._tokens = this.__createTokens(values);
      if (this._tokens.length > 0) { this._placeholder = ''; }
      this.onSearch.emit(this._currentValues);
    }, 500);
  }

  __isEmptyValues(values: any) {
    let _isEmpty = true;
    Object.keys(values).forEach(key => {
      const val = values[key];
      if (val !== '' && val !== null && !(Array.isArray(val) && val.length === 0)) {
        _isEmpty = false;
        return false;
      }
      return true;
    });
    return _isEmpty;
  }

  _onKeyup(event: any) {
    this.formGroup.controls['q'].setValue(this.query);
  }

  __createTokens(values: any = null) {
    const _data: any = values || this._currentValues;
    const _tokens: TokenInterface[] = [];
    Object.keys(_data).forEach(key => {
      // Salta chiavi vuote o non valide
      if (!key || key.trim() === '') {
        return;
      }
      const isDisabled = this.formGroup.get(key)?.disabled;
      const _val = _data[key];
      const _hasValue = _val && _val !== '' && !(Array.isArray(_val) && _val.length === 0);
      if (_hasValue && key !== 'q' && !isDisabled) {
        const _field = this.__getField(key);

        // Se il campo non è valido, salta questo elemento
        if (!_field) {
          console.warn(`Invalid field for key: ${key}`);
          return;
        }

        const _operator = this.__getOperator(key);
        const _value = this.__formatValue(key, _data[key]);
        const hide = _field.options?.hide || false;
        let _token: TokenInterface | null = null;
        if (_field.type === 'multiple') {
          const _relatedField = this.__getField(_field.related);
          const _relatedOperator = this.__getOperator(_field.related);
          const _relatedValue = this.__formatValue(_field.related, _data[_field.related]);

          if (!hide) {
            const _valuesSplit = _value.split(',');
            const _valuesTassonomieList: string[] = [];
            const _valuesCategorieList: string[] = [];
            _valuesSplit.forEach((element: any) => {
              const _split = element.split('|');
              _valuesTassonomieList.push(_split[0]);
              _valuesCategorieList.push(_split[1]);
            });

            const _labelsSplit = _relatedValue.split(',');
            const _labelsTassonomieList: string[] = [];
            const _labelsCategorieList: string[] = [];
            _labelsSplit.forEach((element: any) => {
              const _split = element.split('|');
              _labelsTassonomieList.push(_split[0]);
              _labelsCategorieList.push(_split[1]);
            });

            for (let index = 0; index < _labelsTassonomieList.length; index++) {
              const _original = { key: key, label: _field.label, operator: _operator, value: _value, data: _field };
              const _related = { key: _field.related, label: _relatedField.label, operator: _relatedOperator, value: _relatedValue, data: _relatedField._field };
              _token = { key: key, label: _labelsTassonomieList[index], operator: _operator, value: _labelsCategorieList[index], data: _field, position: index, original: _original, related: _related };
              _tokens.push(_token);
            }
          }
        } else {
          if (!hide) {
            _token = { key: key, label: _field.label, operator: _operator, value: _value, data: _field };
            _tokens.push(_token);
          }
        }
      }
      if (key === 'q') {
        this.query = _data[key];
      }
    });
    return _tokens;
  }

  __getField(key: string) {
    // Validazione della chiave
    if (!key || key.trim() === '') {
      console.warn('__getField called with empty key');
      return null;
    }

    let _field = this.searchFields.find((item) => item.field === key);
    if (!_field) {
      _field = {
        field: key,
        label: `APP.LABEL.${key}`,
        type: 'string',
        condition: 'equal'
      };
    }
    _field.label = this.translate.instant(_field.label);
    return _field;
  }

  __getOperator(key: string) {
    const _field = this.__getField(key);

    // Se il campo non è valido, restituisci un operatore di default
    if (!_field) {
      return '⊂';
    }

    let _operator = '⊂';
    switch (_field.condition) {
      case 'like':
        _operator = '⊂';
        break;
      case 'equal':
        _operator = '=';
        break;
      case 'gt':
        _operator = '>';
        break;
      case 'gte':
        _operator = '>=';
        break;
      case 'lt':
        _operator = '<';
        break;
      case 'lte':
        _operator = '<=';
        break;
      default:
        break;
    }
    return _operator;
  }

  __formatValue(key: string, value: any) {
    if (!key || key.trim() === '') {
      return value;
    }

    const _field = this.__getField(key);
    if (!_field) {
      return value;
    }

    let _value = value;
    if (_field.callBack) {
      _value = _field.callBack(_value);
    } else {
      switch (_field.type) {
        case 'enum': {
          if (Array.isArray(value)) {
            _value = value.map((v: string) => {
              const k = _field.enumValues?.[v];
              return k ? this.translate.instant(k) : v;
            }).join(', ');
          } else {
            const _enumKey = _field.enumValues?.[value];
            _value = _enumKey ? this.translate.instant(_enumKey) : value;
          }
          break;
        }
        case 'boolean': {
          const boolKey = value ? _field.booleanValues?.[0] : _field.booleanValues?.[1];
          _value = boolKey ? this.translate.instant(boolKey) : value;
          break;
        }
        case 'date':
          _value = moment(value.valueOf()).format(_field.format);
          break;
        case 'object':
          _value = value[_field.data.label];
          break;
        default:
          break;
      }
    }
    return _value;
  }

  _clearToken(event: any, token: any, index: number) {
    if (token.data.type === 'multiple') {
      const _valuesSplit = token.original.value.split(',');
      const _valuesTassonomieList: string[] = [];
      const _valuesCategorieList: string[] = [];
      _valuesSplit.forEach((element: any) => {
        const _split = element.split('|');
        _valuesTassonomieList.push(_split[0]);
        _valuesCategorieList.push(_split[1]);
      });
      _valuesTassonomieList.splice(token.position, 1);
      _valuesCategorieList.splice(token.position, 1);

      const _labelsSplit = token.related.value.split(',');
      const _labelsTassonomieList: string[] = [];
      const _labelsCategorieList: string[] = [];
      _labelsSplit.forEach((element: any) => {
        const _split = element.split('|');
        _labelsTassonomieList.push(_split[0]);
        _labelsCategorieList.push(_split[1]);
      });
      _labelsTassonomieList.splice(token.position, 1);
      _labelsCategorieList.splice(token.position, 1);

      let _newValues = [];
      let _newLabels = [];
      for (let index = 0; index < _labelsTassonomieList.length; index++) {
        _newValues.push(`${_valuesTassonomieList[index]}|${_valuesCategorieList[index]}`);
        _newLabels.push(`${_labelsTassonomieList[index]}|${_labelsCategorieList[index]}`);
      }

      this.formGroup.patchValue({
        [token.original.key]: _newValues.join(','),
        [token.related.key]: _newLabels.join(',')
      });
    } else {
      this._tokens.splice(index, 1);
      if (this._tokens.length === 0) {
        this._placeholder = this.placeholder;
      }
      const currentVal = this.formGroup.get(token.key)?.value;
      const _patch: any = { [token.key]: Array.isArray(currentVal) ? [] : '' };
      // Campo collegato (es. etichetta mostrata nel form): va svuotato insieme al valore.
      if (token.data?.related) {
        _patch[token.data.related] = '';
      }
      this.formGroup.patchValue(_patch);
    }
    this._onSearch();
  }

  _restoreSearch(data: any) {
    const _valuesPatch: any = {};
    Object.keys(data).forEach(key => {
      // Salta chiavi vuote o non valide
      if (key && key.trim() !== '') {
        _valuesPatch[key] = this.__restoreValue(key, data[key]);
      }
    });
    this.formGroup.patchValue(_valuesPatch);
    this._onSearch(true, false);
  }

  /**
   * Un `Date` salvato in localStorage torna come stringa ISO con orario: il datepicker richiede un `Date`.
   * Le date semplici (`YYYY-MM-DD` degli input nativi) restano stringhe.
   */
  private __restoreValue(key: string, value: any): any {
    const _field = this.searchFields.find((item: any) => item.field === key);
    if (_field?.type === 'date' && typeof value === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(value)) {
      const _date = moment(value, moment.ISO_8601);
      return _date.isValid() ? _date.toDate() : value;
    }
    return value;
  }

  _openSearch(event: any = null) {
    if (!this.simple) {
      if (this._isOpen) {
        this._isOpen = false;
        $("#form_toggle").dropdown('hide');
      } else {
        this._isOpen = true;
        $("#form_toggle").dropdown('show');
      }
    }
  }

  /** Svuota la ricerca; i campi in `mantieni` conservano il valore corrente. */
  _clearSearch(event: any, mantieni: string[] = []) {
    if (this.simple) {
      this.query = '';
    } else {
      const _mantenuti: any = {};
      mantieni.forEach((key: string) => { _mantenuti[key] = this.formGroup.get(key)?.value; });
      this.query = '';
      this._tokens = [];
      this._currentValues = {};
      this.formGroup.reset();
      this.formGroup.patchValue(_mantenuti);
      this._placeholder = this.placeholder;
    }
    this.formGroup.markAllAsTouched();
    this._onSearch();
  }

  _closeSearchDropDpwn(event: any) {
    if (!this.simple) {
      this._isOpen = false;
      $("#form_toggle").dropdown('hide');
    }
  }

  _onClickSearchInput(event: any) {
    if (!this.simple) {
      if (this.freeSearch) {
        this._closeSearchDropDpwn(event);
      } else {
        this._openSearch(event);
      }
    }
  }

  // History

  _getHistory(): any {
    const _history: any = localStorage.getItem(`History_${this.historyStore}`);
    if (_history && _history !== 'null') {
      return Tools.DecodeDataOptions(_history);
    } else {
      return this.__setDefaultHistory();
    }
  }

  _getHistorytokens(values: any): any {
    return this.__createTokens(values);
  }

  _addHistory(data: any): any {
    let _history: any[] = this._getHistory();
    if (_history) {
      _history.push(data);
    } else {
      _history = [data];
    }
    if (_history.length > this._historyCount) {
      _history = _history.slice(_history.length - this._historyCount);
    }
    return this.__saveHistory(_history);
  }

  _clearHistory() {
    localStorage.removeItem(`History_${this.historyStore}`);
    this._history = this.__setDefaultHistory();
  }

  __setDefaultHistory(): any {
    this.__saveHistory([]);
    return this._getHistory();
  }

  __saveHistory(data: any): any {
    const lStorage = Tools.EncodeDataOptions(data);
    localStorage.setItem(`History_${this.historyStore}`, lStorage);
    return lStorage;
  }

  _isPinned() {
    const _pin: any = localStorage.getItem(`History_Pin_${this.historyStore}`);
    if (_pin && _pin !== 'null') {
      return true;
    } else {
      return false;
    }
  }

  _pinLastSearch() {
    if (!this.__isEmptyValues(this._currentValues)) {
      const lStorage = Tools.EncodeDataOptions(this._currentValues);
      localStorage.setItem(`History_Pin_${this.historyStore}`, lStorage);
    } else if (this.autoPin) {
      localStorage.removeItem(`History_Pin_${this.historyStore}`);
    }
  }

  _clearPinSearch() {
    localStorage.removeItem(`History_Pin_${this.historyStore}`);
  }

  /**
   * Riduce la ricerca fissata di una lista (`historyStore`) ai soli `campi` valorizzati, eliminandola se non ne resta
   * nessuno: alla riapertura della lista la barra ripristina solo quelli.
   */
  static riduciRicercaFissata(historyStore: string, campi: string[] = []) {
    const _chiave = `History_Pin_${historyStore}`;
    try {
      const _fissata: any = localStorage.getItem(_chiave);
      const _valori: any = (_fissata && _fissata !== 'null') ? Tools.DecodeDataOptions(_fissata) : {};
      const _mantenuti: any = {};
      campi.forEach((campo: string) => {
        const _valore = _valori?.[campo];
        if (_valore !== null && _valore !== undefined && _valore !== '') { _mantenuti[campo] = _valore; }
      });
      if (Object.keys(_mantenuti).length) {
        localStorage.setItem(_chiave, Tools.EncodeDataOptions(_mantenuti));
      } else {
        localStorage.removeItem(_chiave);
      }
    } catch {
      localStorage.removeItem(_chiave);
    }
  }

  __restoreLastSearch() {
    try {
      const _pinned: any = localStorage.getItem(`History_Pin_${this.historyStore}`);
      if (_pinned && _pinned !== 'null') {
        const decodedData = Tools.DecodeDataOptions(_pinned);

        // Valida e pulisce i dati decodificati
        const cleanedData: any = {};
        Object.keys(decodedData).forEach(key => {
          if (key && key.trim() !== '') {
            cleanedData[key] = decodedData[key];
          }
        });

        // Ripristina solo se ci sono dati validi
        if (Object.keys(cleanedData).length > 0) {
          this._restoreSearch(cleanedData);
        }
      }
      if (!this.autoPin) {
        localStorage.removeItem(`History_Pin_${this.historyStore}`);
      }
    } catch (error) {
      console.error('Error restoring last search:', error);
      // Pulisci il localStorage corrotto
      localStorage.removeItem(`History_Pin_${this.historyStore}`);
    }
  }
}
