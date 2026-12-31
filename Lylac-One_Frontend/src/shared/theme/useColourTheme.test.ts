import { act, renderHook, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { THEME_KEY } from "./themes";
import { chooseTheme, readShownTheme, useColourTheme, useShownTheme } from "./useColourTheme";

const root = document.documentElement;
let deviceDark = false;
let deviceListeners: (() => void)[] = [];

beforeEach(() => {
  deviceDark = false;
  deviceListeners = [];
  window.matchMedia = ((query: string) => ({
    get matches() {
      return deviceDark && query.includes("dark");
    },
    addEventListener: (_type: string, listener: () => void) => deviceListeners.push(listener),
    removeEventListener: (_type: string, listener: () => void) => {
      deviceListeners = deviceListeners.filter((item) => item !== listener);
    },
  })) as unknown as typeof window.matchMedia;
});

afterEach(() => {
  localStorage.clear();
  root.removeAttribute("data-theme");
  root.classList.remove("dark");
});

describe("useColourTheme", () => {
  it("reads the saved choice, turning the old dark mode into Midnight", async () => {
    localStorage.setItem(THEME_KEY, JSON.stringify("dark"));
    const { result } = renderHook(() => useColourTheme());
    await waitFor(() => expect(result.current[0]).toBe("midnight"));
    expect(root.getAttribute("data-theme")).toBe("midnight");
    expect(root.classList.contains("dark")).toBe(true);
  });

  it("saves a choice and puts it on the page; only dark themes get the dark class", async () => {
    const { result } = renderHook(() => useColourTheme());
    act(() => result.current[1]("sand"));
    await waitFor(() => expect(root.getAttribute("data-theme")).toBe("sand"));
    expect(root.classList.contains("dark")).toBe(false);
    expect(JSON.parse(localStorage.getItem(THEME_KEY) ?? "null")).toBe("sand");

    act(() => result.current[1]("navy"));
    await waitFor(() => expect(root.getAttribute("data-theme")).toBe("navy"));
    expect(root.classList.contains("dark")).toBe(true);
  });

  it("shows the same choice in every picker of the page", async () => {
    const first = renderHook(() => useColourTheme());
    const second = renderHook(() => useColourTheme());
    act(() => first.result.current[1]("lilac"));
    await waitFor(() => expect(second.result.current[0]).toBe("lilac"));
  });

  it("follows the device for System, also when the device changes", async () => {
    const { result } = renderHook(() => useColourTheme());
    act(() => result.current[1]("system"));
    await waitFor(() => expect(root.getAttribute("data-theme")).toBe("light"));
    deviceDark = true;
    act(() => deviceListeners.forEach((listener) => listener()));
    expect(root.getAttribute("data-theme")).toBe("midnight");
    expect(root.classList.contains("dark")).toBe(true);
  });

  it("picks up a choice made in another tab", async () => {
    const { result } = renderHook(() => useColourTheme());
    act(() => {
      localStorage.setItem(THEME_KEY, JSON.stringify("mint"));
      window.dispatchEvent(new StorageEvent("storage", { key: THEME_KEY }));
    });
    await waitFor(() => expect(result.current[0]).toBe("mint"));
  });
});

describe("useShownTheme", () => {
  it("follows the theme on the page", async () => {
    const { result } = renderHook(() => useShownTheme());
    expect(result.current).toBe("light");
    act(() => chooseTheme("contrast"));
    renderHook(() => useColourTheme());
    await waitFor(() => expect(result.current).toBe("contrast"));
    expect(readShownTheme()).toBe("contrast");
  });
});
