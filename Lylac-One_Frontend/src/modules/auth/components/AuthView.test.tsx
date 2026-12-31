import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";

vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => ({ login: vi.fn(), register: vi.fn() }) }));
vi.mock("@/services", () => ({ authApi: {} }));

import { AuthView } from "./AuthView";

afterEach(cleanup);

/** What a password manager is told about the field with this label. */
const autoComplete = (label: string) => screen.getByLabelText(label).getAttribute("autocomplete");

describe("sign-in and sign-up fields", () => {
  it("are named by their labels and tell the browser what to fill in when signing in", () => {
    render(<AuthView mode="login" onBack={() => {}} />);
    expect(autoComplete("Email")).toBe("email");
    expect(autoComplete("Password")).toBe("current-password");
  });

  it("do the same when creating an account", () => {
    render(<AuthView mode="signup" onBack={() => {}} />);
    expect(["Full Name", "Phone", "Email", "Password"].map(autoComplete)).toEqual(["name", "tel", "email", "new-password"]);
    expect(screen.getByRole("combobox", { name: "Country" })).toBeTruthy();
  });
});
