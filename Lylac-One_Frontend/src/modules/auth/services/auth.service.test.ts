import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import api, { sessionStore, tokenStore } from "@/lib/api";
import {
  login,
  logout,
  register,
  requestPasswordReset,
  setNewPassword,
  verifyResetToken,
} from "./auth.service";

beforeEach(() => window.localStorage.clear());
afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllEnvs();
});

describe("sign in and register", () => {
  it("keeps the token from a sign-in", async () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: { id: 5, token: "t-1" } });
    await login({ username: "a@example.test", password: "secret" });
    expect(post.mock.calls[0]).toEqual(["/api/v1/customer/login", { username: "a@example.test", password: "secret" }]);
    expect(tokenStore.get()).toBe("t-1");
  });

  it("keeps the token from a registration", async () => {
    vi.spyOn(api, "post").mockResolvedValue({ data: { id: 6, token: "t-2" } });
    await register({ emailAddress: "b@example.test" } as never);
    expect(tokenStore.get()).toBe("t-2");
  });
});

describe("logout", () => {
  it("ends a bearer token on the API before forgetting it (audit SEC-03)", async () => {
    tokenStore.set("t-1");
    let tokenDuringCall: string | null = null;
    const post = vi.spyOn(api, "post").mockImplementation(async () => {
      tokenDuringCall = tokenStore.get();
      return { data: null };
    });
    await logout();
    expect(post.mock.calls[0][0]).toBe("/api/v1/customer/logout");
    expect(tokenDuringCall).toBe("t-1");
    expect(sessionStore.current()).toBeNull();
  });

  it("forgets a bearer token even if the API call fails", async () => {
    tokenStore.set("t-1");
    vi.spyOn(api, "post").mockRejectedValue(new Error("offline"));
    await logout();
    expect(sessionStore.current()).toBeNull();
  });

  it("does not call the API when nobody is signed in", async () => {
    const post = vi.spyOn(api, "post");
    await logout();
    expect(post).not.toHaveBeenCalled();
  });

  it("ends a cookie session on the API, and signs out here even if that fails", async () => {
    vi.stubEnv("NEXT_PUBLIC_SESSION_COOKIE", "true");
    sessionStore.save({ id: 1, token: null, csrfToken: "csrf-1", expires: Date.now() + 60_000 });
    const post = vi.spyOn(api, "post").mockRejectedValue(new Error("offline"));
    await logout();
    expect(post.mock.calls[0][0]).toBe("/api/v1/customer/logout");
    expect(sessionStore.current()).toBeNull();
  });
});

describe("password reset", () => {
  it("sends the trimmed email with returnUrl /", async () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: {} });
    await requestPasswordReset("  a@example.test ");
    expect(post.mock.calls[0]).toEqual([
      "/api/v1/customer/password/reset/request",
      { username: "a@example.test", returnUrl: "/" },
    ]);
  });

  it("checks and uses the link for the store it was sent from", async () => {
    const get = vi.spyOn(api, "get").mockResolvedValue({ data: {} });
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: {} });
    await verifyResetToken("pharma-a", "tok/1");
    await setNewPassword("pharma-a", "tok/1", "NewPass1");

    expect(get.mock.calls[0][0]).toBe("/api/v1/customer/pharma-a/reset/tok%2F1");
    expect(get.mock.calls[0][1]?.params).toEqual({ store: "pharma-a" });
    expect(post.mock.calls[0][0]).toBe("/api/v1/customer/pharma-a/password/tok%2F1");
    expect(post.mock.calls[0][1]).toEqual({ password: "NewPass1", repeatPassword: "NewPass1" });
  });
});
