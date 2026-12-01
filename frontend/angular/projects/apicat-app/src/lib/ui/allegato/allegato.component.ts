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
import { Component, ElementRef, EventEmitter, Input, OnInit, Output, ViewChild } from '@angular/core';
import { FormControl } from '@angular/forms';

import { TranslateModule } from '@ngx-translate/core';

let _nextId = 0;

@Component({
    selector: 'ui-allegato',
    templateUrl: './allegato.component.html',
    styleUrls: ['./allegato.component.scss'],
    standalone: true,
    imports: [TranslateModule]
})
export class AllegatoComponent implements OnInit {
  @ViewChild('browse', { static: false, read: ElementRef }) _browse!: ElementRef;

  @Input() required: boolean = false;
  @Input() readonly: boolean = false;
  @Input() disabled: boolean = false;
  @Input() multiple: boolean = false;
  @Input() appearance: string = 'fill';
  @Input() label: string = '';
  @Input() hint: string = '';
  @Input() maxUpload: number | null = null;
  @Input() control!: FormControl;
  /** Estensioni ammesse per l'input file (attributo `accept`), es.
   *  ".json,.yml,.yaml,.wsdl". Vuoto = nessun pre-filtro. */
  @Input() accept: string = '';

  @Output() fileChanged: EventEmitter<any> = new EventEmitter();
  @Output() resetControl: EventEmitter<any> = new EventEmitter();
  @Output() oversizeError: EventEmitter<any> = new EventEmitter();

  _file!: File;
  _selected: boolean = false;

  /** Id univoco del campo: il componente convive con altri campi `filename` nella stessa pagina. */
  readonly inputId: string = `allegato-file-${++_nextId}`;

  _file_extension: string = '';

  ngOnInit() {
    if (this.control) {
      this.control.valueChanges.subscribe((value: any) => {
        this._selected = !!value;
      });
      this._selected = !!this.control.value;
    }

    if (this.accept) {
      this._file_extension = this.accept;
    } else {
      (this.label == 'Logo') ? this._file_extension = '.jpg' : this._file_extension = '';
    }
  }

  hasControlError() {
    return (this.required && !this._selected && !this.disabled);
  }

  get fileName(): string {
    if (this.multiple) {
      return '';
    }
    if (!this.control || !this.control.value) {
      return '';
    }
    return this.control.value.file || this.control.value.filename || '';
  }

  __triggering() {
    if (!this.disabled && !this.readonly) {
      if (this._selected) {
        this.__reset();
      } else {
        if (this._browse && this._browse.nativeElement) {
          this._browse.nativeElement.click();
        }
      }
    }
  }

  __onChange(event: any) {
    if (event.currentTarget.files && event.currentTarget.files.length !== 0) {
      if (this.multiple) {
        Array.from(event.currentTarget.files as FileList).forEach((file: File) => {
          this._file = file;
          if (!this.maxUpload || file.size < this.maxUpload) {
            if (this.control) {
              this.toBase64(file);
            }
          } else {
            this.onOversize();
          }
        });
        this.__reset();
      } else {
        this._file = event.currentTarget.files[0];
        if (!this.maxUpload || this._file.size < this.maxUpload) {
          if (this.control) {
            this.toBase64();
          }
        } else {
          this.onOversize();
        }
      }
    }
  }

  public onOversize() {
    this.oversizeError.emit({ type: 'oversize', limit: this.maxUpload });
    if (this._browse && this._browse.nativeElement) {
      this._browse.nativeElement.value = '';
    }
  }

  protected __reset() {
    // this._file = undefined;
    // this._selected = false;
    if (this.control) {
      this.control.setValue('');
      this.resetControl.emit({ type: 'reset' });
    }
    if (this._browse && this._browse.nativeElement) {
      this._browse.nativeElement.value = '';
    }
  }

  /** Nome e tipo vanno presi dal file letto: con la selezione multipla `_file` cambia prima della fine della lettura. */
  protected toBase64(file: File = this._file) {
    if (file) {
      this.hint = '';
      try {
        const reader = new FileReader();
        reader.onload = (e: any) => {
          const result = e.target.result;
          if (result.toString().indexOf('base64,') !== -1) {
            const b64 = result.toString().split('base64,')[1];
            const ext: any = (/\.[A-Za-z0-9]+$/).exec(file.name);
            const _fileType = file.type || (ext && ext.length ? ext[0].substring(1) : '');
            this.loadFile(file.name, b64, _fileType, result.toString());
          }
        };
        reader.readAsDataURL(file);
      } catch (e) {
        this.hint = 'Errore in lettura';
      }
    }
  }

  reset() {
    this.__reset();
  }

  loadFile(_name: string, _data: string, _type: string = '', _dataURL: string = '') {
    if (this.control) {
      this.control.setValue({ file: _name, data: _data, type: _type, dataURL: _dataURL });
      this.fileChanged.emit({ type: 'file_changed' });
      // this._selected = true;
    }
  }
}
