import { describe, it, expect, vi, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { BsModalRef } from 'ngx-bootstrap/modal';

import { RegistroOperazioneDialogComponent } from './registro-operazione-dialog.component';

describe('RegistroOperazioneDialogComponent', () => {
  let hide: any;

  const base = {
    id_operazione: 'o1', data: '2026-12-02T10:00:00Z', origine: 'utente', ambito: 'catalogo', tipo_operazione: 'scrittura',
    operazione: 'updateStatoAdesione', esito: 'ok', stato_http: 200, principal: 'mario', ruolo: 'AMMINISTRATORE',
    ruolo_organizzazione: 'OPERATORE_API', nome_organizzazione: 'Ente', ruoli_risorsa: ['gestore', 'richiedente'],
    descrizione_risorsa: 'Servizio v1', tipo_risorsa: 'adesioni', id_risorsa: 'a1', id_servizio: 's1', id_adesione: 'a1',
    modalita_autenticazione: 'HEADER'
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
    await TestBed.configureTestingModule({
      imports: [RegistroOperazioneDialogComponent, TranslateModule.forRoot()],
      providers: [provideRouter([]), { provide: BsModalRef, useValue: { hide } }]
    }).compileComponents();
    const translate = TestBed.inject(TranslateService);
    translate.setTranslation('it', {
      APP: {
        AUDIT_OPS: {
          OPERAZIONE: { updateStatoAdesione: 'Cambio di stato dell\'adesione' },
          RUOLO_RISORSA: { gestore: 'Gestore', richiedente: 'Richiedente' },
          ESITO: { ok: 'Riuscita', ko: 'Fallita' },
          ERRORE_HTTP: { '500': 'Errore interno del server' }
        },
        USERS: { ROLES: { gestore: 'Gestore' } },
        ROLE: { operatore_api: 'Operatore API' },
        WORKFLOW: { STATUS: { bozza: 'Bozza', archiviato: 'Archiviato', richiesto_collaudo: 'Richiesto in collaudo' } },
        MESSAGE: { ERROR: { AUT: { '403': 'Non autorizzato' }, DOM: { '400': { SOGGETTO: { IN: { USO: 'Soggetto [{{nomeSoggetto}}] in uso nel dominio {{dominio}}' } } } } } }
      }
    });
    translate.use('it');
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
    expect(el.querySelector('a[href="/servizi/s1"]')).not.toBeNull();
    expect(el.querySelector('a[href="/adesioni/a1"]')).not.toBeNull();
  });

  it('should show the status changes of the operation', () => {
    const { component, el } = crea({ ...base, dettaglio: { cambi_stato: [{ id: 'a1', stato_precedente: 'bozza', stato: 'richiesto_collaudo' }] } });
    expect(component._haDettaglio).toBe(true);
    expect(el.querySelector('.ro-elenco')?.textContent).toContain('Bozza');
    expect(el.querySelector('.ro-elenco')?.textContent).toContain('Richiesto in collaudo');
  });

  it('should show the quotas before and after in a table', () => {
    const { el } = crea({ ...base, dettaglio: {
      rate_limiting: { ambiente: 'COLLAUDO', prima: [{ id_api: 'x', periodo: 'giornaliero', quota: 1 }], dopo: [{ id_api: 'x', periodo: 'giornaliero', quota: 2 }] },
      quote_api: { prima: { totale: { 'COLLAUDO/ORARIO': 5 } }, dopo: { totale: { 'COLLAUDO/ORARIO': 6 } } }
    } });
    const tabelle = el.querySelectorAll('table.ro-tabella');
    expect(tabelle.length).toBe(2);
    expect(tabelle[0].querySelector('tbody tr.ro-cambiato')).not.toBeNull();
    expect(tabelle[1].textContent).toContain('COLLAUDO/ORARIO');
  });

  it('should show the batch data and the unknown keys as JSON', () => {
    const { component, el } = crea({ ...base, origine: 'batch', operazione: 'configurazioneAutomaticaAdesione',
      dettaglio: { stato_precedente: 'bozza', stato: 'archiviato', tentativo: 2, nuovo: { a: 1 } } });
    expect(component._batch.map((b) => b.chiave)).toEqual(['stato_precedente', 'stato', 'tentativo']);
    expect(component._valoreBatch('stato', 'archiviato')).toBe('Archiviato');
    expect(el.querySelector('pre.ro-json')?.textContent).toContain('"nuovo"');
  });

  it('should translate the error, without the parameters the log does not keep', () => {
    expect(crea({ ...base, esito: 'ko', stato_http: 403, codice_errore: 'AUT.403' }).component._errore).toBe('Non autorizzato');
    const inUso = crea({ ...base, esito: 'ko', stato_http: 400, codice_errore: 'DOM.400.SOGGETTO.IN.USO' });
    expect(inUso.component._errore).toBe('Soggetto … in uso nel dominio …');
    expect(inUso.el.textContent).toContain('DOM.400.SOGGETTO.IN.USO');
    const npe = crea({ ...base, esito: 'ko', stato_http: 500, codice_errore: 'NullPointerException' });
    expect(npe.component._errore).toBe('Errore interno del server');
    expect(npe.el.textContent).toContain('NullPointerException');
    expect(crea(base).component._errore).toBe('');
  });

  it('should not show the detail section without details', () => {
    const { component, el } = crea(base);
    expect(component._haDettaglio).toBe(false);
    expect(el.querySelector('#ro-dettaglio')).toBeNull();
  });

  it('should hide the link to the resource the log was opened from', () => {
    let el = crea(base, { id_servizio: 's1' }).el;
    expect(el.querySelector('a[href="/servizi/s1"]')).toBeNull();
    expect(el.querySelector('a[href="/adesioni/a1"]')).not.toBeNull();
    el = crea(base, { id_adesione: 'a1' }).el;
    expect(el.querySelector('a[href="/servizi/s1"]')).not.toBeNull();
    expect(el.querySelector('a[href="/adesioni/a1"]')).toBeNull();
    el = crea({ ...base, id_adesione: undefined }, { id_servizio: 's1' }).el;
    expect(el.querySelector('.ro-dettaglio a.btn')).toBeNull();
  });

  it('should close the panel', () => {
    const { component } = crea(base);
    component.chiudi();
    expect(hide).toHaveBeenCalled();
  });
});
