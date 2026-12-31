// The colour themes of Lylac-One's brand pages and storefront (storefront themes plan,
// docs/storefront-themes/plan.md). They are the seven themes of the admin portal, with the
// admin's colours (Lylac-one-admin-web/src/app/@theme/styles/_tokens.scss).
//
// To add a theme: one entry in THEMES, its block in src/styles/globals.css (themes.test.ts
// prints the values) and its name in the four files of src/i18n/messages.

import { msg } from "@/i18n/translate";

export type ThemeId = "light" | "midnight" | "lilac" | "mint" | "navy" | "sand" | "contrast";

/** What the visitor picks: a theme, or "system", which follows the device (Light or Midnight). */
export type ThemeChoice = ThemeId | "system";

/** The browser's saved choice, a JSON string. The same key as before the themes, so a saved choice stays. */
export const THEME_KEY = "lylac-theme";

export interface ThemePalette {
  bg: string;
  surface: string;
  /** a second surface: muted boxes, hovered rows */
  surface2: string;
  text: string;
  textMuted: string;
  border: string;
  /** the outline of a form field, which has to stand out from the page (3:1) */
  inputBorder: string;
  primary: string;
  primaryHover: string;
  onPrimary: string;
  focus: string;
  successBg: string;
  successText: string;
  dangerBg: string;
  dangerText: string;
  /** a dark band: the admin's sidebar colour, used for a store's top strip and footer */
  sidebar: string;
  sidebarText: string;
}

export interface Theme {
  id: ThemeId;
  name: string;
  /** dark themes also put the `dark` class on the page, for Tailwind's `dark:` styles and the toasts */
  dark: boolean;
  palette: ThemePalette;
}

const SOFT_STATUS = { successBg: "#dff3e4", successText: "#14532d", dangerBg: "#fde4e4", dangerText: "#8c1d1d" };
const DARK_STATUS = { successBg: "#173a26", successText: "#9be3b4", dangerBg: "#4d2024", dangerText: "#ffb3b3" };

/** The themes of the picker, in the admin's order. */
export const THEMES: readonly Theme[] = [
  {
    id: "light",
    name: msg("Light"),
    dark: false,
    // Today's storefront colours (the :root block of globals.css, which stays as it was), in hex.
    palette: {
      bg: "#ffffff", surface: "#ffffff", surface2: "#f3f7f7", text: "#0a2925", textMuted: "#577573",
      border: "#e0ebea", inputBorder: "#e0ebea", primary: "#0b7a71", primaryHover: "#0e8173", onPrimary: "#ffffff",
      focus: "#0b7a71", successBg: "#ecfdf5", successText: "#047857", dangerBg: "#fff1f2", dangerText: "#be123c",
      sidebar: "#134e4a", sidebarText: "#ffffff",
    },
  },
  {
    id: "midnight",
    name: msg("Midnight"),
    dark: true,
    palette: {
      bg: "#14161a", surface: "#1d2026", surface2: "#262a31", text: "#e8eaed", textMuted: "#a3a9b2",
      border: "#30343c", inputBorder: "#737a86", primary: "#8ab4f8", primaryHover: "#a6c6fa", onPrimary: "#10203a",
      focus: "#8ab4f8", ...DARK_STATUS,
      sidebar: "#0e1013", sidebarText: "#c9ced6",
    },
  },
  {
    id: "lilac",
    name: msg("Lilac"),
    dark: false,
    palette: {
      bg: "#f7f5fb", surface: "#ffffff", surface2: "#f0ebf8", text: "#261f33", textMuted: "#675f78",
      border: "#e2dcec", inputBorder: "#857b99", primary: "#6b46a8", primaryHover: "#58378e", onPrimary: "#ffffff",
      focus: "#6b46a8", ...SOFT_STATUS,
      sidebar: "#3a2760", sidebarText: "#e6dcf7",
    },
  },
  {
    id: "mint",
    name: msg("Mint"),
    dark: false,
    palette: {
      bg: "#f1f8f5", surface: "#ffffff", surface2: "#e5f2ed", text: "#16302a", textMuted: "#526b64",
      border: "#d5e5df", inputBorder: "#6b857d", primary: "#0f6b55", primaryHover: "#0b5544", onPrimary: "#ffffff",
      focus: "#0f6b55", ...SOFT_STATUS,
      sidebar: "#0c4a3c", sidebarText: "#d3efe6",
    },
  },
  {
    id: "navy",
    name: msg("Navy"),
    dark: true,
    palette: {
      bg: "#0f1a2b", surface: "#17253a", surface2: "#20314a", text: "#e6edf7", textMuted: "#a0b0c6",
      border: "#2a3b55", inputBorder: "#6f83a0", primary: "#5cc8d7", primaryHover: "#7fd6e2", onPrimary: "#06262c",
      focus: "#5cc8d7", ...DARK_STATUS,
      sidebar: "#0a1220", sidebarText: "#c3d2e6",
    },
  },
  {
    id: "sand",
    name: msg("Sand"),
    dark: false,
    palette: {
      bg: "#f6f0e5", surface: "#fffdf8", surface2: "#f0e7d8", text: "#2f2921", textMuted: "#6d6253",
      border: "#e6dccb", inputBorder: "#8c7d68", primary: "#8a4b1f", primaryHover: "#713b16", onPrimary: "#ffffff",
      focus: "#8a4b1f", ...SOFT_STATUS,
      sidebar: "#4a3423", sidebarText: "#f1e3d1",
    },
  },
  {
    id: "contrast",
    name: msg("High contrast"),
    dark: false,
    palette: {
      bg: "#ffffff", surface: "#ffffff", surface2: "#f0f0f0", text: "#000000", textMuted: "#333333",
      border: "#000000", inputBorder: "#000000", primary: "#0033a0", primaryHover: "#00226b", onPrimary: "#ffffff",
      focus: "#0033a0", successBg: "#c9f2d3", successText: "#003816", dangerBg: "#ffd0d0", dangerText: "#6e0000",
      sidebar: "#000000", sidebarText: "#ffffff",
    },
  },
];

export const THEME_IDS: readonly ThemeId[] = THEMES.map((theme) => theme.id);

export function themeById(id: ThemeId): Theme {
  return THEMES.find((theme) => theme.id === id) ?? THEMES[0];
}

/**
 * A stored value as a choice. "dark", the old dark mode, is Midnight now; anything unknown (an old
 * or hand-edited value) is Light.
 */
export function asThemeChoice(value: unknown): ThemeChoice {
  if (value === "dark") return "midnight";
  if (value === "system") return "system";
  return THEME_IDS.find((id) => id === value) ?? "light";
}

/** The theme a choice shows: "system" is Midnight on a device set to dark, Light otherwise. */
export function resolveTheme(choice: ThemeChoice, deviceDark: boolean): ThemeId {
  if (choice === "system") return deviceDark ? "midnight" : "light";
  return choice;
}

/** Puts a theme on the page: the `data-theme` attribute that globals.css reads, and `dark` for dark themes. */
export function applyTheme(root: HTMLElement, id: ThemeId): void {
  root.setAttribute("data-theme", id);
  root.classList.toggle("dark", themeById(id).dark);
}

const DARK_IDS = THEMES.filter((theme) => theme.dark).map((theme) => theme.id);

/**
 * Runs in the page's head before anything shows, so the saved theme is there on the first paint
 * (the admin's assets/theme-init.js does the same). It repeats asThemeChoice, resolveTheme and
 * applyTheme, as it runs before React; themes.test.ts checks that they agree.
 */
export const THEME_INIT_SCRIPT = `(function(){try{var c;try{c=JSON.parse(localStorage.getItem(${JSON.stringify(THEME_KEY)})||'"light"')}catch(e){c="light"}`
  + `if(c==="dark")c="midnight";`
  + `if(c==="system")c=window.matchMedia&&window.matchMedia("(prefers-color-scheme: dark)").matches?"midnight":"light";`
  + `if(${JSON.stringify(THEME_IDS)}.indexOf(c)<0)c="light";`
  + `var r=document.documentElement;r.setAttribute("data-theme",c);`
  + `if(${JSON.stringify(DARK_IDS)}.indexOf(c)>=0)r.classList.add("dark");`
  + `}catch(e){}})();`;

// ---- the CSS of each theme -------------------------------------------------------------------

/** A hex colour as the "H S% L%" that the shadcn variables of globals.css hold. */
export function hexToHslTriple(hex: string): string {
  const value = hex.replace("#", "");
  const [r, g, b] = [0, 2, 4].map((i) => parseInt(value.slice(i, i + 2), 16) / 255);
  const max = Math.max(r, g, b);
  const min = Math.min(r, g, b);
  const l = (max + min) / 2;
  let h = 0;
  let s = 0;
  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    if (max === r) h = (g - b) / d + (g < b ? 6 : 0);
    else if (max === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
    h *= 60;
  }
  const round = (n: number) => Math.round(n * 10) / 10;
  return `${round(h)} ${round(s * 100)}% ${round(l * 100)}%`;
}

/** Which palette colour each shadcn variable of globals.css takes in a theme. */
export const VARIABLE_MAP: Readonly<Record<string, keyof ThemePalette>> = {
  background: "bg",
  foreground: "text",
  card: "surface",
  "card-foreground": "text",
  popover: "surface",
  "popover-foreground": "text",
  primary: "primary",
  "primary-foreground": "onPrimary",
  secondary: "primaryHover",
  "secondary-foreground": "onPrimary",
  muted: "surface2",
  "muted-foreground": "textMuted",
  accent: "surface2",
  "accent-foreground": "primary",
  destructive: "dangerText",
  "destructive-foreground": "dangerBg",
  success: "successText",
  "success-foreground": "successBg",
  border: "border",
  input: "inputBorder",
  ring: "focus",
  "chart-1": "primary",
  "sidebar-background": "surface",
  "sidebar-foreground": "text",
  "sidebar-primary": "primary",
  "sidebar-primary-foreground": "onPrimary",
  "sidebar-accent": "surface2",
  "sidebar-accent-foreground": "primary",
  "sidebar-border": "border",
  "sidebar-ring": "focus",
};

/** The CSS block of a theme, as globals.css must hold it. Light has none: it is the :root block. */
export function themeCss(theme: Theme): string {
  const lines = Object.entries(VARIABLE_MAP).map(([name, key]) => `    --${name}: ${hexToHslTriple(theme.palette[key])};`);
  return [`  :root[data-theme='${theme.id}'] {`, `    color-scheme: ${theme.dark ? "dark" : "light"};`, ...lines, "  }"].join("\n");
}
