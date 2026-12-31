import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { CompanyFactText } from "./CompanyFactText";

afterEach(cleanup);

describe("CompanyFactText", () => {
  it("labels a sample", () => {
    render(<CompanyFactText fact={{ value: "+91 00000 00000", sample: true }} href={null} />);
    expect(screen.getByText("Sample")).toBeTruthy();
    expect(screen.queryByRole("link")).toBeNull();
  });

  it("shows a real value as its link, with no label", () => {
    render(<CompanyFactText fact={{ value: "+91 98765 43210", sample: false }} href="tel:+919876543210" />);
    expect(screen.getByRole("link").getAttribute("href")).toBe("tel:+919876543210");
    expect(screen.queryByText("Sample")).toBeNull();
  });
});
