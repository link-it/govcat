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
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslateModule } from '@ngx-translate/core';
import { TooltipModule } from 'ngx-bootstrap/tooltip';

import { LnkRuoloNonValidoComponent } from '../ruolo-non-valido/ruolo-non-valido.component';

/** Referente di servizio, adesione o dominio: `{ tipo, utente, ruolo_non_valido }`. */
export interface ReferenteCard {
  tipo?: string | null;
  utente?: { id_utente?: string; nome?: string; cognome?: string; email_aziendale?: string; email?: string } | null;
  ruolo_non_valido?: boolean;
}

export function nomeReferente(referente: ReferenteCard | null | undefined): string {
  const _utente = referente?.utente;
  return [_utente?.nome, _utente?.cognome].filter(Boolean).join(' ') || _utente?.email_aziendale || _utente?.email || _utente?.id_utente || '-';
}

export function emailReferente(referente: ReferenteCard | null | undefined): string {
  return referente?.utente?.email_aziendale || referente?.utente?.email || '';
}

export function inizialiReferente(referente: ReferenteCard | null | undefined): string {
  const _n = (referente?.utente?.nome || '').trim().charAt(0);
  const _c = (referente?.utente?.cognome || '').trim().charAt(0);
  // Senza nome e cognome, le prime due lettere della mail
  return (_n + _c).toUpperCase() || emailReferente(referente).slice(0, 2).toUpperCase() || '?';
}

/** Card di un referente: iniziali, nome, mail (se presente), ruolo, avviso di ruolo non valido e rimozione. */
@Component({
  selector: 'lnk-referente-card',
  standalone: true,
  imports: [TranslateModule, TooltipModule, LnkRuoloNonValidoComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './referente-card.component.html',
  styleUrls: ['./referente-card.component.scss']
})
export class LnkReferenteCardComponent {
  readonly referente = input.required<ReferenteCard>();
  /** Mostra la mail sotto il nome, quando presente. */
  readonly mostraEmail = input<boolean>(true);
  /** Mostra il comando di rimozione. */
  readonly rimovibile = input<boolean>(false);

  readonly rimuovi = output<ReferenteCard>();

  readonly nome = computed(() => nomeReferente(this.referente()));
  readonly email = computed(() => this.mostraEmail() ? emailReferente(this.referente()) : '');
  readonly iniziali = computed(() => inizialiReferente(this.referente()));
}
