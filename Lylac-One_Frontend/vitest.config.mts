// Unit tests for services, hooks and mappers (ADR 0012). Journey tests use Playwright instead.
import { fileURLToPath } from "node:url";
import react from "@vitejs/plugin-react";
import { defineConfig } from "vitest/config";

const src = (path: string) => fileURLToPath(new URL(`./src/${path}`, import.meta.url));

export default defineConfig({
  plugins: [react()],
  resolve: {
    // Same aliases as tsconfig.json; the more specific ones first.
    alias: [
      { find: /^@\/components\/ui\/(.*)$/, replacement: src("shared/components/ui/$1") },
      { find: /^@\/components\/(.*)$/, replacement: src("shared/components/$1") },
      { find: /^@\/hooks\/(.*)$/, replacement: src("shared/hooks/$1") },
      { find: /^@\/lib\/constants\/(.*)$/, replacement: src("shared/utils/constants/$1") },
      { find: /^@\/lib\/services$/, replacement: src("services/index") },
      { find: /^@\/services$/, replacement: src("services/index") },
      { find: /^@\/(.*)$/, replacement: src("$1") },
    ],
  },
  test: {
    include: ["src/**/*.test.{ts,tsx}"],
    environment: "jsdom",
    setupFiles: ["./vitest.setup.ts"],
  },
});
