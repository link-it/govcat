import { describe, it, expect, vi, beforeEach } from 'vitest';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { NavigaDirective } from './naviga.directive';
import { NavigationService } from '@app/services/navigation.service';

@Component({
  standalone: true,
  imports: [NavigaDirective],
  template: `<button type="button" [appNaviga]="['/domini', 'd1', 'registro-operazioni']">Registro</button>`
})
class OspiteComponent {}

describe('NavigaDirective', () => {
  let navigation: any;
  let button: HTMLButtonElement;

  beforeEach(() => {
    navigation = { navigateWithEvent: vi.fn() };
    TestBed.configureTestingModule({
      imports: [OspiteComponent],
      providers: [{ provide: NavigationService, useValue: navigation }]
    });
    const fixture = TestBed.createComponent(OspiteComponent);
    fixture.detectChanges();
    button = fixture.nativeElement.querySelector('button');
  });

  it('should navigate with the click event, so that Ctrl/Cmd opens a new tab', () => {
    const event = new MouseEvent('click', { ctrlKey: true });
    button.dispatchEvent(event);
    expect(navigation.navigateWithEvent).toHaveBeenCalledWith(event, ['/domini', 'd1', 'registro-operazioni']);
  });

  it('should handle the middle button and ignore the other auxiliary buttons', () => {
    button.dispatchEvent(new MouseEvent('auxclick', { button: 2 }));
    expect(navigation.navigateWithEvent).not.toHaveBeenCalled();
    button.dispatchEvent(new MouseEvent('auxclick', { button: 1 }));
    expect(navigation.navigateWithEvent).toHaveBeenCalledTimes(1);
  });
});
