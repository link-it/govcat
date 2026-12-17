import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { Router } from '@angular/router';
import { Subject, of } from 'rxjs';
import { vi } from 'vitest';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';

import { ConfigService, Tools } from '@linkit/components';
import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@services/utils.service';

import { OrganizzazioneManageContesto } from '../organizzazione-manage-contesto.service';
import { OrganizzazioneDominiComponent } from './organizzazione-domini.component';

describe('OrganizzazioneDominiComponent', () => {
  let apiService: any;
  let router: any;
  let modalService: any;
  let ctx: any;

  const crea = () => TestBed.runInInjectionContext(() => new OrganizzazioneDominiComponent());

  beforeEach(() => {
    apiService = {
      getList: vi.fn().mockReturnValue(of({ content: [{ id_dominio: 'd1', nome: 'Dominio' }], page: { totalElements: 1 }, _links: { next: { href: 'next-url' } } })),
      deleteElement: vi.fn().mockReturnValue(of({}))
    };
    router = { navigate: vi.fn() };
    modalService = { show: vi.fn() };
    ctx = {
      id: signal('o1'),
      canManage: vi.fn().mockReturnValue(true),
      canModify: vi.fn().mockReturnValue(true),
      aggiornaConteggi: vi.fn()
    };
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: Router, useValue: router },
        { provide: ConfigService, useValue: { getConfig: vi.fn().mockReturnValue(of({ itemRow: {} })) } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: {
          _removeEmpty: (o: any) => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v != null)),
          _queryToHttpParams: (q: any) => q
        } },
        { provide: TranslateService, useValue: { instant: (k: string) => k } },
        { provide: BsModalService, useValue: modalService },
        { provide: OrganizzazioneManageContesto, useValue: ctx }
      ]
    });
  });

  it('should list the domains and load the next page', () => {
    const c = crea();
    expect(apiService.getList).toHaveBeenCalledWith('domini', { params: {} }, '');
    expect(c.righe().length).toBe(1);
    c.__loadMoreData();
    expect(apiService.getList).toHaveBeenLastCalledWith('domini', undefined, 'next-url');
    expect(c.righe().length).toBe(2);
  });

  it('should open creation and detail inside the organization management', () => {
    const c = crea();
    c.apriAggiunta();
    expect(router.navigate).toHaveBeenCalledWith(['/organizzazione-manage', 'o1', 'domini', 'new']);
    c.apriDettaglio({ id_dominio: 'd1' });
    expect(router.navigate).toHaveBeenCalledWith(['/organizzazione-manage', 'o1', 'domini', 'd1']);
  });

  it('should remove a domain after the confirmation and refresh the counters', () => {
    const onClose = new Subject<boolean>();
    modalService.show.mockReturnValue({ content: { onClose } });
    const c = crea();
    c.confermaRimozione({ id_dominio: 'd1', nome: 'Dominio' });
    onClose.next(true);
    expect(apiService.deleteElement).toHaveBeenCalledWith('domini', 'd1');
    expect(ctx.aggiornaConteggi).toHaveBeenCalled();
  });

  it('should not create or remove domains in read-only mode', () => {
    ctx.canModify.mockReturnValue(false);
    const c = crea();
    c.apriAggiunta();
    c.confermaRimozione({ id_dominio: 'd1' });
    expect(router.navigate).not.toHaveBeenCalled();
    expect(modalService.show).not.toHaveBeenCalled();
  });
});
