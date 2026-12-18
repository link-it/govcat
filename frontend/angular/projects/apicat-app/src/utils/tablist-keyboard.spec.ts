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
import { onTablistKeydown } from './tablist-keyboard';

describe('onTablistKeydown', () => {
  let tablist: HTMLElement;
  let tabs: HTMLButtonElement[];

  beforeEach(() => {
    tablist = document.createElement('div');
    tablist.setAttribute('role', 'tablist');
    tablist.innerHTML = `
      <button role="tab" id="a">A</button>
      <button role="tab" id="b" disabled>B</button>
      <button role="tab" id="c">C</button>
      <button role="tab" id="d">D</button>`;
    document.body.appendChild(tablist);
    tablist.addEventListener('keydown', onTablistKeydown);
    tabs = Array.from(tablist.querySelectorAll('button'));
  });

  afterEach(() => tablist.remove());

  const premi = (key: string) => {
    const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true });
    document.activeElement!.dispatchEvent(event);
    return event;
  };

  it('la freccia a destra salta le schede disabilitate e torna alla prima dopo l\'ultima', () => {
    tabs[0].focus();
    premi('ArrowRight');
    expect(document.activeElement?.id).toBe('c');
    premi('ArrowRight');
    premi('ArrowRight');
    expect(document.activeElement?.id).toBe('a');
  });

  it('la freccia a sinistra dalla prima va all\'ultima', () => {
    tabs[0].focus();
    premi('ArrowLeft');
    expect(document.activeElement?.id).toBe('d');
  });

  it('Home e Fine vanno alla prima e all\'ultima scheda attivabile', () => {
    tabs[2].focus();
    premi('End');
    expect(document.activeElement?.id).toBe('d');
    premi('Home');
    expect(document.activeElement?.id).toBe('a');
  });

  it('gli altri tasti non vengono intercettati', () => {
    tabs[0].focus();
    const event = premi('Enter');
    expect(event.defaultPrevented).toBe(false);
    expect(document.activeElement?.id).toBe('a');
  });
});
