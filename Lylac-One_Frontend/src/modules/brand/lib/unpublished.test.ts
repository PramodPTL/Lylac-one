import { afterEach, describe, expect, it, vi } from "vitest";
import { requirePublished } from "./unpublished";

afterEach(() => vi.unstubAllEnvs());

describe("a page that is built but not published", () => {
  it("is not found", () => {
    vi.stubEnv("NEXT_PUBLIC_SHOW_PREVIEW_SCREENS", "");
    expect(() => requirePublished("pricing")).toThrow(/404|NOT_FOUND/i);
    expect(() => requirePublished("about")).not.toThrow();
  });

  it("opens for design work with the preview screens on", () => {
    vi.stubEnv("NEXT_PUBLIC_SHOW_PREVIEW_SCREENS", "true");
    expect(() => requirePublished("pricing")).not.toThrow();
  });
});
