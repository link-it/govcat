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
import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';
import { Subject, of, throwError } from 'rxjs';

import { ConfigService, Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { GruppoDetailsComponent, corpoGruppo, gruppoEDiscendenti } from './gruppo-details.component';

describe('GruppoDetailsComponent', () => {
  let apiService: any;
  let router: any;
  let modalService: any;
  let utils: any;
  let auth: any;

  const gruppo = { id_gruppo: 'g1', nome: 'WAAS', tipo: 'API', descrizione_sintetica: 'Welfare', figli: [{ id_gruppo: 'g2', nome: 'Livello 3', figli: [{ id_gruppo: 'g3', nome: 'Livello 4' }] }] };
  const percorso = [{ id_gruppo: 'p1', nome: 'Servizi INPS' }];

  const crea = (id: string | null, query: Record<string, string> = {}) => {
    TestBed.overrideProvider(ActivatedRoute, { useValue: {
      paramMap: of(convertToParamMap(id ? { id } : {})),
      snapshot: { queryParamMap: convertToParamMap(query) }
    } });
    const c = TestBed.runInInjectionContext(() => new GruppoDetailsComponent());
    c.ngOnInit();
    return c;
  };

  beforeEach(() => {
    apiService = {
      getDetails: vi.fn((_m: string, id: string) => of(id === 'p1' ? { id_gruppo: 'p1', nome: 'Servizi INPS' } : gruppo)),
      getList: vi.fn().mockReturnValue(of({ content: [{ id_gruppo: 'g1', path_gruppo: percorso }] })),
      putElement: vi.fn().mockReturnValue(of({})),
      postElement: vi.fn().mockReturnValue(of({ id_gruppo: 'nuovo' })),
      deleteElement: vi.fn().mockReturnValue(of({}))
    };
    router = { navigate: vi.fn() };
    modalService = { show: vi.fn() };
    utils = {
      _queryToHttpParams: vi.fn((q: any) => q),
      GetErrorMsg: vi.fn().mockReturnValue('Errore'),
      _confirmDelection: vi.fn((data: any, callback: (d: any) => void) => callback(data))
    };
    auth = {
      isGestore: vi.fn().mockReturnValue(true),
      isCoordinatore: vi.fn().mockReturnValue(false),
      isAmministratoreOrganizzazione: vi.fn().mockReturnValue(false),
      verificacanPermessiMenuAmministrazione: vi.fn().mockReturnValue({ canRead: true }),
      hasPermission: vi.fn().mockReturnValue(true)
    };
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: {} },
        { provide: Router, useValue: router },
        { provide: BsModalService, useValue: modalService },
        { provide: TranslateService, useValue: { instant: (k: string) => k } },
        { provide: ConfigService, useValue: { getConfiguration: () => ({ AppConfig: { GOVAPI: { HOST: 'http://api' } } }) } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: utils },
        { provide: AuthenticationService, useValue: auth }
      ]
    });
  });

  afterEach(() => {
    history.replaceState(null, '');
    vi.restoreAllMocks();
  });

  it('should load the group with its path, read from the list filtered on the group', () => {
    const c = crea('g1');
    expect(apiService.getDetails).toHaveBeenCalledWith('gruppi', 'g1');
    expect(apiService.getList).toHaveBeenCalledWith('gruppi', { params: { id_gruppo: 'g1' } });
    expect(c.gruppo()).toEqual(gruppo);
    expect(c.testoPercorso()).toBe('Servizi INPS');
    expect(c.isEdit()).toBe(false);
    expect(c.registroVisibile).toBe(true);
    expect(c.rottaRegistro()).toEqual(['/gruppi', 'g1', 'registro-operazioni']);
    expect(c.breadcrumbs().map((b: any) => b.label)).toEqual(['APP.TITLE.Configurations', 'APP.TITLE.Groups', 'WAAS']);
  });

  it('should hide the operations log to who does not see the operations of others', () => {
    auth.isGestore.mockReturnValue(false);
    expect(crea('g1').registroVisibile).toBe(false);
  });

  it('should show the delete action with the edit and delete permissions', () => {
    expect(crea('g1').eliminaVisibile).toBe(true);
  });

  it('should hide the delete action without the delete permission', () => {
    auth.hasPermission.mockImplementation((_m: string, azione: string) => azione !== 'delete');
    expect(crea('g1').eliminaVisibile).toBe(false);
  });

  it('should keep the parent when saving the changes', () => {
    const c = crea('g1');
    c.modifica();
    expect(c.formGroup.value.id_gruppo_padre).toBe('p1');
    c.formGroup.patchValue({ nome: 'WAAS 2' });
    c.salva();
    expect(apiService.putElement).toHaveBeenCalledWith('gruppi', 'g1', expect.objectContaining({ padre: 'p1', nome: 'WAAS 2', tipo: 'API' }));
    expect(c.isEdit()).toBe(false);
    expect(apiService.getDetails).toHaveBeenCalledTimes(2);
  });

  it('should open the edit mode when asked by the list', () => {
    history.replaceState({ modifica: true }, '');
    expect(crea('g1').isEdit()).toBe(true);
  });

  it('should show the save error and stay in edit mode', () => {
    apiService.putElement.mockReturnValue(throwError(() => ({ status: 400 })));
    const c = crea('g1');
    c.modifica();
    c.salva();
    expect(c.errore()).toBe('Errore');
    expect(c.isEdit()).toBe(true);
  });

  it('should create a child group and open its page', () => {
    const c = crea('new', { padre: 'p1' });
    expect(c.isNew()).toBe(true);
    expect(c.isEdit()).toBe(true);
    expect(c.formGroup.value.id_gruppo_padre).toBe('p1');
    expect(c.formGroup.value.id_gruppo_padre_label).toBe('Servizi INPS');
    c.formGroup.patchValue({ nome: 'Nuovo' });
    c.salva();
    expect(apiService.postElement).toHaveBeenCalledWith('gruppi', expect.objectContaining({ padre: 'p1', nome: 'Nuovo' }));
    expect(router.navigate).toHaveBeenCalledWith(['/gruppi', 'nuovo'], { replaceUrl: true });
  });

  it('should show the created group read only when its page is opened', () => {
    const paramMap = new Subject<any>();
    TestBed.overrideProvider(ActivatedRoute, { useValue: { paramMap, snapshot: { queryParamMap: convertToParamMap({}) } } });
    const c = TestBed.runInInjectionContext(() => new GruppoDetailsComponent());
    c.ngOnInit();
    paramMap.next(convertToParamMap({ id: 'new' }));
    expect(c.isEdit()).toBe(true);
    paramMap.next(convertToParamMap({ id: 'g1' }));
    expect(c.isNew()).toBe(false);
    expect(c.isEdit()).toBe(false);
  });

  it('should go back to the list when the creation is cancelled', () => {
    const c = crea('new');
    expect(c.formGroup.value.id_gruppo_padre).toBeNull();
    c.annulla();
    expect(router.navigate).toHaveBeenCalledWith(['/gruppi']);
  });

  it('should not offer the group and its descendants as parent', () => {
    modalService.show.mockReturnValue({ content: { onClose: of([{ id_gruppo: 'p9', nome: 'Altro' }]) } });
    const c = crea('g1');
    c.modifica();
    c.scegliPadre();
    const _esclusi = modalService.show.mock.calls[0][1].initialState.notSelectable.map((g: any) => g.id_gruppo);
    expect(_esclusi).toEqual(['g1', 'g2', 'g3']);
    expect(c.formGroup.value.id_gruppo_padre).toBe('p9');
    c.togliPadre();
    expect(c.formGroup.value.id_gruppo_padre).toBeNull();
  });

  it('should not delete a group with children', () => {
    const c = crea('g1');
    expect(c.haFigli()).toBe(true);
    c.elimina();
    expect(apiService.deleteElement).not.toHaveBeenCalled();
  });

  it('should delete a group without children and go back to the list', () => {
    apiService.getDetails.mockReturnValue(of({ ...gruppo, figli: [] }));
    const c = crea('g1');
    c.elimina();
    expect(apiService.deleteElement).toHaveBeenCalledWith('gruppi', 'g1');
    expect(router.navigate).toHaveBeenCalledWith(['/gruppi']);
  });

  it('should read the new logo, marked as new when the group exists', () => {
    const c = crea('g1');
    c.modifica();
    c.onImageLoaded('data:image/png;base64,abc');
    expect(c.formGroup.value.immagine).toEqual({ content_type: 'image/png', content: 'abc', tipo_documento: 'nuovo' });
    c.onImageLoaded(null);
    expect(c.formGroup.value.immagine).toBeNull();
  });
});

describe('gruppo-details: funzioni', () => {
  it('should confirm the saved logo by uuid and send the root as null parent', () => {
    const _corpo = corpoGruppo({ id_gruppo_padre: null, nome: 'A', tipo: 'API', immagine: { uuid: 'u1', filename: 'x.png' } });
    expect(_corpo.padre).toBeNull();
    expect(_corpo.immagine).toEqual({ tipo_documento: 'uuid', uuid: 'u1' });
    expect(corpoGruppo({ nome: 'A', tipo: 'API', immagine: null }).immagine).toBeNull();
  });

  it('should list the group and all its descendants', () => {
    expect(gruppoEDiscendenti(null)).toEqual([]);
    expect(gruppoEDiscendenti({ id_gruppo: 'a', figli: [{ id_gruppo: 'b', figli: [{ id_gruppo: 'c' }] }, { id_gruppo: 'd' }] })
      .map((g: any) => g.id_gruppo)).toEqual(['a', 'b', 'c', 'd']);
  });
});
