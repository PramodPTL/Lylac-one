import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { asLanguage, LANGUAGE_COOKIE } from "./languages";
import { LanguageProvider, useT } from "./LanguageProvider";
import { LanguageSelect } from "./LanguageSelect";
import { createTranslate, english } from "./translate";

const refresh = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh }) }));

afterEach(() => {
  document.cookie = `${LANGUAGE_COOKIE}=; Path=/; Max-Age=0`;
  refresh.mockClear();
});

describe("asLanguage", () => {
  it("knows the five languages and reads anything else as English", () => {
    expect(["en", "hi", "gu", "kn", "pa"].map(asLanguage)).toEqual(["en", "hi", "gu", "kn", "pa"]);
    expect(["fr", "", undefined, null, "__proto__"].map(asLanguage)).toEqual(["en", "en", "en", "en", "en"]);
  });
});

describe("createTranslate", () => {
  const t = createTranslate("hi", { "Order {id} of {name}": "{name} का ऑर्डर {id}", Cart: "कार्ट" });

  it("puts the values where the translation wants them", () => {
    expect(t("Order {id} of {name}", { id: 0, name: "$& {id}" })).toBe("$& {id} का ऑर्डर 0");
  });

  it("shows the English text when there is no translation", () => {
    expect(t("Not translated {id}", { id: 7 })).toBe("Not translated 7");
    expect(t("constructor")).toBe("constructor");
    expect(english("Cart")).toBe("Cart");
  });

  it("keeps the digits 0 to 9 in dates", () => {
    expect(new Date(2026, 11, 27).toLocaleDateString(t.locale)).toMatch(/27/);
  });

  it("places elements inside a text", () => {
    const { container } = render(<p>{t.rich("Order {id} of {name}", { id: <b>7</b>, name: "Asha" })}</p>);
    expect(container.innerHTML).toBe("<p>Asha का ऑर्डर <b>7</b></p>");
  });
});

describe("LanguageSelect", () => {
  function Word() {
    return <p>{useT()("Cart")}</p>;
  }

  it("shows the current language, keeps a new choice in the cookie and refreshes the page", () => {
    render(
      <LanguageProvider language="hi" messages={{ Cart: "कार्ट", Language: "भाषा" }}>
        <Word />
        <LanguageSelect />
      </LanguageProvider>,
    );
    screen.getByText("कार्ट");
    const select = screen.getByRole<HTMLSelectElement>("combobox", { name: "भाषा" });
    expect(select.value).toBe("hi");

    fireEvent.change(select, { target: { value: "pa" } });
    expect(document.cookie).toContain(`${LANGUAGE_COOKIE}=pa`);
    expect(refresh).toHaveBeenCalledOnce();
  });
});
