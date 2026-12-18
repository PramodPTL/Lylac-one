import { describe, expect, it } from "vitest";
import { canOptimiseImage, imageHosts, imageRemotePatterns, isLocalHost } from "./imageHosts";

const env = { NEXT_PUBLIC_API_URL: "https://api.lylac.example", NEXT_PUBLIC_IMAGE_HOSTS: "cdn.lylac.example, http://img.example:8443" };

describe("image hosts", () => {
  it("lists the API host and the extra hosts", () => {
    expect(imageRemotePatterns(env)).toEqual([
      { protocol: "https", hostname: "api.lylac.example", pathname: "/**" },
      { protocol: "https", hostname: "cdn.lylac.example", pathname: "/**" },
      { protocol: "http", hostname: "img.example", port: "8443", pathname: "/**" },
    ]);
  });

  it("leaves out local and private hosts, which the optimiser refuses", () => {
    expect(imageHosts({ NEXT_PUBLIC_API_URL: "http://localhost:8080" })).toEqual([]);
    expect(isLocalHost("192.168.1.4")).toBe(true);
    expect(isLocalHost("172.20.0.1")).toBe(true);
    expect(isLocalHost("172.40.0.1")).toBe(false);
    expect(isLocalHost("api.lylac.example")).toBe(false);
  });

  it("optimises site paths and listed hosts only", () => {
    const hosts = imageHosts(env);
    expect(canOptimiseImage("/logo.png", hosts)).toBe(true);
    expect(canOptimiseImage("https://api.lylac.example/static/p/1.jpg", hosts)).toBe(true);
    expect(canOptimiseImage("http://api.lylac.example/static/p/1.jpg", hosts)).toBe(false);
    expect(canOptimiseImage("https://images.pexels.com/a.jpg", hosts)).toBe(false);
    expect(canOptimiseImage("//evil.example/a.jpg", hosts)).toBe(false);
    expect(canOptimiseImage("data:image/png;base64,AAAA", hosts)).toBe(false);
    expect(canOptimiseImage(null, hosts)).toBe(false);
  });
});
