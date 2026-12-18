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
import { describe, it, expect } from 'vitest';

import { profiliUrlDiscordanti, valoriUrlProfilo } from './url-profili';

const VUOTO = { url_invocazione: null, url_prefix_collaudo: null, url_prefix_produzione: null };

describe('url-profili', () => {

    describe('valoriUrlProfilo', () => {
        const profilo = {
            domini: [
                { dominio: 'A', url_prefix_collaudo: 'https://gen' },
                { dominio: 'A', intermediato: true, url_invocazione: '#prefix#/fruizioni' },
                { dominio: 'B', intermediato: false, url_prefix_produzione: 'https://b' }
            ]
        };

        it('should prefer the entry of the service type', () => {
            expect(valoriUrlProfilo(profilo, 'A', true)).toEqual({ ...VUOTO, url_invocazione: '#prefix#/fruizioni' });
        });

        it('should fall back to the generic entry', () => {
            expect(valoriUrlProfilo(profilo, 'A', false)).toEqual({ ...VUOTO, url_prefix_collaudo: 'https://gen' });
        });

        it('should return no values without an entry for the domain', () => {
            expect(valoriUrlProfilo(profilo, 'B', true)).toEqual(VUOTO);
            expect(valoriUrlProfilo(profilo, 'C', false)).toEqual(VUOTO);
            expect(valoriUrlProfilo({}, 'A', false)).toEqual(VUOTO);
        });

        it('should treat blank values as missing', () => {
            expect(valoriUrlProfilo({ domini: [{ dominio: 'A', url_invocazione: ' ' }] }, 'A', false)).toEqual(VUOTO);
        });
    });

    describe('profiliUrlDiscordanti', () => {
        const profili = [
            { codice_interno: 'P1', domini: [{ dominio: 'A', url_prefix_collaudo: 'https://x' }] },
            { codice_interno: 'P2', domini: [{ dominio: 'A' }] },
            { codice_interno: 'P3', domini: [{ dominio: 'A', url_prefix_collaudo: 'https://x' }] },
            { codice_interno: 'P4' }
        ];

        it('should accept profiles with the same values', () => {
            expect(profiliUrlDiscordanti(profili, ['P3', 'P1'], 'A', false)).toBeNull();
            expect(profiliUrlDiscordanti(profili, ['P2', 'P4'], 'A', false)).toBeNull();
            expect(profiliUrlDiscordanti(profili, ['P1'], 'A', false)).toBeNull();
        });

        it('should report the first discordant profile in configuration order', () => {
            expect(profiliUrlDiscordanti(profili, ['P4', 'P1'], 'A', false)).toEqual({ profilo: 'P1', profiloDiscordante: 'P4' });
            expect(profiliUrlDiscordanti(profili, ['P3', 'P2', 'P1'], 'A', false)).toEqual({ profilo: 'P1', profiloDiscordante: 'P2' });
        });

        it('should ignore the other domains', () => {
            expect(profiliUrlDiscordanti(profili, ['P1', 'P4'], 'B', false)).toBeNull();
        });
    });
});
