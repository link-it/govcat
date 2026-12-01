import { describe, it, expect } from 'vitest';

import { etichettaVisibilitaServizio } from './servizio-visibilita';

const TESTI: Record<string, string> = {
  'APP.VISIBILITY.pubblico': 'Pubblico',
  'APP.VISIBILITY.riservato': 'Riservato',
  'APP.VISIBILITY.StessaDelDominio': 'Stessa visibilità del dominio ({{visibilita}})',
  'APP.VISIBILITY.StessaDelDominioNonScelto': 'Stessa visibilità del dominio'
};

const translate: any = {
  instant: (key: string, params?: any) => (TESTI[key] ?? key).replace('{{visibilita}}', params?.visibilita ?? '')
};

describe('etichettaVisibilitaServizio', () => {
  it('should show the domain visibility for the inherited option', () => {
    expect(etichettaVisibilitaServizio(translate, null, 'pubblico')).toBe('Stessa visibilità del dominio (Pubblico)');
    expect(etichettaVisibilitaServizio(translate, 'null', 'riservato')).toBe('Stessa visibilità del dominio (Riservato)');
  });

  it('should omit the domain visibility when the domain is not known', () => {
    expect(etichettaVisibilitaServizio(translate, null, null)).toBe('Stessa visibilità del dominio');
    expect(etichettaVisibilitaServizio(translate, undefined)).toBe('Stessa visibilità del dominio');
  });

  it('should translate the explicit visibility and keep unknown values as they are', () => {
    expect(etichettaVisibilitaServizio(translate, 'riservato', 'pubblico')).toBe('Riservato');
    expect(etichettaVisibilitaServizio(translate, 'altro')).toBe('altro');
  });
});
