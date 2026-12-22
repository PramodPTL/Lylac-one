import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";

const nav = vi.hoisted(() => ({ push: vi.fn() }));
const auth = vi.hoisted(() => ({ isAuthed: false }));
vi.mock("next/navigation", () => ({ useRouter: () => nav }));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));

import { StoreAccountLinks } from "./StoreAccountLinks";
import type { StoreTheme } from "../lib/storeExperience";

afterEach(() => {
  cleanup();
  nav.push.mockClear();
  auth.isAuthed = false;
});

describe("store account links", () => {
  it("opens sign-up on the Lylac-One login and asks to come back to the store page", () => {
    window.history.pushState({}, "", "/city-care/search?q=para");
    render(<StoreAccountLinks theme={{} as StoreTheme} />);

    fireEvent.click(screen.getByText("Sign up"));

    const url = new URL(nav.push.mock.calls[0][0], "http://localhost");
    expect(url.pathname).toBe("/");
    expect(Object.fromEntries(url.searchParams)).toEqual({
      view: "auth",
      mode: "signup",
      next: "/city-care/search?q=para",
    });
  });

  it("shows the account instead once signed in", () => {
    auth.isAuthed = true;
    render(<StoreAccountLinks theme={{} as StoreTheme} />);

    expect(screen.getByLabelText("My account").getAttribute("href")).toBe("/?view=profile");
    expect(screen.queryByText("Log in")).toBeNull();
  });
});
