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
import { TranslateService } from '@ngx-translate/core';

/**
 * Etichetta della visibilita' del servizio. Senza visibilita' il servizio eredita quella del dominio,
 * che si mostra tra parentesi quando il dominio e' noto.
 */
export function etichettaVisibilitaServizio(translate: TranslateService, visibilita: string | null | undefined, visibilitaDominio?: string | null): string {
  if (!visibilita || visibilita === 'null') {
    return visibilitaDominio
      ? translate.instant('APP.VISIBILITY.StessaDelDominio', { visibilita: _traduci(translate, visibilitaDominio) })
      : translate.instant('APP.VISIBILITY.StessaDelDominioNonScelto');
  }
  return _traduci(translate, visibilita);
}

function _traduci(translate: TranslateService, visibilita: string): string {
  const _key = 'APP.VISIBILITY.' + visibilita;
  const _testo = translate.instant(_key);
  return (_testo && _testo !== _key) ? _testo : visibilita;
}
