import { describe, expect, it } from "vitest";
import { HELP_TOPICS } from "../content/help/articles";
import { popularHelp, searchHelp } from "./helpSearch";

const found = (query: string) => searchHelp(query).map(({ article }) => article.slug);

describe("the help centre", () => {
  it("has seven topics and 20 to 25 articles, each address used once", () => {
    const slugs = HELP_TOPICS.flatMap((topic) => topic.articles.map((article) => article.slug));
    expect(HELP_TOPICS).toHaveLength(7);
    expect(slugs.length).toBeGreaterThanOrEqual(20);
    expect(slugs.length).toBeLessThanOrEqual(25);
    expect(new Set(slugs).size).toBe(slugs.length);
    for (const slug of [...slugs, ...HELP_TOPICS.map((topic) => topic.slug)]) expect(slug).toMatch(/^[a-z]+(-[a-z]+)*$/);
    expect(popularHelp().length).toBeGreaterThanOrEqual(5);
  });

  it("finds an article by its title, by another word for it and by the start of a word", () => {
    expect(found("cancel")[0]).toBe("cancel-an-order");
    expect(found("refund")).toContain("get-money-back");
    expect(found("chemist")).toContain("find-a-pharmacy");
    expect(found("prescr")).toContain("prescription-medicines");
    expect(found("How do I cancel my order?")[0]).toBe("cancel-an-order");
  });

  it("finds nothing for an empty search or a word it does not have", () => {
    expect(found("  ")).toEqual([]);
    expect(found("submarine")).toEqual([]);
    expect(found("cancel submarine")).toEqual([]);
  });

  it("makes no promise the product does not keep", () => {
    const text = JSON.stringify(HELP_TOPICS);
    expect(text).not.toMatch(/24\s?[x×]\s?7|licensed|verified|government|GST compliant|within \d+ (minutes|hours)/i);
  });
});
