import { Component } from '@angular/core';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { NbContextMenuDirective } from '@nebular/theme';

import { MenuKeysDirective } from './menu-keys.directive';

@Component({ template: '<button nbContextMenu ngxMenuKeys>Menu</button>', standalone: false })
class HostComponent { }

describe('MenuKeysDirective', () => {
  let menu: jasmine.SpyObj<NbContextMenuDirective>;
  let button: HTMLButtonElement;
  let overlay: HTMLElement;
  const press = (key: string) =>
    document.activeElement.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true }));

  beforeEach(() => {
    menu = jasmine.createSpyObj('NbContextMenuDirective', ['hide']);
    TestBed.configureTestingModule({
      declarations: [HostComponent, MenuKeysDirective],
      providers: [{ provide: NbContextMenuDirective, useValue: menu }],
    });
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    button = fixture.nativeElement.querySelector('button');
    document.body.appendChild(fixture.nativeElement);
    // what Nebular puts on the page: entries without an address, which the keyboard cannot reach
    overlay = document.createElement('nb-context-menu');
    overlay.innerHTML = '<a>Profile</a><a>Log out</a>';
    document.body.appendChild(overlay);
  });
  afterEach(() => overlay.remove());

  it('goes to the first entry, moves with the arrows and chooses with Enter', fakeAsync(() => {
    const chosen: string[] = [];
    overlay.addEventListener('click', event => chosen.push((event.target as HTMLElement).textContent));
    button.click();
    tick();
    expect(document.activeElement.textContent).toBe('Profile');
    press('ArrowDown');
    press('Enter');
    expect(chosen).toEqual(['Log out']);
  }));

  it('closes with Esc and returns to the button', fakeAsync(() => {
    button.click();
    tick();
    press('Escape');
    expect(menu.hide).toHaveBeenCalled();
    expect(document.activeElement).toBe(button);
  }));

  it('leaves the focus alone when the mouse opened it', fakeAsync(() => {
    button.dispatchEvent(new MouseEvent('click', { detail: 1 }));
    tick();
    expect(document.activeElement).not.toBe(overlay.querySelector('a'));
  }));
});
