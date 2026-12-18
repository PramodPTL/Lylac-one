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
    // Still broken by existing code (counts in testing-strategy.md). Warnings until the screens
    // they sit in are cleaned up. no-explicit-any, immutability and purity are errors again
    // since phase 7 (modules 7.3 and 7.6).
    rules: {
      "react/no-unescaped-entities": "warn", // 9
      "react-hooks/set-state-in-effect": "warn", // 2
    },
  },
];

export default config;
