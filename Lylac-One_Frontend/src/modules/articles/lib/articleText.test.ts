import { describe, expect, it } from "vitest";
import { articleDate, articleDescription, knownBlocks, readingTime } from "./articleText";

describe("article text helpers (storefront plan R5)", () => {
  it("writes dates in Indian English and reading time in minutes", () => {
    expect(articleDate("2026-03-03T10:00:00Z")).toBe("3 March 2026");
    expect(articleDate(null)).toBe("");
    expect(articleDate("not a date")).toBe("");
    expect(readingTime(0)).toBe("1 min read");
    expect(readingTime(6)).toBe("6 min read");
  });

  it("keeps only blocks it knows and never a picture from elsewhere", () => {
    const blocks = knownBlocks([
      { type: "HEADING", text: "Why" },
      { type: "PARAGRAPH", text: " " },
      { type: "LIST", items: ["", "One"] },
      { type: "IMAGE", src: "https://elsewhere.test/a.png", alt: "x" },
      { type: "IMAGE", src: "/static/files/a.png", alt: "Label" },
      { type: "VIDEO", text: "x" },
      { type: "CALLOUT", text: "Ask" },
      "junk",
    ]);
    expect(blocks.map((b) => b.type)).toEqual(["HEADING", "LIST", "IMAGE", "CALLOUT"]);
    expect(knownBlocks(null)).toEqual([]);
  });

  it("cuts the search description at 160 characters", () => {
    expect(articleDescription(null, "Short.")).toBe("Short.");
    expect(articleDescription("x".repeat(200), "s")).toHaveLength(160);
  });
});
