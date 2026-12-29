import { THEME_KEY, THEMES, ThemeId, ThemeService } from './theme.service';

describe('ThemeService', () => {
  const shown = () => document.documentElement.getAttribute('data-theme');
  const current = (service: ThemeService) => {
    let theme: ThemeId;
    service.theme$.subscribe(id => theme = id).unsubscribe();
    return theme;
  };

  beforeEach(() => localStorage.removeItem(THEME_KEY));
  afterEach(() => {
    localStorage.removeItem(THEME_KEY);
    document.documentElement.removeAttribute('data-theme');
  });

  it('starts light', () => {
    expect(current(new ThemeService())).toBe('light');
    expect(shown()).toBe('light');
  });

  it('shows and saves the chosen theme', () => {
    const service = new ThemeService();
    THEMES.forEach(({ id }) => {
      service.use(id);
      expect(current(service)).toBe(id);
      expect(shown()).toBe(id);
      expect(localStorage.getItem(THEME_KEY)).toBe(id);
    });
  });

  it('restores the saved theme', () => {
    localStorage.setItem(THEME_KEY, 'midnight');
    expect(current(new ThemeService())).toBe('midnight');
    expect(shown()).toBe('midnight');
  });

  it('corrects a theme that does not exist', () => {
    localStorage.setItem(THEME_KEY, 'neon');
    document.documentElement.setAttribute('data-theme', 'neon');
    expect(current(new ThemeService())).toBe('light');
    expect(shown()).toBe('light');
  });

  it('starts light when storage cannot be read', () => {
    spyOn(Storage.prototype, 'getItem').and.throwError('blocked');
    expect(current(new ThemeService())).toBe('light');
    expect(shown()).toBe('light');
  });

  it('still changes the theme when storage cannot be written', () => {
    const service = new ThemeService();
    spyOn(Storage.prototype, 'setItem').and.throwError('blocked');
    expect(() => service.use('navy')).not.toThrow();
    expect(current(service)).toBe('navy');
    expect(shown()).toBe('navy');
  });
});
