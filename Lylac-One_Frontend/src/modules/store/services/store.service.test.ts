import { afterEach, describe, expect, it, vi } from "vitest";
import api, { API_BASE } from "@/lib/api";
import { getStoreBySlug, normalizeStore } from "./store.service";
import type { ReadableMerchantStore } from "@/types/api";

describe("normalizeStore", () => {
  it("returns null without a store or a store code", () => {
    expect(normalizeStore(null)).toBeNull();
    expect(normalizeStore({ name: "No code" })).toBeNull();
  });

  it("shows an uploaded logo, which the API sends as logo.path", () => {
    const normalized = normalizeStore({
      code: "CITYCARE",
      name: "City Care",
      logo: { path: "https://cdn.example.test/logo.png" },
    } as ReadableMerchantStore)!;
    expect(normalized.logoUrl).toBe("https://cdn.example.test/logo.png");
  });

  it("loads a cover picture chosen in the admin, saved as a path, from the API host", () => {
    const normalized = normalizeStore({
      code: "CITYCARE",
      name: "City Care",
      profile: { coverImageUrl: "/static/files/CITYCARE/IMAGE/cover.jpg" },
    } as ReadableMerchantStore)!;
    expect(normalized.coverImageUrl).toBe(`${API_BASE}/static/files/CITYCARE/IMAGE/cover.jpg`);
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
        fssaiNumber: "12345678901234",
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
    expect(normalized.fssaiNumber).toBe("12345678901234");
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

describe("getStoreBySlug", () => {
  afterEach(() => vi.restoreAllMocks());

  it("resolves the slug to the store code, then reads that store", async () => {
    const get = vi.spyOn(api, "get").mockImplementation(async (url: string) => {
      if (url === "/api/v1/store/slug/city-care") return { data: { code: "CITYCARE" } };
      if (url === "/api/v1/merchant/store/CITYCARE/details")
        return { data: { id: 4, code: "CITYCARE", name: "City Care", profile: { slug: "city-care" } } };
      throw new Error(`unexpected ${url}`);
    });
    const store = await getStoreBySlug("City-Care");
    expect(store?.code).toBe("CITYCARE");
    expect(store?.slug).toBe("city-care");
    expect(get).toHaveBeenCalledTimes(2);
  });

  it("makes no call for a reserved word or a bad shape", async () => {
    const get = vi.spyOn(api, "get");
    expect(await getStoreBySlug("cart")).toBeNull();
    expect(await getStoreBySlug("favicon.ico")).toBeNull();
    expect(get).not.toHaveBeenCalled();
  });

  it("is null for a slug no store has, and rethrows other errors", async () => {
    vi.spyOn(api, "get").mockRejectedValueOnce({ status: 404, message: "no", isNetwork: false });
    expect(await getStoreBySlug("nowhere")).toBeNull();
    vi.spyOn(api, "get").mockRejectedValueOnce({ message: "down", isNetwork: true });
    await expect(getStoreBySlug("nowhere")).rejects.toMatchObject({ isNetwork: true });
  });
});
