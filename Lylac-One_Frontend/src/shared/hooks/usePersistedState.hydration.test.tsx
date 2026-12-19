import { afterEach, describe, expect, it } from "vitest";
import { act } from "react";
import { hydrateRoot } from "react-dom/client";
import { renderToString } from "react-dom/server";
import { usePersistedState } from "./usePersistedState";

function Area() {
  const [area] = usePersistedState("lylac-test-area", "Choose location");
  return <p>{area}</p>;
}

afterEach(() => window.localStorage.clear());

describe("stored values and hydration", () => {
  it("hydrates the server's text first, then shows the stored value", async () => {
    const container = document.createElement("div");
    // The server has no storage.
    container.innerHTML = renderToString(<Area />);
    window.localStorage.setItem("lylac-test-area", JSON.stringify("Koregaon Park"));
    const errors: unknown[] = [];
    (globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;
    await act(async () => {
      hydrateRoot(container, <Area />, { onRecoverableError: (error) => errors.push(error) });
    });
    expect(errors).toEqual([]);
    expect(container.textContent).toBe("Koregaon Park");
    expect(window.localStorage.getItem("lylac-test-area")).toBe(JSON.stringify("Koregaon Park"));
  });
});
