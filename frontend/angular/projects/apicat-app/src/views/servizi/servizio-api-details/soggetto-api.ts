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

/** Profilo utilizzabile nel dominio: senza lista di soggetti, o con almeno uno dei soggetti del dominio. */
export function profiloAmmessoDaiSoggetti(profilo: any, soggettiDominio: string[]): boolean {
    const _soggetti: string[] = profilo?.soggetti || [];
    return _soggetti.length === 0 || _soggetti.some((nome: string) => soggettiDominio.includes(nome));
}

/** Codici dei profili nell'ordine dei gruppi, senza vuoti né duplicati. */
export function profiliDeiGruppi(profili: (string | null | undefined)[]): string[] {
    return Array.from(new Set(profili.filter((p): p is string => !!p)));
}

/**
 * Soggetto che l'API avrà fra quelli ammessi dai profili (il primo è l'automatico):
 * la scelta se ammessa, altrimenti l'attuale se ammesso, altrimenti il primo.
 */
export function soggettoApiRisultante(ammessi: any[], scelta: string | null | undefined, attuale: string | null | undefined): any | null {
    return ammessi.find((s: any) => !!scelta && s.id_soggetto === scelta)
        || ammessi.find((s: any) => !!attuale && s.id_soggetto === attuale)
        || ammessi[0]
        || null;
}
