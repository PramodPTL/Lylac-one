import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import type { HomeContext } from "./context";

vi.mock("./registry", () => {
  function GoodSection() {
    return <p>good section</p>;
  }
  function BrokenSection(): never {
    throw new Error("boom");
  }
  return {
    sectionComponent: (type: string) =>
      type === "GOOD" ? GoodSection : type === "BROKEN" ? BrokenSection : undefined,
  };
});

import { SectionRenderer } from "./SectionRenderer";

// Storefront plan §7.7: one failed section never breaks the page, and an unknown type is skipped.
describe("SectionRenderer", () => {
  it("hides a failing section and an unknown type, and draws the rest", () => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    vi.spyOn(console, "warn").mockImplementation(() => {});
    render(
      <SectionRenderer
        ctx={{} as HomeContext}
        sections={[
          { key: "a", type: "BROKEN", settings: {} },
          { key: "b", type: "NEW_TYPE_FROM_THE_FUTURE", settings: {} },
          { key: "c", type: "GOOD", settings: {} },
        ]}
      />,
    );
    expect(screen.getByText("good section")).toBeTruthy();
  });
});
