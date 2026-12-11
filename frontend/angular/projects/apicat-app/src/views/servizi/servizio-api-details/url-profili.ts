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

/** Valori della URL di invocazione che un profilo fornisce in un dominio. */
export interface ValoriUrlProfilo {
    url_invocazione: string | null;
    url_prefix_collaudo: string | null;
    url_prefix_produzione: string | null;
}

/** Coppia di profili dell'API che portano a URL di invocazione diverse. */
export interface ProfiliUrlDiscordanti {
    profilo: string;
    profiloDiscordante: string;
}

const _valore = (s: any): string | null => (typeof s === 'string' && s.trim()) ? s : null;

/** Voce del dominio specifica per il tipo di servizio, altrimenti quella generica; senza voce nessun valore. */
export function valoriUrlProfilo(profilo: any, dominio: string, intermediato: boolean): ValoriUrlProfilo {
    const _voci = (profilo?.domini || []).filter((d: any) => d?.dominio === dominio);
    const _voce = _voci.find((d: any) => d.intermediato === intermediato)
        || _voci.find((d: any) => d.intermediato === undefined || d.intermediato === null);
    return {
        url_invocazione: _valore(_voce?.url_invocazione),
        url_prefix_collaudo: _valore(_voce?.url_prefix_collaudo),
        url_prefix_produzione: _valore(_voce?.url_prefix_produzione)
    };
}

/** Primo profilo, nell'ordine della configurazione, con valori diversi dal primo profilo scelto. */
export function profiliUrlDiscordanti(profili: any[], scelti: string[], dominio: string, intermediato: boolean): ProfiliUrlDiscordanti | null {
    let _primo: { codice: string, valori: string } | null = null;
    for (const p of (profili || [])) {
        if (!scelti.includes(p?.codice_interno)) { continue; }
        const _valori = JSON.stringify(valoriUrlProfilo(p, dominio, intermediato));
        if (!_primo) {
            _primo = { codice: p.codice_interno, valori: _valori };
        } else if (_valori !== _primo.valori) {
            return { profilo: _primo.codice, profiloDiscordante: p.codice_interno };
        }
    }
    return null;
}
