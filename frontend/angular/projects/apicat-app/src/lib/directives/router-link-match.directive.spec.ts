import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { RouterLinkMatchDirective, primoSegmento } from './router-link-match.directive';
import { ElementRef, QueryList } from '@angular/core';
import { Subject } from 'rxjs';

describe('RouterLinkMatchDirective', () => {
  let directive: RouterLinkMatchDirective;
  let element: HTMLDivElement;
  let mockRenderer: any;
  let mockRouter: any;
  let routerEvents$: Subject<any>;

  beforeEach(() => {
    element = document.createElement('div');
    routerEvents$ = new Subject();
    mockRouter = {
      events: routerEvents$.asObservable(),
      navigated: true,
      url: '/servizi/list'
    };
    mockRenderer = {
      addClass: vi.fn(),
      removeClass: vi.fn()
    };
    directive = new RouterLinkMatchDirective(mockRouter, mockRenderer, new ElementRef(element));
  });

  afterEach(() => {
    directive.ngOnDestroy();
  });

  it('should create', () => {
    expect(directive).toBeTruthy();
  });

  it('should accept match expression object', () => {
    expect(() => {
      directive.routerLinkMatch = { 'active': '/servizi' };
    }).not.toThrow();
  });

  it('should throw for non-object match expression', () => {
    expect(() => {
      directive.routerLinkMatch = 'invalid' as any;
    }).toThrow(TypeError);
  });

  const attivaSu = async (url: string, match: string): Promise<boolean> => {
    mockRouter.url = url;
    directive.routerLinkMatch = { 'active': match };
    directive.links = new QueryList();
    directive.linksWithHrefs = new QueryList();
    directive.ngOnChanges();
    await Promise.resolve();
    return mockRenderer.addClass.mock.calls.some((c: any[]) => c[1] === 'active');
  };

  it('should extract the first segment of the url', () => {
    expect(primoSegmento('/servizi/1/registro-operazioni?page=2#x')).toBe('servizi');
    expect(primoSegmento('/domini;a=1/2')).toBe('domini');
    expect(primoSegmento('')).toBe('');
  });

  it('should match the section of the url', async () => {
    expect(await attivaSu('/servizi/1/registro-operazioni', 'servizi|servizi-generici')).toBe(true);
  });

  it('should not match names found deeper in the url', async () => {
    expect(await attivaSu('/servizi/1/registro-operazioni', 'gruppi|domini|registro-operazioni')).toBe(false);
  });

  it('should not match a section that only contains the name', async () => {
    expect(await attivaSu('/servizi-generici/1', 'servizi')).toBe(false);
    mockRenderer.addClass.mockClear();
    expect(await attivaSu('/miei-domini', 'domini')).toBe(false);
  });

  it('should match the full registry', async () => {
    expect(await attivaSu('/registro-operazioni?tab=servizi', 'registro-operazioni')).toBe(true);
  });

  it('should cleanup subscriptions on destroy', () => {
    expect(() => directive.ngOnDestroy()).not.toThrow();
  });
});
