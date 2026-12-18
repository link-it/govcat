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
import { ActivatedRoute, Router } from '@angular/router';
import { FormControl, FormGroup } from '@angular/forms';

import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';

import { COMPONENTS_IMPORTS, ConfigService, SearchBarFormComponent, Tools, YesnoDialogBsComponent } from '@linkit/components';

import { LnkButtonComponent } from '@app/components/lnk-ui/button/button.component';
import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@services/utils.service';

import { Page } from '../../../models/page';
import { RuoloOrganizzazioneEnum } from '../../../model/ruoloOrganizzazioneEnum';
import { confermaUtenteReferente, isErroreUtenteReferente } from '../../organizzazioni/utente-referente-conferma';
import {
  UtenteOrganizzazioneDialogComponent,
  UtenteOrganizzazioneDialogMode
} from '../../organizzazioni/organizzazione-details/organizzazione-utenti-list/utente-organizzazione-dialog.component';
import {
  FILTRO_DA_GESTIRE, ORG_MODEL, OrganizzazioneManageContesto, PARAMETRI_DA_GESTIRE, UTENTI_MODEL, UTENTI_SUB_PATH, elementiRisposta
} from '../organizzazione-manage-contesto.service';

export type FiltroUtenti = 'associati' | typeof FILTRO_DA_GESTIRE;

/** Sezione Utenti della gestione organizzazione: utenti associati e utenti da gestire. */
@Component({
  selector: 'app-organizzazione-utenti',
  templateUrl: './organizzazione-utenti.component.html',
  standalone: true,
  imports: [TranslateModule, ...COMPONENTS_IMPORTS, LnkButtonComponent]
})
export class OrganizzazioneUtentiComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly translate = inject(TranslateService);
  private readonly modalService = inject(BsModalService);
  private readonly apiService = inject(OpenAPIService);
  private readonly utils = inject(UtilService);
  readonly ctx = inject(OrganizzazioneManageContesto);

  @ViewChild('searchBarForm') searchBarForm!: SearchBarFormComponent;

  readonly filtro = signal<FiltroUtenti>('associati');
  readonly righe = signal<any[]>([]);
  readonly paging = signal<Page>(new Page({}));
  readonly spin = signal<boolean>(true);
  readonly errore = signal<boolean>(false);

  /** Config delle righe: utenti associati (`utenti-organizzazione`) e da gestire (`utenti`, con lo stato). */
  readonly configAssociati = signal<any>(null);
  readonly configDaGestire = signal<any>(null);

  private _links: any = null;
  private _preventMultiCall: boolean = false;
  private _filtri: any = {};

  readonly FILTRO_DA_GESTIRE = FILTRO_DA_GESTIRE;
  readonly filtri: FiltroUtenti[] = ['associati', FILTRO_DA_GESTIRE];

  _formGroup: FormGroup = new FormGroup({ q: new FormControl('') });
  searchFields: any[] = [{ field: 'q', label: 'APP.LABEL.FreeSearch', type: 'string', condition: 'like' }];

  constructor() {
    const _destroyRef = inject(DestroyRef);
    const configService = inject(ConfigService);
    configService.getConfig('utenti-organizzazione').pipe(takeUntilDestroyed(_destroyRef)).subscribe((cfg: any) => this.configAssociati.set(cfg));
    configService.getConfig('utenti').pipe(takeUntilDestroyed(_destroyRef)).subscribe((cfg: any) => this.configDaGestire.set(cfg));
    this.route.queryParamMap.pipe(takeUntilDestroyed(_destroyRef)).subscribe((qp) => {
      this.filtro.set(qp.get('filtro') === FILTRO_DA_GESTIRE ? FILTRO_DA_GESTIRE : 'associati');
      this._carica();
    });
  }

  get config(): any {
    return this.filtro() === FILTRO_DA_GESTIRE ? this.configDaGestire() : this.configAssociati();
  }

  /** Contatore del filtro: quello attivo segue la ricerca, l'altro è il totale. */
  totale(filtro: FiltroUtenti): number {
    if (filtro === this.filtro()) { return this.paging().totalElements || 0; }
    return filtro === FILTRO_DA_GESTIRE ? this.ctx.totaleDaGestire() : this.ctx.totaleUtenti();
  }

  selezionaFiltro(filtro: FiltroUtenti): void {
    if (filtro === this.filtro()) { return; }
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { filtro: filtro === FILTRO_DA_GESTIRE ? filtro : null },
      queryParamsHandling: 'merge',
      replaceUrl: true
    });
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
    const _id = this.ctx.id();
    if (!_id) { return; }
    this.spin.set(true);
    this.errore.set(false);
    const _daGestire = this.filtro() === FILTRO_DA_GESTIRE;
    let _options: any = undefined;
    if (!url) {
      this.righe.set([]);
      this._links = null;
      const _query = _daGestire ? { ...this._filtri, ...PARAMETRI_DA_GESTIRE } : this._filtri;
      _options = { params: this.utils._queryToHttpParams(_query) };
    }
    const _path = _daGestire ? UTENTI_MODEL : `${ORG_MODEL}/${_id}/${UTENTI_SUB_PATH}`;
    this.apiService.getList(_path, _options, url).subscribe({
      next: (response: any) => {
        this.paging.set(new Page(response?.page || {}));
        this._links = response?._links || null;
        const _nuove = _daGestire ? elementiRisposta(response) : elementiRisposta(response).map((u: any) => this._mapItem(u));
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

  /** Estrae i campi anagrafici dal payload relazionale. */
  private _mapItem(raw: any): any {
    const utente = raw?.utente ?? raw;
    return {
      id_utente: utente?.id_utente,
      nome: utente?.nome,
      cognome: utente?.cognome,
      email_aziendale: utente?.email_aziendale,
      ruolo_organizzazione: raw?.ruolo_organizzazione ?? utente?.ruolo_organizzazione ?? null,
      azienda_esterna: utente?.azienda_esterna ?? '',
      // Badge "Ruolo PDND" in lista solo per gli admin
      ruolo_pdnd_admin: utente?.ruolo_pdnd === 'admin' ? utente.ruolo_pdnd : ''
    };
  }

  __loadMoreData(): void {
    if (this._links?.next && !this._preventMultiCall) {
      this._preventMultiCall = true;
      this._carica(this._links.next.href);
    }
  }

  apriDettaglio(item: any): void {
    const _id = this.ctx.id();
    if (!this.ctx.canManage() || !_id || !item?.id_utente) { return; }
    const _filtro = this.filtro() === FILTRO_DA_GESTIRE ? { filtro: FILTRO_DA_GESTIRE } : {};
    this.router.navigate(['/organizzazione-manage', _id, 'utenti', item.id_utente], { queryParams: _filtro });
  }

  apriAggiunta(): void {
    if (!this.ctx.canModify()) { return; }
    const _modalRef = this.modalService.show(UtenteOrganizzazioneDialogComponent, {
      ignoreBackdropClick: true,
      initialState: {
        mode: 'add' as UtenteOrganizzazioneDialogMode,
        title: 'APP.UTENTI_ORG.TITLE.Add',
        utente: null,
        ruolo: null,
        presetIdOrganizzazione: this.ctx.id(),
        presetNomeOrganizzazione: this.ctx.organizzazione()?.nome ?? null
      }
    });
    _modalRef.content?.onClose.subscribe((payload: { id_utente: string; ruolo_organizzazione: RuoloOrganizzazioneEnum | null; alreadyAssociated?: boolean } | null) => {
      if (!payload) { return; }
      if (payload.alreadyAssociated) {
        this.refresh();
      } else {
        this._aggiungi(payload.id_utente, payload.ruolo_organizzazione);
      }
    });
  }

  confermaRimozione(uo: any): void {
    if (!this.ctx.canModify() || !uo?.id_utente) { return; }
    const _modalRef = this.modalService.show(YesnoDialogBsComponent, {
      ignoreBackdropClick: true,
      initialState: {
        title: this.translate.instant('APP.TITLE.Attention'),
        messages: [
          this.translate.instant('APP.UTENTI_ORG.MESSAGE.RemoveConfirm', { nome: `${uo.nome || ''} ${uo.cognome || ''}`.trim() })
        ],
        cancelText: this.translate.instant('APP.BUTTON.Cancel'),
        confirmText: this.translate.instant('APP.BUTTON.Confirm'),
        confirmColor: 'danger'
      }
    });
    _modalRef.content?.onClose.subscribe((response: boolean) => {
      if (response) { this._rimuovi(uo.id_utente); }
    });
  }

  private _aggiungi(idUtente: string, ruolo: RuoloOrganizzazioneEnum | null): void {
    const _id = this.ctx.id();
    if (!_id) { return; }
    const body: any = { id_utente: idUtente };
    if (ruolo !== undefined) { body.ruolo_organizzazione = ruolo; }
    this.apiService.postElementRelated(ORG_MODEL, _id, UTENTI_SUB_PATH, body).subscribe({
      next: () => this.refresh(),
      error: (err: any) => Tools.OnError(err)
    });
  }

  private _rimuovi(idUtente: string, force: boolean = false): void {
    const _id = this.ctx.id();
    if (!_id) { return; }
    this.apiService.deleteElementRelated(ORG_MODEL, _id, `${UTENTI_SUB_PATH}/${idUtente}`, force ? { params: { force: 'true' } } : undefined).subscribe({
      next: () => this.refresh(),
      error: (err: any) => {
        // Utente referente che perde il ruolo: si ripete con `force` solo dopo la conferma
        if (!force && isErroreUtenteReferente(err)) {
          confermaUtenteReferente(err, this.modalService, this.translate).subscribe((ok: boolean) => { if (ok) { this._rimuovi(idUtente, true); } });
          return;
        }
        Tools.OnError(err);
      }
    });
  }
}
