// @vitest-environment node
import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import ts from "typescript";
import { describe, expect, it } from "vitest";
import gu from "./messages/gu.json";
import hi from "./messages/hi.json";
import kn from "./messages/kn.json";
import pa from "./messages/pa.json";

// Every text given to t(), t.rich() or msg() in the source.
function textsInTheCode(): Set<string> {
  const texts = new Set<string>();
  const add = (node: ts.Expression): void => {
    if (ts.isStringLiteralLike(node)) texts.add(node.text);
    else if (ts.isConditionalExpression(node)) [node.whenTrue, node.whenFalse].forEach(add);
    else if (ts.isParenthesizedExpression(node)) add(node.expression);
  };
  const visit = (node: ts.Node): void => {
    if (ts.isCallExpression(node) && node.arguments[0] && /^(t|t\.rich|msg|useT\(\))$/.test(node.expression.getText())) {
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

const names = (text: string) => [...new Set(text.match(/\{\w+\}/g) ?? [])].sort();
const texts = textsInTheCode();

describe.each(Object.entries({ hi, gu, kn, pa }))("messages/%s.json", (_language, file) => {
  const messages: Record<string, string> = file;

  it("translates every text in the code", () => {
    expect(texts.size).toBeGreaterThan(1000);
    expect([...texts].filter((text) => !messages[text]?.trim())).toEqual([]);
  });

  it("holds no text that the code no longer uses", () => {
    expect(Object.keys(messages).filter((text) => !texts.has(text))).toEqual([]);
  });

  it("keeps the {names} of every text", () => {
    expect(Object.entries(messages).filter(([text, value]) => names(text).join() !== names(value).join())).toEqual([]);
  });
});
