import { describe, expect, it } from "vitest";
import { orderErrorMessage } from "./orderErrors";

describe("order error messages", () => {
  it("maps each status to plain words", () => {
    expect(orderErrorMessage({ status: 401 })).toContain("sign in");
    expect(orderErrorMessage({ status: 404 })).toBe("We couldn't find this order.");
    expect(orderErrorMessage({ status: 403 })).toBe("We couldn't find this order.");
    expect(orderErrorMessage({ status: 409 })).toContain("changed");
    expect(orderErrorMessage({ status: 400 })).toContain("could not be handled");
    expect(orderErrorMessage({ isNetwork: true })).toContain("offline");
  });

  it("never shows the server's own text", () => {
    expect(orderErrorMessage({ status: 500, message: "java.lang.NullPointerException at ..." }, "Fallback")).toBe("Fallback");
    expect(orderErrorMessage(null, "Fallback")).toBe("Fallback");
  });
});
