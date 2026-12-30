// @vitest-environment node
import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { isStoreSlug, RESERVED_STORE_SLUGS } from "./storeSlug";

// The backend refuses these words for a store, the storefront never looks them up, and the SQL
// finds stores that already hold one. A word missing from one list hides a store or a page (ADR 0053).
const BACKEND = "../Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/utils/StoreSlugs.java";
const SQL = "../docs/operations/reserved-store-slugs.sql";

const sorted = (words: Iterable<string>) => [...words].sort();

function wordsIn(file: string, block: RegExp, word: RegExp): string[] {
  const found = block.exec(readFileSync(file, "utf8"));
  if (!found) throw new Error(`No reserved word list found in ${file}`);
  return [...found[1].matchAll(word)].map((match) => match[1]);
}

describe("reserved store addresses", () => {
  const storefront = sorted(RESERVED_STORE_SLUGS);

  it("match the backend's list", () => {
    expect(sorted(wordsIn(BACKEND, /RESERVED = Set\.of\(([\s\S]*?)\);/, /"([^"]+)"/g))).toEqual(storefront);
  });

  it("match the SQL check for existing stores", () => {
    expect(sorted(wordsIn(SQL, /IN \(([\s\S]*?)\)\s*ORDER BY/, /'([^']+)'/g))).toEqual(storefront);
  });

  it("cover every page of the brand site plan", () => {
    const pages = [
      "for-pharmacies", "how-it-works", "help", "contact", "about", "trust", "legal", "medicines",
      "categories", "account", "pharmacies", "stories", "health", "updates", "support",
    ];
    expect(pages.filter((page) => isStoreSlug(page))).toEqual([]);
  });
});
