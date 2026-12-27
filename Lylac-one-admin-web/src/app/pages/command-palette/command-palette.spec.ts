import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { NbDialogRef } from '@nebular/theme';

import { adminTestingModule } from '../../../testing/admin-testing';
import { CommandPaletteComponent } from './command-palette.component';
import { matching, menuEntries, searches } from './palette-entries';

describe('command palette', () => {
  const menu: any[] = [
    { title: 'Orders', link: '/pages/orders' },
    { title: 'Customers', link: '/pages/customer', hidden: true },
    { title: 'Advanced', children: [
      { title: 'Shipping', children: [{ title: 'Méthodes', link: '/pages/shipping/methods' }] },
      { title: 'Secret', hidden: true, children: [{ title: 'Order secrets', link: '/x' }] },
    ] },
  ];
  const say = (key: string, params: any) => `${key} ${Object.values(params)}`;

  it('lists what the menu shows, never what it hides', () => {
    expect(menuEntries(menu)).toEqual([
      { title: 'Orders', path: '', link: '/pages/orders' },
      { title: 'Méthodes', path: 'Advanced / Shipping', link: '/pages/shipping/methods' },
    ]);
  });

  it('finds words in any order, without accents or capitals', () => {
    expect(matching(menuEntries(menu), 'methodes ADV').map(e => e.link)).toEqual(['/pages/shipping/methods']);
    expect(matching(menuEntries(menu), 'secret')).toEqual([]);
  });

  it('searches only the lists the user may open', () => {
    expect(searches(menuEntries(menu), ' #12 ', say)).toEqual([
      { title: 'PALETTE.OPEN_ORDER 12', link: '/pages/orders/order-details/12' },
      { title: 'PALETTE.FIND_ORDERS #12', link: '/pages/orders', params: { q: '#12' } },
    ]);
    expect(searches([], 'dolo', say)).toEqual([]);
  });

  describe('dialog', () => {
    let fixture: ComponentFixture<CommandPaletteComponent>;
    const close = jasmine.createSpy('close');
    beforeEach(() => {
      TestBed.configureTestingModule(adminTestingModule(CommandPaletteComponent, {
        providers: [{ provide: NbDialogRef, useValue: { close } }],
      }));
      fixture = TestBed.createComponent(CommandPaletteComponent);
      fixture.componentInstance.entries = menuEntries(menu);
      fixture.detectChanges();
    });

    it('moves with the arrows and opens with Enter', () => {
      const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
      const input: HTMLInputElement = fixture.nativeElement.querySelector('input');
      input.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
      fixture.detectChanges();
      expect(input.getAttribute('aria-activedescendant')).toBe('ly-palette-1');
      input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter' }));
      expect(close).toHaveBeenCalled();
      expect(navigate).toHaveBeenCalledWith(['/pages/shipping/methods'], { queryParams: undefined });
    });
  });
});
