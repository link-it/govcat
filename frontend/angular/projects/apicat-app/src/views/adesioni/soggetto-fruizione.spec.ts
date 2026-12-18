import { describe, it, expect, vi } from 'vitest';
import { of, throwError } from 'rxjs';

import { opzioniSoggettoFruizione, soggettiDominioServizio$, soggettoFruizioneIniziale } from './soggetto-fruizione';

describe('soggetto-fruizione', () => {
  const A = { id_soggetto: 'a', nome: 'A' };
  const B = { id_soggetto: 'b', nome: 'B' };
  const servizio = { fruizione: true, dominio: { soggetto_referente: A } };

  it('should start from the current subject, otherwise the domain default', () => {
    expect(soggettoFruizioneIniziale(servizio, B)).toBe(B);
    expect(soggettoFruizioneIniziale(servizio, null)).toBe(A);
    expect(soggettoFruizioneIniziale({}, undefined)).toBeNull();
  });

  it('should offer the domain subjects plus the current one when no longer among them', () => {
    expect(opzioniSoggettoFruizione([A, B], B)).toEqual([A, B]);
    expect(opzioniSoggettoFruizione([A], B)).toEqual([A, B]);
    expect(opzioniSoggettoFruizione([A, B], null)).toEqual([A, B]);
  });

  it('should read the domain subjects from the service, empty on error', () => {
    const api: any = { getList: vi.fn().mockReturnValue(of({ content: [A, B] })) };
    let res: any[] = [];
    soggettiDominioServizio$(api, 's1').subscribe((l) => { res = l; });
    expect(api.getList).toHaveBeenCalledWith('servizi/s1/soggetti-api');
    expect(res).toEqual([A, B]);

    api.getList.mockReturnValue(throwError(() => new Error('x')));
    soggettiDominioServizio$(api, 's1').subscribe((l) => { res = l; });
    expect(res).toEqual([]);

    soggettiDominioServizio$(api, null).subscribe((l) => { res = l; });
    expect(res).toEqual([]);
  });
});
