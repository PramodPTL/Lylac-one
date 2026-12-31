import { readFileSync } from "node:fs";
import { afterEach, describe, expect, it } from "vitest";
import { contrastRatio } from "@/lib/color";
import {
  THEME_INIT_SCRIPT,
  THEME_KEY,
  THEMES,
  applyTheme,
  asThemeChoice,
  resolveTheme,
  themeCss,
  type ThemeId,
  type ThemePalette,
} from "./themes";

const css = readFileSync("src/styles/globals.css", "utf8");

describe("the theme blocks of globals.css", () => {
  it.each(THEMES.filter((theme) => theme.id !== "light").map((theme) => [theme.id, theme] as const))(
    "%s has the values of themes.ts",
    (_id, theme) => {
      // On a failure, the expected block is printed: paste it into globals.css.
      expect(css, themeCss(theme)).toContain(themeCss(theme));
    },
  );

  it("leaves the light colours in :root, as they were", () => {
    expect(css).toContain("--background: 0 0% 100%;");
    expect(css).toContain("--primary: 175 84% 26%;");
    expect(css).not.toContain(":root[data-theme='light']");
  });
});

// The pairs a page draws: text on a colour. 4.5:1 for text, 3:1 for a field's outline (WCAG 2.1 AA).
const TEXT_PAIRS: [keyof ThemePalette, keyof ThemePalette][] = [
  ["text", "bg"],
  ["text", "surface"],
  ["text", "surface2"],
  ["textMuted", "bg"],
  ["textMuted", "surface"],
  ["textMuted", "surface2"],
  ["primary", "bg"],
  ["primary", "surface"],
  ["primary", "surface2"],
  ["onPrimary", "primary"],
  ["onPrimary", "primaryHover"],
  ["successText", "successBg"],
  ["dangerText", "dangerBg"],
  ["sidebarText", "sidebar"],
];

describe.each(THEMES.filter((theme) => theme.id !== "light").map((theme) => [theme.id, theme] as const))(
  "the %s theme",
  (_id, theme) => {
    it.each(TEXT_PAIRS)("%s on %s reaches 4.5:1", (front, back) => {
      expect(contrastRatio(theme.palette[front], theme.palette[back])).toBeGreaterThanOrEqual(4.5);
    });

    it("has form field outlines of at least 3:1", () => {
      expect(contrastRatio(theme.palette.inputBorder, theme.palette.surface)).toBeGreaterThanOrEqual(3);
    });
  },
);

describe("High contrast", () => {
  it("reaches 7:1 for text (WCAG AAA)", () => {
    const { palette } = THEMES.find((theme) => theme.id === "contrast")!;
    for (const [front, back] of TEXT_PAIRS) {
      expect(contrastRatio(palette[front], palette[back]), `${front} on ${back}`).toBeGreaterThanOrEqual(7);
    }
  });
});

describe("asThemeChoice", () => {
  it("keeps every theme and System", () => {
    for (const { id } of THEMES) expect(asThemeChoice(id)).toBe(id);
    expect(asThemeChoice("system")).toBe("system");
  });

  it("turns the old dark mode into Midnight, and anything unknown into Light", () => {
    expect(asThemeChoice("dark")).toBe("midnight");
    expect(asThemeChoice("purple")).toBe("light");
    expect(asThemeChoice(null)).toBe("light");
    expect(asThemeChoice(3)).toBe("light");
  });
});

describe("resolveTheme", () => {
  it("shows Midnight or Light for System, by the device", () => {
    expect(resolveTheme("system", true)).toBe("midnight");
    expect(resolveTheme("system", false)).toBe("light");
    expect(resolveTheme("sand", true)).toBe("sand");
  });
});

describe("the first-paint script", () => {
  const root = document.documentElement;
  const run = (stored: string | null, deviceDark = false) => {
    root.removeAttribute("data-theme");
    root.classList.remove("dark");
    if (stored === null) localStorage.removeItem(THEME_KEY);
    else localStorage.setItem(THEME_KEY, stored);
    window.matchMedia = ((query: string) => ({ matches: deviceDark && query.includes("dark") })) as unknown as typeof window.matchMedia;
    new Function(THEME_INIT_SCRIPT)();
    return { theme: root.getAttribute("data-theme"), dark: root.classList.contains("dark") };
  };

  afterEach(() => localStorage.clear());

  it("puts the saved theme on the page, as applyTheme does", () => {
    for (const { id, dark } of THEMES) {
      expect(run(JSON.stringify(id))).toEqual({ theme: id, dark });
      const page = document.createElement("html");
      applyTheme(page, id as ThemeId);
      expect({ theme: page.getAttribute("data-theme"), dark: page.classList.contains("dark") }).toEqual({ theme: id, dark });
    }
  });

  it("reads old and unknown values as asThemeChoice does", () => {
    expect(run(JSON.stringify("dark"))).toEqual({ theme: "midnight", dark: true });
    expect(run(JSON.stringify("purple"))).toEqual({ theme: "light", dark: false });
    expect(run("not json")).toEqual({ theme: "light", dark: false });
    expect(run(null)).toEqual({ theme: "light", dark: false });
  });

  it("follows the device for System", () => {
    expect(run(JSON.stringify("system"), true)).toEqual({ theme: "midnight", dark: true });
    expect(run(JSON.stringify("system"), false)).toEqual({ theme: "light", dark: false });
  });
});
