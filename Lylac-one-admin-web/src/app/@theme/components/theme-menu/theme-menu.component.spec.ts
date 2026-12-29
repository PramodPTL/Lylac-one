import { CdkMenuModule } from '@angular/cdk/menu';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NbOverlayContainerAdapter } from '@nebular/theme';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { THEME_KEY, THEMES, ThemeService } from '../../../pages/shared/services/theme.service';
import { ThemeMenuComponent } from './theme-menu.component';

describe('ThemeMenuComponent', () => {
  let fixture: ComponentFixture<ThemeMenuComponent>;
  let button: HTMLButtonElement;
  let layout: HTMLElement;
  const entries = () => Array.from(document.querySelectorAll<HTMLElement>('[role=menuitemradio]'));
  const checked = () => entries().filter(entry => entry.getAttribute('aria-checked') === 'true');
  const shown = () => document.documentElement.getAttribute('data-theme');
  const press = (key: string, keyCode: number) => {
    const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true });
    // the CDK still reads the old code, which the constructor cannot set
    Object.defineProperty(event, 'keyCode', { value: keyCode });
    document.activeElement.dispatchEvent(event);
    fixture.detectChanges();
  };

  beforeEach(() => {
    localStorage.setItem(THEME_KEY, 'mint');
    TestBed.configureTestingModule(adminTestingModule(ThemeMenuComponent, { imports: [CdkMenuModule] }));
    // Nebular puts every overlay in the nb-layout, which this spec does not have
    document.body.appendChild(layout = document.createElement('div'));
    TestBed.inject(NbOverlayContainerAdapter).setContainer(layout);
    fixture = TestBed.createComponent(ThemeMenuComponent);
    fixture.detectChanges();
    button = fixture.nativeElement.querySelector('button');
  });

  afterEach(() => {
    fixture.destroy();
    layout.remove();
    localStorage.removeItem(THEME_KEY);
    document.documentElement.removeAttribute('data-theme');
  });

  it('lists every theme with its own colours and marks the current one', () => {
    button.click();
    fixture.detectChanges();
    expect(entries().map(entry => entry.textContent.trim())).toEqual(THEMES.map(({ name }) => name));
    expect(entries().length).toBe(7);
    expect(entries().map(entry => entry.querySelector('.ly-swatch').getAttribute('data-theme')))
      .toEqual(THEMES.map(({ id }) => id));
    expect(checked().map(entry => entry.textContent.trim())).toEqual(['THEME.MINT']);
    expect(button.getAttribute('aria-label')).toBe('THEME.TITLE: THEME.MINT');
  });

  it('shows the chosen theme and closes', () => {
    button.click();
    fixture.detectChanges();
    entries()[1].click();
    fixture.detectChanges();
    expect(shown()).toBe('midnight');
    expect(entries().length).toBe(0);
    expect(button.getAttribute('aria-label')).toBe('THEME.TITLE: THEME.MIDNIGHT');
  });

  it('follows a change made elsewhere', () => {
    TestBed.inject(ThemeService).use('sand');
    fixture.detectChanges();
    button.click();
    fixture.detectChanges();
    expect(checked().map(entry => entry.textContent.trim())).toEqual(['THEME.SAND']);
  });

  it('works with the keyboard: arrows, Enter and Esc', () => {
    button.focus();
    press('Enter', 13);
    expect(document.activeElement).toBe(entries()[0]);
    press('ArrowDown', 40);
    press('ArrowDown', 40);
    expect(document.activeElement).toBe(entries()[2]);
    press('Enter', 13);
    expect(shown()).toBe('lilac');
    expect(entries().length).toBe(0);

    button.focus();
    press('Enter', 13);
    expect(entries().length).toBe(7);
    press('Escape', 27);
    expect(entries().length).toBe(0);
    expect(shown()).toBe('lilac');
    expect(document.activeElement).toBe(button);
  });
});
