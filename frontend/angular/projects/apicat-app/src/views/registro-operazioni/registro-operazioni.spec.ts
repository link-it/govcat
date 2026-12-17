import { describe, it, expect, beforeAll } from 'vitest';
import { registerLocaleData } from '@angular/common';
import localeIt from '@angular/common/locales/it';
import localeEnGb from '@angular/common/locales/en-GB';

import {
  altriDettagli, cambiStato, contenutoFile, digestBreve, dimensioneLeggibile, fileNelPayload, parametriQuery, contestoRisorsa, erroreDettaglio, filtroContesto, messaggiErrore, chiaveFamigliaMonitoraggio, chiaveRuolo, chiaveRuoloOrganizzazione, chiaveRuoloPdnd,
  analisiContenutiAttiva, chiaveValore, datiBatch, etichettaCampo, etichettaEntita, etichettaOperazione, etichettaTipoRisorsa, nomeLeggibile, righeParametri, tabAmbitiContesto, testoValore, etichettaOperazioneInvocataPdnd, isCodiceErrore, operazioniPdnd, periodoDefault,
  periodoQuery, registroNelMenuAmministrazione, registroRisorsaVisibile, configurazioneAutomaticaAttiva, righeQuoteApi, righeRateLimiting, testoErrore, titoloRiga, vedeOperazioniAltrui
} from './registro-operazioni';

describe('registro-operazioni', () => {
  beforeAll(() => {
    registerLocaleData(localeIt, 'it');
    registerLocaleData(localeEnGb, 'en-gb');
  });

  const ruoli = (r: Partial<Record<string, any>> = {}) => ({
    isGestore: () => !!r['gestore'],
    isCoordinatore: () => !!r['coordinatore'],
    isAmministratoreOrganizzazione: () => !!r['adminOrg'],
    hasMenuAmministrazione: () => !!r['menu'],
    verificacanPermessiMenuAmministrazione: () => ({ canRead: !!r['permesso'] })
  });

  it('should put the log in the administration menu for the gestore and for an enabled coordinatore', () => {
    expect(registroNelMenuAmministrazione(ruoli({ gestore: true }))).toBe(true);
    expect(registroNelMenuAmministrazione(ruoli({ coordinatore: true, menu: true, permesso: true }))).toBe(true);
    expect(registroNelMenuAmministrazione(ruoli({ coordinatore: true, menu: true }))).toBe(false);
    expect(registroNelMenuAmministrazione(ruoli({ adminOrg: true }))).toBe(false);
  });

  it('should tell who sees the operations of other users', () => {
    expect(vedeOperazioniAltrui(ruoli({ gestore: true }))).toBe(true);
    expect(vedeOperazioniAltrui(ruoli({ coordinatore: true }))).toBe(true);
    expect(vedeOperazioniAltrui(ruoli({ adminOrg: true }))).toBe(true);
    expect(vedeOperazioniAltrui(ruoli())).toBe(false);
  });

  it('should filter the log opened from a service, a subscription or an organization', () => {
    expect(filtroContesto('servizio', 's1')).toEqual({ id_servizio: 's1' });
    expect(filtroContesto('organizzazione', 'o1')).toEqual({ id_organizzazione: 'o1' });
    expect(filtroContesto(null, 's1')).toEqual({});
    expect(filtroContesto('adesione', null)).toEqual({});
  });

  it('should filter the log of a configuration object on its type and id', () => {
    expect(filtroContesto('dominio', 'd1')).toEqual({ tipo_risorsa: 'domini', id_risorsa: 'd1' });
    expect(filtroContesto('client', 'c1')).toEqual({ tipo_risorsa: 'client', id_risorsa: 'c1' });
    expect(filtroContesto('soggetto', 's1')).toEqual({ tipo_risorsa: 'soggetti', id_risorsa: 's1' });
    expect(filtroContesto('utente', 'u1')).toEqual({ tipo_risorsa: 'utenti', id_risorsa: 'u1' });
    expect(filtroContesto('gruppo', 'g1')).toEqual({ tipo_risorsa: 'gruppi', id_risorsa: 'g1' });
    expect(filtroContesto('classe_utente', 'cu1')).toEqual({ tipo_risorsa: 'classi-utente', id_risorsa: 'cu1' });
    expect(contestoRisorsa('gruppi')).toBe('gruppo');
    expect(contestoRisorsa('soggetti')).toBe('soggetto');
    expect(contestoRisorsa('servizi')).toBeNull();
  });

  it('should show the log of an object to who sees the other users operations and can open its section', () => {
    expect(registroRisorsaVisibile(ruoli({ gestore: true }), 'dominio')).toBe(true);
    expect(registroRisorsaVisibile(ruoli({ coordinatore: true, permesso: true }), 'client')).toBe(true);
    expect(registroRisorsaVisibile(ruoli({ coordinatore: true }), 'client')).toBe(false);
    expect(registroRisorsaVisibile(ruoli({ permesso: true }), 'utente')).toBe(false);
  });

  it('should build the translation keys of values and roles', () => {
    expect(chiaveValore('ambito', 'pdnd')).toBe('APP.AUDIT_OPS.AMBITO.pdnd');
    expect(chiaveValore('ambito', null)).toBe('');
    expect(chiaveRuolo('gestore')).toBe('APP.USERS.ROLES.gestore');
    expect(chiaveRuolo('utente_organizzazione')).toBe('APP.USERS.ROLES.utente_organizzazione');
    expect(chiaveRuolo(null)).toBe('');
    expect(chiaveRuoloOrganizzazione('operatore_api')).toBe('APP.ROLE.operatore_api');
    expect(chiaveRuoloPdnd('admin')).toBe('APP.USERS.RUOLO_PDND.admin');
  });

  it('should label the operation: translation, monitoring family or operationId', () => {
    const traduci = (k: string) => ({ 'APP.AUDIT_OPS.OPERAZIONE.updateApi': 'Modifica dell\'API', 'APP.AUDIT_OPS.MONITORAGGIO.RicercaTransazioni': 'Ricerca' } as any)[k] || k;
    expect(etichettaOperazione({ operazione: 'updateApi', ambito: 'catalogo' }, traduci)).toBe('Modifica dell\'API');
    expect(etichettaOperazione({ operazione: 'ambienteErogazioniSoggettoDiagnosticaListaTransazioniPost', ambito: 'monitoraggio' }, traduci)).toBe('Ricerca');
    expect(etichettaOperazione({ operazione: 'getAgreements', ambito: 'pdnd' }, traduci)).toBe('getAgreements');
    expect(chiaveFamigliaMonitoraggio('ambienteServiziIdServizioCertificatiScadutiGet')).toBe('APP.AUDIT_OPS.MONITORAGGIO.VerificaCertificati');
    expect(chiaveFamigliaMonitoraggio('altro')).toBe('');
  });

  it('should label the PDND operations, also those invoked by other operations', () => {
    const traduci = (k: string) => ({
      'APP.AUDIT_OPS.OPERAZIONE_PDND.getAgreementPurposes': 'Lettura delle finalità della richiesta di fruizione',
      'APP.AUDIT_OPS.AMBIENTE.collaudo': 'Collaudo'
    } as any)[k] || k;
    expect(etichettaOperazione({ operazione: 'getAgreementPurposes', ambito: 'pdnd' }, traduci)).toBe('Lettura delle finalità della richiesta di fruizione');
    expect(etichettaOperazioneInvocataPdnd('collaudo:getAgreementPurposes', traduci)).toBe('Lettura delle finalità della richiesta di fruizione (Collaudo)');
    expect(etichettaOperazioneInvocataPdnd('PRODUZIONE:getAgreements', traduci)).toBe('getAgreements (PRODUZIONE)');
    expect(etichettaOperazioneInvocataPdnd('getAgreements', traduci)).toBe('getAgreements');
  });

  it('should title the row with the operation and the name of the target', () => {
    const traduci = (k: string) => ({ 'APP.AUDIT_OPS.OPERAZIONE.createServizio': 'Creazione del servizio' } as any)[k] || k;
    expect(titoloRiga({ operazione: 'createServizio', ambito: 'catalogo', descrizione_risorsa: 'Servizio v1' }, traduci)).toBe('Creazione del servizio · Servizio v1');
    expect(titoloRiga({ operazione: 'createServizio', ambito: 'catalogo', tipo_risorsa: 'servizi', id_risorsa: 's1' }, traduci)).toBe('Creazione del servizio');
  });

  it('should label the type of the target without identifiers', () => {
    const traduci = (k: string) => ({ 'APP.AUDIT_OPS.TIPO_RISORSA.domini': 'Dominio' } as any)[k] || k;
    expect(etichettaTipoRisorsa('domini', traduci)).toBe('Dominio');
    expect(etichettaTipoRisorsa('nuovi', traduci)).toBe('nuovi');
    expect(etichettaTipoRisorsa(undefined, traduci)).toBe('');
  });

  it('should show the scope tabs only in the full log and in the log of an organization', () => {
    expect(tabAmbitiContesto(null)).toEqual(['', 'catalogo', 'pdnd', 'monitoraggio', 'configurazione_govway']);
    expect(tabAmbitiContesto('organizzazione')).toEqual(tabAmbitiContesto(null));
    for (const contesto of ['servizio', 'adesione', 'dominio', 'client', 'soggetto', 'utente', 'gruppo'] as const) {
      expect(tabAmbitiContesto(contesto)).toEqual([]);
    }
  });

  it('should hide the GovWay configuration tab without the automatic configuration', () => {
    expect(tabAmbitiContesto(null, false)).toEqual(['', 'catalogo', 'pdnd', 'monitoraggio']);
    expect(tabAmbitiContesto('organizzazione', false)).toEqual(['', 'catalogo', 'pdnd', 'monitoraggio']);
    expect(tabAmbitiContesto('servizio', false)).toEqual([]);
    expect(configurazioneAutomaticaAttiva({ adesione: { configurazione_automatica: [{ stato_iniziale: 'autorizzato_collaudo' }] } })).toBe(true);
    expect(configurazioneAutomaticaAttiva({ adesione: { configurazione_automatica: [] } })).toBe(false);
    expect(configurazioneAutomaticaAttiva({ adesione: {} })).toBe(false);
    expect(configurazioneAutomaticaAttiva(null)).toBe(false);
  });

  describe('contenuti', () => {
    const traduci = (k: string) => ({
      'APP.AUDIT_OPS.ENTITA.api': 'API', 'APP.LABEL.Yes': 'Sì', 'APP.LABEL.No': 'No'
    } as any)[k] || k;

    it('should read the analysis mode of the configuration', () => {
      expect(analisiContenutiAttiva({ audit: { analisi_contenuti: 'diff' } })).toBe(true);
      expect(analisiContenutiAttiva({ audit: { analisi_contenuti: 'payload' } })).toBe(true);
      expect(analisiContenutiAttiva({ audit: { analisi_contenuti: 'disabled' } })).toBe(false);
      expect(analisiContenutiAttiva({})).toBe(false);
      expect(analisiContenutiAttiva(null)).toBe(false);
    });

    it('should label entities and fields, falling back to the readable name', () => {
      expect(nomeLeggibile('descrizione_sintetica')).toBe('Descrizione sintetica');
      expect(nomeLeggibile('')).toBe('');
      expect(etichettaEntita('api', traduci)).toBe('API');
      expect(etichettaEntita('referente_servizio', traduci)).toBe('Referente servizio');
      expect(etichettaCampo('url_prefix_collaudo', traduci)).toBe('Url prefix collaudo');
    });

    it('should render values as text', () => {
      expect(testoValore(null, traduci)).toBe('');
      expect(testoValore('', traduci)).toBe('');
      expect(testoValore(true, traduci)).toBe('Sì');
      expect(testoValore(false, traduci)).toBe('No');
      expect(testoValore(0, traduci)).toBe('0');
      expect(testoValore({ a: 1 }, traduci)).toBe('{"a":1}');
    });

    it('should recognize a file by its numeric size', () => {
      const file = { dimensione: 48213, algoritmo: 'SHA-256', digest: 'ab' };
      expect(contenutoFile(file)).toBe(file);
      expect(contenutoFile({ dimensione: 10 })).toEqual({ dimensione: 10 });
      for (const v of [null, 'testo', 12, [], { dimensione: '10' }, { sha256: 'ab' }]) {
        expect(contenutoFile(v)).toBeNull();
      }
    });

    it('should show the size of a file in the language of the interface', () => {
      expect(dimensioneLeggibile(48213, 'it')).toBe('48,2 KB');
      expect(dimensioneLeggibile(48213, 'en-gb')).toBe('48.2 KB');
      expect(dimensioneLeggibile(512, 'it')).toBe('512 byte');
      expect(dimensioneLeggibile(2000000, 'it')).toBe('2 MB');
    });

    it('should shorten a digest to its first and last 6 characters, whatever its length', () => {
      const sha256 = '9f3c5e' + '0'.repeat(52) + 'abe1a0';
      expect(digestBreve(sha256)).toBe('9f3c5e…abe1a0');
      expect(digestBreve('1a2b3c' + 'f'.repeat(116) + 'dd9f0e')).toBe('1a2b3c…dd9f0e');
      expect(digestBreve('abc')).toBe('abc');
    });

    it('should decode the query string one parameter at a time', () => {
      expect(parametriQuery('data_da=2026-12-01T00%3A00%3A00Z&esito=ko&page=0'))
        .toEqual(['data_da=2026-12-01T00:00:00Z', 'esito=ko', 'page=0']);
      expect(parametriQuery('stato=a&stato=b&vuoto=&solo')).toEqual(['stato=a', 'stato=b', 'vuoto=', 'solo']);
      expect(parametriQuery('q=a%26b%3Dc&secret=******')).toEqual(['q=a&b=c', 'secret=******']);
      expect(parametriQuery('nome=50%&q=caf%C3%A8')).toEqual(['nome=50%', 'q=cafè']);
      expect(parametriQuery(undefined)).toEqual([]);
      expect(parametriQuery('')).toEqual([]);
    });

    it('should find the files in the body with the path of the field', () => {
      const file = { dimensione: 2048, algoritmo: 'SHA-256', digest: 'ab12' };
      expect(fileNelPayload({ nome: 'x', documento: { filename: 'spec.yaml', content: file }, allegati: [{ content: file }] })).toEqual([
        { percorso: 'documento.content', file }, { percorso: 'allegati[0].content', file }
      ]);
      expect(fileNelPayload(file)).toEqual([]);
      expect(fileNelPayload('testo')).toEqual([]);
    });

    it('should list the query parameters', () => {
      expect(righeParametri({ check_only: 'false', tipo: ['a', 'b'] })).toEqual([
        { chiave: 'check_only', valore: 'false' }, { chiave: 'tipo', valore: 'a, b' }
      ]);
      expect(righeParametri(undefined)).toEqual([]);
    });
  });

  const interpola = (testo: string, params?: Record<string, any>) =>
    testo.replace(/\{\{\s*(\w+)\s*\}\}/g, (m, k) => (params && params[k] != null) ? String(params[k]) : m);
  const traduzioni: Record<string, string> = {
    'APP.MESSAGE.ERROR.DOM.400.SOGGETTO.IN.USO': 'Impossibile togliere il soggetto [{{nomeSoggetto}}]: usato da {{numeroApi}} API',
    'APP.MESSAGE.ERROR.VAL.400.REQUIRED': 'Campo obbligatorio [{{campo}}] mancante',
    'APP.MESSAGE.ERROR.SYS.500.DEFAULT': 'Errore interno del sistema (identificativo: {{idErrore}})',
    'APP.MESSAGE.ERROR.AUT.403': 'Non autorizzato',
    'APP.MESSAGE.ERROR.VAL.422.DEFAULT': 'Richiesta non valida semanticamente',
    'APP.AUDIT_OPS.ERRORE_HTTP.500': 'Errore interno del server',
    'APP.AUDIT_OPS.ERRORE_HTTP.Default': 'Operazione non riuscita'
  };
  const traduci = (k: string, params?: Record<string, any>) => traduzioni[k] ? interpola(traduzioni[k], params) : k;

  it('should translate the error codes with the parameters of the response', () => {
    expect(isCodiceErrore('VAL.422.PROFILO.GOVWAY')).toBe(true);
    expect(isCodiceErrore('AUT.403')).toBe(true);
    expect(isCodiceErrore('NullPointerException')).toBe(false);
    expect(testoErrore('AUT.403', traduci)).toBe('Non autorizzato');
    expect(testoErrore('DOM.400.SOGGETTO.IN.USO', traduci, 400, { nomeSoggetto: 'ENTE_B', numeroApi: '2' }))
      .toBe('Impossibile togliere il soggetto [ENTE_B]: usato da 2 API');
    expect(testoErrore('VAL.422.PROFILO.NUOVO', traduci, 422)).toBe('Richiesta non valida semanticamente');
    expect(testoErrore('SYS.500', traduci, 500, { idErrore: '8f0c' })).toBe('Errore interno del sistema (identificativo: 8f0c)');
  });

  it('should show the missing parameters as an ellipsis and the untranslated codes as they are', () => {
    expect(testoErrore('DOM.400.SOGGETTO.IN.USO', traduci)).toBe('Impossibile togliere il soggetto …: usato da … API');
    expect(testoErrore('ClientApiException', traduci, 500)).toBe('ClientApiException');
    expect(testoErrore('XYZ.418.ALTRO', traduci, 418)).toBe('XYZ.418.ALTRO');
    expect(testoErrore(null, traduci, 500)).toBe('Errore interno del server');
    expect(testoErrore(null, traduci, 418)).toBe('Operazione non riuscita');
    expect(testoErrore(null, traduci, null)).toBe('');
  });

  it('should read the error of the response from the detail', () => {
    expect(erroreDettaglio({ errore: { id_errore: 'e1', errori: [{ params: { a: 1 } }] } })).toEqual({ idErrore: 'e1', voci: [{ params: { a: 1 } }] });
    expect(erroreDettaglio({ errore: { id_errore: 'e1' } })).toEqual({ idErrore: 'e1', voci: [] });
    expect(erroreDettaglio(null)).toEqual({ idErrore: null, voci: [] });
  });

  it('should give one message per error of the response, with the field', () => {
    const ko = (dettaglio: any, codice = 'VAL.400.REQUIRED', stato = 400) => ({ esito: 'ko', codice_errore: codice, stato_http: stato, dettaglio });
    expect(messaggiErrore(ko({ errore: { errori: [
      { params: { campo: 'nome' }, campi: [{ nome_campo: 'nome' }] },
      { params: { campo: 'visibilita' }, campi: [{ nome_campo: 'visibilita' }] }
    ] } }), traduci)).toEqual([
      { testo: 'Campo obbligatorio [nome] mancante', campi: 'nome' },
      { testo: 'Campo obbligatorio [visibilita] mancante', campi: 'visibilita' }
    ]);
    expect(messaggiErrore(ko({ errore: { id_errore: '8f0c' } }, 'SYS.500', 500), traduci))
      .toEqual([{ testo: 'Errore interno del sistema (identificativo: 8f0c)', campi: '' }]);
    expect(messaggiErrore(ko(null, 'MethodArgumentNotValidException'), traduci)).toEqual([{ testo: 'MethodArgumentNotValidException', campi: '' }]);
    expect(messaggiErrore({ esito: 'ok', stato_http: 200 }, traduci)).toEqual([]);
  });

  it('should propose the last days and send whole days to the backend', () => {
    const adesso = new Date(2026, 11, 2, 15, 30);
    const p = periodoDefault(adesso, 7);
    expect(p.data_da).toEqual(new Date(2026, 10, 25, 0, 0, 0, 0));
    expect(p.data_a).toBe(adesso);
    const q = periodoQuery(new Date(2026, 10, 25, 10), new Date(2026, 11, 2, 10));
    expect(q.data_da).toBe(new Date(2026, 10, 25, 0, 0, 0, 0).toISOString());
    expect(q.data_a).toBe(new Date(2026, 11, 2, 23, 59, 59, 999).toISOString());
    expect(periodoQuery(null, undefined)).toEqual({});
  });

  describe('dettaglio', () => {
    it('should read status changes and PDND operations', () => {
      const d = { cambi_stato: [{ id: 's1', stato_precedente: 'bozza', stato: 'archiviato' }], operazioni_pdnd: ['collaudo:getEService'] };
      expect(cambiStato(d)).toEqual(d.cambi_stato);
      expect(operazioniPdnd(d)).toEqual(['collaudo:getEService']);
      expect(cambiStato(null)).toEqual([]);
      expect(operazioniPdnd({ operazioni_pdnd: 'x' })).toEqual([]);
    });

    it('should compare the rate limiting of the subscription before and after', () => {
      const d = { rate_limiting: { ambiente: 'COLLAUDO',
        prima: [{ id_api: 'a1', periodo: 'giornaliero', quota: 10 }],
        dopo: [{ id_api: 'a1', periodo: 'giornaliero', quota: 20 }, { id_api: 'a2', periodo: 'orario', quota: 5 }] } };
      expect(righeRateLimiting(d)).toEqual([
        { chiave: 'a1 · giornaliero', prima: 10, dopo: 20 },
        { chiave: 'a2 · orario', prima: null, dopo: 5 }
      ]);
      expect(righeRateLimiting({})).toEqual([]);
    });

    it('should compare the API quotas before and after', () => {
      const d = { quote_api: { id_api: 'a1',
        prima: { totale: { 'COLLAUDO/GIORNALIERO': 100 }, fruitore: {} },
        dopo: { totale: { 'COLLAUDO/GIORNALIERO': 200 }, fruitore: { 'COLLAUDO/GIORNALIERO': 50 } } } };
      expect(righeQuoteApi(d)).toEqual([
        { chiave: 'COLLAUDO/GIORNALIERO', totalePrima: 100, totaleDopo: 200, fruitorePrima: null, fruitoreDopo: 50 }
      ]);
      expect(righeQuoteApi(null)).toEqual([]);
    });

    it('should list the batch data and keep the unknown keys as JSON', () => {
      const d = { stato_precedente: 'richiesto_collaudo', stato: 'autorizzato_collaudo', stato_configurazione: 'OK', tentativo: 1, messaggio: null, extra: { a: 1 } };
      expect(datiBatch(d).map((b) => b.chiave)).toEqual(['stato_precedente', 'stato', 'stato_configurazione', 'tentativo']);
      expect(altriDettagli(d, true)).toEqual({ extra: { a: 1 } });
      expect(altriDettagli({ cambi_stato: [] }, false)).toBeNull();
      expect(altriDettagli({ errore: { id_errore: 'e1' } }, false)).toBeNull();
      expect(altriDettagli({ stato: 'x' }, false)).toEqual({ stato: 'x' });
      expect(altriDettagli(null, false)).toBeNull();
    });
  });
});
