import { describe, expect, it } from "vitest";
import { errorCodeOf, isOfferRefusal, offerConditions, offerEnds, offerProblem, offerValue } from "./offerText";

const percent = { code: "SAVE10", title: "Ten", kind: "PERCENT" as const, value: 10, minOrder: 300, maxDiscount: 50, signInRequired: true };

describe("offer text (storefront plan §8.8)", () => {
  it("says what you get and on what conditions", () => {
    expect(offerValue(percent)).toBe("10% off");
    expect(offerValue({ kind: "FLAT", value: 30 })).toBe("₹30.00 off");
    expect(offerConditions(percent)).toEqual(["On orders of ₹300.00 or more", "Up to ₹50.00 off", "Sign in to use it"]);
    expect(offerConditions({ ...percent, kind: "FLAT", minOrder: null, signInRequired: false })).toEqual([]);
  });

  it("writes the end in India time as sent", () => {
    expect(offerEnds("2027-01-31T23:59")).toBe("Ends 31 Jan 2027, 11:59 PM");
    expect(offerEnds("2027-02-01T00:05")).toBe("Ends 1 Feb 2027, 12:05 AM");
    expect(offerEnds(null)).toBe("");
  });

  it("gives the shopper the reason a code gives nothing", () => {
    expect(offerProblem({ errorCode: "OFFER_MIN_ORDER", amountToUnlock: 80 })).toBe("Add ₹80.00 more to use this offer.");
    expect(offerProblem({ errorCode: "OFFER_SIGN_IN" })).toBe("Sign in to use this offer.");
    expect(offerProblem({ errorCode: "OFFER_NO_ELIGIBLE_ITEMS" })).toContain("Not valid on prescription medicines.");
    expect(offerProblem({ errorCode: "SOMETHING", message: "From the server." })).toBe("From the server.");
  });

  it("reads the error code from an API error", () => {
    const error = { status: 409, message: "x", isNetwork: false, data: { errorCode: "OFFER_USED_UP" } };
    expect(errorCodeOf(error)).toBe("OFFER_USED_UP");
    expect(isOfferRefusal(error)).toBe(true);
    expect(isOfferRefusal({ status: 400, message: "x" })).toBe(false);
  });
});
