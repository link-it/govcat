import { describe, it, expect } from 'vitest';

import { profiliDeiGruppi, profiloAmmessoDaiSoggetti, soggettoApiRisultante } from './soggetto-api';

describe('soggetto-api', () => {
    const A = { id_soggetto: 'a', nome: 'A' };
    const B = { id_soggetto: 'b', nome: 'B' };
    const C = { id_soggetto: 'c', nome: 'C' };

    it('should accept a profile without subjects or with at least one subject of the domain', () => {
        expect(profiloAmmessoDaiSoggetti({ codice_interno: 'P' }, ['A'])).toBe(true);
        expect(profiloAmmessoDaiSoggetti({ soggetti: [] }, ['A'])).toBe(true);
        expect(profiloAmmessoDaiSoggetti({ soggetti: ['C', 'B'] }, ['A', 'B'])).toBe(true);
        expect(profiloAmmessoDaiSoggetti({ soggetti: ['X'] }, ['A', 'B'])).toBe(false);
    });

    it('should keep the order of the groups without empty values and duplicates', () => {
        expect(profiliDeiGruppi(['P2', null, 'P1', '', 'P2', undefined])).toEqual(['P2', 'P1']);
    });

    it('should prefer the choice, then the current subject, then the first admitted', () => {
        expect(soggettoApiRisultante([C, B], 'b', 'c')).toBe(B);
        expect(soggettoApiRisultante([C, B], 'a', 'b')).toBe(B);
        expect(soggettoApiRisultante([C, B], null, 'a')).toBe(C);
        expect(soggettoApiRisultante([C, B], null, null)).toBe(C);
        expect(soggettoApiRisultante([], 'a', 'a')).toBeNull();
        expect(soggettoApiRisultante([A], undefined, undefined)).toBe(A);
    });
});
