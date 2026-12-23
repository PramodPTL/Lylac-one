import { describe, expect, it } from "vitest";
import { choiceKey, preferencesBody } from "./preferences";

describe("preferencesBody", () => {
  it("sends every choice shown with the switches as set and the consent version shown", () => {
    const shown = {
      consentTextVersion: "placeholder-2026-12",
      consentText: "x",
      consentTextPlaceholder: true,
      preferences: [
        { store: null, channel: "EMAIL", category: "PROMOTIONS", optedIn: false },
        { store: { code: "CITYCARE", name: "City Care" }, channel: "EMAIL", category: "PROMOTIONS", optedIn: true },
      ],
    };
    expect(preferencesBody(shown, { [choiceKey({ store: null, channel: "EMAIL", category: "PROMOTIONS" })]: true })).toEqual({
      consentTextVersion: "placeholder-2026-12",
      preferences: [
        { store: null, channel: "EMAIL", category: "PROMOTIONS", optedIn: true },
        { store: "CITYCARE", channel: "EMAIL", category: "PROMOTIONS", optedIn: true },
      ],
    });
  });
});
