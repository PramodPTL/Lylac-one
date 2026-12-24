import { afterEach, describe, expect, it, vi } from "vitest";
import { act, cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState } from "react";

const service = vi.hoisted(() => ({ autocomplete: vi.fn() }));
vi.mock("@/modules/medicine/services/medicine.service", () => service);

import { StoreSearchBox } from "./StoreSearchBox";

function Box({ onSearch, recent = [] }: { onSearch: (term: string) => void; recent?: string[] }) {
  const [query, setQuery] = useState("");
  return (
    <StoreSearchBox
      storeCode="CITYCARE"
      idPrefix="test-search"
      label="Search medicines at City Care"
      placeholder="Search..."
      query={query}
      onQueryChange={setQuery}
      onSearch={onSearch}
      recent={recent}
    />
  );
}

const show = (ui: React.ReactNode) =>
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{ui}</QueryClientProvider>);

const typeText = async (box: HTMLElement, text: string) => {
  fireEvent.change(box, { target: { value: text } });
  // The box waits 300 ms after the last key before asking for suggestions.
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 350));
  });
};

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("store header search box (Phase 1, 1.1)", () => {
  it("shows this store's suggestions from 2 characters and picks one with the keyboard", async () => {
    service.autocomplete.mockResolvedValue(["Paracetamol 500 mg tablets", "Paracetamol syrup"]);
    const onSearch = vi.fn();
    show(<Box onSearch={onSearch} />);
    const box = screen.getByRole("combobox", { name: "Search medicines at City Care" });
    fireEvent.focus(box);
    await typeText(box, "p");
    expect(service.autocomplete).not.toHaveBeenCalled();

    await typeText(box, "para");
    expect(await screen.findByRole("option", { name: "Paracetamol syrup" })).toBeTruthy();
    expect(service.autocomplete).toHaveBeenCalledWith("para", "CITYCARE");
    expect(box.getAttribute("aria-expanded")).toBe("true");

    fireEvent.keyDown(box, { key: "ArrowDown" });
    fireEvent.keyDown(box, { key: "ArrowDown" });
    expect(box.getAttribute("aria-activedescendant")).toBe("test-search-suggestion-1");
    fireEvent.keyDown(box, { key: "Enter" });
    expect(onSearch).toHaveBeenCalledWith("Paracetamol syrup");
  });

  it("highlights the typed text as plain text", async () => {
    service.autocomplete.mockResolvedValue(["Paracetamol <b>500</b>"]);
    show(<Box onSearch={() => {}} />);
    const box = screen.getByRole("combobox");
    fireEvent.focus(box);
    await typeText(box, "para");
    const option = await screen.findByRole("option", { name: "Paracetamol <b>500</b>" });
    expect(option.querySelector("mark")?.textContent).toBe("Para");
    expect(option.querySelector("b")).toBeNull();
  });

  it("searches for the typed text on Enter and closes on Escape", async () => {
    service.autocomplete.mockResolvedValue([]);
    const onSearch = vi.fn();
    show(<Box onSearch={onSearch} />);
    const box = screen.getByRole("combobox");
    fireEvent.focus(box);
    await typeText(box, "zinc");
    expect(await screen.findByRole("option", { name: 'See all results for "zinc"' })).toBeTruthy();
    fireEvent.keyDown(box, { key: "Escape" });
    expect(box.getAttribute("aria-expanded")).toBe("false");
    fireEvent.keyDown(box, { key: "Enter" });
    expect(onSearch).toHaveBeenCalledWith("zinc");
  });

  it("lists recent searches when empty and says when suggestions fail", async () => {
    service.autocomplete.mockRejectedValue(new Error("down"));
    const onSearch = vi.fn();
    show(<Box onSearch={onSearch} recent={["ors", "vitamin c"]} />);
    const box = screen.getByRole("combobox");
    fireEvent.focus(box);
    expect(screen.getByRole("group", { name: "Recent searches" })).toBeTruthy();
    fireEvent.click(screen.getByRole("option", { name: "vitamin c" }));
    expect(onSearch).toHaveBeenCalledWith("vitamin c");

    fireEvent.focus(box);
    await typeText(box, "para");
    expect(await screen.findByText("Suggestions are unavailable right now.")).toBeTruthy();
    // The shopper can still search for the text.
    expect(screen.getByRole("option", { name: 'See all results for "para"' })).toBeTruthy();
  });
});
