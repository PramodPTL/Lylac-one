/** WCAG 2.1 contrast of the design tokens, read from the page like a component does. */
const token = (name: string) =>
  getComputedStyle(document.documentElement).getPropertyValue(`--ly-color-${name}`).trim();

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

describe('design tokens', () => {
  const pairs: [string, string, number][] = [
    ['text', 'bg', 4.5],
    ['text', 'surface', 4.5],
    ['text-muted', 'bg', 4.5],
    ['text-muted', 'surface', 4.5],
    ['accent', 'bg', 4.5],
    ['accent', 'surface', 4.5],
    ['accent', 'accent-soft', 4.5],
    ['on-accent', 'accent', 4.5],
    ['on-accent', 'accent-hover', 4.5],
    ['success-text', 'success-bg', 4.5],
    ['pending-text', 'pending-bg', 4.5],
    ['danger-text', 'danger-bg', 4.5],
    ['danger-text', 'surface', 4.5],
    ['neutral-text', 'neutral-bg', 4.5],
    ['border-control', 'surface', 3],
  ];

  pairs.forEach(([text, background, least]) => {
    it(`${text} on ${background} reaches ${least}:1`, () => {
      const [a, b] = [token(text), token(background)].map(full);
      expect(a).toMatch(/^#[0-9a-f]{6}$/i);
      expect(b).toMatch(/^#[0-9a-f]{6}$/i);
      expect(contrast(a, b)).toBeGreaterThanOrEqual(least);
    });
  });
});
