import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";

const orders = vi.hoisted(() => ({ downloadOrderDocument: vi.fn() }));
const toast = vi.hoisted(() => ({ error: vi.fn(), success: vi.fn() }));
vi.mock("@/services", () => ({ orderApi: orders }));
vi.mock("sonner", () => ({ toast }));

import { OrderDocuments } from "./OrderDocuments";

const none = { state: "none" as const, number: "" };

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("order documents (Phase 4, 4.2 and N3)", () => {
  it("tells a customer of a store off the ERP to ask for a bill", () => {
    render(<OrderDocuments orderId={7} storeCode="CITYCARE" storeName="City Care" invoice={none} creditNote={none} />);
    expect(screen.getByText("City Care does not issue invoices online. Ask the pharmacy for a bill.")).toBeTruthy();
    expect(screen.queryByRole("button")).toBeNull();
  });

  it("says when the invoice comes before it is issued", () => {
    render(<OrderDocuments orderId={7} storeCode="CITYCARE" storeName="City Care" invoice={{ state: "pending", number: "" }} creditNote={none} />);
    expect(screen.getByText("The invoice is issued when the pharmacy sends or hands over your order.")).toBeTruthy();
    expect(screen.queryByRole("button")).toBeNull();
  });

  it("downloads the invoice and the credit note from the order's own store", async () => {
    const createObjectURL = vi.fn(() => "blob:doc");
    Object.assign(URL, { createObjectURL, revokeObjectURL: vi.fn() });
    const click = vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {});
    orders.downloadOrderDocument.mockResolvedValue({ blob: new Blob(["%PDF"]), fileName: "invoice-SI-1.pdf" });
    render(
      <OrderDocuments
        orderId={7}
        storeCode="CITYCARE"
        storeName="City Care"
        invoice={{ state: "ready", number: "SI/1" }}
        creditNote={{ state: "ready", number: "CN/1" }}
      />,
    );
    expect(screen.getByText(/cancelled after it was invoiced/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Download tax invoice SI/1" }));
    await waitFor(() => expect(click).toHaveBeenCalledTimes(1));
    expect(orders.downloadOrderDocument).toHaveBeenCalledWith(7, "CITYCARE", "invoice", "SI/1");
    fireEvent.click(screen.getByRole("button", { name: "Download credit note CN/1" }));
    await waitFor(() => expect(orders.downloadOrderDocument).toHaveBeenCalledWith(7, "CITYCARE", "credit-note", "CN/1"));
    click.mockRestore();
  });

  it("reports a document that is not there without raw server text", async () => {
    orders.downloadOrderDocument.mockRejectedValue({ status: 404, message: "No document for order 7" });
    render(<OrderDocuments orderId={7} storeCode="CITYCARE" storeName="City Care" invoice={{ state: "ready", number: "SI/1" }} creditNote={none} />);
    fireEvent.click(screen.getByRole("button", { name: "Download tax invoice SI/1" }));
    await waitFor(() => expect(toast.error).toHaveBeenCalledWith("This document is not available yet."));
  });
});
