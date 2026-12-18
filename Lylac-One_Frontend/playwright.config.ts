import { defineConfig, devices } from "@playwright/test";

// Journey tests (testing strategy, plan module 0.5). They run against a production build
// served by `next start`, so build first: `npm run build && npm run test:e2e`.
// The real backend is not started here. The journeys (module 7.7) run against
// e2e/stub-api/server.mjs, a stand-in with two pharmacies, on the port the build calls:
// build with NEXT_PUBLIC_API_URL=http://localhost:8080 (as CI does), and stop a local backend
// on 8080 first. STUB_API_PORT moves the stand-in if the build calls another port.
const port = Number(process.env.E2E_PORT ?? 3100);
const apiPort = Number(process.env.STUB_API_PORT ?? 8080);

export default defineConfig({
  testDir: "./e2e",
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL: `http://localhost:${port}`,
    trace: "retain-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: [
    {
      command: "node e2e/stub-api/server.mjs",
      url: `http://localhost:${apiPort}/__health`,
      env: { STUB_API_PORT: String(apiPort) },
      reuseExistingServer: false,
      timeout: 30_000,
    },
    {
      command: `npx next start --port ${port}`,
      url: `http://localhost:${port}`,
      reuseExistingServer: !process.env.CI,
      timeout: 120_000,
    },
  ],
});
