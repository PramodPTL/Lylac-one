import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";

const auth = vi.hoisted(() => ({ verifyResetToken: vi.fn(), setNewPassword: vi.fn() }));
vi.mock("@/services", () => ({ authApi: auth }));

import { ResetPasswordView } from "./ResetPasswordView";

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("password reset link", () => {
  it("can be tried again when the server could not be reached", async () => {
    auth.verifyResetToken.mockRejectedValueOnce({ isNetwork: true, message: "Network Error" }).mockResolvedValue(undefined);
    render(<ResetPasswordView store="CITY" token="t" />);
    fireEvent.click(await screen.findByRole("button", { name: "Try again" }));
    expect(await screen.findByRole("button", { name: "Save New Password" })).toBeTruthy();
    expect(screen.queryByText(/expired or was already used/)).toBeNull();
  });

  it("says a rejected link is no longer valid", async () => {
    auth.verifyResetToken.mockRejectedValue({ isNetwork: false, status: 400, message: "no" });
    render(<ResetPasswordView store="CITY" token="t" />);
    expect(await screen.findByText(/expired or was already used/)).toBeTruthy();
  });

  it("keeps the form when saving fails on the server", async () => {
    auth.verifyResetToken.mockResolvedValue(undefined);
    auth.setNewPassword.mockRejectedValue({ isNetwork: false, status: 503, message: "busy" });
    render(<ResetPasswordView store="CITY" token="t" />);
    fireEvent.change(await screen.findByLabelText("New Password"), { target: { value: "Abcdef1" } });
    fireEvent.change(screen.getByLabelText("Confirm New Password"), { target: { value: "Abcdef1" } });
    fireEvent.click(screen.getByRole("button", { name: "Save New Password" }));
    await vi.waitFor(() => expect(auth.setNewPassword).toHaveBeenCalled());
    expect(await screen.findByRole("button", { name: "Save New Password" })).toBeTruthy();
    expect(screen.queryByText(/expired or was already used/)).toBeNull();
  });
});
