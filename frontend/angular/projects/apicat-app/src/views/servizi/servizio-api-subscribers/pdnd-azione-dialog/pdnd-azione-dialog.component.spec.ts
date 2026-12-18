import { describe, it, expect, vi, beforeEach } from 'vitest';
import { PdndAzioneDialogComponent } from './pdnd-azione-dialog.component';

describe('PdndAzioneDialogComponent', () => {
  let component: PdndAzioneDialogComponent;
  let bsModalRef: any;
  let esiti: any[];

  beforeEach(() => {
    bsModalRef = { hide: vi.fn() };
    component = new PdndAzioneDialogComponent(bsModalRef);
    component.ngOnInit();
    esiti = [];
    component.onClose.subscribe((e) => esiti.push(e));
  });

  it('should keep the reject button disabled until the reason is between 20 and 1000 characters for an agreement', () => {
    component.azione = 'reject';
    expect(component._motivazioneMancante).toBe(true);
    component._onMotivazione('x'.repeat(19));
    expect(component._motivazioneMancante).toBe(true);
    component._onMotivazione('x'.repeat(20));
    expect(component._motivazioneMancante).toBe(false);
    component._onMotivazione('x'.repeat(1001));
    expect(component._motivazioneMancante).toBe(true);
    component.azione = 'suspend';
    expect(component._motivazioneMancante).toBe(false);
  });

  it('should limit the reason of a purpose rejection to 10-250 characters', () => {
    component.oggetto = 'purpose';
    component.azione = 'reject';
    expect([component.motivazioneMin, component.motivazioneMax]).toEqual([10, 250]);
    component._onMotivazione('x'.repeat(9));
    expect(component._motivazioneMancante).toBe(true);
    component._onMotivazione('x'.repeat(10));
    expect(component._motivazioneMancante).toBe(false);
    component._onMotivazione('x'.repeat(251));
    expect(component._motivazioneMancante).toBe(true);
  });

  it('should reject the first activation of a purpose: dedicated texts and rejected state', () => {
    component.oggetto = 'purpose';
    component.azione = 'reject';
    component.statoAttuale = 'WAITING_FOR_APPROVAL';
    component.caricoRichiesto = '5.000';
    component.primaApprovazione = true;
    expect(component._chiave).toBe('APP.SUBSCRIBERS.DIALOG.PURPOSE.rejectFirst');
    expect(component._mostraCarico).toBe(false);
    expect(component._statoRisultante).toBe('REJECTED');
  });

  it('should keep the current state when rejecting an increase of a purpose', () => {
    component.oggetto = 'purpose';
    component.azione = 'reject';
    component.statoAttuale = 'SUSPENDED';
    component.caricoRichiesto = '20.000';
    expect(component._chiave).toBe('APP.SUBSCRIBERS.DIALOG.PURPOSE.reject');
    expect(component._mostraCarico).toBe(true);
    expect(component._statoRisultante).toBe('SUSPENDED');
  });

  it('should require the reason to reject', () => {
    component.azione = 'reject';
    component.conferma();
    expect(esiti).toEqual([]);
    expect(bsModalRef.hide).not.toHaveBeenCalled();
    component._onMotivazione('  Dati mancanti ');
    component.conferma();
    expect(esiti).toEqual([]);
    component._onMotivazione('  Dati del fruitore mancanti ');
    component.conferma();
    expect(esiti).toEqual([{ reason: 'Dati del fruitore mancanti' }]);
    expect(bsModalRef.hide).toHaveBeenCalled();
  });

  it('should confirm the other actions without reason and emit null on cancel', () => {
    component.azione = 'suspend';
    component.conferma();
    component.annulla();
    expect(esiti).toEqual([{ reason: '' }, null]);
  });

  it('should show the load change only for increases of a purpose', () => {
    component.oggetto = 'purpose';
    component.azione = 'approve';
    component.caricoRichiesto = '20.000';
    expect(component._mostraCarico).toBe(true);
    component.azione = 'suspend';
    expect(component._mostraCarico).toBe(false);
    expect(component._statoRisultante).toBe('SUSPENDED');
    expect(component._chiave).toBe('APP.SUBSCRIBERS.DIALOG.PURPOSE.suspend');
  });

  it('should foresee the suspended state when others keep their suspension', () => {
    component.azione = 'unsuspend';
    expect(component._statoRisultante).toBe('ACTIVE');
    component.altreSospensioni = 'fruitore';
    expect(component._restaSospeso).toBe(true);
    expect(component._statoRisultante).toBe('SUSPENDED');
  });
});
