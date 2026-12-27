import { afterEach, describe, expect, it } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import { ArticleBody } from "./ArticleBody";
import { english } from "@/i18n/translate";
import { ArticleCard } from "./ArticleCard";

afterEach(cleanup);

describe("article components (storefront plan R5)", () => {
  it("draws blocks as text, never as markup", () => {
    const { container } = render(
      <ArticleBody blocks={[
        { type: "HEADING", text: "Why it matters" },
        { type: "PARAGRAPH", text: "Plain <b>words</b>" },
        { type: "LIST", items: ["One", "Two"], ordered: true },
        { type: "CALLOUT", text: "Ask your pharmacist." },
      ]} />,
    );
    expect(screen.getByRole("heading", { level: 2, name: "Why it matters" })).toBeTruthy();
    expect(screen.getByText("Plain <b>words</b>")).toBeTruthy();
    expect(container.querySelector("b")).toBeNull();
    expect(container.querySelectorAll("ol li")).toHaveLength(2);
    expect(screen.getByText("Ask your pharmacist.").tagName).toBe("ASIDE");
  });

  it("names the reviewer on a card and links to the article", () => {
    render(<ul><ArticleCard t={english} article={{ id: 1, slug: "storing", title: "Storing medicines", summary: "Where to keep them.",
      category: "Using medicines safely", readingMinutes: 3, canonicalPath: "/health/storing",
      reviewer: { name: "A Reviewer", qualification: "B.Pharm" } }} /></ul>);
    expect(screen.getByRole("link", { name: "Storing medicines" }).getAttribute("href")).toBe("/health/storing");
    expect(screen.getByText(/Reviewed by A Reviewer, B.Pharm/)).toBeTruthy();
  });
});
