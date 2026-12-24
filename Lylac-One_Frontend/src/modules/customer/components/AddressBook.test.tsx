import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const service = vi.hoisted(() => ({
  MAX_ADDRESSES: 10,
  listAddresses: vi.fn(),
  createAddress: vi.fn(),
  editAddress: vi.fn(),
  deleteAddress: vi.fn(),
  makeDefaultAddress: vi.fn(),
}));
vi.mock("../services/address.service", () => service);
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => ({ isAuthed: true }) }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import { AddressBook } from "./AddressBook";

const address = (id: number, over: Record<string, unknown> = {}) => ({
  id,
  label: "HOME",
  customLabel: null,
  firstName: "Asha",
  lastName: "Rao",
  phone: "9876543210",
  addressLine: `${id} MG Road`,
  landmark: null,
  city: "Pune",
  stateProvince: null,
  country: "IN",
  postalCode: "411001",
  defaultAddress: false,
  ...over,
});

const show = () =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AddressBook />
    </QueryClientProvider>,
  );

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
  service.MAX_ADDRESSES = 10;
});

describe("address book screen (Phase 3b)", () => {
  it("lists the addresses with the default marked, and makes another the default", async () => {
    service.listAddresses.mockResolvedValue([address(1, { defaultAddress: true }), address(2, { label: "WORK" })]);
    service.makeDefaultAddress.mockResolvedValue(undefined);
    show();
    expect(await screen.findByText("1 MG Road")).toBeTruthy();
    expect(screen.getByText("Default")).toBeTruthy();
    expect(screen.getAllByRole("button", { name: /Make default/ })).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: /Make default\s*Work/ }));
    await waitFor(() => expect(service.makeDefaultAddress).toHaveBeenCalledWith(2));
  });

  it("adds a first address after checking the PIN code", async () => {
    service.listAddresses.mockResolvedValue([]);
    service.createAddress.mockResolvedValue(address(3, { defaultAddress: true }));
    show();
    fireEvent.click(await screen.findByRole("button", { name: /Add address/ }));
    expect(screen.getByText("Your first address becomes your default address.")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("First name"), { target: { value: "Asha" } });
    fireEvent.change(screen.getByLabelText("Phone"), { target: { value: "9876543210" } });
    fireEvent.change(screen.getByLabelText("House, street and area"), { target: { value: "3 MG Road" } });
    fireEvent.change(screen.getByLabelText("City"), { target: { value: "Pune" } });
    fireEvent.change(screen.getByLabelText("PIN code"), { target: { value: "4110" } });
    fireEvent.click(screen.getByRole("button", { name: "Add address" }));
    expect(await screen.findByText("Enter a 6-digit PIN code.")).toBeTruthy();
    expect(service.createAddress).not.toHaveBeenCalled();
    fireEvent.change(screen.getByLabelText("PIN code"), { target: { value: "411003" } });
    fireEvent.click(screen.getByRole("button", { name: "Add address" }));
    await waitFor(() =>
      expect(service.createAddress).toHaveBeenCalledWith(
        expect.objectContaining({ label: "HOME", addressLine: "3 MG Road", postalCode: "411003", country: "IN" }),
      ),
    );
  });

  it("asks for a custom name only with Other", async () => {
    service.listAddresses.mockResolvedValue([address(1, { defaultAddress: true })]);
    show();
    fireEvent.click(await screen.findByRole("button", { name: /Add address/ }));
    expect(screen.queryByLabelText(/Name for this address/)).toBeNull();
    fireEvent.click(screen.getByLabelText("Other"));
    expect(screen.getByLabelText(/Name for this address/)).toBeTruthy();
    expect(screen.getByLabelText("Make this my default address")).toBeTruthy();
  });

  it("stops offering to add at ten addresses", async () => {
    service.listAddresses.mockResolvedValue(Array.from({ length: 10 }, (_, i) => address(i + 1, { defaultAddress: i === 0 })));
    show();
    expect(await screen.findByText(/You can keep up to 10 addresses/)).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Add address/ })).toBeNull();
  });

  it("offers a retry when the addresses cannot be loaded", async () => {
    service.listAddresses.mockRejectedValue({ status: 500 });
    show();
    expect(await screen.findByRole("button", { name: "Try again" })).toBeTruthy();
  });
});
