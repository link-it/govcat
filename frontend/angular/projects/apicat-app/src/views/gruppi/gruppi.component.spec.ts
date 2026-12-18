import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { of } from 'rxjs';
import { Tools } from '@linkit/components';
import { GruppiComponent } from './gruppi.component';

describe('GruppiComponent', () => {
  let component: GruppiComponent;
  const mockRouter = { navigate: vi.fn() } as any;
  const mockConfigService = {
    getConfiguration: vi.fn().mockReturnValue({ AppConfig: { GOVAPI: { HOST: 'http://api' } } }),
    getConfig: vi.fn().mockReturnValue(of({ defaultView: 'card' })),
  } as any;
  const mockTools = {} as any;
  const mockApiService = {
    getList: vi.fn().mockReturnValue(of({ content: [], page: {} })),
    getDetails: vi.fn().mockReturnValue(of({})),
    postElement: vi.fn().mockReturnValue(of({})),
    putElement: vi.fn().mockReturnValue(of({})),
    deleteElement: vi.fn().mockReturnValue(of({})),
  } as any;
  const mockUtils = {
    _queryToHttpParams: vi.fn().mockReturnValue({}),
    GetErrorMsg: vi.fn().mockReturnValue('error'),
    _confirmDelection: vi.fn(),
  } as any;
  const mockAuthService = {
    hasPermission: vi.fn().mockReturnValue(true),
  } as any;

  beforeEach(() => {
    vi.clearAllMocks();
    Tools.ScrollTo = vi.fn();
    Tools.ScrollElement = vi.fn();
    Tools.Configurazione = { gruppo: { max_image_size: 2 } } as any;
    component = new GruppiComponent(
      mockRouter, mockConfigService, mockTools, mockApiService,
      mockUtils, mockAuthService
    );
  });

  afterEach(() => {
    Tools.Configurazione = null;
  });

  it('should be created', () => {
    expect(component).toBeTruthy();
  });

  it('should have static Name', () => {
    expect(GruppiComponent.Name).toBe('GruppiComponent');
  });

  it('should set apiUrl from config', () => {
    expect(component.apiUrl).toBe('http://api');
  });

  it('should have breadcrumbs', () => {
    expect(component.breadcrumbs.length).toBe(2);
  });

  it('should set error messages', () => {
    component._setErrorMessages(true);
    expect(component._error).toBe(true);
    expect(component._message).toBe('APP.MESSAGE.ERROR.Default');
    component._setErrorMessages(false);
    expect(component._error).toBe(false);
    expect(component._message).toBe('APP.MESSAGE.NoResults');
  });

  it('should reset error', () => {
    component._error = true;
    component._errorMsg = 'test';
    (component as any).__resetError();
    expect(component._error).toBe(false);
    expect(component._errorMsg).toBe('');
  });

  it('should navigate on breadcrumb', () => {
    component.onBreadcrumb({ url: '/test' });
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/test']);
  });

  it('should reset scroll', () => {
    component._resetScroll();
    expect(Tools.ScrollElement).toHaveBeenCalledWith('container-scroller', 0);
  });

  it('should convert timestamp to moment', () => {
    expect(component._timestampToMoment(1000)).toEqual(new Date(1000));
    expect(component._timestampToMoment(0)).toBeNull();
  });

  it('should check permission via mapper', () => {
    expect(component._hasPermissioMapper('gruppi', 'write')).toBe(true);
  });

  it('should open the new group page, also as child of a group', () => {
    component._onNew();
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/gruppi', 'new']);
    component.onAction({ action: 'add', item: { id_gruppo: 'p1' } });
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/gruppi', 'new'], { queryParams: { padre: 'p1' } });
  });

  it('should open the group page, in edit mode from the pencil', () => {
    component.onAction({ action: 'link', item: { id_gruppo: 'g1' } });
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/gruppi', 'g1']);
    component.onAction({ action: 'edit', item: { id_gruppo: 'g1' } });
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/gruppi', 'g1'], { state: { modifica: true } });
  });

  it('should handle onAction remove', () => {
    const item = { id_gruppo: '1', nome: 'G' };
    component.onAction({ action: 'remove', item });
    expect(component._currentGroup).toBe(item);
    expect(mockUtils._confirmDelection).toHaveBeenCalled();
  });

  it('should set filter data on search', () => {
    component._onSearch([{ field: 'q', value: 'test' }]);
    expect(component._filterData).toEqual([{ field: 'q', value: 'test' }]);
  });

  it('should reset form', () => {
    component._filterData = [{ field: 'q', value: 'test' }];
    component._resetForm();
    expect(component._filterData).toEqual([]);
  });
});
