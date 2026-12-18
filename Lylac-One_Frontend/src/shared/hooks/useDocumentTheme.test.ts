import { act, renderHook, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { readDocumentTheme, useDocumentTheme } from "./useDocumentTheme";

describe("useDocumentTheme", () => {
  afterEach(() => document.documentElement.classList.remove("dark"));

  it("reads light without the dark class", () => {
    expect(readDocumentTheme()).toBe("light");
  });

  it("follows the dark class as it changes", async () => {
    const { result } = renderHook(() => useDocumentTheme());
    expect(result.current).toBe("light");
    act(() => document.documentElement.classList.add("dark"));
    await waitFor(() => expect(result.current).toBe("dark"));
    act(() => document.documentElement.classList.remove("dark"));
    await waitFor(() => expect(result.current).toBe("light"));
  });
});
