import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, within } from "@testing-library/react";
import { findTicket, sendTicket } from "../services/support.service";
import { TicketForm } from "./TicketForm";
import { TicketStatus } from "./TicketStatus";

vi.mock("../services/support.service", () => ({ sendTicket: vi.fn(), findTicket: vi.fn() }));
const send = vi.mocked(sendTicket);
const find = vi.mocked(findTicket);

const fill = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });

beforeEach(() => {
  send.mockReset().mockResolvedValue("LY-7KQ4M2XB");
  find.mockReset();
});
afterEach(cleanup);

describe("the ticket form", () => {
  it("offers matching answers first, then sends the ticket and shows its number", async () => {
    render(<TicketForm />);
    fill("What is it about?", "ORDER");
    expect(screen.getByRole("link", { name: /How do I cancel an order\?/ }).getAttribute("href")).toBe("/help/ordering/cancel-an-order");
    fill("Your name", "Asha");
    fill("Phone number", "9000000001");
    fill("Order number (optional)", "4001");
    fill("What happened?", "One strip is missing");
    fireEvent.click(screen.getByRole("button", { name: "Send" }));
    expect((await screen.findByRole("status")).textContent).toContain("LY-7KQ4M2XB");
    expect(send).toHaveBeenCalledWith(expect.objectContaining({ audience: "CUSTOMER", topic: "ORDER", orderNumber: "4001", website: "" }));
  });

  it("starts with the order it was opened from", () => {
    render(<TicketForm start={{ topic: "RETURN", orderNumber: "4001", pharmacyName: "City Care" }} />);
    expect(screen.getByLabelText("Order number (optional)")).toHaveProperty("value", "4001");
    expect(screen.getByLabelText("Pharmacy name (optional)")).toHaveProperty("value", "City Care");
  });

  it("changes the topics with who is asking, and drops an order the pharmacy form does not show", async () => {
    render(<TicketForm start={{ topic: "RETURN", orderNumber: "4001" }} />);
    fireEvent.click(screen.getByLabelText("I run a pharmacy"));
    const topics = within(screen.getByLabelText("What is it about?"));
    expect(topics.queryByText("An order")).toBeNull();
    expect(screen.getByLabelText("What is it about?")).toHaveProperty("value", "");
    fill("What is it about?", "BILLING");
    fill("Your name", "Ravi");
    fill("Phone number", "9000000002");
    fill("What happened?", "The stock report is empty");
    fireEvent.click(screen.getByRole("button", { name: "Send" }));
    await screen.findByRole("status");
    expect(send).toHaveBeenCalledWith(expect.objectContaining({ audience: "PHARMACY", topic: "BILLING", orderNumber: "" }));
  });

  it("names what is missing and sends nothing", () => {
    render(<TicketForm />);
    fill("Email (optional)", "asha");
    fireEvent.click(screen.getByRole("button", { name: "Send" }));
    for (const text of ["Choose what it is about.", "Enter your name.", "Enter a 10-digit phone number.", "Enter a full email address, or leave it empty.", "Write what happened."]) {
      expect(screen.getByText(text)).toBeTruthy();
    }
    expect(send).not.toHaveBeenCalled();
  });
});

describe("the ticket status", () => {
  const check = (number: string, phone: string) => {
    fill("Ticket number", number);
    fill("Your phone number", phone);
    fireEvent.click(screen.getByRole("button", { name: "Check" }));
  };

  it("shows the status and the answers", async () => {
    find.mockResolvedValue({
      number: "LY-7KQ4M2XB", topic: "ORDER", status: "WAITING", createdAt: "2026-12-31T05:00:00Z", updatedAt: "2026-12-31T06:00:00Z",
      replies: [{ message: "Please send us a photo.", createdAt: "2026-12-31T06:00:00Z" }],
    });
    render(<TicketStatus />);
    check("LY-7KQ4M2XB", "9000000001");
    const answer = await screen.findByRole("status");
    expect(answer.textContent).toContain("Waiting for you");
    expect(answer.textContent).toContain("Please send us a photo.");
  });

  it("says the same for a wrong number and a wrong phone", async () => {
    find.mockResolvedValue(null);
    render(<TicketStatus />);
    check("LY-22222222", "9000000001");
    expect((await screen.findByRole("alert")).textContent).toContain("No ticket has this number and phone number");
  });

  it("asks for both before it looks", () => {
    render(<TicketStatus />);
    check("LY-7KQ4M2XB", "12");
    expect(screen.getByRole("alert").textContent).toContain("10-digit phone number");
    expect(find).not.toHaveBeenCalled();
  });
});
