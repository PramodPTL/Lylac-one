import { THEMES, ThemeId } from '../../pages/shared/services/theme.service';

/** WCAG 2.1 contrast of the design tokens, read from the page like a component does. */
const luminance = (hex: string): number => {
  const [r, g, b] = [1, 3, 5]
    .map(i => parseInt(hex.substring(i, i + 2), 16) / 255)
    .map(v => v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
};

const contrast = (a: string, b: string): number => {
  const [light, dark] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (light + 0.05) / (dark + 0.05);
};

/** Chrome may shorten #ffffff to #fff. */
const full = (hex: string) => hex.length === 4 ? '#' + [...hex.slice(1)].map(c => c + c).join('') : hex;

/** The style rules of the page, also those inside @media. */
const rules = (list: CSSRuleList): CSSStyleRule[] =>
  [].concat(...Array.from(list).map((rule: any) => rule.selectorText ? [rule] : rules(rule.cssRules || [] as any)));

const tokensOf = (selector: string): string[] => {
  const found = [].concat(...Array.from(document.styleSheets).map(sheet => rules(sheet.cssRules)))
    .filter((rule: CSSStyleRule) => rule.selectorText.replace(/["']/g, '').split(', ').includes(selector));
  return [].concat(...found.map((rule: CSSStyleRule) => Array.from(rule.style)))
    .filter((name: string) => /^--ly-(color|link|icon)-/.test(name)).sort();
};

describe('design tokens', () => {
  const surfaces = ['bg', 'surface', 'neutral-bg'];
  const status = ['success', 'pending', 'danger', 'info'];
  const texts: [string, string][] = [
    ...surfaces.map(on => ['text', on]),
    ['text-muted', 'bg'],
    ['text-muted', 'surface'],
    ...surfaces.map(on => ['neutral-text', on]),
    ...surfaces.map(on => ['accent', on]),
    ...surfaces.map(on => ['accent-hover', on]),
    ['accent', 'accent-soft'],
    ['text', 'accent-soft'],
    ['on-accent', 'accent'],
    ['on-accent', 'accent-hover'],
    ['sidebar-text', 'sidebar'],
    ['sidebar-text', 'sidebar-active'],
    ['sidebar-active-text', 'sidebar'],
    ['sidebar-active-text', 'sidebar-active'],
    ['sidebar-icon', 'sidebar'],
    ...status.map(tone => [`${tone}-text`, `${tone}-bg`]),
    ...[].concat(...status.map(tone => surfaces.map(on => [`${tone}-text`, on]))),
  ] as [string, string][];
  const outlines: [string, string][] = [
    ...surfaces.map(on => ['border-control', on]),
    ...surfaces.map(on => ['focus', on]),
  ] as [string, string][];

  let box: HTMLElement;
  const show = (theme: ThemeId) => box.setAttribute('data-theme', theme);
  const token = (name: string) => full(getComputedStyle(box).getPropertyValue(`--ly-color-${name}`).trim());

  beforeEach(() => document.body.appendChild(box = document.createElement('div')));
  afterEach(() => box.remove());

  THEMES.forEach(({ id }) => {
    const check = (pairs: [string, string][], least: number) => pairs.forEach(([colour, background]) => {
      it(`${id}: ${colour} on ${background} reaches ${least}:1`, () => {
        show(id);
        const [a, b] = [token(colour), token(background)];
        expect(a).toMatch(/^#[0-9a-f]{6}$/i);
        expect(b).toMatch(/^#[0-9a-f]{6}$/i);
        expect(contrast(a, b)).toBeGreaterThanOrEqual(least);
      });
    });
    check(texts, id === 'contrast' ? 7 : 4.5);
    check(outlines, 3);

    it(`${id} defines every token`, () => {
      const all = tokensOf('[data-theme=light]');
      expect(all.length).toBeGreaterThan(20);
      expect(tokensOf(`[data-theme=${id}]`)).toEqual(all);
    });
  });

  it('prints black on white from every theme', () => {
    expect(tokensOf(':root:root')).toEqual(tokensOf('[data-theme=light]'));
    expect(tokensOf('.ly-paper')).toEqual(tokensOf('[data-theme=light]'));
  });
});
