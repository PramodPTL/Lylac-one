import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { THEME_KEY } from "./themes";
import { ThemeList, ThemeMenu } from "./ThemeMenu";

const root = document.documentElement;

afterEach(() => {
  cleanup();
  localStorage.clear();
  root.removeAttribute("data-theme");
  root.classList.remove("dark");
});

describe("ThemeMenu", () => {
  it("lists the admin's seven themes and System, with the current one ticked", async () => {
    localStorage.setItem(THEME_KEY, JSON.stringify("navy"));
    render(<ThemeMenu />);
    const button = await screen.findByRole("button", { name: "Theme: Navy" });
    fireEvent.click(button);
    const items = screen.getAllByRole("menuitemradio");
    expect(items.map((item) => item.textContent)).toEqual(["Light", "Midnight", "Lilac", "Mint", "Navy", "Sand", "High contrast", "System"]);
    expect(screen.getByRole("menuitemradio", { name: "Navy" }).getAttribute("aria-checked")).toBe("true");
    // the current theme takes the focus
    expect(document.activeElement).toBe(screen.getByRole("menuitemradio", { name: "Navy" }));
  });

  it("puts the picked theme on the page, saves it and closes", async () => {
    render(<ThemeMenu />);
    fireEvent.click(screen.getByRole("button", { name: /^Theme:/ }));
    fireEvent.click(screen.getByRole("menuitemradio", { name: "Sand" }));
    await waitFor(() => expect(root.getAttribute("data-theme")).toBe("sand"));
    expect(JSON.parse(localStorage.getItem(THEME_KEY) ?? "null")).toBe("sand");
    expect(screen.queryByRole("menu")).toBeNull();
    expect(document.activeElement).toBe(screen.getByRole("button", { name: "Theme: Sand" }));
  });

  it("moves with the arrow keys and closes on Escape", () => {
    render(<ThemeMenu />);
    const button = screen.getByRole("button", { name: /^Theme:/ });
    fireEvent.click(button);
    const menu = screen.getByRole("menu");
    expect(document.activeElement).toBe(screen.getByRole("menuitemradio", { name: "Light" }));
    fireEvent.keyDown(menu, { key: "ArrowDown" });
    expect(document.activeElement).toBe(screen.getByRole("menuitemradio", { name: "Midnight" }));
    fireEvent.keyDown(menu, { key: "ArrowUp" });
    fireEvent.keyDown(menu, { key: "ArrowUp" });
    expect(document.activeElement).toBe(screen.getByRole("menuitemradio", { name: "System" }));
    fireEvent.keyDown(menu, { key: "Escape" });
    expect(screen.queryByRole("menu")).toBeNull();
    expect(document.activeElement).toBe(button);
  });

  it("closes on a click outside", () => {
    render(<div><p>outside</p><ThemeMenu /></div>);
    fireEvent.click(screen.getByRole("button", { name: /^Theme:/ }));
    fireEvent.pointerDown(screen.getByText("outside"));
    expect(screen.queryByRole("menu")).toBeNull();
  });
});

describe("ThemeList", () => {
  it("picks a theme from a phone menu, and every picker shows it", async () => {
    render(<><ThemeList /><ThemeMenu /></>);
    fireEvent.click(screen.getByRole("radio", { name: "High contrast" }));
    await waitFor(() => expect(root.getAttribute("data-theme")).toBe("contrast"));
    expect(screen.getByRole("radio", { name: "High contrast" }).getAttribute("aria-checked")).toBe("true");
    expect(await screen.findByRole("button", { name: "Theme: High contrast" })).toBeTruthy();
  });
});
