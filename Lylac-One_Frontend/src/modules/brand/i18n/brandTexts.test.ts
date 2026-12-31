// @vitest-environment node
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import ts from "typescript";
import { describe, expect, it } from "vitest";
import mainGu from "@/i18n/messages/gu.json";
import mainHi from "@/i18n/messages/hi.json";
import mainKn from "@/i18n/messages/kn.json";
import mainPa from "@/i18n/messages/pa.json";
import { createTranslate } from "@/i18n/translate";
import { ABOUT, TRUST_POINTS } from "../content/about";
import { liveFeatureGroups } from "../content/features";
import { CONTROL, OWNER_FAQS, PROBLEMS } from "../content/forPharmacies";
import { HELP_TOPICS } from "../content/help/articles";
import { CUSTOMER_STEPS, PHARMACY_STEPS } from "../content/howItWorks";
import { PLANS } from "../content/pricing";
import { UPDATES } from "../content/updates";
import { withBrandTexts } from "./brandTexts";
import gu from "./gu.json";
import hi from "./hi.json";
import kn from "./kn.json";
import pa from "./pa.json";

// Every text given to b(), b.rich() or brandMsg() in the source.
function textsInTheCode(): string[] {
  const texts: string[] = [];
  const add = (node: ts.Expression): void => {
    if (ts.isStringLiteralLike(node)) texts.push(node.text);
    else if (ts.isConditionalExpression(node)) [node.whenTrue, node.whenFalse].forEach(add);
    else if (ts.isParenthesizedExpression(node)) add(node.expression);
  };
  const visit = (node: ts.Node): void => {
    if (ts.isCallExpression(node) && node.arguments[0] && /^(b|b\.rich|brandMsg)$/.test(node.expression.getText())) {
      add(node.arguments[0]);
    }
    ts.forEachChild(node, visit);
  };
  const files = readdirSync("src", { recursive: true, encoding: "utf8" });
  for (const file of files.filter((name) => /\.tsx?$/.test(name) && !/\.test\./.test(name))) {
    const kind = file.endsWith("x") ? ts.ScriptKind.TSX : ts.ScriptKind.TS;
    visit(ts.createSourceFile(file, readFileSync(join("src", file), "utf8"), ts.ScriptTarget.Latest, true, kind));
  }
  return texts;
}

/** The texts of the content files, without the fields a visitor never reads. */
function textsInTheContent(): string[] {
  const hidden = new Set(["id", "slug", "audience", "words", "status", "popular", "groups", "date"]);
  const read = (value: unknown): string[] => {
    if (typeof value === "string") return [value];
    if (Array.isArray(value)) return value.flatMap(read);
    if (value && typeof value === "object") return Object.entries(value).flatMap(([key, part]) => (hidden.has(key) ? [] : read(part)));
    return [];
  };
  return read([ABOUT, TRUST_POINTS, liveFeatureGroups(), PLANS, PROBLEMS, CONTROL, OWNER_FAQS, CUSTOMER_STEPS, PHARMACY_STEPS, HELP_TOPICS, UPDATES]);
}

const names = (text: string) => [...new Set(text.match(/\{\w+\}|<\/?\w+>/g) ?? [])].sort().join();
const texts = new Set([...textsInTheCode(), ...textsInTheContent()]);
const languages: Record<string, { own: Record<string, string>; main: Record<string, string> }> = {
  hi: { own: hi, main: mainHi },
  gu: { own: gu, main: mainGu },
  kn: { own: kn, main: mainKn },
  pa: { own: pa, main: mainPa },
};

describe.each(Object.entries(languages))("the brand pages in %s", (_language, { own, main }) => {
  it("are translated in full", () => {
    expect(texts.size).toBeGreaterThan(250);
    expect([...texts].filter((text) => !(own[text] ?? main[text])?.trim())).toEqual([]);
  });

  it("have no text that is unused, or is in the main file already", () => {
    expect(Object.keys(own).filter((text) => !texts.has(text) || text in main)).toEqual([]);
  });

  it("keep the {names} and tags of every text", () => {
    expect(Object.entries(own).filter(([text, value]) => names(text) !== names(value))).toEqual([]);
  });
});

describe("withBrandTexts", () => {
  it("reads the brand texts first, then the main texts, then the English", () => {
    const b = withBrandTexts(createTranslate("hi", { Cart: "कार्ट", Help: "main" }), createTranslate("hi", { Help: "मदद" }), { Help: "मदद" });
    expect([b("Help"), b("Cart"), b("Not there")]).toEqual(["मदद", "कार्ट", "Not there"]);
  });
});
