/**
 * How the storefront fills in and draws a store's theme, for the preview. The standard values and the
 * readable-text rule repeat `modules/store/lib/storeExperience.ts` and `lib/color.ts` of the storefront;
 * change them together.
 */
import { ThemeSettings } from '../storefront-settings';

export interface PreviewTheme {
  primary: string;
  secondary: string;
  background: string;
  dark: string;
  font: string;
  radius: string;
  header: string;
  onPrimary: string;
  onDark: string;
  onHero: string;
}

const WHITE = '#FFFFFF';
const NEAR_BLACK = '#111827';

/** Red, green and blue of a #rgb or #rrggbb colour, or null for anything else. */
const parse = (color: string): number[] | null => {
  const match = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i.exec(color);
  if (!match) {
    return null;
  }
  const hex = match[1].length === 3 ? match[1].replace(/./g, c => c + c) : match[1];
  return [0, 2, 4].map(at => parseInt(hex.slice(at, at + 2), 16));
};

const luminance = (color: string): number => {
  const [r, g, b] = parse(color).map(value => {
    const c = value / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
};

const contrast = (a: string, b: string): number => {
  const [light, dark] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (light + 0.05) / (dark + 0.05);
};

/** White where white is readable enough, else whichever of white and near-black reads better. */
export const readableTextOn = (background: string, ratio = 4.5): string => {
  const white = contrast(background, WHITE);
  return white >= ratio || white >= contrast(background, NEAR_BLACK) ? WHITE : NEAR_BLACK;
};

/** The theme as shoppers would see it: an empty or half-typed value shows the standard one. */
export const previewTheme = (theme: ThemeSettings | null | undefined): PreviewTheme => {
  const color = (name: string, standard: string) => {
    const value = String(theme?.[name] || '').trim();
    return parse(value) ? value : standard;
  };
  const primary = color('primaryColor', '#0F766E');
  const dark = color('textColor', '#134E4A');
  return {
    primary,
    dark,
    secondary: color('secondaryColor', '#0EA5E9'),
    background: color('backgroundColor', WHITE),
    font: theme?.fontFamily || 'Inter, sans-serif',
    radius: theme?.borderRadius || '12px',
    header: theme?.headerStyle || '',
    onPrimary: readableTextOn(primary),
    onDark: readableTextOn(dark),
    onHero: readableTextOn(primary, 3),
  };
};
