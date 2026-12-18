import { describe, expect, it } from "vitest";
import { normalizeStore } from "./store.service";
import type { ReadableMerchantStore } from "@/types/api";

describe("normalizeStore", () => {
  it("returns null without a store or a store code", () => {
    expect(normalizeStore(null)).toBeNull();
    expect(normalizeStore({ name: "No code" })).toBeNull();
  });

  it("maps the store's own profile", () => {
    const store: ReadableMerchantStore = {
      code: "CITYCARE",
      name: "City Care Pharmacy",
      phone: "9000000000",
      address: { address: "1 Test Road", city: "Bengaluru" },
      profile: {
        description: "Family pharmacy since 1998.",
        shortDescription: "Open late",
        coverImageUrl: "https://cdn.example.test/cover.jpg",
        whatsappNumber: "919000000001",
        supportEmail: "help@citycare.test",
        pharmacyLicenseNumber: "KA-RX-1234",
        drugLicenseNumber: "DL-5678",
        gstNumber: "29ABCDE1234F1Z5",
        licenseExpiryDate: "2030-03-31",
        latitude: 12.9716,
        longitude: 77.5946,
        acceptingOrders: false,
        verified: true,
      },
    };
    const normalized = normalizeStore(store)!;
    expect(normalized.description).toBe("Family pharmacy since 1998.");
    expect(normalized.shortDescription).toBe("Open late");
    expect(normalized.coverImageUrl).toBe("https://cdn.example.test/cover.jpg");
    expect(normalized.image).toBe("https://cdn.example.test/cover.jpg");
    expect(normalized.whatsappNumber).toBe("919000000001");
    expect(normalized.supportEmail).toBe("help@citycare.test");
    expect(normalized.pharmacyLicenseNumber).toBe("KA-RX-1234");
    expect(normalized.drugLicenseNumber).toBe("DL-5678");
    expect(normalized.gstNumber).toBe("29ABCDE1234F1Z5");
    expect(normalized.licenseExpiryDate).toBe("2030-03-31");
    expect(normalized.latitude).toBe(12.9716);
    expect(normalized.longitude).toBe(77.5946);
    expect(normalized.acceptingOrders).toBe(false);
    expect(normalized.isVerified).toBe(true);
    expect(normalized.address).toBe("1 Test Road, Bengaluru");
  });

  it("invents nothing for a store that has filled in nothing", () => {
    const normalized = normalizeStore({ code: "BARE", name: "Bare Pharmacy" })!;
    expect(normalized.image).toBeNull();
    expect(normalized.description).toBeUndefined();
    expect(normalized.isVerified).toBe(false);
    expect(normalized.acceptingOrders).toBe(true);
    expect(normalized.rating).toBeNull();
    expect(normalized.reviews).toBeNull();
    expect(normalized.deliveryTime).toBeNull();
    expect(normalized.isOpen).toBeNull();
    expect(normalized.minOrder).toBeNull();
    expect(normalized.discount).toBeNull();
    expect(normalized.hours).toBeNull();
    expect(normalized.categories).toEqual([]);
  });
});
