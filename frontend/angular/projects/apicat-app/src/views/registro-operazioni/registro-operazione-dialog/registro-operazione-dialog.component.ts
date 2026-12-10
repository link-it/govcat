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
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';
import { TooltipModule } from 'ngx-bootstrap/tooltip';
import moment from 'moment/moment';

import {
  CambioStato, ItemAudit, RigaPrimaDopo, RigaQuoteApi,
  altriDettagli, etichettaApriRisorsa, puoAprireSezione, cambiStato, chiaveRuolo, chiaveRuoloOrganizzazione, chiaveRuoloPdnd,
  chiaveRuoloRisorsa, chiaveValore, datiBatch, descrizioneRisorsa, etichettaOperazione, etichettaOperazioneInvocataPdnd, operazioniPdnd,
  erroreDettaglio, messaggiErrore, righeQuoteApi, righeRateLimiting
} from '../registro-operazioni';
import { AuthenticationService } from '@app/services/authentication.service';
import { NavigationService } from '@app/services/navigation.service';

/** Dettaglio di un'operazione del registro, in un pannello laterale. */
@Component({
  selector: 'app-registro-operazione-dialog',
  templateUrl: 'registro-operazione-dialog.component.html',
  styleUrls: ['registro-operazione-dialog.component.scss'],
  standalone: true,
  imports: [CommonModule, TranslateModule, TooltipModule]
})
export class RegistroOperazioneDialogComponent implements OnInit {
  readonly bsModalRef = inject(BsModalRef);
  private readonly translate = inject(TranslateService);
  private readonly authenticationService = inject(AuthenticationService);
  private readonly navigationService = inject(NavigationService);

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
  /** Valore appena copiato negli appunti (per il riscontro sul pulsante). */
  _copiato: string | null = null;
  /** Data relativa ("2 giorni fa"), accanto a quella assoluta. */
  _dataRelativa: string = '';
  _cambiStato: CambioStato[] = [];
  _rateLimiting: RigaPrimaDopo[] = [];
  _quoteApi: RigaQuoteApi[] = [];
  _operazioniPdnd: string[] = [];
  _batch: { chiave: string; valore: any }[] = [];
  _altri: string = '';
  /** Link all'oggetto della riga (dominio, client, soggetto, utente). */
  _linkOggetto: { rotta: any[]; etichetta: string } | null = null;
  /** Pagine collegate alla riga: oggetto, servizio, adesione. */
  _collegamenti: { rotta: any[]; etichetta: string }[] = [];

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
    this._operazioniPdnd = this._senzaOperazioneStessa(
      operazioniPdnd(_dettaglio).map((o: string) => etichettaOperazioneInvocataPdnd(o, (k: string) => this.translate.instant(k)))
    );
    this._dataRelativa = _item.data ? moment(_item.data).fromNow() : '';
    this._linkOggetto = this._calcolaLinkOggetto(_item);
    this._collegamenti = [
      ...(this._linkOggetto ? [this._linkOggetto] : []),
      ...(this._linkApi ? [{ rotta: ['/servizi', _item.id_servizio, 'api', this._linkApi], etichetta: 'APP.AUDIT_OPS.BUTTON.ApriApi' }] : []),
      ...(this._linkServizio ? [{ rotta: ['/servizi', this._linkServizio], etichetta: 'APP.AUDIT_OPS.BUTTON.ApriServizio' }] : []),
      ...(this._linkAdesione ? [{ rotta: ['/adesioni', this._linkAdesione], etichetta: 'APP.AUDIT_OPS.BUTTON.ApriAdesione' }] : [])
    ];
    this._batch = _isBatch ? datiBatch(_dettaglio) : [];
    const _altri = altriDettagli(_dettaglio, _isBatch);
    this._altri = _altri ? JSON.stringify(_altri, null, 2) : '';
  }

  /** Link all'oggetto, se la sezione si apre e non è l'oggetto da cui si è aperto il registro. */
  private _calcolaLinkOggetto(item: ItemAudit): { rotta: any[]; etichetta: string } | null {
    const _etichetta = etichettaApriRisorsa(item.tipo_risorsa);
    if (!_etichetta || !item.id_risorsa || Object.values(this.filtroContesto || {}).includes(item.id_risorsa)) { return null; }
    if (!puoAprireSezione(this.authenticationService, item.tipo_risorsa as string)) { return null; }
    return { rotta: [`/${item.tipo_risorsa}`, item.id_risorsa], etichetta: _etichetta };
  }

  /** L'elenco con la sola operazione della riga ripete titolo e ambiente dell'intestazione. */
  private _senzaOperazioneStessa(operazioni: string[]): string[] {
    const _stessa = this._operazione
      + (this.item?.ambiente ? ` (${this._valore('ambiente', this.item.ambiente)})` : '');
    return (operazioni.length === 1 && operazioni[0] === _stessa) ? [] : operazioni;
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

  /** Ruolo PDND, vuoto se l'utente non ne ha (senza etichetta "Nessuno" non si capirebbe). */
  get _ruoloPdnd(): string {
    const _ruolo = this.item?.ruolo_pdnd;
    if (!_ruolo || _ruolo === 'nessuno') { return ''; }
    return this.traduci(chiaveRuoloPdnd(_ruolo), _ruolo);
  }

  get _ruoloOrganizzazione(): string {
    return this.traduci(chiaveRuoloOrganizzazione(this.item?.ruolo_organizzazione), this.item?.ruolo_organizzazione);
  }

  get _ruoliRisorsa(): string[] {
    return (this.item?.ruoli_risorsa || []).map((r: string) => this.traduci(chiaveRuoloRisorsa(r), r));
  }

  /** Iniziali dell'utente per l'avatar. */
  get _iniziali(): string {
    return (this.item?.principal || '').split(/[.\s_@-]+/).filter(Boolean).slice(0, 2)
      .map((p: string) => p[0].toUpperCase()).join('');
  }

  /** Anteprima della sezione Richiesta chiusa: metodo, stato HTTP e durata. */
  get _anteprimaRichiesta(): string {
    const _i = this.item;
    return [_i?.metodo_http, _i?.stato_http ? `HTTP ${_i.stato_http}` : '', _i?.durata != null ? `${_i.durata} ms` : '']
      .filter(Boolean).join(' · ');
  }

  get _haAutenticazione(): boolean {
    const _i = this.item;
    return !!(_i?.modalita_autenticazione || _i?.token_issuer || _i?.token_subject || _i?.token_id || _i?.token_client);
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

  /** Link all'API del servizio coinvolto. */
  get _linkApi(): string | null {
    const _id = this.item?.id_api;
    return (_id && this.item?.id_servizio) ? _id : null;
  }

  /** Link all'adesione, tranne nel registro aperto da quell'adesione. */
  get _linkAdesione(): string | null {
    const _id = this.item?.id_adesione;
    return (_id && this.filtroContesto?.['id_adesione'] !== _id) ? _id : null;
  }

  copia(testo: string | null | undefined) {
    if (!testo || !navigator?.clipboard) { return; }
    navigator.clipboard.writeText(testo).then(() => {
      this._copiato = testo;
      setTimeout(() => { if (this._copiato === testo) { this._copiato = null; } }, 2000);
    }).catch(() => {});
  }

  /** Apre la pagina collegata; con Ctrl/Cmd o il tasto centrale in una nuova scheda, e il pannello resta aperto. */
  apri(event: MouseEvent, rotta: any[]) {
    if (event.type === 'auxclick' && event.button !== 1) { return; }
    if (this.navigationService.shouldOpenInNewTab(event)) {
      event.preventDefault();
      this.navigationService.openInNewTab(rotta);
      return;
    }
    this.chiudi();
    this.navigationService.navigateWithEvent(undefined, rotta);
  }

  chiudi() {
    this.bsModalRef.hide();
  }
}
