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
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';

import {
  CambioStato, ItemAudit, RigaPrimaDopo, RigaQuoteApi,
  altriDettagli, cambiStato, chiaveRuolo, chiaveRuoloOrganizzazione, chiaveRuoloPdnd,
  chiaveRuoloRisorsa, chiaveValore, datiBatch, descrizioneRisorsa, etichettaOperazione, etichettaOperazioneInvocataPdnd, operazioniPdnd,
  erroreDettaglio, messaggiErrore, righeQuoteApi, righeRateLimiting
} from '../registro-operazioni';

/** Dettaglio di un'operazione del registro, in un pannello laterale. */
@Component({
  selector: 'app-registro-operazione-dialog',
  templateUrl: 'registro-operazione-dialog.component.html',
  styleUrls: ['registro-operazione-dialog.component.scss'],
  standalone: true,
  imports: [CommonModule, TranslateModule, RouterLink]
})
export class RegistroOperazioneDialogComponent implements OnInit {
  readonly bsModalRef = inject(BsModalRef);
  private readonly translate = inject(TranslateService);

  // Valorizzato da `initialState` del BsModalService
  item: ItemAudit | null = null;
  /** Filtro della pagina d'origine (es. `{ id_servizio }`): il link a quella risorsa non serve. */
  filtroContesto: Record<string, string> = {};

  _operazione: string = '';
  _risorsa: string = '';
  /** Messaggi dell'errore, uno per voce della risposta, con il campo se indicato. */
  _errori: { testo: string; campi: string }[] = [];
  /** Identificativo dell'errore interno nel log del server (per l'assistenza). */
  _idErrore: string | null = null;
  _copiato: boolean = false;
  _cambiStato: CambioStato[] = [];
  _rateLimiting: RigaPrimaDopo[] = [];
  _quoteApi: RigaQuoteApi[] = [];
  _operazioniPdnd: string[] = [];
  _batch: { chiave: string; valore: any }[] = [];
  _altri: string = '';

  ngOnInit(): void {
    const _item = this.item;
    if (!_item) { return; }
    this._operazione = etichettaOperazione(_item, (k: string) => this.translate.instant(k));
    this._risorsa = descrizioneRisorsa(_item);
    this._errori = messaggiErrore(_item, (k: string, p?: any) => this.translate.instant(k, p));
    this._idErrore = erroreDettaglio(_item.dettaglio).idErrore;
    const _dettaglio = _item.dettaglio || null;
    const _isBatch = _item.origine === 'batch';
    this._cambiStato = cambiStato(_dettaglio);
    this._rateLimiting = righeRateLimiting(_dettaglio);
    this._quoteApi = righeQuoteApi(_dettaglio);
    this._operazioniPdnd = operazioniPdnd(_dettaglio).map((o: string) => etichettaOperazioneInvocataPdnd(o, (k: string) => this.translate.instant(k)));
    this._batch = _isBatch ? datiBatch(_dettaglio) : [];
    const _altri = altriDettagli(_dettaglio, _isBatch);
    this._altri = _altri ? JSON.stringify(_altri, null, 2) : '';
  }

  /** Traduzione della chiave, con fallback quando manca. */
  traduci(chiave: string, fallback: any = ''): string {
    if (!chiave) { return fallback ?? ''; }
    const _testo = this.translate.instant(chiave);
    return (_testo && _testo !== chiave) ? _testo : (fallback ?? '');
  }

  _valore(campo: string, valore: string | null | undefined): string {
    return this.traduci(chiaveValore(campo, valore), valore);
  }

  _stato(stato: string | null | undefined): string {
    return stato ? this.traduci(`APP.WORKFLOW.STATUS.${stato}`, stato) : '';
  }

  get _ruolo(): string {
    return this.traduci(chiaveRuolo(this.item?.ruolo), this.item?.ruolo);
  }

  get _ruoloPdnd(): string {
    return this.traduci(chiaveRuoloPdnd(this.item?.ruolo_pdnd), this.item?.ruolo_pdnd);
  }

  get _ruoloOrganizzazione(): string {
    return this.traduci(chiaveRuoloOrganizzazione(this.item?.ruolo_organizzazione), this.item?.ruolo_organizzazione);
  }

  get _ruoliRisorsa(): string[] {
    return (this.item?.ruoli_risorsa || []).map((r: string) => this.traduci(chiaveRuoloRisorsa(r), r));
  }

  get _haDettaglio(): boolean {
    return !!(this._cambiStato.length || this._rateLimiting.length || this._quoteApi.length
      || this._operazioniPdnd.length || this._batch.length || this._altri);
  }

  _chiaveBatch(chiave: string): string {
    return `APP.AUDIT_OPS.DETTAGLIO.${chiave}`;
  }

  _valoreBatch(chiave: string, valore: any): string {
    if (chiave === 'stato' || chiave === 'stato_precedente') { return this._stato(valore); }
    return valore;
  }

  /** Link al servizio, tranne nel registro aperto da quel servizio. */
  get _linkServizio(): string | null {
    const _id = this.item?.id_servizio;
    return (_id && this.filtroContesto?.['id_servizio'] !== _id) ? _id : null;
  }

  /** Link all'adesione, tranne nel registro aperto da quell'adesione. */
  get _linkAdesione(): string | null {
    const _id = this.item?.id_adesione;
    return (_id && this.filtroContesto?.['id_adesione'] !== _id) ? _id : null;
  }

  copiaIdErrore() {
    if (!this._idErrore || !navigator?.clipboard) { return; }
    navigator.clipboard.writeText(this._idErrore).then(() => {
      this._copiato = true;
      setTimeout(() => { this._copiato = false; }, 2000);
    }).catch(() => {});
  }

  chiudi() {
    this.bsModalRef.hide();
  }
}
