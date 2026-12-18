/**
 * Lylac-One: which images the storefront resizes and compresses itself (plan module 7.5).
 *
 * Next.js only optimises pictures from hosts listed in next.config.ts. Those are the API
 * host (product and store pictures) and any extra hosts in NEXT_PUBLIC_IMAGE_HOSTS
 * (comma-separated, for example a CDN). Pictures from anywhere else, and from a local or
 * private address, which the optimiser refuses, are shown as they are, loaded lazily.
 */

export type ImageHostPattern = { protocol: "http" | "https"; hostname: string; port?: string; pathname: string };

function parseHost(value: string): URL | null {
  try {
    return new URL(value.includes("://") ? value : `https://${value}`);
  } catch {
    return null;
  }
}

/** Hosts whose pictures may be optimised, from the API URL and NEXT_PUBLIC_IMAGE_HOSTS. */
export function imageHosts(env: Record<string, string | undefined>): URL[] {
  const values = [env.NEXT_PUBLIC_API_URL ?? "", ...(env.NEXT_PUBLIC_IMAGE_HOSTS ?? "").split(",")];
  return values
    .map((value) => value.trim())
    .filter(Boolean)
    .map(parseHost)
    .filter((url): url is URL => url !== null && !isLocalHost(url.hostname));
}

/** next.config.ts remotePatterns for the hosts above. */
export function imageRemotePatterns(env: Record<string, string | undefined>): ImageHostPattern[] {
  return imageHosts(env).map((url) => ({
    protocol: url.protocol === "http:" ? "http" : "https",
    hostname: url.hostname,
    ...(url.port ? { port: url.port } : {}),
    pathname: "/**",
  }));
}

/** True for addresses the optimiser will not fetch: localhost and private networks. */
export function isLocalHost(hostname: string): boolean {
  const host = hostname.toLowerCase().replace(/^\[|\]$/g, "");
  if (host === "localhost" || host.endsWith(".localhost") || host === "::1") return true;
  const parts = host.split(".").map(Number);
  if (parts.length !== 4 || parts.some((part) => !Number.isInteger(part))) return false;
  const [a, b] = parts;
  return a === 127 || a === 10 || a === 0 || (a === 172 && b >= 16 && b <= 31) || (a === 192 && b === 168) || (a === 169 && b === 254);
}

/** Whether a picture address can go through the optimiser: a site path or a listed host. */
export function canOptimiseImage(src: string | null | undefined, hosts: URL[]): boolean {
  if (!src) return false;
  if (src.startsWith("/") && !src.startsWith("//")) return true;
  let url: URL;
  try {
    url = new URL(src);
  } catch {
    return false;
  }
  if (url.protocol !== "https:" && url.protocol !== "http:") return false;
  return hosts.some((host) => host.protocol === url.protocol && host.host === url.host);
}
