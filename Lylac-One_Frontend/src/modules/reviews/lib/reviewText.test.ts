import { describe, expect, it } from "vitest";
import { draftProblem, monthLabel, reviewProblem, starShare, summaryLine } from "./reviewText";

describe("review words (storefront plan §9.3)", () => {
  it("turns refusal codes into plain words and keeps the server's message otherwise", () => {
    expect(reviewProblem({ data: { errorCode: "REVIEW_NOT_DELIVERED", message: "x" } })).toMatch(/once it has been delivered/);
    expect(reviewProblem({ data: { errorCode: "REVIEW_PRESCRIPTION" } })).toMatch(/Prescription and scheduled medicines are not reviewed/);
    expect(reviewProblem({ data: { errorCode: "SOMETHING_NEW", message: "Server words" } })).toBe("Server words");
    expect(reviewProblem(new Error("boom"))).toBe("That did not work. Please try again.");
  });

  it("checks the stars and the length before sending", () => {
    expect(draftProblem(0, "")).toBe("Choose from 1 to 5 stars.");
    expect(draftProblem(4, "a".repeat(1001))).toMatch(/1,000 characters/);
    expect(draftProblem(5, "Kind staff")).toBeNull();
  });

  it("shows the average only from three reviews", () => {
    expect(summaryLine({ average: null, count: 0, stars: [0, 0, 0, 0, 0] })).toBe("No reviews yet");
    expect(summaryLine({ average: null, count: 2, stars: [0, 0, 0, 1, 1] })).toBe("2 reviews");
    expect(summaryLine({ average: 4, count: 3, stars: [0, 0, 1, 1, 1] })).toBe("4.0 out of 5 from 3 reviews");
  });

  it("works out each star's share and the month", () => {
    expect(starShare({ average: 4, count: 4, stars: [0, 0, 1, 1, 2] }, 5)).toBe(50);
    expect(starShare({ average: null, count: 0, stars: [0, 0, 0, 0, 0] }, 5)).toBe(0);
    expect(monthLabel("2026-11")).toBe("November 2026");
    expect(monthLabel(null)).toBe("");
  });
});
