import { describe, expect, it } from "vitest";
import { asColourTheme, showsDark } from "./usePersistedState";

describe("colour theme", () => {
  it("reads only the three known choices and treats anything else as light", () => {
    expect(asColourTheme("dark")).toBe("dark");
    expect(asColourTheme("system")).toBe("system");
    expect(asColourTheme("light")).toBe("light");
    expect(asColourTheme("purple")).toBe("light");
    expect(asColourTheme(null)).toBe("light");
  });

  it("follows the device only for the system choice", () => {
    expect(showsDark("dark", false)).toBe(true);
    expect(showsDark("light", true)).toBe(false);
    expect(showsDark("system", true)).toBe(true);
    expect(showsDark("system", false)).toBe(false);
  });
});
