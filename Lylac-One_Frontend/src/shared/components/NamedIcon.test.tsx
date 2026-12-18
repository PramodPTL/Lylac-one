import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Pill, Sparkles, Truck } from "lucide-react";
import { NamedIcon } from "./NamedIcon";
import { NAMED_ICONS } from "@/lib/icons";
import * as builtInData from "@/lib/constants/mockData";

const iconClass = (container: HTMLElement) => container.querySelector("svg")?.getAttribute("class") ?? "";

describe("NamedIcon", () => {
  it("draws a listed icon by name", () => {
    const { container } = render(<NamedIcon name="Truck" fallback={Pill} />);
    const expected = render(<Truck />).container;
    expect(iconClass(container)).toBe(iconClass(expected));
  });

  it("falls back for unknown, missing or inherited names", () => {
    const fallback = iconClass(render(<Sparkles />).container);
    for (const name of ["NoSuchIcon", undefined, "constructor"]) {
      expect(iconClass(render(<NamedIcon name={name} fallback={Sparkles} />).container)).toBe(fallback);
    }
  });

  it("covers every icon the built-in data names", () => {
    const names = JSON.stringify(builtInData).match(/"icon":"([A-Za-z0-9]+)"/g) ?? [];
    expect(names.length).toBeGreaterThan(0);
    for (const entry of names) {
      const name = entry.slice(8, -1);
      expect(NAMED_ICONS, name).toHaveProperty(name);
    }
  });
});
