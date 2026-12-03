import { describe, it, expect, vi, beforeEach } from 'vitest';
import { WorkflowComponent } from './workflow.component';

describe('WorkflowComponent', () => {
  let component: WorkflowComponent;
  const mockAuthService = {
    getRequiredProfiles: vi.fn().mockImplementation((e: any) => [...new Set((e?.client_richiesti || []).map((c: any) => c?.profilo).filter(Boolean))]),
    canChangeStatus: vi.fn().mockReturnValue(false),
    isGestore: vi.fn().mockReturnValue(false),
    isCoordinatore: vi.fn().mockReturnValue(false),
    isAmministratoreOrganizzazione: vi.fn().mockReturnValue(false),
    canArchiviare: vi.fn().mockReturnValue(false),
  } as any;

  const mockConfigService = { getConfiguration: vi.fn().mockReturnValue({ AppConfig: {} }) } as any;
  const mockModalService = { show: vi.fn() } as any;
  const mockRouter = { navigate: vi.fn() } as any;

  beforeEach(() => {
    component = new WorkflowComponent(mockAuthService, mockConfigService, mockModalService, mockRouter);
    vi.clearAllMocks();
    mockConfigService.getConfiguration.mockReturnValue({ AppConfig: {} });
  });

  it('should be created', () => {
    expect(component).toBeTruthy();
  });

  it('should have default showStatus false', () => {
    expect(component.showStatus).toBe(false);
  });

  it('should initialize with archiviato status', () => {
    component.data = { stato: 'archiviato', stato_precedente: 'pubblicato' };
    component.workflow = { cambi_stato: [] };
    component.config = { options: { status: { values: {} } } };
    component.ngOnInit();
    expect(component._currentStatus).toBe('archiviato');
    expect(component._previousStatus).toEqual({ nome: 'pubblicato' });
  });

  it('should initialize with non-archiviato status', () => {
    component.data = { stato: 'bozza' };
    component.workflow = { cambi_stato: [{ stato_attuale: 'bozza', stato_successivo: 'pubblicato' }] };
    component.config = { options: { status: { values: { bozza: { label: 'Bozza' } } } } };
    component.ngOnInit();
    expect(component._currentStatus).toBe('bozza');
    expect(component._cambioStato).toEqual({ stato_attuale: 'bozza', stato_successivo: 'pubblicato' });
  });

  it('should emit action on onAction', () => {
    const spy = vi.fn();
    component.action.subscribe(spy);
    component.onAction('change', 'pubblicato');
    expect(spy).toHaveBeenCalledWith({ action: 'change', status: 'pubblicato' });
  });

  it('should delegate isActionEnabled to authService', () => {
    component.module = 'servizi';
    component.data = { stato: 'bozza' };
    component.grant = { ruoli: ['referente_servizio'] } as any;
    component.isActionEnabled('stato_successivo');
    expect(mockAuthService.canChangeStatus).toHaveBeenCalledWith('servizi', 'bozza', 'stato_successivo', ['referente_servizio'], '', []);
  });

  it('should block the transitions to production states when produzioneBloccata', () => {
    mockAuthService.canChangeStatus.mockReturnValue(true);
    component.module = 'adesione';
    component.data = { stato: 'bozza' };
    component._cambioStato = { stato_successivo: { nome: 'richiesto_collaudo' } };
    component.produzioneBloccata = true;
    expect(component._isActionEnabledMapper('stati_ulteriori', 'richiesto_produzione_senza_collaudo')).toBe(false);
    expect(component._isActionEnabledMapper('stato_successivo')).toBe(true);
    component.produzioneBloccata = false;
    expect(component._isActionEnabledMapper('stati_ulteriori', 'richiesto_produzione_senza_collaudo')).toBe(true);
    mockAuthService.canChangeStatus.mockReturnValue(false);
  });

  it('should delegate isGestore to authService', () => {
    component.grant = { ruoli: ['gestore'] } as any;
    component.isGestore();
    expect(mockAuthService.isGestore).toHaveBeenCalledWith(['gestore']);
  });

  it('should delegate canArchiviare to authService', () => {
    component.module = 'servizi';
    component.data = { stato: 'pubblicato' };
    component.grant = { ruoli: ['gestore'] } as any;
    component.canArchiviare();
    expect(mockAuthService.canArchiviare).toHaveBeenCalledWith('servizi', 'pubblicato', ['gestore']);
  });

  it('should _hasActions return true if gestore', () => {
    component.data = { stato: 'bozza' };
    component.module = 'servizi';
    component.grant = { ruoli: ['gestore'] } as any;
    mockAuthService.isGestore.mockReturnValue(true);
    expect(component._hasActions()).toBe(true);
  });

  describe('storico degli stati', () => {
    const avvia = (workflowConfig: any, module = 'servizio', data: any = { id_servizio: 's1', stato: 'bozza', nome: 'Servizio', versione: 2 }) => {
      mockConfigService.getConfiguration.mockReturnValue({ AppConfig: { Workflow: workflowConfig } });
      component.module = module;
      component.data = data;
      component.workflow = { cambi_stato: [{ stato_attuale: 'bozza', stato_successivo: { nome: 'pubblicato' } }] };
      component.config = { options: { status: { values: { bozza: { background: '#ddd' } } } } };
      component.ngOnInit();
    };

    it('should add the item only when enabled and with the entity id', () => {
      avvia({ showStatusHistory: true });
      expect(component._storicoAttivo).toBe(true);
      avvia({ showStatusHistory: false });
      expect(component._storicoAttivo).toBe(false);
      avvia({ showStatusHistory: true }, 'adesione', { stato: 'bozza' });
      expect(component._storicoAttivo).toBe(false);
    });

    it('should open the side panel with the entity, the status colors and the mock flag', () => {
      avvia({ showStatusHistory: true, statusHistoryMock: true });
      component.apriStorico();
      expect(mockModalService.show).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({
        class: 'modal-drawer-end',
        initialState: expect.objectContaining({
          modulo: 'servizio', sottotitolo: 'Servizio v. 2', mock: true, stati: { bozza: { background: '#ddd' } }
        })
      }));
    });

    it('should describe the subscription with requester and service', () => {
      avvia({ showStatusHistory: true }, 'adesione', { id_adesione: 'a1', stato: 'bozza', soggetto: { nome: 'Ente' }, servizio: { nome: 'Servizio', versione: 1 } });
      component.apriStorico();
      expect(mockModalService.show.mock.calls[0][1].initialState.sottotitolo).toBe('Ente · Servizio v. 1');
    });
  });

  describe('registro operazioni', () => {
    const avvia = (module: string, data: any) => {
      component.module = module;
      component.data = data;
      component.workflow = { cambi_stato: [] };
      component.config = { options: { status: { values: {} } } };
      component.ngOnInit();
    };

    it('should add the item of the subscription only for who sees the operations of the others', () => {
      mockAuthService.isGestore.mockReturnValue(false);
      avvia('adesione', { id_adesione: 'a1', stato: 'bozza' });
      expect(component._registroAttivo).toBe(false);
      mockAuthService.isAmministratoreOrganizzazione.mockReturnValue(true);
      avvia('adesione', { id_adesione: 'a1', stato: 'bozza' });
      expect(component._registroAttivo).toBe(true);
      avvia('adesione', { stato: 'bozza' });
      expect(component._registroAttivo).toBe(false);
      avvia('servizio', { id_servizio: 's1', stato: 'bozza' });
      expect(component._registroAttivo).toBe(false);
      mockAuthService.isAmministratoreOrganizzazione.mockReturnValue(false);
    });

    it('should open the log as a child page of the subscription', () => {
      mockAuthService.isGestore.mockReturnValue(true);
      avvia('servizio', { id_servizio: 's1', stato: 'bozza' });
      component.apriRegistro();
      expect(mockRouter.navigate).not.toHaveBeenCalled();
      avvia('adesione', { id_adesione: 'a1', stato: 'bozza' });
      mockRouter.url = '/adesioni/a1';
      component.apriRegistro();
      expect(mockRouter.navigate).toHaveBeenLastCalledWith(['/adesioni', 'a1', 'registro-operazioni']);
      mockRouter.url = '/servizi/s1/adesioni/a1';
      component.apriRegistro();
      expect(mockRouter.navigate).toHaveBeenLastCalledWith(['/servizi', 's1', 'adesioni', 'a1', 'registro-operazioni']);
      mockAuthService.isGestore.mockReturnValue(false);
    });
  });
});
