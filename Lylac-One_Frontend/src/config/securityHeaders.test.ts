import { describe, expect, it } from "vitest";
import { apiOrigin, contentSecurityPolicy, createNonce, STATIC_SECURITY_HEADERS } from "./securityHeaders";

function directive(policy: string, name: string): string[] {
  const part = policy.split("; ").find((d) => d.startsWith(`${name} `));
  return part ? part.split(" ").slice(1) : [];
}

describe("contentSecurityPolicy", () => {
  const policy = contentSecurityPolicy({ nonce: "abc123", apiUrl: "https://api.example.in/" });

  it("allows only this site to frame the storefront", () => {
    expect(directive(policy, "frame-ancestors")).toEqual(["'self'"]);
  });

  it("allows scripts only from this site or with the nonce", () => {
    const scripts = directive(policy, "script-src");
    expect(scripts).toEqual(["'self'", "'nonce-abc123'", "'strict-dynamic'"]);
    expect(scripts).not.toContain("'unsafe-inline'");
    expect(scripts).not.toContain("'unsafe-eval'");
  });

  it("lets the browser call the configured API", () => {
    expect(directive(policy, "connect-src")).toEqual(["'self'", "https://api.example.in"]);
  });

  it("blocks plugins and foreign base URLs", () => {
    expect(directive(policy, "object-src")).toEqual(["'none'"]);
    expect(directive(policy, "base-uri")).toEqual(["'self'"]);
  });

  it("adds eval and the reload websocket only for next dev", () => {
    const dev = contentSecurityPolicy({ nonce: "n", apiUrl: "http://localhost:8080", dev: true });
    expect(directive(dev, "script-src")).toContain("'unsafe-eval'");
    expect(directive(dev, "connect-src")).toEqual(["'self'", "http://localhost:8080", "ws:", "wss:"]);
  });
});

describe("apiOrigin", () => {
  it("keeps scheme, host and port only", () => {
    expect(apiOrigin("http://localhost:8080/api")).toBe("http://localhost:8080");
  });
  it("returns null for a missing or broken value", () => {
    expect(apiOrigin(undefined)).toBeNull();
    expect(apiOrigin("not a url")).toBeNull();
  });
});

describe("createNonce", () => {
  it("returns a different base64 value each time", () => {
    const a = createNonce();
    expect(a).toMatch(/^[A-Za-z0-9+/]+=*$/);
    expect(a).not.toBe(createNonce());
  });
});

describe("STATIC_SECURITY_HEADERS", () => {
  it("never allows framing by every site and sends no CORS headers", () => {
    const keys = STATIC_SECURITY_HEADERS.map((h) => h.key);
    expect(STATIC_SECURITY_HEADERS.find((h) => h.key === "X-Frame-Options")?.value).toBe("SAMEORIGIN");
    expect(keys.some((k) => k.startsWith("Access-Control-"))).toBe(false);
  });
});
