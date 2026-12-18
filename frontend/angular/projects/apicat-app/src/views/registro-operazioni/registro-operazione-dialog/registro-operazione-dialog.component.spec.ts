import { describe, it, expect, vi, beforeAll, beforeEach, afterEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeIt from '@angular/common/locales/it';
import { provideRouter } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';
import { of, throwError } from 'rxjs';

import { RegistroOperazioneDialogComponent } from './registro-operazione-dialog.component';
import { AuthenticationService } from '@app/services/authentication.service';
import { OpenAPIService } from '@app/services/openAPI.service';
import { Tools } from '@linkit/components';

describe('RegistroOperazioneDialogComponent', () => {
  let hide: any;
  let auth: any;
  let api: any;
  const configurazione = Tools.Configurazione;

  beforeAll(() => {
    // jsdom non ha ResizeObserver, usato dalle regioni scorrevoli
    (globalThis as any).ResizeObserver ??= class { observe() {} disconnect() {} };
    registerLocaleData(localeIt, 'it');
  });

  const base = {
    id_operazione: 'o1', data: '2026-12-02T10:00:00Z', origine: 'utente', ambito: 'catalogo', tipo_operazione: 'scrittura',
    operazione: 'updateStatoAdesione', esito: 'ok', stato_http: 200, principal: 'mario', ruolo: 'gestore',
    ruolo_organizzazione: 'operatore_api', nome_organizzazione: 'Ente', ruoli_risorsa: ['gestore', 'richiedente'],
    descrizione_risorsa: 'Servizio v1', tipo_risorsa: 'adesioni', id_risorsa: 'a1', id_servizio: 's1', id_adesione: 'a1',
    modalita_autenticazione: 'HEADER'
  };

  /** Rotte dei pulsanti verso le pagine collegate. */
  const rotte = (el: HTMLElement, component: RegistroOperazioneDialogComponent) => {
    const link = Array.from(el.querySelectorAll('section[aria-labelledby="ro-risorsa"] a[target="_blank"]'));
    expect(link.length).toBe(component._collegamenti.length);
    return link.map((a) => a.getAttribute('href'));
  };

  const crea = (item: any, filtroContesto: Record<string, string> = {}) => {
    const fixture = TestBed.createComponent(RegistroOperazioneDialogComponent);
    fixture.componentInstance.item = item;
    fixture.componentInstance.filtroContesto = filtroContesto;
    fixture.detectChanges();
    return { fixture, component: fixture.componentInstance, el: fixture.nativeElement as HTMLElement };
  };

  beforeEach(async () => {
    hide = vi.fn();
    api = { getDetails: vi.fn() };
    auth = { isGestore: vi.fn().mockReturnValue(true), verificacanPermessiMenuAmministrazione: vi.fn().mockReturnValue({ canRead: false }) };
    await TestBed.configureTestingModule({
      imports: [RegistroOperazioneDialogComponent, TranslateModule.forRoot()],
      providers: [provideRouter([]), { provide: BsModalRef, useValue: { hide } }, { provide: AuthenticationService, useValue: auth },
        { provide: OpenAPIService, useValue: api }]
    }).compileComponents();
    const translate = TestBed.inject(TranslateService);
    translate.setTranslation('it', {
      APP: {
        AUDIT_OPS: {
          OPERAZIONE: { updateStatoAdesione: 'Cambio di stato dell\'adesione' },
          OPERAZIONE_PDND: { getAgreementPurposes: 'Lettura delle finalità della richiesta di fruizione' },
          AMBIENTE: { collaudo: 'Collaudo' },
          RUOLO_RISORSA: { gestore: 'Gestore', richiedente: 'Richiedente' },
          ESITO: { ok: 'Riuscita', ko: 'Fallita' },
          ERRORE_HTTP: { '500': 'Errore interno del server' },
          MODALITA_AUTENTICAZIONE: { HEADER: 'Header HTTP', BATCH: 'Batch' },
          AZIONE: { modifica: 'Modifica', creazione: 'Creazione' },
          ENTITA: { api: 'API' },
          TIPO_RISORSA: { adesioni: 'Adesione' }
        },
        LABEL: { Yes: 'Sì', No: 'No' },
        USERS: { ROLES: { gestore: 'Gestore' } },
        ROLE: { operatore_api: 'Operatore API' },
        WORKFLOW: { STATUS: { bozza: 'Bozza', archiviato: 'Archiviato', richiesto_collaudo: 'Richiesto in collaudo' } },
        MESSAGE: { ERROR: {
          AUT: { '403': 'Non autorizzato' },
          DOM: { '400': { SOGGETTO: { IN: { USO: 'Soggetto [{{nomeSoggetto}}] in uso nel dominio {{dominio}}' } } } },
          VAL: { '400': { REQUIRED: 'Campo obbligatorio [{{campo}}] mancante' } },
          SYS: { '500': { DEFAULT: 'Errore interno (identificativo: {{idErrore}})' } },
          AUD: { '404': 'Operazione [{{idOperazione}}] non trovata nel registro' }
        } }
      }
    });
    translate.use('it');
  });

  afterEach(() => {
    Tools.Configurazione = configurazione;
  });

  it('should show the key data as chips labelled by their field', () => {
    const { el } = crea({ ...base, ambiente: 'collaudo' });
    const chips = Array.from(el.querySelectorAll('.ro-chips .ro-chip')).map((c) => (c.textContent || '').replace(/\s+/g, ' ').trim());
    expect(chips.length).toBe(4);
    expect(chips[0]).toContain('Riuscita');
    expect(chips[3]).toContain('Collaudo');
    expect(el.querySelectorAll('.ro-chips .ro-chip .visually-hidden').length).toBe(4);
  });

  it('should show the authentication in a closed section of the user', () => {
    const { el } = crea({ ...base, token_client: 'c1' });
    const come = el.querySelector('section[aria-labelledby="ro-chi"] details#ro-come') as HTMLDetailsElement;
    expect(come.open).toBe(false);
    expect(come.querySelector('.ro-anteprima')?.textContent).toBe('Header HTTP');
    expect(Array.from(come.querySelectorAll('dt')).map((dt) => dt.textContent)).toEqual([
      'APP.AUDIT_OPS.FIELD.modalita_autenticazione', 'APP.AUDIT_OPS.FIELD.token_client'
    ]);
    expect(el.querySelectorAll('#ro-come').length).toBe(1);
    expect(crea({ ...base, modalita_autenticazione: undefined }).el.querySelector('#ro-come')).toBeNull();
  });

  it('should keep the request in a closed section, without repeating the preview', () => {
    const { component, el } = crea({ ...base, metodo_http: 'POST', path: '/api/v1/adesioni/a1/stato', durata: 87 });
    const sezioni = Array.from(el.querySelectorAll('#ro-tecnici ~ details')).map((d) => d.id);
    expect(sezioni).toEqual(['ro-richiesta']);
    expect(el.querySelectorAll('#ro-tecnici ~ details[open]').length).toBe(0);
    expect(component._anteprimaRichiesta).toBe('POST · HTTP 200 · 87 ms');
    expect(el.querySelector('#ro-richiesta .ro-metodo')?.textContent).toBe('POST');
    const campi = Array.from(el.querySelectorAll('#ro-richiesta dt')).map((dt) => dt.textContent);
    expect(campi).toEqual(['APP.AUDIT_OPS.LABEL.Operazione', 'APP.AUDIT_OPS.LABEL.Ambito', 'APP.AUDIT_OPS.LABEL.TipoOperazione',
      'APP.AUDIT_OPS.FIELD.stato_http', 'APP.AUDIT_OPS.FIELD.durata']);
  });

  it('should show the decoded query parameters, copying the original query string', () => {
    const query = 'data_da=2026-12-01T00%3A00%3A00Z&esito=ko';
    const { component, el } = crea({ ...base, metodo_http: 'GET', path: '/monitor/v1/lista-transazioni', query });
    const righe = Array.from(el.querySelectorAll('#ro-query span')).map((s) => s.textContent);
    expect(righe).toEqual(['data_da=2026-12-01T00:00:00Z', 'esito=ko']);
    expect(el.querySelector('.ro-etichetta-query')?.textContent).toBe('APP.AUDIT_OPS.FIELD.query');
    const copia = vi.spyOn(component, 'copia').mockImplementation(() => {});
    (el.querySelector('.ro-riquadro-query .ro-copia') as HTMLButtonElement).click();
    expect(copia).toHaveBeenCalledWith(query);
  });

  it('should not show the query parameters when the request has none', () => {
    expect(crea({ ...base, metodo_http: 'GET', path: '/api/v1/servizi' }).el.querySelector('#ro-query')).toBeNull();
  });

  it('should label the type of the target', () => {
    const { el } = crea(base);
    expect(el.querySelector('.ro-chip-tipo')?.textContent).toContain('Adesione');
  });

  describe('contenuti', () => {
    const diff = {
      modalita: 'diff',
      modifiche: [
        { entita: 'api', id: 'x1', descrizione: 'PetStore v2', azione: 'modifica', campi: [
          { campo: 'descrizione_sintetica', prima: 'a', dopo: 'b' },
          { campo: 'gruppi', aggiunti: ['Sanità'], rimossi: ['Tributi'] },
          { campo: 'abilitato', prima: false, dopo: true }
        ] },
        { entita: 'stato_servizio', id: '812', azione: 'creazione', campi: [{ campo: 'stato', dopo: 'bozza' }] }
      ],
      troncato: true
    };

    const attiva = (modalita: string = 'diff') => { Tools.Configurazione = { audit: { analisi_contenuti: modalita } } as any; };

    it('should not read the contents when the analysis is disabled', () => {
      attiva('disabled');
      const { el } = crea(base);
      expect(api.getDetails).not.toHaveBeenCalled();
      expect(el.querySelector('#ro-contenuti')).toBeNull();
      Tools.Configurazione = {} as any;
      crea(base);
      expect(api.getDetails).not.toHaveBeenCalled();
    });

    it('should not show nor read the contents of a read operation', () => {
      attiva();
      const { el } = crea({ ...base, tipo_operazione: 'lettura' });
      expect(api.getDetails).not.toHaveBeenCalled();
      expect(el.querySelector('section[aria-labelledby="ro-contenuti"]')).toBeNull();
    });

    it('should show the changes of each entity', () => {
      attiva();
      api.getDetails.mockReturnValue(of({ ...base, contenuti: diff }));
      const { component, fixture, el } = crea(base);
      fixture.detectChanges();
      expect(api.getDetails).toHaveBeenCalledWith('audit', 'o1');
      const sezione = el.querySelector('#ro-contenuti-operazione') as HTMLDetailsElement;
      expect(sezione.open).toBe(false);
      expect(sezione.querySelector(':scope > summary')?.textContent).toContain('APP.AUDIT_OPS.CONTENUTI.diff');
      const schede = el.querySelectorAll('details.ro-annidato') as NodeListOf<HTMLDetailsElement>;
      expect(schede.length).toBe(2);
      expect(Array.from(schede).some((d) => d.open)).toBe(false);
      expect(Array.from(schede[0].querySelectorAll('.ro-modifica-testata > *')).map((e) => e.textContent?.trim())).toEqual(['Modifica', 'API', 'PetStore v2']);
      expect(schede[1].querySelector('.ro-modifica-testata code')?.textContent).toBe('812');
      const campi = component._modifiche()[0].campi;
      expect(campi[0]).toEqual({ etichetta: 'Descrizione sintetica', prima: 'a', dopo: 'b', filePrima: null, fileDopo: null, aggiunti: [], rimossi: [], collezione: false, nonVisualizzabile: false });
      expect(campi[1]).toEqual(expect.objectContaining({ aggiunti: ['Sanità'], rimossi: ['Tributi'], collezione: true }));
      expect(campi[2]).toEqual(expect.objectContaining({ prima: 'No', dopo: 'Sì' }));
      expect(schede[0].querySelectorAll('.ro-chip-aggiunto').length).toBe(1);
      expect(schede[1].querySelectorAll('thead th').length).toBe(2);
      expect(el.querySelector('section[aria-labelledby="ro-contenuti"] .alert-warning')?.textContent).toContain('APP.AUDIT_OPS.CONTENUTI.ModificheTroncate');
    });

    it('should keep the line breaks of the values', () => {
      attiva();
      const risorse = 'openapi: 3.0.0\ninfo:\n  title: PetStore';
      api.getDetails.mockReturnValue(of({ ...base, contenuti: { modalita: 'diff', modifiche: [
        { entita: 'api', id: 'x1', azione: 'modifica', campi: [{ campo: 'descrizione', prima: 'a', dopo: risorse }] }
      ] } }));
      const { fixture, el } = crea(base);
      fixture.detectChanges();
      const valori = el.querySelectorAll('details.ro-annidato td .ro-valore');
      expect(valori.length).toBe(2);
      expect(valori[1].textContent).toBe(risorse);
    });

    it('should explain the changes that cannot be shown', () => {
      attiva();
      api.getDetails.mockReturnValue(of({ ...base, contenuti: { modalita: 'diff', modifiche: [
        { entita: 'estensione_client', id: 'e1', azione: 'modifica', campi: [
          { campo: 'valore', prima: '******', dopo: '******' },
          { campo: 'nome', prima: 'a', dopo: 'b' }
        ] }
      ] } }));
      const { component, fixture, el } = crea(base);
      fixture.detectChanges();
      expect(component._modifiche()[0].campi.map((c) => c.nonVisualizzabile)).toEqual([true, false]);
      const righe = el.querySelectorAll('details.ro-annidato tbody tr');
      const celle = righe[0].querySelectorAll('td');
      expect(celle.length).toBe(1);
      expect(celle[0].getAttribute('colspan')).toBe('2');
      expect(celle[0].querySelector('.ro-valore')?.textContent).toBe('******');
      expect(celle[0].querySelector('.ro-non-visualizzabile')?.textContent).toContain('APP.AUDIT_OPS.CONTENUTI.NonVisualizzabile');
      expect(righe[1].querySelectorAll('td').length).toBe(2);
      expect(el.querySelectorAll('.ro-non-visualizzabile').length).toBe(1);
    });

    it('should show the files of a change with size, algorithm and shortened digest', () => {
      attiva();
      const digest = '9f3c5e' + '0'.repeat(52) + 'abe1a0';
      api.getDetails.mockReturnValue(of({ ...base, contenuti: { modalita: 'diff', modifiche: [
        { entita: 'documento', id: 'd1', azione: 'modifica', campi: [
          { campo: 'raw_data', prima: { dimensione: 100, algoritmo: 'SHA3-512', digest: '1a2b3c' + 'f'.repeat(116) + 'dd9f0e' }, dopo: { dimensione: 48213, algoritmo: 'SHA-256', digest } },
          { campo: 'immagine', dopo: { dimensione: 512 } }
        ] }
      ] } }));
      const { component, fixture, el } = crea(base);
      fixture.detectChanges();
      const righe = el.querySelectorAll('details.ro-annidato tbody tr');
      const celle = righe[0].querySelectorAll('td');
      const testo = (e: Element | null) => (e?.textContent || '').replace(/\s+/g, ' ').trim();
      expect(testo(celle[0].querySelector('.ro-file'))).toContain('100 byte · SHA3-512 1a2b3c…dd9f0e');
      expect(testo(celle[1].querySelector('.ro-file'))).toContain('48,2 KB · SHA-256 9f3c5e…abe1a0');
      expect(celle[1].querySelector('.ro-copia')?.getAttribute('aria-label')).toBe('APP.AUDIT_OPS.CONTENUTI.DIGEST_COPIA');
      const copia = vi.spyOn(component, 'copia').mockImplementation(() => {});
      (celle[1].querySelector('.ro-copia') as HTMLButtonElement).click();
      expect(copia).toHaveBeenCalledWith(digest);
      expect(testo(righe[1].querySelector('.ro-file'))).toBe('512 byte');
      expect(righe[1].querySelector('.ro-digest')).toBeNull();
    });

    it('should show the files of the body, or the body itself when it is a file', () => {
      attiva('payload');
      const file = { dimensione: 2048, algoritmo: 'SHA-256', digest: 'ab12' };
      api.getDetails.mockReturnValue(of({ contenuti: { modalita: 'payload', payload: { documento: { filename: 'spec.yaml', content: file } } } }));
      let { fixture, el } = crea(base);
      fixture.detectChanges();
      expect(el.querySelector('#ro-payload pre')?.textContent).toContain('"filename": "spec.yaml"');
      expect(el.querySelector('#ro-file-payload dt')?.textContent).toBe('documento.content');
      expect(el.querySelector('#ro-file-payload .ro-file')?.textContent).toContain('2 KB');
      expect(el.querySelector('#ro-file-payload .ro-digest code')?.textContent).toBe('ab12');

      api.getDetails.mockReturnValue(of({ contenuti: { modalita: 'payload', payload: file } }));
      ({ fixture, el } = crea(base));
      fixture.detectChanges();
      expect(el.querySelector('#ro-payload pre')).toBeNull();
      expect(el.querySelector('#ro-payload .ro-file')?.textContent).toContain('SHA-256');
    });

    it('should show parameters and body of the request', () => {
      attiva('payload');
      api.getDetails.mockReturnValue(of({ contenuti: { modalita: 'payload', parametri: { check_only: 'false', tipo: ['a', 'b'] }, payload: { stato: 'pubblicato' } } }));
      const { component, fixture, el } = crea(base);
      fixture.detectChanges();
      expect(component._parametri()).toEqual([{ chiave: 'check_only', valore: 'false' }, { chiave: 'tipo', valore: 'a, b' }]);
      expect(el.querySelector('#ro-contenuti-operazione > summary')?.textContent).toContain('APP.AUDIT_OPS.CONTENUTI.payload');
      expect((el.querySelector('#ro-parametri') as HTMLDetailsElement).open).toBe(false);
      expect((el.querySelector('#ro-payload') as HTMLDetailsElement).open).toBe(false);
      expect(el.querySelector('#ro-payload pre')?.textContent).toContain('"stato": "pubblicato"');
    });

    it('should say when nothing was recorded, without a section to open', () => {
      attiva();
      for (const risposta of [{ ...base }, { contenuti: { modalita: 'payload' } }, { contenuti: { modalita: 'diff', modifiche: [] } }]) {
        api.getDetails.mockReturnValue(of(risposta));
        const { fixture, el } = crea(base);
        fixture.detectChanges();
        expect(el.querySelector('section[aria-labelledby="ro-contenuti"]')?.textContent).toContain('APP.AUDIT_OPS.CONTENUTI.Nessuno');
        expect(el.querySelector('#ro-contenuti-operazione')).toBeNull();
      }
    });

    it('should show the error when the operation is no longer in the log', () => {
      attiva();
      api.getDetails.mockReturnValue(throwError(() => ({ status: 404, error: { detail: 'AUD.404', errori: [{ params: { idOperazione: 'o1' } }] } })));
      const { fixture, el } = crea(base);
      fixture.detectChanges();
      expect(el.querySelector('.ro-errore-contenuti')?.textContent).toContain('Operazione [o1] non trovata nel registro');
    });
  });

  it('should show the identifier of the target and copy it', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    const id = 'a50f9fd5-355c-42da-b982-d8fb6daf5432';
    const { component, el } = crea({ ...base, id_risorsa: id });
    expect(el.querySelector('.ro-riquadro #ro-id-risorsa')?.textContent).toBe(id);
    component.copia(id);
    await Promise.resolve();
    expect(writeText).toHaveBeenCalledWith(id);
    expect(component._copiato).toBe(id);
  });

  it('should show the initials of the user and the gear for the batch', () => {
    expect(crea({ ...base, principal: 'lorenzo.gestore' }).component._iniziali).toBe('LG');
    expect(crea({ ...base, ruolo_pdnd: 'nessuno' }).component._ruoloPdnd).toBe('');
    const batch = crea({ ...base, origine: 'batch', principal: 'mario' }).el;
    expect(batch.querySelector('.ro-avatar-batch')).not.toBeNull();
  });

  it('should label the operations invoked on the PDND', () => {
    const { component } = crea({ ...base, dettaglio: { operazioni_pdnd: ['collaudo:getAgreementPurposes', 'collaudo:altra'] } });
    expect(component._operazioniPdnd).toEqual(['Lettura delle finalità della richiesta di fruizione (Collaudo)', 'altra (Collaudo)']);
  });

  it('should not list the PDND operation when it is the operation of the row', () => {
    const { component } = crea({ ...base, ambito: 'pdnd', operazione: 'getAgreementPurposes', ambiente: 'collaudo',
      dettaglio: { operazioni_pdnd: ['collaudo:getAgreementPurposes'] } });
    expect(component._operazioniPdnd).toEqual([]);
    expect(component._haDettaglio).toBe(false);
  });

  it('should show who did what on which resource', () => {
    const { component, el } = crea(base);
    expect(component._operazione).toBe('Cambio di stato dell\'adesione');
    expect(component._ruolo).toBe('Gestore');
    expect(component._ruoloOrganizzazione).toBe('Operatore API');
    expect(component._ruoliRisorsa).toEqual(['Gestore', 'Richiedente']);
    const testo = el.textContent || '';
    expect(testo).toContain('Cambio di stato dell\'adesione');
    expect(testo).toContain('Servizio v1');
    expect(rotte(el, component)).toEqual(['/servizi/s1', '/adesioni/a1']);
  });

  it('should show the status changes of the operation', () => {
    const { component, el } = crea({ ...base, dettaglio: { cambi_stato: [{ id: 'a1', stato_precedente: 'bozza', stato: 'richiesto_collaudo' }] } });
    expect(component._haDettaglio).toBe(true);
    expect(el.querySelector('.ro-stati .ro-stato')?.textContent).toContain('Bozza');
    expect(el.querySelector('.ro-stati .ro-stato-nuovo')?.textContent).toContain('Richiesto in collaudo');
  });

  it('should show the quotas before and after in a table', () => {
    const { el } = crea({ ...base, dettaglio: {
      rate_limiting: { ambiente: 'COLLAUDO', prima: [{ id_api: 'x', periodo: 'giornaliero', quota: 1 }], dopo: [{ id_api: 'x', periodo: 'giornaliero', quota: 2 }] },
      quote_api: { prima: { totale: { 'COLLAUDO/ORARIO': 5 } }, dopo: { totale: { 'COLLAUDO/ORARIO': 6 } } }
    } });
    const tabelle = el.querySelectorAll('table.ro-tabella');
    expect(tabelle.length).toBe(2);
    expect(tabelle[0].querySelector('tbody td.ro-prima')?.textContent).toBe('1');
    expect(tabelle[0].querySelector('tbody td.ro-dopo')?.textContent).toBe('2');
    expect(tabelle[1].textContent).toContain('COLLAUDO/ORARIO');
  });

  it('should show the batch data and the unknown keys as JSON', () => {
    const { component, el } = crea({ ...base, origine: 'batch', operazione: 'configurazioneAutomaticaAdesione',
      dettaglio: { stato_precedente: 'bozza', stato: 'archiviato', tentativo: 2, nuovo: { a: 1 } } });
    expect(component._batch.map((b) => b.chiave)).toEqual(['stato_precedente', 'stato', 'tentativo']);
    expect(component._valoreBatch('stato', 'archiviato')).toBe('Archiviato');
    expect(el.querySelector('pre.ro-json')?.textContent).toContain('"nuovo"');
  });

  it('should translate the error with the parameters of the response', () => {
    const inUso = crea({ ...base, esito: 'ko', stato_http: 400, codice_errore: 'DOM.400.SOGGETTO.IN.USO',
      dettaglio: { errore: { errori: [{ params: { nomeSoggetto: 'ENTE_B', dominio: 'Dominio' } }] } } });
    expect(inUso.component._errori).toEqual([{ testo: 'Soggetto [ENTE_B] in uso nel dominio Dominio', campi: '' }]);
    expect(inUso.el.textContent).toContain('DOM.400.SOGGETTO.IN.USO');
    expect(inUso.el.querySelector('pre.ro-json')).toBeNull();
    expect(crea({ ...base, esito: 'ko', stato_http: 400, codice_errore: 'DOM.400.SOGGETTO.IN.USO' }).component._errori[0].testo)
      .toBe('Soggetto … in uso nel dominio …');
    expect(crea(base).component._errori).toEqual([]);
  });

  it('should list one error per invalid field', () => {
    const { el } = crea({ ...base, esito: 'ko', stato_http: 400, codice_errore: 'VAL.400.REQUIRED', dettaglio: { errore: { errori: [
      { params: { campo: 'nome' }, campi: [{ nome_campo: 'nome' }] },
      { params: { campo: 'visibilita' }, campi: [{ nome_campo: 'visibilita' }] }
    ] } } });
    const voci = Array.from(el.querySelectorAll('#ro-errore li')).map((li) => (li.textContent || '').replace(/\s+/g, ' ').trim());
    expect(voci).toEqual(['nome: Campo obbligatorio [nome] mancante', 'visibilita: Campo obbligatorio [visibilita] mancante']);
  });

  it('should show the internal error identifier and copy it', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    const { component, el } = crea({ ...base, esito: 'ko', stato_http: 500, codice_errore: 'SYS.500', dettaglio: { errore: { id_errore: '8f0c' } } });
    expect(component._errori[0].testo).toBe('Errore interno (identificativo: 8f0c)');
    expect(el.querySelector('#ro-id-errore')?.textContent).toBe('8f0c');
    component.copia(component._idErrore);
    await Promise.resolve();
    expect(writeText).toHaveBeenCalledWith('8f0c');
    expect(component._copiato).toBe('8f0c');
  });

  it('should show untranslated codes as they are', () => {
    const npe = crea({ ...base, esito: 'ko', stato_http: 500, codice_errore: 'ClientApiException' });
    expect(npe.component._errori[0].testo).toBe('ClientApiException');
  });

  it('should not show the detail section without details', () => {
    const { component, el } = crea(base);
    expect(component._haDettaglio).toBe(false);
    expect(el.querySelector('#ro-dettaglio')).toBeNull();
  });

  it('should hide the link to the resource the log was opened from', () => {
    let r = crea(base, { id_servizio: 's1' });
    expect(rotte(r.el, r.component)).toEqual(['/adesioni/a1']);
    r = crea(base, { id_adesione: 'a1' });
    expect(rotte(r.el, r.component)).toEqual(['/servizi/s1']);
    r = crea({ ...base, id_adesione: undefined }, { id_servizio: 's1' });
    expect(rotte(r.el, r.component)).toEqual([]);
  });

  it('should open the linked pages in a new tab, keeping the panel open', () => {
    const { el } = crea(base);
    const link = Array.from(el.querySelectorAll('section[aria-labelledby="ro-risorsa"] a[target="_blank"]'));
    expect(link.length).toBeGreaterThan(0);
    link.forEach((a) => {
      expect(a.getAttribute('rel')).toBe('noopener');
      expect(a.querySelector('.visually-hidden')?.textContent).toContain('APP.TOOLTIP.OpenInNewTab');
      (a as HTMLAnchorElement).addEventListener('click', (e) => e.preventDefault());
      (a as HTMLAnchorElement).click();
    });
    expect(hide).not.toHaveBeenCalled();
  });

  it('should link the domain, client, subject or user of the row', () => {
    const riga = { ...base, tipo_risorsa: 'domini', id_risorsa: 'd1', id_servizio: undefined, id_adesione: undefined };
    let r = crea(riga);
    expect(r.component._linkOggetto?.etichetta).toBe('APP.AUDIT_OPS.BUTTON.ApriDominio');
    expect(rotte(r.el, r.component)).toEqual(['/domini/d1']);
    const utente = crea({ ...riga, tipo_risorsa: 'utenti', id_risorsa: 'u1' });
    expect(rotte(utente.el, utente.component)).toEqual(['/utenti/u1']);
    expect(crea({ ...riga, tipo_risorsa: 'agreements' }).component._linkOggetto).toBeNull();
    r = crea(riga, { tipo_risorsa: 'domini', id_risorsa: 'd1' });
    expect(r.component._linkOggetto).toBeNull();
    auth.isGestore.mockReturnValue(false);
    expect(crea(riga).component._linkOggetto).toBeNull();
    auth.verificacanPermessiMenuAmministrazione.mockReturnValue({ canRead: true });
    expect(crea(riga).component._linkOggetto).not.toBeNull();
  });

  it('should link the other objects with a detail page, not the one the log was opened from', () => {
    const riga = { ...base, tipo_risorsa: 'tassonomie', id_risorsa: 't1', id_servizio: undefined, id_adesione: undefined };
    let r = crea(riga);
    expect(r.component._linkOggetto?.etichetta).toBe('APP.AUDIT_OPS.BUTTON.ApriTassonomia');
    expect(rotte(r.el, r.component)).toEqual(['/tassonomie/t1']);
    expect(crea({ ...riga, tipo_risorsa: 'notifiche' }).component._linkOggetto).toBeNull();
    r = crea({ ...riga, tipo_risorsa: 'gruppi', id_risorsa: 'g1' });
    expect(r.component._linkOggetto?.etichetta).toBe('APP.AUDIT_OPS.BUTTON.ApriGruppo');
    expect(rotte(r.el, r.component)).toEqual(['/gruppi/g1']);
    r = crea({ ...riga, tipo_risorsa: 'organizzazioni', id_risorsa: 'o1' }, { id_organizzazione: 'o1' });
    expect(r.component._linkOggetto).toBeNull();
  });

  it('should link the API of the service', () => {
    let r = crea({ ...base, id_api: 'api1' });
    expect(rotte(r.el, r.component)).toEqual(['/servizi/s1?api=api1', '/servizi/s1', '/adesioni/a1']);
    r = crea({ ...base, id_api: 'api1' }, { id_servizio: 's1' });
    expect(rotte(r.el, r.component)).toEqual(['/servizi/s1?api=api1', '/adesioni/a1']);
    expect(crea({ ...base, id_api: 'api1', id_servizio: undefined }).component._linkApi).toBeNull();
  });

  it('should close the panel', () => {
    const { component } = crea(base);
    component.chiudi();
    expect(hide).toHaveBeenCalled();
  });
});
