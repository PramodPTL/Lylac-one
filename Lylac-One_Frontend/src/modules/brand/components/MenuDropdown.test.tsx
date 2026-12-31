import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { MenuDropdown } from "./MenuDropdown";

const group = { id: "shop", label: "Shop", links: [{ label: "Medicines", href: "/?view=search" }] };

afterEach(cleanup);

describe("MenuDropdown", () => {
  it("opens on a click and closes with Escape, giving the button focus back", () => {
    render(<MenuDropdown group={group} />);
    const button = screen.getByRole("button", { name: "Shop" });
    expect(button.getAttribute("aria-expanded")).toBe("false");
    expect(screen.queryByRole("link", { name: "Medicines" })).toBeNull();

    fireEvent.click(button);
    expect(button.getAttribute("aria-expanded")).toBe("true");
    const link = screen.getByRole("link", { name: "Medicines" });
    expect(link.getAttribute("href")).toBe("/?view=search");

    link.focus();
    fireEvent.keyDown(link, { key: "Escape" });
    expect(screen.queryByRole("link", { name: "Medicines" })).toBeNull();
    expect(document.activeElement).toBe(button);
  });

  it("closes on a click outside", () => {
    render(<div><MenuDropdown group={group} /><p>Outside</p></div>);
    fireEvent.click(screen.getByRole("button", { name: "Shop" }));
    fireEvent.pointerDown(screen.getByText("Outside"));
    expect(screen.queryByRole("link", { name: "Medicines" })).toBeNull();
  });
});
