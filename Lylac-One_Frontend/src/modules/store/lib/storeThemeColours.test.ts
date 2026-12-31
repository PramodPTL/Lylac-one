import { describe, expect, it } from "vitest";
import { contrastRatio } from "@/lib/color";
import { THEMES } from "@/shared/theme/themes";
import { buildStoreExperience } from "./storeExperience";
import { readableOn, storeThemeColours } from "./storeThemeColours";
import type { StoreWithConfiguration } from "../services/store.service";
import { english } from "@/i18n/translate";

const storeWith = (theme: Record<string, string>) =>
  buildStoreExperience({ configuration: { theme } } as unknown as StoreWithConfiguration, english).brand.theme;

describe("readableOn", () => {
  it("keeps a colour that is already readable", () => {
    expect(readableOn("#0F766E", ["#ffffff"], 4.5, "#000000")).toBe("#0F766E");
  });

  it("makes a pale colour darker on a light page and a deep one lighter on a dark page, keeping the hue", () => {
    const darker = readableOn("#7dd3c8", ["#ffffff"], 4.5, "#000000");
    expect(contrastRatio(darker, "#ffffff")).toBeGreaterThanOrEqual(4.5);
    const lighter = readableOn("#0F766E", ["#14161a", "#1d2026"], 4.5, "#000000");
    expect(contrastRatio(lighter, "#14161a")).toBeGreaterThanOrEqual(4.5);
    expect(lighter).not.toBe("#000000");
  });

  it("gives the fallback for a colour that is not hex", () => {
    expect(readableOn("teal", ["#ffffff"], 4.5, "#123456")).toBe("#123456");
  });
});

describe("storeThemeColours", () => {
  const pale = storeWith({ primaryColor: "#facc15", secondaryColor: "#a5f3fc", textColor: "#334155" });

  it("leaves the store's theme alone in Light", () => {
    expect(storeThemeColours(pale, "light")).toBe(pale);
  });

  it.each(THEMES.filter((theme) => theme.id !== "light").map((theme) => [theme.id, theme] as const))(
    "keeps every store colour readable in %s",
    (id, theme) => {
      const colours = storeThemeColours(pale, id);
      const minimum = id === "contrast" ? 7 : 4.5;
      for (const page of [theme.palette.bg, theme.palette.surface, theme.palette.surface2]) {
        expect(contrastRatio(colours.primary, page), `primary on ${page}`).toBeGreaterThanOrEqual(minimum);
        expect(contrastRatio(colours.secondary, page), `secondary on ${page}`).toBeGreaterThanOrEqual(minimum);
      }
      expect(contrastRatio(colours.onPrimary, colours.primary)).toBeGreaterThanOrEqual(4.5);
      expect(contrastRatio(colours.onDark, colours.dark)).toBeGreaterThanOrEqual(4.5);
      expect(colours.background).toBe("hsl(var(--background))");
      expect(colours.text).toBe("hsl(var(--foreground))");
    },
  );

  it("keeps the store's own button and card styles", () => {
    const styled = storeWith({ primaryColor: "#134E4A", buttonStyle: "pill", borderRadius: "4px" });
    const colours = storeThemeColours(styled, "sand");
    expect(colours.buttonStyle).toBe("pill");
    expect(colours.borderRadius).toBe("4px");
    expect(colours.primary).toBe("#134E4A");
  });
});
