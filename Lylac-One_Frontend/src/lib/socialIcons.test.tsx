import { render } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { SOCIAL_ICONS } from "./socialIcons";

// lucide-react 1.0 removed its brand icons; the store footer keeps its own copies (Dependabot PR 84).
describe("social icons", () => {
  it.each(["facebook", "instagram", "twitter", "youtube"])("draws the %s icon", (platform) => {
    const Icon = SOCIAL_ICONS[platform];
    expect(Icon, platform).toBeDefined();
    const svg = render(<Icon />).container.querySelector("svg");
    expect(svg).not.toBeNull();
    expect(svg!.getAttribute("class")).toContain(`lucide-${platform}`);
    expect(svg!.querySelectorAll("path, rect, line").length).toBeGreaterThan(0);
  });

  it("has no icon for names that are not platforms", () => {
    expect(Object.prototype.hasOwnProperty.call(SOCIAL_ICONS, "constructor")).toBe(false);
  });
});
