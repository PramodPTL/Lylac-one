// A store's colours in the visitor's theme (storefront themes plan, phase 3). The pharmacy is the
// hero of its own pages: in Light its colours show exactly as it set them. In the other themes
// the page, its text and its panels follow the theme, and the store's own colours keep their hue
// but are made lighter or darker until text in them is readable on the theme's page colours. The
// hero band keeps the store's own colours in every theme: it has its own background and text.

import { contrastRatio, parseHex, readableTextOn } from "@/lib/color";
import { themeById, type ThemeId } from "@/shared/theme/themes";
import type { StoreTheme } from "./storeExperience";

/** The page's own colours, from globals.css, so the store's pages match the rest of the site. */
const THEME_SURFACES = {
  background: "hsl(var(--background))",
  text: "hsl(var(--foreground))",
  panel: "hsl(var(--accent))",
};

function toHsl([r, g, b]: [number, number, number]): [number, number, number] {
  const [rr, gg, bb] = [r / 255, g / 255, b / 255];
  const max = Math.max(rr, gg, bb);
  const min = Math.min(rr, gg, bb);
  const l = (max + min) / 2;
  if (max === min) return [0, 0, l];
  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  let h = max === rr ? (gg - bb) / d + (gg < bb ? 6 : 0) : max === gg ? (bb - rr) / d + 2 : (rr - gg) / d + 4;
  h /= 6;
  return [h, s, l];
}

function toHex([h, s, l]: [number, number, number]): string {
  const hue = (p: number, q: number, t: number) => {
    const x = t < 0 ? t + 1 : t > 1 ? t - 1 : t;
    if (x < 1 / 6) return p + (q - p) * 6 * x;
    if (x < 1 / 2) return q;
    if (x < 2 / 3) return p + (q - p) * (2 / 3 - x) * 6;
    return p;
  };
  let rgb: number[];
  if (s === 0) rgb = [l, l, l];
  else {
    const q = l < 0.5 ? l * (1 + s) : l + s - l * s;
    const p = 2 * l - q;
    rgb = [hue(p, q, h + 1 / 3), hue(p, q, h), hue(p, q, h - 1 / 3)];
  }
  return `#${rgb.map((c) => Math.round(c * 255).toString(16).padStart(2, "0")).join("")}`;
}

/**
 * The colour with its hue and saturation, made lighter (on dark pages) or darker (on light pages)
 * until it reaches the ratio on every background. A colour that already reaches it is kept as it
 * is; one that is not a hex colour, or cannot reach it, gives the fallback.
 */
export function readableOn(color: string | null | undefined, backgrounds: string[], minimumRatio: number, fallback: string): string {
  const rgb = parseHex(color);
  if (!rgb) return fallback;
  const reaches = (candidate: string) => backgrounds.every((back) => (contrastRatio(candidate, back) ?? 0) >= minimumRatio);
  if (reaches(String(color))) return String(color);
  const [h, s, l] = toHsl(rgb);
  const darkPage = backgrounds.every((back) => (contrastRatio(back, "#000000") ?? 21) < (contrastRatio(back, "#ffffff") ?? 0));
  for (let step = 1; step <= 100; step += 1) {
    const lightness = darkPage ? l + (step / 100) * (1 - l) : l - (step / 100) * l;
    const candidate = toHex([h, s, lightness]);
    if (reaches(candidate)) return candidate;
  }
  return fallback;
}

/** The store's theme as the visitor's chosen theme shows it. */
export function storeThemeColours(brandTheme: StoreTheme, themeId: ThemeId): StoreTheme {
  if (themeId === "light") return brandTheme;
  const { palette } = themeById(themeId);
  const minimum = themeId === "contrast" ? 7 : 4.5;
  const pages = [palette.bg, palette.surface, palette.surface2];
  const primary = readableOn(brandTheme.primary, pages, minimum, palette.primary);
  const secondary = readableOn(brandTheme.secondary, pages, minimum, palette.primaryHover);
  return {
    ...brandTheme,
    ...THEME_SURFACES,
    primary,
    secondary,
    accent: palette.surface2,
    // the top strip and the footer: the theme's dark band, as the admin's sidebar
    dark: palette.sidebar,
    onPrimary: readableTextOn(primary, minimum),
    onSecondary: readableTextOn(secondary, minimum),
    onDark: palette.sidebarText,
  };
}
