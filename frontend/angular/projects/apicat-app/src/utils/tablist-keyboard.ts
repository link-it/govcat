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

const TABLIST_KEYS = ['ArrowLeft', 'ArrowRight', 'Home', 'End'];

/**
 * Navigazione da tastiera di un elenco di schede (role="tablist"): una sola scheda raggiungibile col Tab,
 * le frecce sinistra e destra (in ciclo), Home e Fine spostano il focus fra le schede attivabili.
 * La scheda si apre con Invio o Spazio. Da collegare al keydown del contenitore con role="tablist".
 */
export function onTablistKeydown(event: KeyboardEvent): void {
  if (!TABLIST_KEYS.includes(event.key)) { return; }
  const tablist = event.currentTarget as HTMLElement;
  const tabs = Array.from(tablist.querySelectorAll<HTMLElement>('[role="tab"]:not([disabled])'));
  const idx = tabs.indexOf(document.activeElement as HTMLElement);
  if (idx === -1) { return; }
  event.preventDefault();
  const last = tabs.length - 1;
  let next: number;
  switch (event.key) {
    case 'Home': next = 0; break;
    case 'End': next = last; break;
    case 'ArrowRight': next = idx === last ? 0 : idx + 1; break;
    default: next = idx === 0 ? last : idx - 1;
  }
  tabs[next].focus();
}
