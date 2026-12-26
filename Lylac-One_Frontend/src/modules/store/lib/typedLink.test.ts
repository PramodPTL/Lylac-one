import { describe, expect, it } from "vitest";
import { linkTarget, parseTypedLink, whatsappHref } from "./typedLink";

const store = { slug: "city-care", name: "City Care" };

// Storefront plan §7.4 (P12): a section's link names what it leads to, never a free address.
describe("typed links", () => {
  it("reads known link types and drops anything else", () => {
    expect(parseTypedLink({ type: "CATEGORY", id: 42 })).toEqual({ type: "CATEGORY", id: 42 });
    expect(parseTypedLink({ type: "SEARCH", term: "  vitamin c " })).toEqual({ type: "SEARCH", term: "vitamin c" });
    expect(parseTypedLink({ type: "URL", url: "https://elsewhere.test" })).toBeNull();
    expect(parseTypedLink({ type: "PRODUCT", id: -1 })).toBeNull();
    expect(parseTypedLink({ type: "PRODUCT", id: "7" })).toBeNull();
    expect(parseTypedLink("CATEGORY")).toBeNull();
  });

  it("leads only inside the store, or to the store's own phone and WhatsApp", () => {
    expect(linkTarget({ type: "CATEGORY", id: 42 }, store, {})).toEqual({ href: "/city-care/category/42", external: false });
    expect(linkTarget({ type: "PRODUCT", id: 7 }, store, {})?.href).toBe("/city-care/product/product-7");
    expect(linkTarget({ type: "ABOUT" }, store, {})?.href).toBe("/city-care/about");
    expect(linkTarget({ type: "CALL" }, store, { phone: "+91 98220 01234" })).toEqual({ href: "tel:+919822001234", external: true });
    expect(linkTarget({ type: "CALL" }, store, {})).toBeNull();
    expect(linkTarget({ type: "WHATSAPP" }, store, {})).toBeNull();
    // articles arrive in R5
    expect(linkTarget({ type: "ARTICLE", id: 3 }, store, {})).toEqual({ href: "/health?article=3", external: false });
  });

  it("opens WhatsApp with a greeting naming the store and no medicine", () => {
    expect(whatsappHref("+91 98220 01234", "City Care")).toBe(
      "https://wa.me/919822001234?text=Hello%20City%20Care%2C%20I%20would%20like%20to%20place%20an%20order.",
    );
  });
});
