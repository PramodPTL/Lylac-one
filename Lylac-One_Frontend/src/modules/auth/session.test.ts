import { describe, expect, it } from "vitest";
import {
  accountSyncMessage,
  clearSessionData,
  isCredentialsCall,
  MAX_TIMER_MS,
  parseCookieSession,
  refreshDelay,
  refreshDelayAt,
  REFRESH_WINDOW_MS,
  signInErrorMessage,
  tokenExpiry,
} from "./session";

function jwt(payload: object): string {
  const b64 = (o: object) => btoa(JSON.stringify(o)).replace(/=+$/, "").replace(/\+/g, "-").replace(/\//g, "_");
  return `${b64({ alg: "HS512" })}.${b64(payload)}.sig`;
}

describe("tokenExpiry", () => {
  it("reads exp in milliseconds", () => {
    expect(tokenExpiry(jwt({ sub: "a", exp: 1_700_000_000 }))).toBe(1_700_000_000_000);
  });
  it("returns null for missing or broken tokens", () => {
    expect(tokenExpiry(null)).toBeNull();
    expect(tokenExpiry("not-a-token")).toBeNull();
    expect(tokenExpiry("a.###.c")).toBeNull();
    expect(tokenExpiry(jwt({ sub: "a" }))).toBeNull();
  });
});

describe("refreshDelay", () => {
  const now = 1_000_000_000_000;
  it("waits until the refresh window opens", () => {
    const token = jwt({ exp: (now + 3 * REFRESH_WINDOW_MS) / 1000 });
    expect(refreshDelay(token, now)).toBe(2 * REFRESH_WINDOW_MS);
  });
  it("refreshes at once inside the window", () => {
    expect(refreshDelay(jwt({ exp: (now + 60_000) / 1000 }), now)).toBe(0);
  });
  it("gives up on an expired or unreadable token", () => {
    expect(refreshDelay(jwt({ exp: (now - 1) / 1000 }), now)).toBeNull();
    expect(refreshDelay("x", now)).toBeNull();
  });
});

describe("isCredentialsCall", () => {
  it("matches login and register only", () => {
    expect(isCredentialsCall("/api/v1/customer/login")).toBe(true);
    expect(isCredentialsCall("/api/v1/customer/register")).toBe(true);
    expect(isCredentialsCall("/api/v1/auth/customer/profile")).toBe(false);
    expect(isCredentialsCall(undefined)).toBe(false);
  });
});

describe("clearSessionData", () => {
  it("removes every lylac key except those kept on sign-out", () => {
    localStorage.clear();
    for (const k of ["lylac-token", "lylac-cart", "lylac-cart-code", "lylac-wishlist", "lylac-theme", "lylac-shop-history", "other"]) {
      localStorage.setItem(k, "1");
    }
    clearSessionData(localStorage);
    expect(Object.keys({ ...localStorage }).sort()).toEqual(["lylac-shop-history", "lylac-theme", "other"]);
  });
});

describe("signInErrorMessage", () => {
  it("says invalid credentials on 401, not session expired", () => {
    expect(signInErrorMessage({ status: 401, message: "Bad credentials" })).toBe("Invalid email or password.");
  });
  it("names network failures", () => {
    expect(signInErrorMessage({ isNetwork: true })).toMatch(/reach the server/);
  });
});

describe("cookie session (ADR 0024)", () => {
  const now = 1_000_000_000_000;
  it("times the refresh from the session's end time", () => {
    expect(refreshDelayAt(now + REFRESH_WINDOW_MS + 5_000, now)).toBe(5_000);
    expect(refreshDelayAt(now + 1_000, now)).toBe(0);
    expect(refreshDelayAt(now - 1, now)).toBeNull();
    expect(refreshDelayAt(null, now)).toBeNull();
  });
  it("never waits longer than a browser timer can hold", () => {
    const days = 24 * 60 * 60 * 1000;
    expect(refreshDelayAt(now + 90 * days, now)).toBe(MAX_TIMER_MS);
    expect(refreshDelayAt(now + 20 * days, now)).toBe(20 * days - REFRESH_WINDOW_MS);
  });
  it("reads a stored session and ignores anything else", () => {
    expect(parseCookieSession(JSON.stringify({ csrf: "c", expires: 5 }))).toEqual({ csrf: "c", expires: 5 });
    expect(parseCookieSession(JSON.stringify({ csrf: "", expires: 5 }))).toBeNull();
    expect(parseCookieSession(JSON.stringify({ csrf: "c" }))).toBeNull();
    expect(parseCookieSession("not json")).toBeNull();
    expect(parseCookieSession(null)).toBeNull();
  });
});

describe("accountSyncMessage", () => {
  it("names lowered quantities first, then account carts that were added", () => {
    expect(accountSyncMessage({ merged: 1, reduced: ["X"], added: 0 })).toMatch(/lowered/);
    expect(accountSyncMessage({ merged: 1, reduced: [], added: 0 })).toMatch(/saved on your account/);
    expect(accountSyncMessage({ merged: 0, reduced: [], added: 2 })).toMatch(/saved on your account/);
    expect(accountSyncMessage({ merged: 0, reduced: [], added: 0 })).toBeNull();
  });
});
