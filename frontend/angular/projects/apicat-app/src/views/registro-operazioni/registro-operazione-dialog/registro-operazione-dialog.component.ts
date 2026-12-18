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
import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';
import { TooltipModule } from 'ngx-bootstrap/tooltip';
import moment from 'moment/moment';

import { Tools } from '@linkit/components';
import {
  CambioStato, ContenutiAudit, ContenutoFile, ItemAudit, ModificaEntita, RigaPrimaDopo, RigaQuoteApi,
  altriDettagli, analisiContenutiAttiva, etichettaApriRisorsa, puoAprireSezione, cambiStato, chiaveRuolo, chiaveRuoloOrganizzazione, chiaveRuoloPdnd,
  chiaveRuoloRisorsa, chiaveValore, datiBatch, etichettaCampo, etichettaEntita, etichettaOperazione, etichettaOperazioneInvocataPdnd,
  etichettaTipoRisorsa, operazioniPdnd, erroreDettaglio, messaggiErrore, righeParametri, righeQuoteApi, righeRateLimiting, testoErrore, testoValore,
  contenutoFile, digestBreve, dimensioneLeggibile, fileNelPayload, parametriQuery
} from '../registro-operazioni';
import { localeDaLingua } from '@app/pipes/locale-number.pipe';
import { AuthenticationService } from '@app/services/authentication.service';
import { NavigationService } from '@app/services/navigation.service';
import { OpenAPIService } from '@app/services/openAPI.service';
import { ScrollableRegionFocusableDirective } from '@linkit/components';

/** Campo di un'entità modificata, con etichetta e valori già resi come testo. */
interface CampoVista {
  etichetta: string;
  prima: string;
  dopo: string;
  /** Valori che sono file (dimensione e digest), resi a parte. */
  filePrima: ContenutoFile | null;
  fileDopo: ContenutoFile | null;
  aggiunti: string[];
  rimossi: string[];
  collezione: boolean;
  /** Modificato ma con prima e dopo che si leggono uguali (riservato, troncato o binario). */
  nonVisualizzabile: boolean;
}

/** Entità modificata dall'operazione, pronta per la resa. */
interface ModificaVista {
  azione: string;
  etichettaAzione: string;
  entita: string;
  descrizione: string;
  id: string;
  campi: CampoVista[];
}

/** Dettaglio di un'operazione del registro, in un pannello laterale. */
@Component({
  selector: 'app-registro-operazione-dialog',
  templateUrl: 'registro-operazione-dialog.component.html',
  styleUrls: ['registro-operazione-dialog.component.scss'],
  standalone: true,
  imports: [CommonModule, TranslateModule, TooltipModule, ScrollableRegionFocusableDirective]
})
export class RegistroOperazioneDialogComponent implements OnInit {
  readonly bsModalRef = inject(BsModalRef);
  private readonly translate = inject(TranslateService);
  private readonly authenticationService = inject(AuthenticationService);
  private readonly navigationService = inject(NavigationService);
  private readonly apiService = inject(OpenAPIService);

  // Valorizzato da `initialState` del BsModalService
  item: ItemAudit | null = null;
  /** Filtro della pagina d'origine (es. `{ id_servizio }`): il link a quella risorsa non serve. */
  filtroContesto: Record<string, string> = {};

  _operazione: string = '';
  /** Etichetta del tipo di oggetto. */
  _tipoRisorsa: string = '';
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
  /** Pagine collegate alla riga: oggetto, API, servizio, adesione. */
  /** Pagine collegate all'operazione, aperte in una nuova scheda (il pannello resta disponibile). */
  _collegamenti: { href: string; etichetta: string }[] = [];

  /** Analisi dei contenuti abilitata (non per le letture): i contenuti si leggono dal dettaglio dell'operazione. */
  _analisiContenuti: boolean = false;
  readonly _caricamentoContenuti = signal<boolean>(false);
  readonly _erroreContenuti = signal<string>('');
  readonly _contenuti = signal<ContenutiAudit | null>(null);
  readonly _modifiche = signal<ModificaVista[]>([]);
  readonly _parametri = signal<{ chiave: string; valore: string }[]>([]);
  readonly _payload = signal<string>('');
  /** Body che è un file (body binario). */
  readonly _payloadFile = signal<ContenutoFile | null>(null);
  /** File contenuti nel body, con il percorso del campo. */
  readonly _filePayload = signal<{ percorso: string; file: ContenutoFile }[]>([]);

  ngOnInit(): void {
    const _item = this.item;
    if (!_item) { return; }
    this._operazione = etichettaOperazione(_item, (k: string) => this.translate.instant(k));
    this._tipoRisorsa = etichettaTipoRisorsa(_item.tipo_risorsa, (k: string) => this.translate.instant(k));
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
    const _collegamenti: { rotta: any[]; etichetta: string; query?: Record<string, string> }[] = [
      ...(this._linkOggetto ? [this._linkOggetto] : []),
      // L'API si apre nel wizard del servizio, nella fase delle API
      ...(this._linkApi ? [{ rotta: ['/servizi', _item.id_servizio], query: { api: this._linkApi }, etichetta: 'APP.AUDIT_OPS.BUTTON.ApriApi' }] : []),
      ...(this._linkServizio ? [{ rotta: ['/servizi', this._linkServizio], etichetta: 'APP.AUDIT_OPS.BUTTON.ApriServizio' }] : []),
      ...(this._linkAdesione ? [{ rotta: ['/adesioni', this._linkAdesione], etichetta: 'APP.AUDIT_OPS.BUTTON.ApriAdesione' }] : [])
    ];
    this._collegamenti = _collegamenti.map((c) => ({ href: this.navigationService.externalUrl(c.rotta, c.query), etichetta: c.etichetta }));
    this._batch = _isBatch ? datiBatch(_dettaglio) : [];
    const _altri = altriDettagli(_dettaglio, _isBatch);
    this._altri = _altri ? JSON.stringify(_altri, null, 2) : '';
    this._analisiContenuti = analisiContenutiAttiva(Tools.Configurazione) && _item.tipo_operazione !== 'lettura';
    if (this._analisiContenuti && _item.id_operazione) { this._caricaContenuti(_item.id_operazione); }
  }

  /** La lista non riporta i contenuti: si leggono dal dettaglio dell'operazione. */
  private _caricaContenuti(idOperazione: string) {
    this._caricamentoContenuti.set(true);
    this.apiService.getDetails('audit', idOperazione).subscribe({
      next: (response: any) => {
        this._impostaContenuti(response?.contenuti || null);
        this._caricamentoContenuti.set(false);
      },
      error: (error: any) => {
        const _problem = error?.error || {};
        const _params = { idOperazione, ...(_problem.errori?.[0]?.params || {}) };
        this._erroreContenuti.set(testoErrore(_problem.detail, (k: string, p?: any) => this.translate.instant(k, p), error?.status, _params)
          || this.translate.instant('APP.MESSAGE.ERROR.Default'));
        this._caricamentoContenuti.set(false);
      }
    });
  }

  /** Contenuti senza modifiche, parametri né body valgono come assenti. */
  private _impostaContenuti(contenuti: ContenutiAudit | null) {
    const _traduci = (k: string) => this.translate.instant(k);
    this._modifiche.set((contenuti?.modifiche || []).map((m: ModificaEntita) => ({
      azione: m.azione,
      etichettaAzione: this.traduci(`APP.AUDIT_OPS.AZIONE.${m.azione}`, m.azione),
      entita: etichettaEntita(m.entita, _traduci),
      descrizione: m.descrizione || '',
      id: m.id || '',
      campi: (m.campi || []).map((c) => {
        const prima = testoValore(c.prima, _traduci);
        const dopo = testoValore(c.dopo, _traduci);
        const collezione = !!(c.aggiunti || c.rimossi);
        return {
          etichetta: etichettaCampo(c.campo, _traduci),
          prima,
          dopo,
          filePrima: contenutoFile(c.prima),
          fileDopo: contenutoFile(c.dopo),
          aggiunti: (c.aggiunti || []).map((v: any) => testoValore(v, _traduci)),
          rimossi: (c.rimossi || []).map((v: any) => testoValore(v, _traduci)),
          collezione,
          nonVisualizzabile: m.azione === 'modifica' && !collezione && prima === dopo
        };
      })
    })));
    this._parametri.set(righeParametri(contenuti?.parametri));
    const _payload = contenuti?.payload;
    const _payloadFile = contenutoFile(_payload);
    this._payloadFile.set(_payloadFile);
    this._filePayload.set(_payloadFile ? [] : fileNelPayload(_payload));
    this._payload.set(_payload == null || _payloadFile ? '' : (typeof _payload === 'string' ? _payload : JSON.stringify(_payload, null, 2)));
    const _vuoti = !this._modifiche().length && !this._parametri().length && !this._payload() && !_payloadFile;
    this._contenuti.set(_vuoti ? null : contenuti);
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

  /** Dimensione del file nella lingua dell'interfaccia. */
  _dimensione(file: ContenutoFile): string {
    return dimensioneLeggibile(file.dimensione, localeDaLingua(this.translate.currentLang || this.translate.getDefaultLang()));
  }

  _digestBreve(digest: string): string {
    return digestBreve(digest);
  }

  /** Parametri della query string della richiesta, decodificati per la lettura. */
  get _parametriQuery(): string[] {
    return parametriQuery(this.item?.query);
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

  chiudi() {
    this.bsModalRef.hide();
  }
}
