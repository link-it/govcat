import { describe, it, expect, vi, beforeEach } from 'vitest';
import { of } from 'rxjs';
import { MonitorDropdwnComponent, senzaDivisoriIsolati } from './monitor-dropdown.component';

describe('MonitorDropdwnComponent', () => {
  let component: MonitorDropdwnComponent;

  const mockRouter = {
    navigate: vi.fn()
  } as any;

  const mockAuthenticationService = {
    _getConfigModule: vi.fn().mockReturnValue({
      abilitato: true,
      transazioni_abilitate: true,
      statistiche_abilitate: true,
      verifiche_abilitate: true,
      ruoli_abilitati: []
    }),
    hasRole: vi.fn().mockReturnValue(false),
    isGestore: vi.fn().mockReturnValue(false),
    isCoordinatore: vi.fn().mockReturnValue(false),
    isAmministratoreOrganizzazione: vi.fn().mockReturnValue(false)
  } as any;

  const mockConfigService = {
    getConfiguration: vi.fn().mockReturnValue({
      AppConfig: {
        Layout: { showCommunicationsMenu: true }
      }
    })
  } as any;

  const mockApiService = {
    getList: vi.fn().mockReturnValue(of({ content: [] }))
  } as any;

  beforeEach(() => {
    vi.clearAllMocks();
    mockApiService.getList.mockReturnValue(of({ content: [] }));
    mockConfigService.getConfiguration.mockReturnValue({
      AppConfig: {
        Layout: { showCommunicationsMenu: true }
      }
    });
    mockAuthenticationService._getConfigModule.mockReturnValue({
      abilitato: true,
      transazioni_abilitate: true,
      statistiche_abilitate: true,
      verifiche_abilitate: true,
      ruoli_abilitati: []
    });
    mockAuthenticationService.hasRole.mockReturnValue(false);
    component = new MonitorDropdwnComponent(
      mockRouter,
      mockAuthenticationService,
      mockConfigService,
      mockApiService
    );
  });

  it('should be created', () => {
    expect(component).toBeTruthy();
  });

  it('should have default input values', () => {
    expect(component.service_id).toBeNull();
    expect(component.showComunications).toBe(true);
    expect(component.showMonitoring).toBe(true);
    expect(component.showManagement).toBe(true);
    expect(component.returnWeb).toBe(false);
    expect(component.returnWebTitle).toBe('APP.MENU.BackView');
    expect(component.otherActions).toEqual([]);
  });

  it('should set appConfig from configService in constructor', () => {
    expect(component.appConfig).toEqual({
      AppConfig: {
        Layout: { showCommunicationsMenu: true }
      }
    });
  });

  it('should set _showCommunicationsMenuConfig to true when config is true', () => {
    expect(component._showCommunicationsMenuConfig).toBe(true);
  });

  it('should set _showCommunicationsMenuConfig to false when config is false', () => {
    mockConfigService.getConfiguration.mockReturnValue({
      AppConfig: {
        Layout: { showCommunicationsMenu: false }
      }
    });
    const comp = new MonitorDropdwnComponent(mockRouter, mockAuthenticationService, mockConfigService, mockApiService);
    expect(comp._showCommunicationsMenuConfig).toBe(false);
  });

  it('should have default visibility flags', () => {
    expect(component._showMonitoraggio).toBe(true);
    expect(component._showTransazioni).toBe(true);
    expect(component._showStatistiche).toBe(true);
    expect(component._showVerifiche).toBe(true);
  });

  it('should emit action on onAction', () => {
    const emitSpy = vi.spyOn(component.action, 'emit');
    component.onAction({ action: 'comunicazioni' });
    expect(emitSpy).toHaveBeenCalledWith({ action: 'comunicazioni' });
  });

  it('should initialize monitoring flags in ngOnInit', () => {
    component.ngOnInit();
    expect(mockAuthenticationService._getConfigModule).toHaveBeenCalledWith('monitoraggio');
    expect(component._showTransazioni).toBe(true);
    expect(component._showStatistiche).toBe(true);
    expect(component._showVerifiche).toBe(true);
  });

  it('should build menu actions on initMenu', () => {
    component.ngOnInit();
    expect(component._menuActions.length).toBeGreaterThan(0);
  });

  describe('voci di monitoraggio (Issue #418)', () => {
    const voci = () => component._menuActions.filter((m: any) => ['transazioni', 'statistiche', 'verifiche'].includes(m.action) && m.enabled).map((m: any) => m.action);

    it('should follow showMonitoring (grant of the service) and not the general role', () => {
      mockAuthenticationService._getConfigModule.mockReturnValue({
        abilitato: true, ruoli_abilitati: ['referente'],
        transazioni_abilitate: true, statistiche_abilitate: true, verifiche_abilitate: false
      });
      mockAuthenticationService.hasRole.mockReturnValue(false);
      component.showMonitoring = true;
      component.ngOnInit();
      expect(voci()).toEqual(['transazioni', 'statistiche']);
      component.showMonitoring = false;
      component.initMenu();
      expect(voci()).toEqual([]);
    });

    it('should exclude the item of the current page', () => {
      mockAuthenticationService._getConfigModule.mockReturnValue({
        abilitato: true, transazioni_abilitate: true, statistiche_abilitate: true, verifiche_abilitate: false
      });
      component.showMonitoring = true;
      component.currentAction = 'transazioni';
      component.ngOnInit();
      expect(voci()).toEqual(['statistiche']);
    });

    it('should hide the monitoring label when the current page is the only monitoring item', () => {
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, statistiche_abilitate: true });
      component.showMonitoring = true;
      component.currentAction = 'statistiche';
      component.ngOnInit();
      expect(voci()).toEqual([]);
      expect(component._menuActions.find((m: any) => m.title === 'APP.MENU.Monitoring')?.enabled).toBe(false);
    });

    it('should show the item of the view together with the management, not with returnWeb', () => {
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, statistiche_abilitate: true });
      const abilitata = (azione: string) => component._menuActions.find((m: any) => m.action === azione)?.enabled;
      component.showVetrina = true;
      component.ngOnInit();
      expect(abilitata('vetrina')).toBe(true);
      expect(abilitata('gestione')).toBe(true);
      component.returnWeb = true;
      component.initMenu();
      expect(abilitata('vetrina')).toBe(false);
      component.returnWeb = false;
      component.showVetrina = false;
      component.initMenu();
      expect(abilitata('vetrina')).toBe(false);
    });

    it('should show the operations log of the service under the communications, with the same permissions', () => {
      const registro = () => component._menuActions.find((m: any) => m.action === 'registro-operazioni');
      component.showComunications = true;
      component.ngOnInit();
      expect(registro()?.enabled).toBe(false);
      component.showRegistro = true;
      component.initMenu();
      expect(registro()?.enabled).toBe(false);
      mockAuthenticationService.isAmministratoreOrganizzazione.mockReturnValue(true);
      component.initMenu();
      expect(registro()?.enabled).toBe(true);
      const azioni = component._menuActions.map((m: any) => m.action);
      expect(azioni.indexOf('registro-operazioni')).toBe(azioni.indexOf('comunicazioni') + 1);
      component.currentAction = 'registro-operazioni';
      component.initMenu();
      expect(registro()?.enabled).toBe(false);
      mockAuthenticationService.isAmministratoreOrganizzazione.mockReturnValue(false);
    });

    it('should keep the divider after the log when the communications are hidden', () => {
      mockAuthenticationService.isGestore.mockReturnValue(true);
      component.showComunications = false;
      component.showRegistro = true;
      component.showManagement = true;
      component.ngOnInit();
      const i = component._menuActions.findIndex((m: any) => m.action === 'registro-operazioni');
      expect(component._menuActions[i].enabled).toBe(true);
      expect(component._menuActions[i + 1].type).toBe('divider');
      expect(component._menuActions[i + 1].enabled).toBe(true);
      mockAuthenticationService.isGestore.mockReturnValue(false);
    });

    it('should exclude the communications item on the communications page', () => {
      component.showComunications = true;
      component.currentAction = 'comunicazioni';
      component.ngOnInit();
      expect(component._menuActions.find((m: any) => m.action === 'comunicazioni')?.enabled).toBe(false);
    });

    it('should not fail when ruoli_abilitati is missing', () => {
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, transazioni_abilitate: true });
      expect(() => component.ngOnInit()).not.toThrow();
    });
  });

  describe('divisori', () => {
    const voce = (action: string, enabled = true) => ({ type: 'menu', action, enabled });
    const divisore = (enabled = true) => ({ type: 'divider', enabled });
    const visibili = (voci: any[]) => voci.filter((v: any) => v.enabled).map((v: any) => v.type === 'divider' ? '|' : v.action);

    it('should hide the dividers at the start, at the end and in a row', () => {
      const voci = [divisore(), voce('a'), divisore(), voce('x', false), divisore(), voce('b'), divisore()];
      expect(visibili(senzaDivisoriIsolati(voci))).toEqual(['a', '|', 'b']);
    });

    it('should not change the received items', () => {
      const d = divisore();
      senzaDivisoriIsolati([d, voce('a')]);
      expect(d.enabled).toBe(true);
    });

    it('should not leave a lone divider above the bottom actions when the communications are disabled', () => {
      mockConfigService.getConfiguration.mockReturnValue({ AppConfig: { Layout: { showCommunicationsMenu: false } } });
      component = new MonitorDropdwnComponent(mockRouter, mockAuthenticationService, mockConfigService, mockApiService);
      component.showMonitoring = false;
      component.showManagement = false;
      component.bottomActions = [divisore(), voce('configura')];
      component.ngOnInit();
      expect(visibili(component._menuActions)).toEqual(['configura']);
      mockConfigService.getConfiguration.mockReturnValue({ AppConfig: { Layout: { showCommunicationsMenu: true } } });
      component = new MonitorDropdwnComponent(mockRouter, mockAuthenticationService, mockConfigService, mockApiService);
      component.showMonitoring = false;
      component.showManagement = false;
      component.bottomActions = [divisore(), voce('configura')];
      component.ngOnInit();
      expect(visibili(component._menuActions)).toEqual(['comunicazioni', '|', 'configura']);
    });
  });

  describe('voce Audit (Issue #404)', () => {
    const audit = () => component._menuActions.find((m: any) => m.action === 'audit')?.enabled;
    const label = () => component._menuActions.find((m: any) => m.title === 'APP.MENU.Monitoring')?.enabled;
    const proprieta_audit = [{ nome_gruppo: 'PDNDProduzione', nome_proprieta: 'audit', ambiente: 'produzione' }];
    const apiAudit = { id_api: 'a1', proprieta_custom: [{ gruppo: 'PDNDProduzione', proprieta: [{ nome: 'audit', valore: 'AUDIT_REST_02' }] }] };

    beforeEach(() => {
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, audit_abilitato: true, proprieta_audit });
      component.service_id = 's1';
      component._menuAuditAttivo = true;
    });

    it('should keep the item hidden while the audit menu is not active', () => {
      component._menuAuditAttivo = false;
      mockApiService.getList.mockReturnValue(of({ content: [apiAudit] }));
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, audit_abilitato: true, proprieta_audit });
      component.ngOnInit();
      expect(audit()).toBe(false);
      expect(label()).toBeFalsy();
      expect(mockApiService.getList).not.toHaveBeenCalled();
    });

    it('should show the item when the service has an API with audit', () => {
      mockApiService.getList.mockReturnValue(of({ content: [{ id_api: 'a0' }, apiAudit] }));
      component.ngOnInit();
      expect(mockApiService.getList).toHaveBeenCalledWith('api', { params: { id_servizio: 's1', size: '100' } });
      expect(audit()).toBe(true);
      expect(label()).toBe(true);
      component.ngOnChanges({});
      expect(mockApiService.getList).toHaveBeenCalledTimes(1);
    });

    it('should hide the item without APIs with audit, with audit disabled or without showMonitoring', () => {
      component.ngOnInit();
      expect(audit()).toBe(false);
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, audit_abilitato: false, proprieta_audit });
      mockApiService.getList.mockReturnValue(of({ content: [apiAudit] }));
      component.ngOnInit();
      expect(audit()).toBe(false);
      expect(label()).toBeFalsy();
      mockAuthenticationService._getConfigModule.mockReturnValue({ abilitato: true, audit_abilitato: true, proprieta_audit });
      component.service_id = 's2';
      component.showMonitoring = false;
      component.ngOnInit();
      expect(audit()).toBe(false);
      expect(mockApiService.getList).toHaveBeenCalledTimes(1);
    });
  });
});
