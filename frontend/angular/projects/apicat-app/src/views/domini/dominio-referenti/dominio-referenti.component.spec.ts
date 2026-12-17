import { describe, it, expect, vi, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';
import { of, throwError } from 'rxjs';

import { Tools } from '@linkit/components';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { DominioReferentiComponent } from './dominio-referenti.component';

describe('DominioReferentiComponent', () => {
  let apiService: any;
  let router: any;
  let modalService: any;
  let auth: any;
  let utils: any;
  let params: any;

  const dominio = { id_dominio: 'd1', nome: 'Interno', soggetto_referente: { organizzazione: { id_organizzazione: 'org1' } } };
  const referente = { tipo: 'referente', utente: { id_utente: 'me', nome: 'Claudio', cognome: 'Rossi', email_aziendale: 'c@ente.it' } };
  const tecnico = { tipo: 'referente_tecnico', utente: { id_utente: 't1', nome: 'Giovanni', cognome: 'Bianchi', email: 'g@ente.it' } };

  const crea = (url: string = '/domini/d1/referenti') => {
    router.url = url;
    const c = TestBed.runInInjectionContext(() => new DominioReferentiComponent());
    c.ngOnInit();
    return c;
  };
  const conferma = (risposta: boolean) => modalService.show.mockReturnValue({ content: { onClose: of(risposta) } });

  beforeEach(() => {
    params = { id: 'd1' };
    apiService = {
      getDetails: vi.fn((model: string, id: string, sub?: string) => of(sub === 'referenti' ? { content: [referente, tecnico] } : dominio)),
      deleteElementRelated: vi.fn().mockReturnValue(of({}))
    };
    router = { url: '', navigate: vi.fn(), navigateByUrl: vi.fn() };
    modalService = { show: vi.fn() };
    utils = { GetErrorMsg: vi.fn().mockReturnValue('Il referente del dominio può rimuovere solo i referenti tecnici') };
    auth = {
      canManageReferentiDominio: vi.fn().mockReturnValue(false),
      canRemoveReferenteDominio: vi.fn().mockReturnValue(false),
      getUser: vi.fn().mockReturnValue({ id_utente: 'me' })
    };
    vi.spyOn(Tools, 'OnError').mockImplementation(() => {});
    TestBed.configureTestingModule({
      providers: [
        { provide: ActivatedRoute, useValue: { params: of(params) } },
        { provide: Router, useValue: router },
        { provide: BsModalService, useValue: modalService },
        { provide: TranslateService, useValue: { instant: (k: string) => k } },
        { provide: OpenAPIService, useValue: apiService },
        { provide: UtilService, useValue: utils },
        { provide: AuthenticationService, useValue: auth }
      ]
    });
  });

  it('should load the domain and its referents', () => {
    const c = crea();
    expect(c.id).toBe('d1');
    expect(apiService.getDetails).toHaveBeenCalledWith('domini', 'd1');
    expect(apiService.getDetails).toHaveBeenCalledWith('domini', 'd1', 'referenti', { params: { size: '100' } });
    expect(c.dominio).toEqual(dominio);
    expect(c._idOrganizzazione).toBe('org1');
    expect(c.referenti().length).toBe(2);
    expect(c.spin()).toBe(false);
  });

  it('should signal an error loading the referents', () => {
    apiService.getDetails.mockImplementation((model: string, id: string, sub?: string) => sub === 'referenti' ? throwError(() => ({ status: 500 })) : of(dominio));
    const c = crea();
    expect(c.errore()).toBe(true);
    expect(c.spin()).toBe(false);
    expect(Tools.OnError).toHaveBeenCalled();
  });

  describe('permessi', () => {
    it('should enable the addition from the domain and its referents', () => {
      auth.canManageReferentiDominio.mockReturnValue(true);
      const c = crea();
      expect(auth.canManageReferentiDominio).toHaveBeenCalledWith(dominio, [referente, tecnico]);
      expect(c._canManage).toBe(true);
    });

    it('should offer the removal row by row, only with the addition enabled', () => {
      const c = crea();
      expect(c._canRemove(tecnico)).toBe(false);
      c._canManage = true;
      auth.canRemoveReferenteDominio.mockImplementation((d: any, r: any, riga: any) => riga.tipo === 'referente_tecnico');
      expect(c._canRemove(tecnico)).toBe(true);
      expect(c._canRemove(referente)).toBe(false);
      expect(auth.canRemoveReferenteDominio).toHaveBeenCalledWith(dominio, [referente, tecnico], tecnico);
    });
  });

  describe('aggiunta', () => {
    it('should open and close the inline form', () => {
      const c = crea();
      c.apriAggiunta();
      expect(c._aggiuntaAperta).toBe(true);
      c.chiudiAggiunta();
      expect(c._aggiuntaAperta).toBe(false);
    });

    it('should reload the referents after the addition', () => {
      const c = crea();
      c.apriAggiunta();
      apiService.getDetails.mockClear();
      c.onReferenteAggiunto();
      expect(c._aggiuntaAperta).toBe(false);
      expect(apiService.getDetails).toHaveBeenCalledWith('domini', 'd1', 'referenti', { params: { size: '100' } });
    });
  });

  describe('rimozione', () => {
    it('should remove the referent with its type after the confirmation', () => {
      conferma(true);
      const c = crea();
      apiService.getDetails.mockClear();
      c._deleteReferente(tecnico);
      expect(apiService.deleteElementRelated).toHaveBeenCalledWith('domini', 'd1', 'referenti/t1?tipo_referente=referente_tecnico');
      expect(apiService.getDetails).toHaveBeenCalledWith('domini', 'd1', 'referenti', { params: { size: '100' } });
    });

    it('should do nothing when the confirmation is cancelled', () => {
      conferma(false);
      const c = crea();
      c._deleteReferente(tecnico);
      expect(apiService.deleteElementRelated).not.toHaveBeenCalled();
    });

    it('should show the translated error of a refused removal', () => {
      const spy = vi.spyOn(Tools, 'showMessage').mockImplementation(() => {});
      conferma(true);
      apiService.deleteElementRelated.mockReturnValue(throwError(() => ({ status: 403, error: { detail: 'AUT.403.REFERENTE.DOMINIO.RIMOZIONE' } })));
      const c = crea();
      c._deleteReferente(referente);
      expect(utils.GetErrorMsg).toHaveBeenCalled();
      expect(spy).toHaveBeenCalledWith('Il referente del dominio può rimuovere solo i referenti tecnici', 'danger', true);
    });

    it('should show the generic error without a backend code', () => {
      const spy = vi.spyOn(Tools, 'showMessage').mockImplementation(() => {});
      conferma(true);
      apiService.deleteElementRelated.mockReturnValue(throwError(() => ({ status: 0 })));
      const c = crea();
      c._deleteReferente(tecnico);
      expect(spy).toHaveBeenCalledWith('APP.MESSAGE.ERROR.NoDeleteReferent', 'danger', true);
    });
  });

  describe('contesti', () => {
    it('should lead the breadcrumb to the domains list from the configurations', () => {
      const c = crea('/domini/d1/referenti');
      expect(c.breadcrumbs.map((b: any) => b.url)).toEqual(['', '/domini', '/domini/d1', '']);
      expect(c.breadcrumbs[2].label).toBe('Interno');
    });

    it('should lead the breadcrumb to the organization management', () => {
      params.idDominio = 'd1';
      params.id = 'org1';
      const c = crea('/organizzazione-manage/org1/domini/d1/referenti');
      expect(c._fromOrgManage).toBe(true);
      expect(c._orgManageId).toBe('org1');
      expect(c.breadcrumbs.map((b: any) => [b.label, b.url])).toEqual([
        ['APP.ORGANIZATION_MANAGE.Title', ''], ['APP.ORGANIZATION_MANAGE.TabDomini', '/organizzazione-manage/org1/domini'],
        ['Interno', '/organizzazione-manage/org1/domini/d1'], ['APP.TITLE.ServiceReferents', '']
      ]);
    });

    it('should lead back to the domain in "I miei domini"', () => {
      const c = crea('/miei-domini/d1/referenti');
      expect(c._fromReferente).toBe(true);
      expect(c.breadcrumbs.map((b: any) => b.url)).toEqual(['/miei-domini', '/miei-domini/d1', '']);
      c._onBack();
      expect(router.navigateByUrl).toHaveBeenCalledWith('/miei-domini/d1');
    });

    it('should go back after the self removal that takes away the commands', () => {
      conferma(true);
      const c = crea('/miei-domini/d1/referenti');
      c._deleteReferente(referente);
      expect(router.navigateByUrl).toHaveBeenCalledWith('/miei-domini/d1');
    });

    it('should navigate the breadcrumb urls, with query params as a whole', () => {
      const c = crea();
      c.onBreadcrumb({ url: '/organizzazione-manage/org1/utenti?filtro=da_gestire' });
      expect(router.navigateByUrl).toHaveBeenCalledWith('/organizzazione-manage/org1/utenti?filtro=da_gestire');
      c.onBreadcrumb({ url: '/domini' });
      expect(router.navigate).toHaveBeenCalledWith(['/domini']);
      c.onBreadcrumb({ url: '' });
      expect(router.navigate).toHaveBeenCalledTimes(1);
    });
  });
});
