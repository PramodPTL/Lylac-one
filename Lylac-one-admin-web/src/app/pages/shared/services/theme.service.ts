import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';

/** The themes of the picker, in its order. The colours of each are in `@theme/styles/_tokens.scss`. */
export const THEMES = [
  { id: 'light', name: 'THEME.LIGHT' },
  { id: 'midnight', name: 'THEME.MIDNIGHT' },
  { id: 'lilac', name: 'THEME.LILAC' },
  { id: 'mint', name: 'THEME.MINT' },
  { id: 'navy', name: 'THEME.NAVY' },
  { id: 'sand', name: 'THEME.SAND' },
  { id: 'contrast', name: 'THEME.CONTRAST' },
] as const;

export type ThemeId = typeof THEMES[number]['id'];

/** Also read by assets/theme-init.js, before Angular starts. */
export const THEME_KEY = 'lylac-admin-theme';

/** The colours of the admin's own screens: the choice of this browser, not of the store. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly theme$: Observable<ThemeId>;

  private readonly theme = new BehaviorSubject<ThemeId>(this.saved());

  constructor() {
    this.theme$ = this.theme.asObservable();
    this.apply(this.theme.value);
  }

  use(id: ThemeId) {
    this.apply(id);
    try {
      localStorage.setItem(THEME_KEY, id);
    } catch {
      // storage is blocked: the choice lasts until the page is left
    }
    this.theme.next(id);
  }

  private apply(id: ThemeId) {
    document.documentElement.setAttribute('data-theme', id);
  }

  private saved(): ThemeId {
    try {
      const saved = localStorage.getItem(THEME_KEY);
      return THEMES.find(({ id }) => id === saved)?.id ?? 'light';
    } catch {
      return 'light';
    }
  }
}
