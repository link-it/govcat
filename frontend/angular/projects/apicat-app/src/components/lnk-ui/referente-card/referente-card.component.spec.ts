import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { TranslateModule, TranslateService } from '@ngx-translate/core';

import { LnkReferenteCardComponent, ReferenteCard, emailReferente, inizialiReferente, nomeReferente } from './referente-card.component';

describe('LnkReferenteCardComponent', () => {
  const referente: ReferenteCard = {
    tipo: 'referente_tecnico',
    utente: { id_utente: 'u1', nome: 'Giovanni', cognome: 'Bianchi', email_aziendale: 'g@ente.it', email: 'g@casa.it' }
  };

  const crea = (inputs: Record<string, any>) => {
    const fixture = TestBed.createComponent(LnkReferenteCardComponent);
    Object.entries(inputs).forEach(([k, v]) => fixture.componentRef.setInput(k, v));
    fixture.detectChanges();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [LnkReferenteCardComponent, TranslateModule.forRoot()] }).compileComponents();
    const translate = TestBed.inject(TranslateService);
    translate.setTranslation('it', { APP: { ROLE: { referente_tecnico: 'Referente tecnico' }, BUTTON: { Remove: 'Rimuovi' } } });
    translate.use('it');
  });

  it('should show initials, name, company email and role', () => {
    const { el } = crea({ referente });
    expect(el.querySelector('.av')?.textContent?.trim()).toBe('GB');
    expect(el.querySelector('.who')?.textContent?.trim()).toBe('Giovanni Bianchi');
    expect(el.querySelector('.when')?.textContent?.trim()).toBe('g@ente.it');
    expect(el.querySelector('.referent-role-tag')?.textContent?.trim()).toBe('Referente tecnico');
    expect(el.querySelector('lnk-ruolo-non-valido')).toBeNull();
    expect(el.querySelector('.rc-remove')).toBeNull();
  });

  it('should hide the email on request or when missing', () => {
    expect(crea({ referente, mostraEmail: false }).el.querySelector('.when')).toBeNull();
    expect(crea({ referente: { utente: { nome: 'Anna' } } }).el.querySelector('.when')).toBeNull();
  });

  it('should signal an invalid role', () => {
    const { el } = crea({ referente: { ...referente, ruolo_non_valido: true } });
    expect(el.querySelector('lnk-ruolo-non-valido')).not.toBeNull();
  });

  it('should emit the removal of the referent', () => {
    const { fixture, el } = crea({ referente, rimovibile: true });
    let rimosso: ReferenteCard | null = null;
    fixture.componentInstance.rimuovi.subscribe((r) => { rimosso = r; });
    const pulsante = el.querySelector('.rc-remove') as HTMLButtonElement;
    expect(pulsante.getAttribute('aria-label')).toBe('Rimuovi Giovanni Bianchi');
    pulsante.click();
    expect(rimosso).toBe(referente);
  });

  it('should fall back on email and identifier', () => {
    expect(nomeReferente({ utente: { email: 'x@ente.it' } })).toBe('x@ente.it');
    expect(nomeReferente({ utente: { id_utente: 'u9' } })).toBe('u9');
    expect(nomeReferente(null)).toBe('-');
    expect(emailReferente({ utente: { email: 'p@casa.it' } })).toBe('p@casa.it');
    expect(inizialiReferente({ utente: { email_aziendale: 'mario@ente.it' } })).toBe('MA');
    expect(inizialiReferente({})).toBe('?');
  });
});
