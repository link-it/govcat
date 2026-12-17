import { describe, it, expect, vi, afterEach } from 'vitest';
import { Tools } from '@linkit/components';
import { ServizioWorkflowWizardComponent } from './servizio-workflow-wizard.component';
import { STEP_WIZARD_SERVIZIO_FALLBACK, STEP_WIZARD_COLLAUDO_SERVIZIO, STEP_WIZARD_PRODUZIONE_SERVIZIO } from './servizio-wizard.config';
import { EMPTY, Subject, of, throwError } from 'rxjs';

describe('ServizioWorkflowWizardComponent - fase iniziale', () => {
  const build = (data: any, requestedFase: string | null = null): any => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.stepWizard = STEP_WIZARD_SERVIZIO_FALLBACK;
    component.data = data;
    component._requestedFase = requestedFase;
    component._initSelectedFase();
    return component;
  };

  it('should open the collaudo phase after creation', () => {
    expect(build({ stato: 'bozza' }, 'api')._selectedFase).toBe('collaudo');
  });

  it('should open the produzione phase after creation when collaudo is skipped', () => {
    expect(build({ stato: 'bozza', skip_collaudo: true }, 'api')._selectedFase).toBe('produzione');
  });

  it('should ignore a requested phase that is skipped', () => {
    expect(build({ stato: 'bozza', skip_collaudo: true }, 'collaudo')._selectedFase).toBe('produzione');
    expect(build({ stato: 'bozza' }, 'collaudo')._selectedFase).toBe('collaudo');
  });

  it('should follow the current state without a requested phase', () => {
    expect(build({ stato: 'bozza', skip_collaudo: true })._selectedFase).toBe('produzione');
    expect(build({ stato: 'richiesto_collaudo' })._selectedFase).toBe('collaudo');
  });

  it('should open a phase with the API list when an API is requested', () => {
    const conApi = (data: any): string => {
      const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
      component.stepWizard = STEP_WIZARD_SERVIZIO_FALLBACK;
      component.data = data;
      component._requestedFase = null;
      component._apiRichiesta = 'a1';
      component._initSelectedFase();
      return component._selectedFase;
    };
    expect(conApi({ stato: 'bozza' })).toBe('collaudo');
    expect(conApi({ stato: 'bozza', skip_collaudo: true })).toBe('produzione');
    expect(conApi({ stato: 'pubblicato_produzione' })).toBe('produzione');
  });
});

describe('ServizioWorkflowWizardComponent - API richiesta dal link', () => {
  const build = (lista: any[]): any => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.servizioApiList = lista;
    component._apiRichiesta = 'a2';
    component._substepApertiDaLink = [];
    component._createApiOpen = true;
    component._configApiId = null;
    component._apiAllegatiOpenId = 'a1';
    return component;
  };

  it('should show the requested API read only, opening the compilation step', () => {
    vi.useFakeTimers();
    const component = build([{ id_api: 'a1' }, { id_api: 'a2' }]);
    component._apriApiRichiesta();
    vi.runAllTimers();
    vi.useRealTimers();
    expect(component._configApiId).toBe('a2');
    expect(component._configApiTab).toBe('info_generali');
    expect(component._configApiStartEdit).toBe(false);
    expect(component._createApiOpen).toBe(false);
    expect(component._apiAllegatiOpenId).toBeNull();
    expect(component._substepApertiDaLink).toEqual(['in_compilazione']);
    expect(component._apiRichiesta).toBeNull();
  });

  it('should ignore an API that is not in the service', () => {
    const component = build([{ id_api: 'a1' }]);
    component._apriApiRichiesta();
    expect(component._configApiId).toBeNull();
    expect(component._apiRichiesta).toBe('a2');
  });
});

describe('ServizioWorkflowWizardComponent - ritorno dalle pagine collegate', () => {
  it('should bring the linked pages back to the management, not to the view', () => {
    localStorage.setItem('SERVIZI_VIEW', 'TRUE');
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component._verificaTrigger$ = new Subject<void>();
    component._destroyRef = { onDestroy: () => () => {} };
    component.translate = { onLangChange: new Subject<any>() };
    component.route = { queryParams: of({}), params: EMPTY };
    component.ngOnInit();
    expect(localStorage.getItem('SERVIZI_VIEW')).toBe('FALSE');
    localStorage.removeItem('SERVIZI_VIEW');
  });
});

describe('ServizioWorkflowWizardComponent - rifiuto (Issue 401)', () => {
  const _configurazione = Tools.Configurazione;
  afterEach(() => { Tools.Configurazione = _configurazione; vi.restoreAllMocks(); });

  const build = (canChange: (type: string) => boolean): any => {
    Tools.Configurazione = { servizio: { workflow: { cambi_stato: [{
      stato_attuale: 'richiesto_collaudo',
      stato_successivo: { nome: 'autorizzato_collaudo', ruoli_abilitati: ['gestore'] },
      stato_precedente: { nome: 'bozza', ruoli_abilitati: ['richiedente', 'gestore'] }
    }] } } };
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.model = 'servizi';
    component.id = 's1';
    component.data = { id_servizio: 's1', nome: 'PetStore', versione: 1, stato: 'richiesto_collaudo' };
    component.stepWizard = STEP_WIZARD_SERVIZIO_FALLBACK;
    component.stepWizardCollaudo = STEP_WIZARD_COLLAUDO_SERVIZIO;
    component._selectedFase = 'collaudo';
    component._grant = { ruoli: ['gestore'] };
    component.authenticationService = {
      canChangeStatus: vi.fn((_m: string, _s: string, type: string) => canChange(type)),
      getRequiredProfiles: vi.fn().mockReturnValue([])
    };
    component.translate = { instant: vi.fn((k: string) => k), currentLang: 'it', getDefaultLang: vi.fn().mockReturnValue('it') };
    component.apiService = { postElementRelated: vi.fn(), getDetails: vi.fn().mockReturnValue(of([])) };
    component.utils = { GetErrorMsg: vi.fn().mockReturnValue('Errore') };
    component._verificaTrigger$ = { next: vi.fn() };
    vi.spyOn(Tools, 'showMessage').mockImplementation(() => {});
    return component;
  };

  it('should offer the rejection in the approval step only to who can also authorize', () => {
    expect(build(() => true).canRifiutare()).toBe(true);
    expect(build((type: string) => type === 'stato_precedente').canRifiutare()).toBe(false);
    const _bozza = build(() => true);
    _bozza.data.stato = 'bozza';
    expect(_bozza.canRifiutare()).toBe(false);
  });

  it('should go back to the previous state and message the service referents', () => {
    const component = build(() => true);
    component.apiService.postElementRelated.mockReturnValue(of({ id_servizio: 's1', stato: 'bozza' }));
    component._rifiutoOpen = true;
    component.onConfermaRifiuto({ oggetto: 'Oggetto', testo: 'Motivo' });
    expect(component.apiService.postElementRelated).toHaveBeenCalledWith('servizi', 's1', 'stato-messaggio', {
      stato: { stato: 'bozza' },
      messaggio: { oggetto: 'Oggetto', testo: 'Motivo', target: ['REFERENTI_SERVIZIO'], includi_tecnici: true }
    });
    expect(component._rifiutoOpen).toBe(false);
    expect(component.data.stato).toBe('bozza');
  });

  it('should keep the form open with the error when the rejection fails', () => {
    const component = build(() => true);
    component.apiService.postElementRelated.mockReturnValue(throwError(() => ({ status: 400 })));
    component._rifiutoOpen = true;
    component.onConfermaRifiuto({ oggetto: 'Oggetto', testo: 'Motivo' });
    expect(component._rifiutoOpen).toBe(true);
    expect(component._rifiutoErrore).toBeTruthy();
    expect(component._changingStatus).toBe(false);
  });
});

describe('ServizioWorkflowWizardComponent - quote nella riga API (Issue #402)', () => {
  const build = (): any => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component._apiRateLimiting = {};
    component._selectedFase = 'collaudo';
    component.servizioApiList = [
      { id_api: 'a1', ruolo: 'erogato_soggetto_dominio' },
      { id_api: 'a2', ruolo: 'erogato_soggetto_aderente' }
    ];
    component.apiService = {
      getDetails: vi.fn().mockReturnValue(of({
        configurazione_collaudo: { rate_limiting: [{ quota: 20, periodo: 'ora' }, { quota: 300, periodo: 'giorno' }] },
        configurazione_produzione: {}
      }))
    };
    component._loadApiRateLimiting();
    return component;
  };

  it('should read the quotas only for the domain APIs, sorted by period, for the phase environment', () => {
    const component = build();
    expect(component.apiService.getDetails).toHaveBeenCalledTimes(1);
    expect(component.apiService.getDetails).toHaveBeenCalledWith('api', 'a1');
    expect(component.apiRateLimiting({ id_api: 'a1' }).map((q: any) => q.periodo)).toEqual(['giorno', 'ora']);
    expect(component.apiRateLimiting({ id_api: 'a2' })).toEqual([]);
    component._selectedFase = 'produzione';
    expect(component.apiRateLimiting({ id_api: 'a1' })).toEqual([]);
  });
});

describe('ServizioWorkflowWizardComponent - errore di cambio stato (Issue 501)', () => {
  afterEach(() => { vi.restoreAllMocks(); vi.useRealTimers(); });

  const build = (fase: string, transizione: string | null): any => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.stepWizard = STEP_WIZARD_SERVIZIO_FALLBACK;
    component.stepWizardCollaudo = STEP_WIZARD_COLLAUDO_SERVIZIO;
    component.stepWizardProduzione = STEP_WIZARD_PRODUZIONE_SERVIZIO;
    component.data = { stato: 'pubblicato_collaudo' };
    component._selectedFase = fase;
    component._cdr = { detectChanges: vi.fn() };
    component._transizionePrincipale = () => (transizione ? { nome: transizione } : null);
    component.selectFase = vi.fn((code: string) => { component._selectedFase = code; });
    return component;
  };
  const erroreVisibileIn = (component: any, fasi: string[]) => {
    const el = { scrollIntoView: vi.fn() };
    vi.spyOn(document, 'getElementById').mockImplementation(() => (fasi.includes(component._selectedFase) ? el as any : null));
    return el;
  };

  it('should stay on the phase showing the status buttons', () => {
    vi.useFakeTimers();
    const component = build('produzione', 'richiesto_produzione');
    const el = erroreVisibileIn(component, ['produzione']);
    component._showStatusError();
    vi.runAllTimers();
    expect(component._selectedFase).toBe('produzione');
    expect(component.selectFase).not.toHaveBeenCalled();
    expect(component._errorFromStatus).toBe(true);
    expect(el.scrollIntoView).toHaveBeenCalled();
  });

  it('should go to the phase of the transition, not to the phase closed by the current state', () => {
    const component = build('info_generali', 'richiesto_produzione');
    erroreVisibileIn(component, ['produzione']);
    component._showStatusError();
    expect(component.selectFase).toHaveBeenCalledWith('produzione');
    expect(component._selectedFase).toBe('produzione');
    expect(component._errorFromStatus).toBe(true);
  });

  it('should leave the error on top of the wizard without status buttons', () => {
    const component = build('info_generali', null);
    erroreVisibileIn(component, []);
    component._showStatusError();
    expect(component._selectedFase).toBe('collaudo');
    expect(component._errorFromStatus).toBe(false);
  });

  it('should map the transition to its phase', () => {
    expect(build('info_generali', 'richiesto_produzione')._faseDellaTransizione()).toBe('produzione');
    expect(build('info_generali', 'richiesto_collaudo')._faseDellaTransizione()).toBe('collaudo');
  });
});

describe('ServizioWorkflowWizardComponent - eliminazione nel menu', () => {
  const build = (data: any, solaLettura = false): any => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.authenticationService = { isSolaLettura: vi.fn().mockReturnValue(solaLettura) };
    component.data = data;
    component._apiListLoaded = true;
    component.servizioApiList = [{ id_api: 'a1' }];
    component._aggiornaEliminazione();
    return component;
  };
  const voci = (component: any) => component._bottomActions.map((m: any) => m.action || m.type);

  it('should add the delete as the last item, separated from the others', () => {
    const component = build({ eliminabile: true });
    expect(voci(component)).toEqual(['divider', 'delete_servizio']);
    const elimina = component._bottomActions[1];
    expect(elimina.danger).toBe(true);
    expect(elimina.ariaDisabled).toBe(false);
    expect(elimina.tooltip).toBe('');
  });

  it('should show the delete inactive with the reason when the service cannot be deleted', () => {
    const component = build({ eliminabile: false });
    const elimina = component._bottomActions[1];
    expect(elimina.ariaDisabled).toBe(true);
    expect(elimina.danger).toBe(true);
    expect(elimina.tooltip).toBe(component._motivoNonEliminabile());
    expect(elimina.tooltip).not.toBe('');
  });

  it('should not show the delete in read-only mode or without the service', () => {
    expect(voci(build({ eliminabile: true }, true))).toEqual([]);
    expect(voci(build(null))).toEqual([]);
  });

  it('should ask for confirmation on the delete action', () => {
    const component: any = Object.create(ServizioWorkflowWizardComponent.prototype);
    component.confirmDeleteServizio = vi.fn();
    component.onActionMonitor({ action: 'delete_servizio' });
    expect(component.confirmDeleteServizio).toHaveBeenCalled();
  });
});
