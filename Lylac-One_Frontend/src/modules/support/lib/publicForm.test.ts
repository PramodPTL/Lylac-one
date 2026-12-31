import { describe, expect, it } from "vitest";
import { isPhone, sendProblem } from "./publicForm";

describe("public forms", () => {
  it("read an Indian phone number however it is typed", () => {
    for (const phone of ["9000000001", "+91 90000 00001", "090000-00001", "0291 2000000"]) expect(isPhone(phone), phone).toBe(true);
    for (const phone of ["", "12345", "00000 00000", "+1 202 555 0100", "phone"]) expect(isPhone(phone), phone).toBe(false);
  });

  it("say what the visitor can do when the form did not arrive", () => {
    expect(sendProblem({ status: 429, message: "x" })).toMatch(/15 minutes/);
    expect(sendProblem({ status: 400, message: "Enter a 10-digit phone number." })).toBe("Enter a 10-digit phone number.");
    expect(sendProblem({ status: 500, message: "Request failed with status code 500" })).toMatch(/did not reach us/);
    expect(sendProblem(null)).toMatch(/did not reach us/);
  });
});
