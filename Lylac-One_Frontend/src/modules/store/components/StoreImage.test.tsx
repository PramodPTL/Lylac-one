import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { StoreImage } from "./StoreImage";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe("store picture", () => {
  it("gives way to the fallback when it cannot be loaded", () => {
    render(<StoreImage src="/logo.jpg" alt="City Care logo" fallback={<span>C</span>} />);

    fireEvent.error(screen.getByAltText("City Care logo"));

    expect(screen.queryByAltText("City Care logo")).toBeNull();
    expect(screen.getByText("C")).toBeTruthy();
  });

  it("notices a picture that failed before the page became interactive", async () => {
    vi.spyOn(HTMLImageElement.prototype, "complete", "get").mockReturnValue(true);
    vi.spyOn(HTMLImageElement.prototype, "naturalWidth", "get").mockReturnValue(0);
    HTMLImageElement.prototype.decode = () => Promise.reject(new Error("broken"));
    const onFail = vi.fn();

    render(<StoreImage src="/logo.jpg" alt="City Care logo" onFail={onFail} />);

    await waitFor(() => expect(screen.queryByAltText("City Care logo")).toBeNull());
    expect(onFail).toHaveBeenCalled();
  });
});
