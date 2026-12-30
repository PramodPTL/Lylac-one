import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { PolicyDocument } from "../../components/PolicyDocument";
import { BRAND_PAGES } from "../../lib/brandPaths";
import { createElement } from "react";
import { ABOUT, TRUST_POINTS } from "../about";
import { LEGAL_DOCUMENTS, legalDocument, unreviewedDocuments } from "./documents";

afterEach(cleanup);

describe("legal documents", () => {
  it("are the seven of the plan, each with an address", () => {
    const addresses = Object.values(BRAND_PAGES).map((page) => page.path).filter((path) => path.startsWith("/legal/"));
    expect(LEGAL_DOCUMENTS.map((document) => `/legal/${document.slug}`).sort()).toEqual([...addresses].sort());
    expect(LEGAL_DOCUMENTS).toHaveLength(7);
    expect(legalDocument("nothing")).toBeUndefined();
  });

  it("say they are drafts until a lawyer has checked them", () => {
    const terms = legalDocument("terms")!;
    render(createElement(PolicyDocument, { document: { ...terms, reviewed: false } }));
    expect(screen.getByRole("note").textContent).toBe("Draft, to be reviewed by a lawyer");
    cleanup();
    render(createElement(PolicyDocument, { document: { ...terms, reviewed: true } }));
    expect(screen.queryByRole("note")).toBeNull();
    expect(unreviewedDocuments([{ ...terms, reviewed: true }])).toEqual([]);
  });

  it("make no claim the plan rules out", () => {
    const text = JSON.stringify([LEGAL_DOCUMENTS, ABOUT, TRUST_POINTS]);
    expect(text).not.toMatch(/verified pharmac|licensed e-pharmacy|government approved|24\s*[x×]\s*7|GST compliant/i);
    // company facts come from company.ts only
    expect(text).not.toMatch(/@|\+91|example\.com|Jodhpur/);
  });
});
