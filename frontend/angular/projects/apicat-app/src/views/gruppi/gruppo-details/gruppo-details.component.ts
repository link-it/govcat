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
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';
import { forkJoin, Observable, of } from 'rxjs';
import { catchError } from 'rxjs/operators';

import { COMPONENTS_IMPORTS, ConfigService, Tools } from '@linkit/components';
import { CustomValidators } from '@linkit/validators';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';
import { ModalGroupChoiceComponent } from '@app/components/modal-group-choice/modal-group-choice.component';
import { HasPermissionDirective } from '@app/directives/has-permission/has-permission.directive';
import { MarkAsteriskDirective } from '@app/directives/mark-asterisk/mark-asterisk.directive';
import { TrimOnBlurDirective } from '@app/directives/trim-on-blur/trim-on-blur.directive';
import { NavigaDirective } from '@app/directives/naviga/naviga.directive';
import { PhotoBase64Component } from '@app/lib/ui/photo-base64/photo-base64.component';
import { HttpImgSrcPipe } from '@app/lib/pipes/http-img-src.pipe';
import { CARD_IMAGE_ASPECT_RATIO } from '@app/components/lnk-ui/card/card.component';
import { registroRisorsaVisibile, SEGMENTO_REGISTRO } from '@app/views/registro-operazioni/registro-operazioni';

export const ROTTA_GRUPPI = '/gruppi';

/** Elemento del percorso di un gruppo (`path_gruppo`): gli antenati, dalla radice al padre. */
export interface GruppoNelPercorso {
  id_gruppo: string;
  nome: string;
}

/** Il gruppo e tutti i suoi discendenti: non possono diventarne il padre. */
export function gruppoEDiscendenti(gruppo: any): any[] {
  if (!gruppo) { return []; }
  return [gruppo, ...(gruppo.figli || []).flatMap((f: any) => gruppoEDiscendenti(f))];
}

/** Corpo di `POST`/`PUT /gruppi`: il logo gia` salvato si conferma con il suo uuid. */
export function corpoGruppo(valori: any): any {
  const _immagine = valori.immagine?.uuid ? { tipo_documento: 'uuid', uuid: valori.immagine.uuid } : valori.immagine;
  return {
    padre: valori.id_gruppo_padre || null,
    nome: valori.nome || '',
    tipo: valori.tipo || '',
    descrizione_sintetica: valori.descrizione_sintetica || undefined,
    descrizione: valori.descrizione || undefined,
    immagine: _immagine
  };
}

/** Dettaglio di un gruppo: consultazione, creazione, modifica ed eliminazione, con il registro delle operazioni. */
@Component({
  selector: 'app-gruppo-details',
  templateUrl: 'gruppo-details.component.html',
  styleUrls: ['gruppo-details.component.scss'],
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    TranslateModule,
    ...COMPONENTS_IMPORTS,
    HasPermissionDirective,
    MarkAsteriskDirective,
    TrimOnBlurDirective,
    NavigaDirective,
    PhotoBase64Component,
    HttpImgSrcPipe
  ]
})
export class GruppoDetailsComponent implements OnInit {
  static readonly Name = 'GruppoDetailsComponent';
  readonly model: string = 'gruppi';

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly translate = inject(TranslateService);
  private readonly modalService = inject(BsModalService);
  private readonly configService = inject(ConfigService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utils = inject(UtilService);
  private readonly authenticationService = inject(AuthenticationService);

  readonly gruppo = signal<any>(null);
  /** Antenati del gruppo salvato, dalla radice al padre. */
  readonly percorso = signal<GruppoNelPercorso[]>([]);
  readonly spin = signal<boolean>(true);
  readonly isNew = signal<boolean>(false);
  readonly isEdit = signal<boolean>(false);
  readonly saving = signal<boolean>(false);
  readonly errore = signal<string>('');
  readonly breadcrumbs = signal<any[]>([]);

  readonly haFigli = computed(() => !!this.gruppo()?.figli?.length);
  readonly testoPercorso = computed(() => this.percorso().map((g) => g.nome).join(' / '));

  id: string | null = null;
  registroVisibile: boolean = false;
  eliminaVisibile: boolean = false;
  formGroup: FormGroup = new FormGroup({});

  readonly apiUrl: string = this.configService.getConfiguration()?.AppConfig?.GOVAPI?.HOST || '';
  readonly logoRatio: number = CARD_IMAGE_ASPECT_RATIO;
  readonly maxImageSize: number = (Tools.Configurazione?.gruppo?.max_image_size || 2) * 1024 * 1024;
  readonly imagePlaceHolder: string = './assets/images/logo-placeholder-16x9.svg';
  readonly rottaRegistro = computed(() => [ROTTA_GRUPPI, this.gruppo()?.id_gruppo, SEGMENTO_REGISTRO]);

  ngOnInit(): void {
    this.registroVisibile = registroRisorsaVisibile(this.authenticationService, 'gruppo');
    this.eliminaVisibile = this.authenticationService.hasPermission('gruppi', 'edit') && this.authenticationService.hasPermission('gruppi', 'delete');
    this.route.paramMap.subscribe((params) => {
      const _id = params.get('id');
      if (_id && _id !== 'new') {
        this.id = _id;
        this.isNew.set(false);
        this.isEdit.set(false);
        // La matita della lista apre direttamente la modifica
        this._carica(history.state?.modifica === true);
      } else {
        this.id = null;
        this.isNew.set(true);
        this._nuovo(this.route.snapshot.queryParamMap.get('padre'));
      }
    });
  }

  get f(): { [key: string]: AbstractControl } {
    return this.formGroup.controls;
  }

  _hasControlError(name: string): boolean {
    return !!(this.f[name]?.errors && this.f[name].touched);
  }

  /** Dettaglio del gruppo e, dall'elenco filtrato sul gruppo, il suo percorso (il dettaglio non riporta il padre). */
  private _carica(modifica: boolean = false) {
    this.spin.set(true);
    const _elenco = this.apiService.getList(this.model, { params: this.utils._queryToHttpParams({ id_gruppo: this.id }) })
      .pipe(catchError(() => of(null)));
    forkJoin({ dettaglio: this.apiService.getDetails(this.model, this.id), elenco: _elenco }).subscribe({
      next: ({ dettaglio, elenco }: any) => {
        const _item = (elenco?.content || []).find((g: any) => g.id_gruppo === this.id);
        this.gruppo.set(dettaglio);
        this.percorso.set(_item?.path_gruppo || []);
        this._initBreadcrumbs();
        this.spin.set(false);
        if (modifica) { this.modifica(); }
      },
      error: (error: any) => {
        Tools.OnError(error);
        this.spin.set(false);
      }
    });
  }

  /** Nuovo gruppo, figlio del gruppo indicato (`?padre=`) o alla radice. */
  private _nuovo(idPadre: string | null) {
    this.gruppo.set(null);
    this.percorso.set([]);
    this.formGroup = this._creaForm(null, null);
    this.isEdit.set(true);
    this._initBreadcrumbs();
    if (!idPadre) { this.spin.set(false); return; }
    this.apiService.getDetails(this.model, idPadre).pipe(catchError(() => of(null))).subscribe((padre: any) => {
      if (padre) { this.formGroup.patchValue({ id_gruppo_padre: padre.id_gruppo, id_gruppo_padre_label: padre.nome }); }
      this.spin.set(false);
    });
  }

  private _creaForm(dati: any, padre: GruppoNelPercorso | null): FormGroup {
    return new FormGroup({
      id_gruppo_padre: new FormControl(padre?.id_gruppo || null),
      id_gruppo_padre_label: new FormControl(padre?.nome || this.translate.instant('APP.LABEL.RootGroup')),
      nome: new FormControl(dati?.nome || null, [Validators.required, CustomValidators.notOnlyWhitespace, Validators.maxLength(255)]),
      tipo: new FormControl(dati?.tipo || 'API', [Validators.required]),
      descrizione_sintetica: new FormControl(dati?.descrizione_sintetica || null, [Validators.maxLength(255)]),
      descrizione: new FormControl(dati?.descrizione || null, [Validators.maxLength(255)]),
      immagine: new FormControl(dati?.immagine || null)
    });
  }

  private _initBreadcrumbs() {
    const _titolo = this.isNew() ? this.translate.instant('APP.GROUPS.TITLE.Add') : (this.gruppo()?.nome || this.id || '');
    this.breadcrumbs.set([
      { label: 'APP.TITLE.Configurations', url: '', type: 'title', iconBs: 'gear' },
      { label: 'APP.TITLE.Groups', url: ROTTA_GRUPPI, type: 'link' },
      { label: _titolo, url: '', type: 'title' }
    ]);
  }

  onBreadcrumb(event: any) {
    if (event?.url) { this.router.navigate([event.url]); }
  }

  logoMapper = (gruppo: any): string => {
    return gruppo?.immagine ? `${this.apiUrl}/${this.model}/${gruppo.id_gruppo}/immagine` : '';
  }

  modifica() {
    const _percorso = this.percorso();
    this.formGroup = this._creaForm(this.gruppo(), _percorso.length ? _percorso[_percorso.length - 1] : null);
    this.errore.set('');
    this.isEdit.set(true);
  }

  annulla() {
    this.errore.set('');
    if (this.isNew()) {
      this.router.navigate([ROTTA_GRUPPI]);
    } else {
      this.isEdit.set(false);
    }
  }

  salva() {
    if (!this.isEdit() || this.formGroup.invalid) { return; }
    this.errore.set('');
    this.saving.set(true);
    const _corpo = corpoGruppo(this.formGroup.value);
    const _richiesta: Observable<any> = this.isNew()
      ? this.apiService.postElement(this.model, _corpo)
      : this.apiService.putElement(this.model, this.id, _corpo);
    _richiesta.subscribe({
      next: (response: any) => {
        this.saving.set(false);
        if (this.isNew()) {
          this.router.navigate([ROTTA_GRUPPI, response?.id_gruppo], { replaceUrl: true });
          return;
        }
        HttpImgSrcPipe.invalidateCache(`/${this.model}/${this.id}/immagine`);
        this.isEdit.set(false);
        this._carica();
      },
      error: (error: any) => {
        this.saving.set(false);
        this.errore.set(this.utils.GetErrorMsg(error));
      }
    });
  }

  /** Il padre si sceglie nell'albero, escludendo il gruppo stesso e i suoi discendenti. */
  scegliPadre() {
    const _ref = this.modalService.show(ModalGroupChoiceComponent, {
      ignoreBackdropClick: true,
      initialState: { gruppi: [], selected: [], notSelectable: gruppoEDiscendenti(this.gruppo()) }
    });
    _ref.content?.onClose.subscribe((result: any[]) => {
      if (result?.length) {
        this.formGroup.patchValue({ id_gruppo_padre: result[0].id_gruppo, id_gruppo_padre_label: result[0].nome });
      }
    });
  }

  togliPadre() {
    this.formGroup.patchValue({ id_gruppo_padre: null, id_gruppo_padre_label: this.translate.instant('APP.LABEL.RootGroup') });
  }

  onImageLoaded(event: string | null) {
    if (!event) {
      this.formGroup.get('immagine')?.setValue(null);
      return;
    }
    const _split = event.split(',');
    const _immagine: any = {
      content_type: _split[0].split(';')[0].replace('data:', ''),
      content: _split[1]
    };
    if (!this.isNew()) { _immagine.tipo_documento = 'nuovo'; }
    this.formGroup.get('immagine')?.setValue(_immagine);
  }

  elimina() {
    if (this.haFigli()) { return; }
    this.utils._confirmDelection(this.gruppo(), () => {
      this.apiService.deleteElement(this.model, this.id).subscribe({
        next: () => this.router.navigate([ROTTA_GRUPPI]),
        error: (error: any) => this.errore.set(this.utils.GetErrorMsg(error))
      });
    });
  }
}
