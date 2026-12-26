import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { NbOverlayContainerAdapter, NbThemeModule } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';
import { of } from 'rxjs';

import { ConfirmService } from '../confirm-dialog/confirm.service';
import { SharedUiModule } from '../shared-ui.module';

@Component({
  template: `<ngx-drawer [open]="open" heading="Edit" [dirty]="dirty" (closed)="open = false">
    <ng-template><input id="inside"></ng-template></ngx-drawer>`,
  standalone: false,
})
class HostComponent {
  open = true;
  dirty = false;
}

describe('DrawerComponent', () => {
  const setUp = (dirty: boolean, discard = false) => {
    const ask = jasmine.createSpy('ask').and.returnValue(of(discard));
    TestBed.configureTestingModule({
      declarations: [HostComponent],
      imports: [NbThemeModule.forRoot(), NbEvaIconsModule, TranslateModule.forRoot(), SharedUiModule],
      providers: [provideRouter([]), { provide: ConfirmService, useValue: { ask } }],
    });
    TestBed.inject(NbOverlayContainerAdapter).setContainer(document.body);
    const fixture = TestBed.createComponent(HostComponent);
    fixture.componentInstance.dirty = dirty;
    fixture.detectChanges();
    const close = () => {
      document.querySelector<HTMLElement>('.ly-drawer header button').click();
      fixture.changeDetectorRef.markForCheck();
      fixture.detectChanges();
    };
    return { ask, close, host: fixture.componentInstance, fixture };
  };
  const shown = () => !!document.querySelector('.ly-drawer #inside');

  afterEach(() => TestBed.resetTestingModule());

  it('holds its content only while it is open', () => {
    const { ask, close, host } = setUp(false);
    expect(shown()).toBeTrue();
    close();
    expect([host.open, shown(), ask.calls.count()]).toEqual([false, false, 0]);
  });

  it('asks before it throws away changes', () => {
    const kept = setUp(true, false);
    kept.close();
    expect([kept.host.open, kept.ask.calls.count()]).toEqual([true, 1]);
    kept.fixture.destroy();
    TestBed.resetTestingModule();

    const dropped = setUp(true, true);
    dropped.close();
    expect(dropped.host.open).toBeFalse();
    dropped.fixture.destroy();
  });

  it('acts on Esc when the key is released, as the dialogs do', () => {
    const { ask, fixture } = setUp(true);
    document.body.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    expect(ask).not.toHaveBeenCalled();
    document.body.dispatchEvent(new KeyboardEvent('keyup', { key: 'Escape', bubbles: true }));
    expect(ask).toHaveBeenCalledTimes(1);
    fixture.destroy();
  });

  it('closes with the page it belongs to', () => {
    setUp(false).fixture.destroy();
    expect(shown()).toBeFalse();
  });
});
