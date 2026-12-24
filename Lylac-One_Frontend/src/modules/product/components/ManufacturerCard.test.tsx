import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";

const api = vi.hoisted(() => ({ getManufacturer: vi.fn() }));
vi.mock("@/modules/medicine/services/medicine.service", () => api);

import { ManufacturerCard } from "./ManufacturerCard";

const wrap = (node: ReactNode) =>
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{node}</QueryClientProvider>);

afterEach(() => {
  cleanup();
  api.getManufacturer.mockReset();
});

describe("ManufacturerCard", () => {
  it("shows the brand's name, description and a link to its products", async () => {
    api.getManufacturer.mockResolvedValue({ id: 3, code: "acme", description: { name: "Acme", description: "<p>Makes medicines.</p>" } });
    wrap(<ManufacturerCard id={3} code="acme" storeCode="CITYCARE" moreHref="/city-care/search?brand=3" />);
    expect(await screen.findByRole("heading", { name: "About Acme" })).toBeTruthy();
    expect(screen.getByText("Makes medicines.")).toBeTruthy();
    expect(screen.getByRole("link", { name: "More from Acme" }).getAttribute("href")).toBe("/city-care/search?brand=3");
    expect(api.getManufacturer).toHaveBeenCalledWith(3, "CITYCARE");
  });

  it("stays hidden for the sign-up placeholder brand and when the brand cannot be read", async () => {
    const { container } = wrap(<ManufacturerCard id={1} code="DEFAULT" storeCode="CITYCARE" moreHref="/x" />);
    expect(api.getManufacturer).not.toHaveBeenCalled();
    expect(container.textContent).toBe("");
    cleanup();
    api.getManufacturer.mockResolvedValue(null);
    const other = wrap(<ManufacturerCard id={9} code="other" storeCode="CITYCARE" moreHref="/x" />);
    await vi.waitFor(() => expect(api.getManufacturer).toHaveBeenCalled());
    expect(other.container.textContent).toBe("");
  });
});
