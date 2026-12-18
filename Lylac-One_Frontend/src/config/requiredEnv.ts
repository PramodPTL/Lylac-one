/**
 * Lylac-One: storefront settings that a production build must have.
 *
 * NEXT_PUBLIC_* values are copied into the browser bundle at build time, so a build without
 * them would silently fall back to localhost. `next build` calls checkRequiredEnv() from
 * next.config.ts and stops with a clear message instead. Local dev keeps the fallbacks.
 */
export const REQUIRED_ENV = {
  NEXT_PUBLIC_API_URL: "Base URL of the Lylac-One API, for example https://api.example.in",
  NEXT_PUBLIC_STORE_CODE: "Code of the store the storefront opens by default, for example DEFAULT",
} as const;

export function findEnvProblems(env: Record<string, string | undefined>): string[] {
  const problems: string[] = [];
  for (const [name, hint] of Object.entries(REQUIRED_ENV)) {
    if (!env[name]?.trim()) {
      problems.push(`${name} is not set (${hint}).`);
    }
  }
  const apiUrl = env.NEXT_PUBLIC_API_URL?.trim();
  if (apiUrl) {
    let url: URL | null = null;
    try {
      url = new URL(apiUrl);
    } catch {
      url = null;
    }
    if (!url || (url.protocol !== "http:" && url.protocol !== "https:")) {
      problems.push(`NEXT_PUBLIC_API_URL must be an http or https URL; got "${apiUrl}".`);
    } else if (apiUrl.endsWith("/")) {
      problems.push(`NEXT_PUBLIC_API_URL must not end with "/"; got "${apiUrl}".`);
    }
  }
  return problems;
}

export function checkRequiredEnv(env: Record<string, string | undefined> = process.env): void {
  const problems = findEnvProblems(env);
  if (problems.length > 0) {
    throw new Error(
      "Storefront configuration is incomplete:\n  - " +
        problems.join("\n  - ") +
        "\nSet these in the build environment, or copy .env.example to .env.local for a local build."
    );
  }
}
