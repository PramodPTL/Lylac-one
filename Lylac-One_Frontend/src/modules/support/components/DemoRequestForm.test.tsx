import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { requestDemo } from "../services/lead.service";
import { DemoRequestForm } from "./DemoRequestForm";

vi.mock("../services/lead.service", () => ({ requestDemo: vi.fn() }));
const send = vi.mocked(requestDemo);

const fill = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });
const submit = () => fireEvent.click(screen.getByRole("button", { name: "Request a demo" }));
const fillAll = () => {
  fill("Your name", "Asha");
  fill("Pharmacy name", "Test Medicals");
  fill("City or town", "Pune");
  fill("Phone number", "90000 00001");
};

describe("the demo request form", () => {
  beforeEach(() => {
    send.mockReset().mockResolvedValue();
  });
  afterEach(cleanup);

  it("sends the five answers and thanks the visitor", async () => {
    render(<DemoRequestForm />);
    fillAll();
    fill("Best time to call", "EVENING");
    submit();
    expect((await screen.findByRole("status")).textContent).toContain("We have your request");
    expect(send).toHaveBeenCalledWith({ name: "Asha", pharmacyName: "Test Medicals", city: "Pune", phone: "90000 00001", bestTime: "EVENING", website: "" });
  });

  it("names each missing answer and sends nothing", () => {
    render(<DemoRequestForm />);
    submit();
    expect(screen.getByRole("textbox", { name: "Your name", description: "Enter your name." })).toBeTruthy();
    expect(screen.getByRole("textbox", { name: "Phone number", description: "Enter a 10-digit phone number." })).toBeTruthy();
    expect(send).not.toHaveBeenCalled();
  });

  it("keeps what was typed when it did not arrive", async () => {
    send.mockRejectedValue({ status: 429, message: "Too many", isNetwork: false });
    render(<DemoRequestForm />);
    fillAll();
    submit();
    await waitFor(() => expect(screen.getByRole("alert").textContent).toContain("Wait 15 minutes"));
    expect(screen.getByLabelText("Pharmacy name")).toHaveProperty("value", "Test Medicals");
  });
});
