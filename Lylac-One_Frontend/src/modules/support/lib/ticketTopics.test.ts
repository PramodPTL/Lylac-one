import { describe, expect, it } from "vitest";
import { helpTopic } from "@/modules/brand/content/help/articles";
import { asksForOrder, reportProblemHref, TICKET_TOPICS, ticketStart, topicsFor } from "./ticketTopics";

describe("ticket topics", () => {
  it("lead to help topics that exist", () => {
    for (const { help } of TICKET_TOPICS) if (help) expect(helpTopic(help), help).not.toBeNull();
  });

  it("differ for customers and pharmacies", () => {
    expect(topicsFor("CUSTOMER").map((topic) => topic.value)).not.toContain("BILLING");
    expect(topicsFor("PHARMACY").map((topic) => topic.value)).not.toContain("ORDER");
    expect(asksForOrder("CUSTOMER", "RETURN")).toBe(true);
    expect(asksForOrder("CUSTOMER", "ACCOUNT")).toBe(false);
    expect(asksForOrder("PHARMACY", "COMPLAINT")).toBe(false);
  });

  it("carry an order from its page to the form, and nothing else", () => {
    const href = reportProblemHref({ id: 4001, pharmacyName: "City Care & Co" });
    const query = Object.fromEntries(new URL(href, "http://localhost").searchParams);
    expect(ticketStart(query)).toEqual({ topic: "RETURN", orderNumber: "4001", pharmacyName: "City Care & Co" });
  });

  it("ignore what the form does not know", () => {
    expect(ticketStart({ topic: "BILLING", order: "4001; drop", pharmacy: ["a", "b"] })).toEqual({ topic: undefined, orderNumber: undefined, pharmacyName: undefined });
    expect(ticketStart({ pharmacy: "x".repeat(500) }).pharmacyName).toHaveLength(160);
  });
});
