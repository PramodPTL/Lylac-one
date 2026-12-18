// Storefront lint (ADR 0012). Next's recommended rules plus Core Web Vitals and TypeScript.
// Rules that the existing code breaks in many places are lowered to warnings for now and
// listed in docs/development/testing-strategy.md; later plan modules turn them back to errors.
import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";

const config = [
  ...nextVitals,
  ...nextTs,
  {
    ignores: [".next/**", "node_modules/**", "playwright-report/**", "test-results/**", "next-env.d.ts"],
  },
  {
    // Broken by existing code on 2026-12-18 (counts in testing-strategy.md). Warnings until the
    // plan module that cleans each area up switches it back to an error.
    rules: {
      "@typescript-eslint/no-explicit-any": "warn", // 29: module 7.6 strict TypeScript
      "react/no-unescaped-entities": "warn", // 14: module 7.3 view cleanup
      "react-hooks/set-state-in-effect": "warn", // 4: modules 2.1 and 7.3
      "react-hooks/immutability": "warn", // 1: module 7.3
      "react-hooks/purity": "warn", // 1: module 7.3
      "@typescript-eslint/no-require-imports": "warn", // 2: config files, module 7.5
    },
  },
];

export default config;
