import { describe, it, expect, vi, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';

import { RegistroOperazioneDialogComponent } from './registro-operazione-dialog.component';
import { AuthenticationService } from '@app/services/authentication.service';
import { NavigationService } from '@app/services/navigation.service';

describe('RegistroOperazioneDialogComponent', () => {
  let hide: any;
  let auth: any;

  const base = {
    id_operazione: 'o1', data: '2026-12-02T10:00:00Z', origine: 'utente', ambito: 'catalogo', tipo_operazione: 'scrittura',
    operazione: 'updateStatoAdesione', esito: 'ok', stato_http: 200, principal: 'mario', ruolo: 'gestore',
    ruolo_organizzazione: 'operatore_api', nome_organizzazione: 'Ente', ruoli_risorsa: ['gestore', 'richiedente'],
    descrizione_risorsa: 'Servizio v1', tipo_risorsa: 'adesioni', id_risorsa: 'a1', id_servizio: 's1', id_adesione: 'a1',
    modalita_autenticazione: 'HEADER'
  };

  /** Rotte dei pulsanti verso le pagine collegate. */
  const rotte = (el: HTMLElement, component: RegistroOperazioneDialogComponent) => {
    expect(el.querySelectorAll('section[aria-labelledby="ro-risorsa"] button.supports-new-tab').length).toBe(component._collegamenti.length);
    return component._collegamenti.map((c) => c.rotta.join('/'));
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
    auth = { isGestore: vi.fn().mockReturnValue(true), verificacanPermessiMenuAmministrazione: vi.fn().mockReturnValue({ canRead: false }) };
    await TestBed.configureTestingModule({
      imports: [RegistroOperazioneDialogComponent, TranslateModule.forRoot()],
      providers: [provideRouter([]), { provide: BsModalRef, useValue: { hide } }, { provide: AuthenticationService, useValue: auth }]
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
          ERRORE_HTTP: { '500': 'Errore interno del server' }
        },
        USERS: { ROLES: { gestore: 'Gestore' } },
        ROLE: { operatore_api: 'Operatore API' },
        WORKFLOW: { STATUS: { bozza: 'Bozza', archiviato: 'Archiviato', richiesto_collaudo: 'Richiesto in collaudo' } },
        MESSAGE: { ERROR: {
          AUT: { '403': 'Non autorizzato' },
          DOM: { '400': { SOGGETTO: { IN: { USO: 'Soggetto [{{nomeSoggetto}}] in uso nel dominio {{dominio}}' } } } },
          VAL: { '400': { REQUIRED: 'Campo obbligatorio [{{campo}}] mancante' } },
          SYS: { '500': { DEFAULT: 'Errore interno (identificativo: {{idErrore}})' } }
        } }
      }
    });
    translate.use('it');
  });

  it('should show the key data as chips labelled by their field', () => {
    const { el } = crea({ ...base, ambiente: 'collaudo' });
    const chips = Array.from(el.querySelectorAll('.ro-chips .ro-chip')).map((c) => (c.textContent || '').replace(/\s+/g, ' ').trim());
    expect(chips.length).toBe(4);
    expect(chips[0]).toContain('Riuscita');
    expect(chips[3]).toContain('Collaudo');
    expect(el.querySelectorAll('.ro-chips .ro-chip .visually-hidden').length).toBe(4);
  });

  it('should keep request and authentication in closed sections, without repeating the preview', () => {
    const { component, el } = crea({ ...base, metodo_http: 'POST', path: '/api/v1/adesioni/a1/stato', durata: 87 });
    const sezioni = Array.from(el.querySelectorAll('#ro-tecnici ~ details')).map((d) => d.id);
    expect(sezioni).toEqual(['ro-richiesta', 'ro-come']);
    expect(el.querySelectorAll('#ro-tecnici ~ details[open]').length).toBe(0);
    expect(component._anteprimaRichiesta).toBe('POST · HTTP 200 · 87 ms');
    expect(el.querySelector('#ro-richiesta .ro-metodo')?.textContent).toBe('POST');
    const campi = Array.from(el.querySelectorAll('#ro-richiesta dt')).map((dt) => dt.textContent);
    expect(campi).toEqual(['APP.AUDIT_OPS.LABEL.Operazione', 'APP.AUDIT_OPS.LABEL.Ambito', 'APP.AUDIT_OPS.LABEL.TipoOperazione',
      'APP.AUDIT_OPS.FIELD.stato_http', 'APP.AUDIT_OPS.FIELD.durata']);
    expect(crea({ ...base, modalita_autenticazione: undefined }).el.querySelector('#ro-come')).toBeNull();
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

  it('should open the linked page, in a new tab with Ctrl/Cmd or the middle button', () => {
    const nav = TestBed.inject(NavigationService);
    const navigate = vi.spyOn(nav, 'navigateWithEvent').mockImplementation(() => {});
    const nuovaScheda = vi.spyOn(nav, 'openInNewTab').mockImplementation(() => {});
    const { component } = crea(base);
    component.apri(new MouseEvent('click', { ctrlKey: true }), ['/servizi', 's1']);
    component.apri(new MouseEvent('auxclick', { button: 1 }), ['/servizi', 's1']);
    expect(nuovaScheda).toHaveBeenCalledTimes(2);
    expect(hide).not.toHaveBeenCalled();
    component.apri(new MouseEvent('auxclick', { button: 2 }), ['/servizi', 's1']);
    expect(nuovaScheda).toHaveBeenCalledTimes(2);
    component.apri(new MouseEvent('click'), ['/servizi', 's1']);
    expect(hide).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(undefined, ['/servizi', 's1']);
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
    expect(crea({ ...riga, tipo_risorsa: 'gruppi' }).component._linkOggetto).toBeNull();
    r = crea({ ...riga, tipo_risorsa: 'organizzazioni', id_risorsa: 'o1' }, { id_organizzazione: 'o1' });
    expect(r.component._linkOggetto).toBeNull();
  });

  it('should link the API of the service', () => {
    let r = crea({ ...base, id_api: 'api1' });
    expect(rotte(r.el, r.component)).toEqual(['/servizi/s1/api/api1', '/servizi/s1', '/adesioni/a1']);
    r = crea({ ...base, id_api: 'api1' }, { id_servizio: 's1' });
    expect(rotte(r.el, r.component)).toEqual(['/servizi/s1/api/api1', '/adesioni/a1']);
    expect(crea({ ...base, id_api: 'api1', id_servizio: undefined }).component._linkApi).toBeNull();
  });

  it('should close the panel', () => {
    const { component } = crea(base);
    component.chiudi();
    expect(hide).toHaveBeenCalled();
  });
});
