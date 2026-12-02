import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { NEVER, of } from 'rxjs';
import { FormControl, FormGroup } from '@angular/forms';
import { Tools } from '@linkit/components';
import { AdesioneCreateComponent } from './adesione-create.component';

/**
 * Test del componente di creazione adesione (FASE 0 wizard-like).
 * Il componente serve il solo flusso "new" (rotta `new/edit`); qui
 * verifichiamo istanziazione, chip riepilogo servizio, costruzione del
 * payload `POST /adesioni`, submit (busy + saveElement) e chiusura.
 */
describe('AdesioneCreateComponent', () => {
  let component: AdesioneCreateComponent;

  const mockRoute = {
    params: of({ id: 'new' }),
    queryParams: of({}),
    data: of({}),
    parent: { params: of({}) },
  } as any;
  const mockRouter = { navigate: vi.fn(), navigateByUrl: vi.fn() } as any;
  const mockTranslate = { instant: vi.fn((k: string) => k) } as any;
  const mockConfigService = {
    getConfiguration: vi.fn().mockReturnValue({
      AppConfig: { Services: { hideVersions: false }, GOVAPI: { HOST: 'http://localhost' } }
    }),
    getConfig: vi.fn().mockReturnValue(of({})),
  } as any;
  const mockTools = {} as any;
  const mockEventsManager = { on: vi.fn(), broadcast: vi.fn() } as any;
  const mockApiService = {
    getDetails: vi.fn().mockReturnValue(of({})),
    getList: vi.fn().mockReturnValue(of({ content: [] })),
    saveElement: vi.fn().mockReturnValue(of({ id_adesione: 'AD1', servizio: { nome: 's' }, soggetto: { nome: 'sog', organizzazione: { id_organizzazione: 'o', nome: 'o' } } })),
  } as any;
  const mockUtils = {
    GetErrorMsg: vi.fn().mockReturnValue('Error'),
  } as any;
  const mockAuthService = {
    isGestore: vi.fn().mockReturnValue(false),
    getUser: vi.fn().mockReturnValue({ id_utente: 'U1', ruolo: 'referente_servizio' }),
    getCurrentSession: vi.fn().mockReturnValue(null),
    getCurrentOrganization: vi.fn().mockReturnValue(null),
  } as any;
  const mockLocation = { back: vi.fn() } as any;

  const newComponent = () => new AdesioneCreateComponent(
    mockRoute, mockRouter, mockTranslate,
    mockConfigService, mockTools, mockEventsManager,
    mockApiService, mockUtils, mockAuthService, mockLocation
  );

  // Tools e` un singleton: salviamo gli static mutati e ripristiniamo in
  // afterEach per non inquinare altri spec file (es. tools.service.spec).
  const _origTools = { OnError: Tools.OnError, showMessage: Tools.showMessage };

  beforeEach(() => {
    vi.clearAllMocks();
    Tools.OnError = vi.fn();
    Tools.showMessage = vi.fn();
    Tools.Configurazione = null;
    component = newComponent();
  });

  afterEach(() => {
    Tools.Configurazione = null;
    Tools.OnError = _origTools.OnError;
    Tools.showMessage = _origTools.showMessage;
  });

  it('should be created', () => {
    expect(component).toBeTruthy();
  });

  it('should have static Name', () => {
    expect(AdesioneCreateComponent.Name).toBe('AdesioneCreateComponent');
  });

  it('should have model set to adesioni', () => {
    expect(component.model).toBe('adesioni');
  });

  it('should expose 3 static fasi-bar steps starting at "info_referenti" (FASE 1)', () => {
    expect(component._fasiBarSteps).toHaveLength(3);
    expect(component._fasiBarSteps[0].code).toBe('info_referenti');
    expect(component._fasiBarSteps[0].stati).toContain('creazione');
    expect(component._fasiCurrent).toBe('creazione');
  });

  describe('creazione del form', () => {
    it('should create the form fields before the configuration is loaded', () => {
      mockConfigService.getConfig.mockReturnValueOnce(NEVER);
      component.ngOnInit();
      expect(component._formGroup.get('id_servizio')).toBeTruthy();
      expect(component._formGroup.get('id_organizzazione')).toBeTruthy();
    });

    it('should preset the service from the query params in the form', () => {
      const route = { ...mockRoute, queryParams: of({ id_servizio: 'S1' }) };
      mockApiService.getDetails.mockReturnValueOnce(NEVER);
      const comp = new AdesioneCreateComponent(
        route, mockRouter, mockTranslate,
        mockConfigService, mockTools, mockEventsManager,
        mockApiService, mockUtils, mockAuthService, mockLocation
      );
      mockConfigService.getConfig.mockReturnValueOnce(NEVER);
      comp.ngOnInit();
      expect(comp._formGroup.get('id_servizio')?.value).toBe('S1');
    });
  });

  describe('_servizioChips', () => {
    it('should be empty when no service is selected', () => {
      component._servizio = null;
      expect(component._servizioChips).toEqual([]);
    });

    it('should build chips for dominio, stato (ok) and visibilita', () => {
      component._servizio = {
        nome: 'Srv', versione: '1',
        dominio: { nome: 'Welfare' },
        stato: 'pubblicato_produzione',
        visibilita: 'pubblico',
      };
      const chips = component._servizioChips;
      expect(chips.map(c => c.label)).toContain('Welfare');
      const stato = chips.find(c => c.icon === 'bi-broadcast');
      expect(stato?.variant).toBe('lnk-pill-ok');
      const vis = chips.find(c => c.icon === 'bi-globe');
      expect(vis?.variant).toBe('lnk-pill-muted');
    });

    it('should mark non-public visibility as warn with lock icon', () => {
      component._servizio = { dominio: { nome: 'D' }, visibilita: 'riservato' };
      const vis = component._servizioChips.find(c => c.icon === 'bi-lock');
      expect(vis?.variant).toBe('lnk-pill-warn');
    });
  });

  describe('_prepareBodySaveAdesione', () => {
    it('should add current user as referente when self-referente is on', () => {
      component._isSelfReferente = true;
      const body = component._prepareBodySaveAdesione({
        id_soggetto: 'S1', id_servizio: 'SRV1', id_logico: null, referente_tecnico: 'RT1',
      });
      expect(body.id_servizio).toBe('SRV1');
      expect(body.referenti).toContainEqual({ id_utente: 'U1', tipo: 'referente' });
      expect(body.referenti).toContainEqual({ id_utente: 'RT1', tipo: 'referente_tecnico' });
      expect(body.id_logico).toBeUndefined(); // null rimosso
    });

    it('should use selected referente when self-referente is off', () => {
      component._isSelfReferente = false;
      const body = component._prepareBodySaveAdesione({
        id_soggetto: 'S1', id_servizio: 'SRV1', referente: 'R9',
      });
      expect(body.referenti).toContainEqual({ id_utente: 'R9', tipo: 'referente' });
      expect(body.referenti).not.toContainEqual({ id_utente: 'U1', tipo: 'referente' });
    });

    it('should set skip_collaudo for a service with skip collaudo or in a *_senza_collaudo state', () => {
      const _body = { id_soggetto: 'S1', id_servizio: 'SRV1' };
      component._servizio = { id_servizio: 'SRV1', skip_collaudo: true, stato: 'pubblicato_produzione' };
      expect(component._prepareBodySaveAdesione({ ..._body }).skip_collaudo).toBe(true);
      component._servizio = { id_servizio: 'SRV1', skip_collaudo: false, stato: 'pubblicato_produzione_senza_collaudo' };
      expect(component._prepareBodySaveAdesione({ ..._body }).skip_collaudo).toBe(true);
      component._servizio = { id_servizio: 'SRV1', skip_collaudo: false, stato: 'pubblicato_produzione' };
      expect(component._prepareBodySaveAdesione({ ..._body }).skip_collaudo).toBeUndefined();
    });
  });

  describe('__onSave', () => {
    it('should set busy, POST adesioni and navigate to the created id', () => {
      component._isSelfReferente = true;
      component.__onSave({ id_soggetto: 'S1', id_servizio: 'SRV1' });
      expect(mockApiService.saveElement).toHaveBeenCalledWith('adesioni', expect.objectContaining({ id_servizio: 'SRV1' }));
      expect(mockRouter.navigate).toHaveBeenCalled();
      expect(component._spin).toBe(false); // observable sincrono -> torna false a fine
    });

    it('should surface the error and clear busy on failure', () => {
      mockApiService.saveElement.mockReturnValueOnce({
        subscribe: ({ error }: any) => error({ error: 'boom' }),
      });
      component.__onSave({ id_soggetto: 'S1', id_servizio: 'SRV1' });
      expect(component._error).toBe(true);
      expect(component._spin).toBe(false);
    });
  });

  it('_onSubmit should save only when editing and form valid', () => {
    const saveSpy = vi.spyOn(component, '__onSave');
    component._isEdit = false;
    component._onSubmit({});
    expect(saveSpy).not.toHaveBeenCalled();
  });

  it('onCloseCreate should go back in history', () => {
    component.onCloseCreate();
    expect(mockLocation.back).toHaveBeenCalled();
  });

  describe('_checkSoggetto con abilita_selezione_soggetto=false', () => {
    beforeEach(() => {
      component.generalConfig = { adesione: { abilita_selezione_soggetto: false } } as any;
      component._formGroup = new FormGroup({
        id_soggetto: new FormControl(null),
        soggetto_nome: new FormControl(null),
        referente: new FormControl(null),
      });
      // 2 soggetti -> ramo "selezione disabilitata o singolo" (else)
      mockApiService.getList.mockReturnValue(of({ content: [{ id_soggetto: 'DEF' }, { id_soggetto: 'B' }] }));
    });

    it('servizio NON intermediato: seleziona il soggetto_default dell\'organizzazione', () => {
      component._servizio = { fruizione: false } as any;
      component._checkSoggetto({ organizzazione: { soggetto_default: { id_soggetto: 'DEF', nome: 'Default' } } });
      expect(component._formGroup.controls.id_soggetto.value).toBe('DEF');
      expect(component._formGroup.controls.soggetto_nome.value).toBe('Default');
    });

    it('servizio intermediato: seleziona il soggetto referente del dominio del servizio', () => {
      component._servizio = { fruizione: true, dominio: { soggetto_referente: { id_soggetto: 'SR1', nome: 'Ref Dominio' } } } as any;
      component._checkSoggetto({ organizzazione: { soggetto_default: { id_soggetto: 'DEF', nome: 'Default' } } });
      expect(component._formGroup.controls.id_soggetto.value).toBe('SR1');
      expect(component._formGroup.controls.soggetto_nome.value).toBe('Ref Dominio');
    });

    it('servizio intermediato, gestore: sceglie fra i soggetti del dominio partendo dal default (Issue 479)', () => {
      mockApiService.getList.mockImplementation((url: string) => of({ content: url.includes('soggetti-api')
        ? [{ id_soggetto: 'SR1', nome: 'Ref Dominio' }, { id_soggetto: 'SB', nome: 'Soggetto B' }]
        : [{ id_soggetto: 'DEF' }, { id_soggetto: 'B' }] }));
      mockAuthService.isGestore.mockReturnValue(true);
      component._servizio = { id_servizio: 'S1', fruizione: true, dominio: { soggetto_referente: { id_soggetto: 'SR1', nome: 'Ref Dominio' } } } as any;
      component._checkSoggetto({ organizzazione: { soggetto_default: { id_soggetto: 'DEF', nome: 'Default' } } });
      expect(mockApiService.getList).toHaveBeenCalledWith('servizi/S1/soggetti-api');
      expect(component._hideSoggettoDropdown).toBe(false);
      expect(component._elencoSoggetti.map((s: any) => s.id_soggetto)).toEqual(['SR1', 'SB']);
      expect(component._formGroup.controls.id_soggetto.enabled).toBe(true);
      expect(component._formGroup.controls.id_soggetto.value).toBe('SR1');
      expect(component._disabled_id_soggetto).toBeNull();
      mockAuthService.isGestore.mockReturnValue(false);
      mockApiService.getList.mockReset().mockReturnValue(of({ content: [] }));
    });

    it('servizio intermediato, non gestore: soggetto di default bloccato senza scelta (Issue 479)', () => {
      mockApiService.getList.mockImplementation((url: string) => of({ content: url.includes('soggetti-api')
        ? [{ id_soggetto: 'SR1', nome: 'Ref Dominio' }, { id_soggetto: 'SB', nome: 'Soggetto B' }]
        : [{ id_soggetto: 'DEF' }, { id_soggetto: 'B' }] }));
      component._servizio = { id_servizio: 'S1', fruizione: true, dominio: { soggetto_referente: { id_soggetto: 'SR1', nome: 'Ref Dominio' } } } as any;
      component._checkSoggetto({ organizzazione: { soggetto_default: { id_soggetto: 'DEF', nome: 'Default' } } });
      expect(mockApiService.getList).not.toHaveBeenCalledWith('servizi/S1/soggetti-api');
      expect(component._hideSoggettoDropdown).toBe(true);
      expect(component._formGroup.controls.id_soggetto.disabled).toBe(true);
      mockApiService.getList.mockReset().mockReturnValue(of({ content: [] }));
    });
  });

  describe('servizio intermediato (Issue #426)', () => {
    const orgEnte = { id_organizzazione: 'ORG-ENTE', nome: 'Ente' };
    const intermediato = { id_servizio: 'S1', fruizione: true, multi_adesione: false, dominio: { soggetto_referente: { id_soggetto: 'SR1', nome: 'Ente', organizzazione: orgEnte } } } as any;

    beforeEach(() => {
      component._formGroup = new FormGroup({
        id_organizzazione: new FormControl('ORG-SESSIONE'),
        id_soggetto: new FormControl(null),
        soggetto_nome: new FormControl(null),
        referente: new FormControl(null),
        id_logico: new FormControl(null)
      });
      mockApiService.getList.mockReturnValue(of({ content: [] }));
    });

    it('should lock organization and subject to the referent of the domain', async () => {
      const referente = vi.spyOn(component as any, 'isCurrentUserReferenteServizio');
      await component._onChangeServizio(intermediato);
      const org = component._formGroup.get('id_organizzazione');
      expect(org?.value).toBe('ORG-ENTE');
      expect(org?.disabled).toBe(true);
      expect(component._lockedOrgNome).toBe('Ente');
      expect(component._orgIntermediato).toBe(true);
      expect(component._formGroup.controls['id_soggetto'].value).toBe('SR1');
      expect(component._disabled_id_soggetto).toBe('SR1');
      expect(referente).not.toHaveBeenCalled();
    });

    it('should not lock the organization for a service that is not intermediated', () => {
      component._servizio = { ...intermediato, fruizione: false };
      expect(component._bloccaOrganizzazioneIntermediato()).toBe(false);
      expect(component._formGroup.get('id_organizzazione')?.value).toBe('ORG-SESSIONE');
      expect(component._formGroup.get('id_organizzazione')?.enabled).toBe(true);
    });

    it('should go back to the session organization when moving to a service that is not intermediated', async () => {
      await component._onChangeServizio(intermediato);
      const profilo = vi.spyOn(component, '_loadProfilo').mockImplementation(() => {});
      vi.spyOn(component as any, 'isCurrentUserReferenteServizio').mockResolvedValue(true);
      await component._onChangeServizio({ ...intermediato, fruizione: false });
      expect(component._orgIntermediato).toBe(false);
      expect(component._formGroup.get('id_organizzazione')?.enabled).toBe(true);
      expect(profilo).toHaveBeenCalled();
    });
  });
});
