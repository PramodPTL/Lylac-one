import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const content = vi.hoisted(() => ({ value: {} as Record<string, unknown> }));
vi.mock("./StoreShell", () => ({
  useStoreShell: () => ({
    store: { code: "CITY", slug: "city-care", name: "City Care", content: content.value }, theme: {}, brand: {}, details: {},
  }),
}));
vi.mock("@/modules/order/services/order.service", () => ({ listPaymentMethods: async () => [] }));
vi.mock("@/modules/reviews/components/StoreReviewsBlock", () => ({ StoreReviewsBlock: () => null }));

import { StoreAboutPage } from "./StoreAboutPage";

afterEach(cleanup);

const open = (value: Record<string, unknown>) => {
  content.value = value;
  render(
    <QueryClientProvider client={new QueryClient()}>
      <StoreAboutPage />
    </QueryClientProvider>,
  );
};

describe("a pharmacy's policies on its information page", () => {
  it("shows each policy with its whole text, as plain text", () => {
    open({ policies: [{ policyType: "RETURN", title: "Returns", content: "Within 7 days.\n<b>Sealed</b> packs only." }], pages: [] });
    expect(screen.getByRole("heading", { name: "Returns" })).toBeTruthy();
    expect(screen.getByText(/<b>Sealed<\/b> packs only\./)).toBeTruthy();
  });

  it("leaves the part out when the pharmacy wrote none", () => {
    open({ policies: [], pages: [] });
    expect(screen.queryByText("Policies and pages")).toBeNull();
  });
});
