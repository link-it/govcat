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

import { formatNumber } from '@angular/common';

import { RuoloOrganizzazioneEnum } from '../../model/ruoloOrganizzazioneEnum';
import { RuoloUtenteEnum } from '../../model/ruoloUtenteEnum';

/** Riga del registro delle operazioni (`GET /audit`). */
export interface ItemAudit {
  id_operazione: string;
  data: string;
  durata?: number;
  origine: string;
  ambito: string;
  tipo_operazione: string;
  operazione: string;
  metodo_http?: string;
  path?: string;
  /** Query string della richiesta così come ricevuta (codificata, senza `?`). */
  query?: string;
  ambiente?: string;
  tipo_risorsa?: string;
  id_risorsa?: string;
  descrizione_risorsa?: string;
  id_servizio?: string;
  id_adesione?: string;
  id_api?: string;
  id_organizzazione_erogatrice?: string;
  id_organizzazione_aderente?: string;
  id_utente?: string;
  principal?: string;
  ruolo?: RuoloUtenteEnum;
  ruolo_pdnd?: 'admin' | 'nessuno';
  id_organizzazione?: string;
  nome_organizzazione?: string;
  ruolo_organizzazione?: RuoloOrganizzazioneEnum;
  ruoli_risorsa?: string[];
  modalita_autenticazione?: string;
  token_issuer?: string;
  token_subject?: string;
  token_id?: string;
  token_client?: string;
  esito: string;
  stato_http?: number;
  codice_errore?: string;
  dettaglio?: Record<string, any> | null;
}

export const ROTTA_REGISTRO = '/registro-operazioni';
/** Chiave della voce di menu (`configurazione.amministrazione`). */
export const MENU_REGISTRO = 'registro-operazioni';

export const ORIGINI = ['utente', 'batch'];
export const AMBITI = ['catalogo', 'pdnd', 'monitoraggio', 'configurazione_govway'];
export const TIPI_OPERAZIONE = ['lettura', 'scrittura'];
export const ESITI = ['ok', 'ko'];
export const AMBIENTI = ['collaudo', 'produzione'];

/** Oggetti della configurazione con un registro filtrato per `tipo_risorsa` + `id_risorsa`. */
export type ContestoRisorsa = 'dominio' | 'client' | 'soggetto' | 'utente' | 'gruppo' | 'classe_utente';

/** Pagina da cui si apre il registro come pagina figlia (`data.registro` della rotta). */
export type ContestoRegistro = 'servizio' | 'adesione' | 'organizzazione' | ContestoRisorsa;

/**
 * Per ogni oggetto: `tipo_risorsa` registrato dal backend (primo segmento del path dell'API), che è
 * anche la rotta della sezione, il modello dell'API e la voce del menu "Configurazioni".
 */
export const RISORSE_REGISTRO: Record<ContestoRisorsa, { tipo: string; titolo: string; apri: string }> = {
  dominio: { tipo: 'domini', titolo: 'APP.LABEL.Domain', apri: 'APP.AUDIT_OPS.BUTTON.ApriDominio' },
  client: { tipo: 'client', titolo: 'APP.TITLE.Client', apri: 'APP.AUDIT_OPS.BUTTON.ApriClient' },
  soggetto: { tipo: 'soggetti', titolo: 'APP.TITLE.Subjects', apri: 'APP.AUDIT_OPS.BUTTON.ApriSoggetto' },
  utente: { tipo: 'utenti', titolo: 'APP.TITLE.Users', apri: 'APP.AUDIT_OPS.BUTTON.ApriUtente' },
  gruppo: { tipo: 'gruppi', titolo: 'APP.TITLE.Groups', apri: 'APP.AUDIT_OPS.BUTTON.ApriGruppo' },
  classe_utente: { tipo: 'classi-utente', titolo: 'APP.TITLE.UserClasses', apri: 'APP.AUDIT_OPS.BUTTON.ApriClasseUtente' }
};

/** Altri oggetti della configurazione con una pagina di dettaglio, aperti dal dettaglio dell'operazione. */
const ALTRE_RISORSE: Record<string, string> = {
  organizzazioni: 'APP.AUDIT_OPS.BUTTON.ApriOrganizzazione',
  tassonomie: 'APP.AUDIT_OPS.BUTTON.ApriTassonomia'
};

/** Etichetta del link al dettaglio dell'oggetto di un `tipo_risorsa` (vuota se l'oggetto non ha una pagina). */
export function etichettaApriRisorsa(tipo: string | null | undefined): string {
  const _contesto = contestoRisorsa(tipo);
  return _contesto ? RISORSE_REGISTRO[_contesto].apri : (ALTRE_RISORSE[tipo || ''] || '');
}

/** Oggetto della configurazione corrispondente a un `tipo_risorsa` (null per gli altri tipi). */
export function contestoRisorsa(tipo: string | null | undefined): ContestoRisorsa | null {
  return (Object.keys(RISORSE_REGISTRO) as ContestoRisorsa[]).find((c) => RISORSE_REGISTRO[c].tipo === tipo) || null;
}

/** Pagine d'origine con le tab degli ambiti, oltre al registro completo: gli altri registri sono già filtrati sull'oggetto. */
const CONTESTI_CON_TAB: ContestoRegistro[] = ['organizzazione'];

/** La configurazione automatica di GovWay è attiva: almeno uno stato dell'adesione è configurato dal batch. */
export function configurazioneAutomaticaAttiva(configurazione: any): boolean {
  return (configurazione?.adesione?.configurazione_automatica?.length || 0) > 0;
}

/**
 * Tab della lista: tutte le operazioni e una per ambito, solo nel registro completo e in quello dell'organizzazione.
 * Senza la configurazione automatica non c'è la tab "Configurazione GovWay".
 */
export function tabAmbitiContesto(contesto: ContestoRegistro | null | undefined, configurazioneAutomatica: boolean = true): string[] {
  if (contesto && !CONTESTI_CON_TAB.includes(contesto)) { return []; }
  return ['', ...AMBITI.filter((ambito: string) => ambito !== 'configurazione_govway' || configurazioneAutomatica)];
}

/** Segmento delle rotte figlie del registro (`/servizi/:id/registro-operazioni`, ...). */
export const SEGMENTO_REGISTRO = 'registro-operazioni';

/** Filtro fisso del registro aperto da un servizio, da un'adesione, da un'organizzazione o da un oggetto. */
export function filtroContesto(contesto: ContestoRegistro | null | undefined, id: string | null | undefined): Record<string, string> {
  if (!contesto || !id) { return {}; }
  const _risorsa = RISORSE_REGISTRO[contesto as ContestoRisorsa];
  return _risorsa ? { tipo_risorsa: _risorsa.tipo, id_risorsa: id } : { [`id_${contesto}`]: id };
}

/** La sezione dell'oggetto si apre: sempre per il gestore, per gli altri con il permesso sulla voce di menu. */
export function puoAprireRisorsa(auth: RuoliRegistro, contesto: ContestoRisorsa): boolean {
  return puoAprireSezione(auth, RISORSE_REGISTRO[contesto].tipo);
}

/** Come `puoAprireRisorsa`, per il `tipo_risorsa` (rotta e voce di menu della sezione). */
export function puoAprireSezione(auth: RuoliRegistro, tipo: string): boolean {
  return auth.isGestore() || auth.verificacanPermessiMenuAmministrazione(tipo).canRead;
}

/** Link al registro dell'oggetto: per chi vede le operazioni altrui e può aprire la sezione dell'oggetto. */
export function registroRisorsaVisibile(auth: RuoliRegistro, contesto: ContestoRisorsa): boolean {
  return vedeOperazioniAltrui(auth) && puoAprireRisorsa(auth, contesto);
}

/** Giorni del periodo proposto all'apertura della vista. */
export const GIORNI_DEFAULT = 7;

const PREFISSO = 'APP.AUDIT_OPS';

/** Metodi dell'AuthenticationService usati per decidere menu e filtri del registro. */
export interface RuoliRegistro {
  isGestore(): boolean;
  isCoordinatore(): boolean;
  isAmministratoreOrganizzazione(): boolean;
  hasMenuAmministrazione(): boolean;
  verificacanPermessiMenuAmministrazione(menu: string): { canRead: boolean };
}

/** La voce è nel menu "Configurazioni": sempre per il gestore, per il coordinatore se abilitata. */
export function registroNelMenuAmministrazione(auth: RuoliRegistro): boolean {
  if (auth.isGestore()) { return true; }
  return auth.isCoordinatore()
    && auth.hasMenuAmministrazione()
    && auth.verificacanPermessiMenuAmministrazione(MENU_REGISTRO).canRead;
}

/** Il backend restituisce anche le operazioni degli altri utenti (gestore, coordinatore, amministratore di organizzazione). */
export function vedeOperazioniAltrui(auth: RuoliRegistro): boolean {
  return auth.isGestore() || auth.isCoordinatore() || auth.isAmministratoreOrganizzazione();
}

/** Etichetta di un valore enumerato (`ambito`, `origine`, ...), con fallback al valore. */
export function chiaveValore(campo: string, valore: string | null | undefined): string {
  return valore ? `${PREFISSO}.${campo.toUpperCase()}.${valore}` : '';
}

/** Chiave dell'etichetta dell'operazione (operationId). */
export function chiaveOperazione(operazione: string): string {
  return `${PREFISSO}.OPERAZIONE.${operazione}`;
}

/** Operazioni del monitoraggio (operationId generati dai path): famiglia riconosciuta dal nome. */
const FAMIGLIE_MONITORAGGIO: [string, string][] = [
  ['listatransazioni', 'RicercaTransazioni'],
  ['diagnostica', 'DettaglioTransazione'],
  ['report', 'Statistiche'],
  ['certificati', 'VerificaCertificati'],
  ['ratelimiting', 'VerificaRateLimiting'],
  ['timeout', 'VerificaTimeout'],
  ['backend', 'VerificaBackend']
];

export function chiaveFamigliaMonitoraggio(operazione: string): string {
  const _op = (operazione || '').toLowerCase();
  const _famiglia = FAMIGLIE_MONITORAGGIO.find(([parte]) => _op.includes(parte));
  return _famiglia ? `${PREFISSO}.MONITORAGGIO.${_famiglia[1]}` : '';
}

/** Chiave dell'etichetta di un'operazione della PDND (operationId dell'API PDND). */
export function chiaveOperazionePdnd(operazione: string): string {
  return `${PREFISSO}.OPERAZIONE_PDND.${operazione}`;
}

/** Testo tradotto della chiave, vuoto se la traduzione manca. */
function tradottaOVuota(chiave: string, traduci: (chiave: string) => string): string {
  if (!chiave) { return ''; }
  const _testo = traduci(chiave);
  return (_testo && _testo !== chiave) ? _testo : '';
}

/** Etichetta dell'operazione: tradotta, per il monitoraggio la famiglia, altrimenti l'operationId. */
export function etichettaOperazione(item: Partial<ItemAudit>, traduci: (chiave: string) => string): string {
  const _operazione = item.operazione || '';
  return (item.ambito === 'pdnd' ? tradottaOVuota(chiaveOperazionePdnd(_operazione), traduci) : '')
    || tradottaOVuota(chiaveOperazione(_operazione), traduci)
    || (item.ambito === 'monitoraggio' ? tradottaOVuota(chiaveFamigliaMonitoraggio(_operazione), traduci) : '')
    || _operazione;
}

/** Operazione invocata sulla PDND registrata nel dettaglio (`ambiente:operazione`): etichetta e ambiente tradotti. */
export function etichettaOperazioneInvocataPdnd(voce: string, traduci: (chiave: string) => string): string {
  const [_ambiente, _operazione] = voce.includes(':') ? voce.split(':', 2) : ['', voce];
  const _etichetta = tradottaOVuota(chiaveOperazionePdnd(_operazione), traduci) || _operazione;
  const _nomeAmbiente = tradottaOVuota(chiaveValore('ambiente', _ambiente.toLowerCase()), traduci) || _ambiente;
  return _nomeAmbiente ? `${_etichetta} (${_nomeAmbiente})` : _etichetta;
}

/** Titolo della riga: operazione seguita dal nome dell'oggetto, quando registrato. */
export function titoloRiga(item: Partial<ItemAudit>, traduci: (chiave: string) => string): string {
  const _operazione = etichettaOperazione(item, traduci);
  return item.descrizione_risorsa ? `${_operazione} · ${item.descrizione_risorsa}` : _operazione;
}

/** Etichetta del tipo di oggetto (`tipo_risorsa`), con fallback al valore. */
export function etichettaTipoRisorsa(tipo: string | null | undefined, traduci: (chiave: string) => string): string {
  return tipo ? (tradottaOVuota(`${PREFISSO}.TIPO_RISORSA.${tipo}`, traduci) || tipo) : '';
}

/** Ruoli registrati con i valori degli enum dell'API: etichette esistenti. */
export function chiaveRuolo(ruolo: string | null | undefined): string {
  return ruolo ? `APP.USERS.ROLES.${ruolo}` : '';
}

export function chiaveRuoloOrganizzazione(ruolo: string | null | undefined): string {
  return ruolo ? `APP.ROLE.${ruolo}` : '';
}

export function chiaveRuoloPdnd(ruolo: string | null | undefined): string {
  return ruolo ? `APP.USERS.RUOLO_PDND.${ruolo}` : '';
}

export function chiaveRuoloRisorsa(ruolo: string): string {
  return `${PREFISSO}.RUOLO_RISORSA.${ruolo}`;
}

/** Codice d'errore applicativo (es. `VAL.422.PROFILO.GOVWAY`), non il nome di un'eccezione. */
export function isCodiceErrore(codice: string | null | undefined): boolean {
  return !!codice && /^[A-Z]+\.\d{3}(\.|$)/.test(codice);
}

/** Traduzione con parametri (`TranslateService.instant`). */
export type Traduci = (chiave: string, params?: Record<string, any>) => string;

/** Segnaposto rimasti senza valore (righe precedenti ai parametri, parametri mancanti). */
const SEGNAPOSTO = /\[?\{\{\s*\w+\s*\}\}\]?/g;

/** Testo di una chiave di traduzione con i parametri; i segnaposto senza valore diventano "…". Vuoto se manca. */
function testoTradotto(chiave: string, traduci: Traduci, params?: Record<string, any>): string {
  const _testo = traduci(chiave, params);
  if (!_testo || _testo === chiave || typeof _testo !== 'string') { return ''; }
  return _testo.replace(SEGNAPOSTO, '…');
}

/**
 * Testo dell'errore con i parametri della risposta: il messaggio del codice, altrimenti il messaggio
 * generico della categoria (es. `VAL.422.DEFAULT`), altrimenti il codice così com'è (es. il nome di
 * una classe Java); senza codice il messaggio dello stato HTTP.
 */
export function testoErrore(codice: string | null | undefined, traduci: Traduci, statoHttp?: number | null, params?: Record<string, any>): string {
  if (isCodiceErrore(codice)) {
    const _parti = (codice as string).split('.');
    const _testo = testoTradotto(`APP.MESSAGE.ERROR.${codice}`, traduci, params);
    if (_testo) { return _testo; }
    for (let i = _parti.length; i >= 2; i--) {
      const _default = testoTradotto(`APP.MESSAGE.ERROR.${_parti.slice(0, i).join('.')}.DEFAULT`, traduci, params);
      if (_default) { return _default; }
    }
  }
  if (codice) { return codice; }
  if (!statoHttp) { return ''; }
  return testoTradotto(`${PREFISSO}.ERRORE_HTTP.${statoHttp}`, traduci)
    || testoTradotto(`${PREFISSO}.ERRORE_HTTP.Default`, traduci);
}

/** Voce di `dettaglio.errore.errori` (stessa struttura di `Problem.errori` della risposta). */
export interface VoceErrore {
  params?: Record<string, any>;
  campi?: { nome_campo?: string }[];
  sottotipo?: { tipo?: string; identificativo?: string }[];
  dato?: any;
}

/** Dati dell'errore della risposta registrati nel dettaglio (chiavi presenti solo se valorizzate). */
export function erroreDettaglio(dettaglio: any): { idErrore: string | null; voci: VoceErrore[] } {
  const _errore = dettaglio?.errore;
  return {
    idErrore: _errore?.id_errore || null,
    voci: Array.isArray(_errore?.errori) ? _errore.errori : []
  };
}

/** Messaggio dell'errore di una riga KO: una voce per ogni errore della risposta, con il campo se indicato. */
export function messaggiErrore(item: Partial<ItemAudit>, traduci: Traduci): { testo: string; campi: string }[] {
  if (item.esito !== 'ko') { return []; }
  const { idErrore, voci } = erroreDettaglio(item.dettaglio);
  const _idErrore = idErrore ? { idErrore } : {};
  const _voci: VoceErrore[] = voci.length ? voci : [{}];
  return _voci.map((voce: VoceErrore) => ({
    testo: testoErrore(item.codice_errore, traduci, item.stato_http, { ...(voce.params || {}), ..._idErrore }),
    campi: (voce.campi || []).map((c: any) => c?.nome_campo).filter(Boolean).join(', ')
  }));
}

/** Periodo proposto: dagli ultimi `giorni` fino ad adesso. */
export function periodoDefault(adesso: Date = new Date(), giorni: number = GIORNI_DEFAULT): { data_da: Date; data_a: Date } {
  const _da = new Date(adesso);
  _da.setDate(_da.getDate() - giorni);
  _da.setHours(0, 0, 0, 0);
  return { data_da: _da, data_a: adesso };
}

/** Estremi del periodo per la query: inizio del giorno di `da`, fine del giorno di `a`. */
export function periodoQuery(da: Date | null | undefined, a: Date | null | undefined): { data_da?: string; data_a?: string } {
  const _query: { data_da?: string; data_a?: string } = {};
  if (da) {
    const _da = new Date(da);
    _da.setHours(0, 0, 0, 0);
    _query.data_da = _da.toISOString();
  }
  if (a) {
    const _a = new Date(a);
    _a.setHours(23, 59, 59, 999);
    _query.data_a = _a.toISOString();
  }
  return _query;
}

// --- Dettaglio dell'operazione ---

export interface CambioStato { id?: string; stato_precedente?: string; stato?: string; }

export interface RigaPrimaDopo { chiave: string; prima: any; dopo: any; }

export interface RigaQuoteApi { chiave: string; totalePrima: any; totaleDopo: any; fruitorePrima: any; fruitoreDopo: any; }

/** Chiavi del dettaglio con una resa dedicata. */
const CHIAVI_DEDICATE = ['cambi_stato', 'rate_limiting', 'quote_api', 'operazioni_pdnd', 'errore'];
/** Chiavi del dettaglio del batch, mostrate come coppie etichetta/valore. */
export const CHIAVI_BATCH = ['stato_precedente', 'stato', 'stato_configurazione', 'tentativo', 'messaggio'];

export function cambiStato(dettaglio: any): CambioStato[] {
  return Array.isArray(dettaglio?.cambi_stato) ? dettaglio.cambi_stato : [];
}

export function operazioniPdnd(dettaglio: any): string[] {
  return Array.isArray(dettaglio?.operazioni_pdnd) ? dettaglio.operazioni_pdnd : [];
}

/** Quote di rate limiting di un'adesione prima e dopo, per API e periodo. */
export function righeRateLimiting(dettaglio: any): RigaPrimaDopo[] {
  const _rl = dettaglio?.rate_limiting;
  if (!_rl) { return []; }
  const _chiave = (q: any) => [q?.id_api, q?.periodo].filter((v) => v != null && v !== '').join(' · ');
  const _prima = new Map<string, any>();
  const _dopo = new Map<string, any>();
  (Array.isArray(_rl.prima) ? _rl.prima : []).forEach((q: any) => _prima.set(_chiave(q), q?.quota));
  (Array.isArray(_rl.dopo) ? _rl.dopo : []).forEach((q: any) => _dopo.set(_chiave(q), q?.quota));
  const _chiavi = Array.from(new Set([..._prima.keys(), ..._dopo.keys()]));
  return _chiavi.map((chiave: string) => ({ chiave, prima: _prima.get(chiave) ?? null, dopo: _dopo.get(chiave) ?? null }));
}

/** Quote dell'API (totale e per fruitore) prima e dopo, per ambiente e periodo (`AMBIENTE/PERIODO`). */
export function righeQuoteApi(dettaglio: any): RigaQuoteApi[] {
  const _q = dettaglio?.quote_api;
  if (!_q) { return []; }
  const _mappa = (lato: any, tipo: string): Record<string, any> => lato?.[tipo] || {};
  const _tp = _mappa(_q.prima, 'totale');
  const _td = _mappa(_q.dopo, 'totale');
  const _fp = _mappa(_q.prima, 'fruitore');
  const _fd = _mappa(_q.dopo, 'fruitore');
  const _chiavi = Array.from(new Set([...Object.keys(_tp), ...Object.keys(_td), ...Object.keys(_fp), ...Object.keys(_fd)]));
  return _chiavi.sort().map((chiave: string) => ({
    chiave,
    totalePrima: _tp[chiave] ?? null,
    totaleDopo: _td[chiave] ?? null,
    fruitorePrima: _fp[chiave] ?? null,
    fruitoreDopo: _fd[chiave] ?? null
  }));
}

/** Coppie del dettaglio del batch presenti. */
export function datiBatch(dettaglio: any): { chiave: string; valore: any }[] {
  return CHIAVI_BATCH
    .filter((chiave: string) => dettaglio?.[chiave] != null && dettaglio[chiave] !== '')
    .map((chiave: string) => ({ chiave, valore: dettaglio[chiave] }));
}

/** Parte del dettaglio senza una resa dedicata, da mostrare come JSON (null se vuota). */
export function altriDettagli(dettaglio: any, batch: boolean): Record<string, any> | null {
  if (!dettaglio || typeof dettaglio !== 'object') { return null; }
  const _escluse = batch ? [...CHIAVI_DEDICATE, ...CHIAVI_BATCH] : CHIAVI_DEDICATE;
  const _altri: Record<string, any> = {};
  Object.keys(dettaglio).filter((k: string) => !_escluse.includes(k)).forEach((k: string) => { _altri[k] = dettaglio[k]; });
  return Object.keys(_altri).length ? _altri : null;
}

// --- Contenuti dell'operazione (`GET /audit/{id_operazione}`) ---

export type AzioneModifica = 'creazione' | 'modifica' | 'eliminazione';

/** Campo di un'entità: valori prima e dopo, oppure elementi aggiunti e rimossi per le collezioni. */
export interface CampoModifica {
  campo: string;
  prima?: any;
  dopo?: any;
  aggiunti?: any[];
  rimossi?: any[];
}

export interface ModificaEntita {
  entita: string;
  id?: string;
  descrizione?: string;
  azione: AzioneModifica;
  campi?: CampoModifica[];
}

/** Contenuti salvati con la modalità in vigore al momento dell'operazione. */
export interface ContenutiAudit {
  modalita: 'diff' | 'payload';
  modifiche?: ModificaEntita[];
  parametri?: Record<string, any>;
  payload?: any;
  troncato?: boolean;
}

/** Analisi dei contenuti attiva in configurazione (`audit.analisi_contenuti`, assente = `disabled`). */
export function analisiContenutiAttiva(configurazione: any): boolean {
  const _modalita = configurazione?.audit?.analisi_contenuti;
  return !!_modalita && _modalita !== 'disabled';
}

/** Nome interno in snake_case reso leggibile (`descrizione_sintetica` → `Descrizione sintetica`). */
export function nomeLeggibile(nome: string | null | undefined): string {
  const _testo = (nome || '').replace(/_/g, ' ').trim();
  return _testo ? _testo[0].toUpperCase() + _testo.slice(1) : '';
}

export function etichettaEntita(entita: string, traduci: (chiave: string) => string): string {
  return tradottaOVuota(`${PREFISSO}.ENTITA.${entita}`, traduci) || nomeLeggibile(entita);
}

export function etichettaCampo(campo: string, traduci: (chiave: string) => string): string {
  return tradottaOVuota(`${PREFISSO}.CAMPO.${campo}`, traduci) || nomeLeggibile(campo);
}

/** Valore di un campo come testo (assente = vuoto, booleani tradotti). */
export function testoValore(valore: any, traduci: (chiave: string) => string): string {
  if (valore === null || valore === undefined || valore === '') { return ''; }
  if (typeof valore === 'boolean') { return traduci(valore ? 'APP.LABEL.Yes' : 'APP.LABEL.No'); }
  if (typeof valore === 'object') { return JSON.stringify(valore); }
  return String(valore);
}

/** Contenuto binario o file riportato al posto del contenuto (`ContenutoFileAudit`). */
export interface ContenutoFile {
  dimensione: number;
  algoritmo?: string;
  digest?: string;
}

/** Il valore è un file se è un oggetto con la dimensione numerica. */
export function contenutoFile(valore: any): ContenutoFile | null {
  return (!!valore && typeof valore === 'object' && !Array.isArray(valore) && typeof valore.dimensione === 'number') ? valore : null;
}

const UNITA_DIMENSIONE = ['byte', 'KB', 'MB', 'GB', 'TB'];

/** Dimensione leggibile in base 1000, con un decimale (`48,2 KB`). */
export function dimensioneLeggibile(byte: number, locale: string): string {
  let _valore = byte;
  let _unita = 0;
  while (_valore >= 1000 && _unita < UNITA_DIMENSIONE.length - 1) {
    _valore /= 1000;
    _unita++;
  }
  return `${formatNumber(_valore, locale, '1.0-1')} ${UNITA_DIMENSIONE[_unita]}`;
}

/** Digest abbreviato ai primi e agli ultimi 6 caratteri. */
export function digestBreve(digest: string): string {
  return digest.length > 13 ? `${digest.slice(0, 6)}…${digest.slice(-6)}` : digest;
}

/** Decodifica di un pezzo della query string, con il testo originale se la codifica non è valida. */
function decodificaQuery(testo: string): string {
  try {
    return decodeURIComponent(testo);
  } catch {
    return testo;
  }
}

/**
 * Parametri leggibili della query string, uno per elemento (`nome=valore`): nomi e valori si decodificano
 * separatamente, così un `&` o un `=` codificato in un valore non crea falsi parametri.
 */
export function parametriQuery(query: string | null | undefined): string[] {
  if (!query) { return []; }
  return query.split('&').filter(Boolean).map((parametro: string) => {
    const _uguale = parametro.indexOf('=');
    return _uguale < 0
      ? decodificaQuery(parametro)
      : `${decodificaQuery(parametro.slice(0, _uguale))}=${decodificaQuery(parametro.slice(_uguale + 1))}`;
  });
}

/** File contenuti nel body, con il percorso del campo (`documento.content`, `allegati[0].content`). */
export function fileNelPayload(payload: any, percorso: string = ''): { percorso: string; file: ContenutoFile }[] {
  const _file = contenutoFile(payload);
  if (_file) { return percorso ? [{ percorso, file: _file }] : []; }
  if (Array.isArray(payload)) {
    return payload.flatMap((v: any, i: number) => fileNelPayload(v, `${percorso}[${i}]`));
  }
  if (payload && typeof payload === 'object') {
    return Object.keys(payload).flatMap((k: string) => fileNelPayload(payload[k], percorso ? `${percorso}.${k}` : k));
  }
  return [];
}

/** Parametri della query come coppie, con i valori ripetuti uniti. */
export function righeParametri(parametri: Record<string, any> | null | undefined): { chiave: string; valore: string }[] {
  return Object.keys(parametri || {}).map((chiave: string) => {
    const _valore = (parametri as Record<string, any>)[chiave];
    return { chiave, valore: Array.isArray(_valore) ? _valore.join(', ') : String(_valore ?? '') };
  });
}
